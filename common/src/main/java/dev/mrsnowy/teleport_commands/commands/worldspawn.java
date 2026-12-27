package dev.mrsnowy.teleport_commands.commands;

import static dev.mrsnowy.teleport_commands.utils.Tools.getSafeBlockPos;
import static net.minecraft.commands.Commands.argument;

import java.util.Optional;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;

import dev.mrsnowy.teleport_commands.Constants;
import dev.mrsnowy.teleport_commands.TeleportCommands;
import dev.mrsnowy.teleport_commands.common.TeleportCommand;
import dev.mrsnowy.teleport_commands.storage.ConfigManager;
import dev.mrsnowy.teleport_commands.utils.Tools;
import dev.mrsnowy.teleport_commands.utils.Translator;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

public class worldspawn implements TeleportCommand{
    TeleportCommands teleportCommands;
    Translator translator;

    @Override
	public String getName() {
		return "worldspawn";
	}

	@Override
	public String getDescription() {
	    return "Teleports you to the world spawn";
	}

	@Override
	public boolean isEnabled(ConfigManager configManager) {
		return configManager.config.commands.worldSpawn.isEnabled();
	}

	@Override
	public void setEnabled(boolean enabled, ConfigManager configManager, MinecraftServer server) {
	    configManager.config.commands.worldSpawn.setEnabled(enabled, configManager, server);
	}

    public worldspawn(TeleportCommands teleportCommands) {
        this.teleportCommands = teleportCommands;
        this.translator = teleportCommands.translator;
    }

    @Override
    public void register(CommandDispatcher<CommandSourceStack> commandDispatcher) {
        commandDispatcher.register(Commands.literal(teleportCommands.configManager.config.commands.worldSpawn.getCommand())
                .requires(source -> source.getPlayer() != null)
                .executes(context -> {
                    final ServerPlayer player = context.getSource().getPlayerOrException();

                    try {
                        toWorldSpawn(player, false);

                    } catch (Exception error) {
                        Constants.LOGGER.error("Error while going to the worldspawn! => ", error);
                        // player.displayClientMessage(getTranslation("commands.teleport_commands.common.teleportError", player).withStyle(ChatFormatting.RED, ChatFormatting.BOLD), true);
                        throw new SimpleCommandExceptionType(translator.getTranslation("commands.teleport_commands.common.executionError", player)).create();
                    }
                    return 0;
                })
                .then(argument("Disable Safety", BoolArgumentType.bool())
                        .requires(source -> source.getPlayer() != null)
                        .executes(context -> {
                            final boolean safety = BoolArgumentType.getBool(context, "Disable Safety");
                            final ServerPlayer player = context.getSource().getPlayerOrException();

                            try {
                                toWorldSpawn(player, safety);
                            } catch (Exception error) {
                                Constants.LOGGER.error("Error while going to the worldspawn! => ", error);
                                throw new SimpleCommandExceptionType(translator.getTranslation("commands.teleport_commands.common.executionError", player)).create();
                            }
                            return 0;
                        })));
    }

    private void toWorldSpawn(ServerPlayer player, boolean safetyDisabled) throws Exception {
        String worldId = teleportCommands.configManager.config.commands.worldSpawn.getWorld_id();

        ServerLevel world = Tools.getWorldLevel(player.server, worldId).orElse(null);
        if (world == null) {
            String errorString = String.format("The configured world_id \"%s\" of WorldSpawn is not a valid world!", worldId);

            Constants.LOGGER.error(errorString);
            throw new Exception(errorString);
        }

        BlockPos worldSpawn = world.getSharedSpawnPos();

        if (!safetyDisabled) {
            Optional<BlockPos> teleportData = getSafeBlockPos(worldSpawn, world);

            if (teleportData.isPresent()) {
                BlockPos safeBlockPos = teleportData.get();

                // check if the player is already at this location
                if (player.blockPosition().equals(safeBlockPos) && player.level() == world) {
                    player.displayClientMessage(translator.getTranslation("commands.teleport_commands.worldspawn.same", player).withStyle(ChatFormatting.AQUA), true);
                } else {
                    // add 0.5 to center it in the middle :P
                    Vec3 teleportPos = new Vec3(safeBlockPos.getX() + 0.5, safeBlockPos.getY(), safeBlockPos.getZ() + 0.5);
                    teleportCommands.teleporter.queue(player, world, teleportPos, "commands.teleport_commands.worldspawn.go");
                }
            } else {
                Tools.sendSafetyWarning(player, "/" + teleportCommands.configManager.config.commands.worldSpawn.getCommand() + " true", translator);
            }
        } else {

            if (player.blockPosition().equals(worldSpawn) && player.level() == world) {
                player.displayClientMessage(translator.getTranslation("commands.teleport_commands.worldspawn.same", player).withStyle(ChatFormatting.AQUA), true);
            } else {
                // add 0.5 to center it in the middle :P
                Vec3 teleportPos = new Vec3(worldSpawn.getX() + 0.5, worldSpawn.getY(), worldSpawn.getZ() + 0.5);
                teleportCommands.teleporter.queue(player, world, teleportPos, "commands.teleport_commands.worldspawn.go");
            }
        }
    }
}
