package dev.mrsnowy.teleport_commands.commands;

import static net.minecraft.commands.Commands.argument;

import java.util.Optional;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;

import dev.mrsnowy.teleport_commands.Constants;
import dev.mrsnowy.teleport_commands.TeleportCommands;
import dev.mrsnowy.teleport_commands.common.DeathLocation;
import dev.mrsnowy.teleport_commands.common.TeleportCommand;
import dev.mrsnowy.teleport_commands.storage.ConfigManager;
import dev.mrsnowy.teleport_commands.utils.Tools;
import dev.mrsnowy.teleport_commands.utils.Translator;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

public class back implements TeleportCommand {
    TeleportCommands teleportCommands;
    Translator translator;

	@Override
	public String getName() {
	    return "back";
	}

	@Override
	public String getDescription() {
	    return "Teleports you to the location where you last died.";
	}

	@Override
	public boolean isEnabled(ConfigManager configManager) {
		return configManager.config.commands.back.isEnabled();
	}

	@Override
	public void setEnabled(boolean enabled, ConfigManager configManager, MinecraftServer server) {
	    configManager.config.commands.back.setEnabled(enabled, configManager, server);
	}

	@Override
	public void register(CommandDispatcher<CommandSourceStack> commandDispatcher) {

	    commandDispatcher.register(Commands.literal(this.teleportCommands.configManager.config.commands.back.getCommand())
            .requires(source -> source.getPlayer() != null)
            .executes(context -> {
                CommandSourceStack source = context.getSource();
                ServerPlayer player = source.getPlayerOrException();

                try {
                    ToDeathLocation(player, player.server, false, teleportCommands);
                } catch (Exception e) {
                    Constants.LOGGER.error("Error while going back! => ", e);
                    // player.displayClientMessage(getTranslation("commands.teleport_commands.common.teleportError", player).withStyle(ChatFormatting.RED, ChatFormatting.BOLD), true);
                    throw new SimpleCommandExceptionType(translator.getTranslation("commands.teleport_commands.common.executionError", player)).create();
                }
                return 0;
            })
            .then(argument("Disable Safety", BoolArgumentType.bool())
                .requires(source -> source.getPlayer() != null)
                .executes(context -> {
                    final boolean safety = BoolArgumentType.getBool(context, "Disable Safety");
                    ServerPlayer player = context.getSource().getPlayerOrException();

                    try {
                        ToDeathLocation(player, player.server, safety, teleportCommands);
                    } catch (Exception e) {
                        Constants.LOGGER.error("Error while going back! => ", e);
                        throw new SimpleCommandExceptionType(translator.getTranslation("commands.teleport_commands.common.executionError", player)).create();
                    }
                    return 0;
                }))
        );
	}

	// -----

	public back(TeleportCommands teleportCommands) {
        this.teleportCommands = teleportCommands;
        this.translator = teleportCommands.translator;
    }

    // Gets the DeathLocation of the player and teleports the player to it
    private void ToDeathLocation(ServerPlayer player, MinecraftServer server, boolean safetyDisabled, TeleportCommands teleportCommands) throws Exception {

        DeathLocation deathLocation = teleportCommands.deathLocationStorage
            .getDeathLocation(player.getStringUUID())
            .orElse(null);

        if (deathLocation == null) {
            player.displayClientMessage(translator.getTranslation("commands.teleport_commands.common.noLocation", player).withStyle(ChatFormatting.RED), true);
            return;
        }

        // Get the world, otherwise give a warning and error message
        ServerLevel deathLocationWorld = deathLocation.getWorld(server).orElse(null);

        if (deathLocationWorld == null) {
            Constants.LOGGER.warn("({}) Error while going back! \nCouldn't find a world with the id: \"{}\" \nAvailable worlds: {}",
                    player.getName().getString(),
                    deathLocation.getWorldString(),
                    Tools.getWorldIds(server));

            player.displayClientMessage(translator.getTranslation("commands.teleport_commands.common.worldNotFound", player)
                    .withStyle(ChatFormatting.RED, ChatFormatting.BOLD), true);

            return;
        }

        BlockPos teleportBlockPos;

        // Sets the teleportBlockPos based on if it should do safety checking
        if (!safetyDisabled) {
            Optional<BlockPos> safeBlockPos = Tools.getSafeBlockPos(deathLocation.getBlockPos(), deathLocationWorld);

            // Check if there is a safe BlockPos
            if (safeBlockPos.isEmpty()) {
                Tools.sendSafetyWarning(player, "/" + teleportCommands.configManager.config.commands.back.getCommand() + " true", translator);
                return;
            } else {
                teleportBlockPos = safeBlockPos.get();
            }
        } else {
            // no checking needed, just set it.
            teleportBlockPos = deathLocation.getBlockPos();
        }

        // check if the player is already at this location (in the same world)
        if (player.blockPosition().equals(teleportBlockPos) && player.serverLevel() == deathLocationWorld) {
            player.displayClientMessage(translator.getTranslation("commands.teleport_commands.back.same", player).withStyle(ChatFormatting.AQUA), true);

        } else {
            // teleport the player!
            Vec3 teleportPos = new Vec3(teleportBlockPos.getX() + 0.5, teleportBlockPos.getY(), teleportBlockPos.getZ() + 0.5);

            teleportCommands.teleporter.queue(player, deathLocationWorld, teleportPos,
                "commands.teleport_commands.back.go", new MutableComponent[] {}, () -> {
                    if (teleportCommands.configManager.config.commands.back.isDeleteAfterTeleport()) {
                        teleportCommands.deathLocationStorage.removeDeathLocation(player.getStringUUID(), deathLocation);
                    }
                }
            );
        }
    }
}
