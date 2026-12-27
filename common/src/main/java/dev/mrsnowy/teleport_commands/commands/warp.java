package dev.mrsnowy.teleport_commands.commands;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import dev.mrsnowy.teleport_commands.Constants;
import dev.mrsnowy.teleport_commands.TeleportCommands;
import dev.mrsnowy.teleport_commands.common.NamedLocation;
import dev.mrsnowy.teleport_commands.common.TeleportCommand;
import dev.mrsnowy.teleport_commands.storage.ConfigManager;
import dev.mrsnowy.teleport_commands.suggestions.WarpSuggestionProvider;
import dev.mrsnowy.teleport_commands.utils.Translator;
import dev.mrsnowy.teleport_commands.utils.Tools;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Optional;

import static net.minecraft.commands.Commands.argument;

public class warp implements TeleportCommand {
    TeleportCommands teleportCommands;
    Translator translator;

    public warp(TeleportCommands teleportCommands) {
        this.teleportCommands = teleportCommands;
        this.translator = teleportCommands.translator;
    }

    @Override
	public String getName() {
		return "warp";
	}

	@Override
	public String getDescription() {
	    return "Warps are op managed locations that all players can teleport to.";
	}

	@Override
	public boolean isEnabled(ConfigManager configManager) {
		return configManager.config.commands.warp.isEnabled();
	}

	@Override
	public void setEnabled(boolean enabled, ConfigManager configManager, MinecraftServer server) {
	    configManager.config.commands.warp.setEnabled(enabled, configManager, server);
	}

   	@Override
	public void register(CommandDispatcher<CommandSourceStack> commandDispatcher) {
        commandDispatcher.register(Commands.literal("setwarp")
            .requires(source ->
                source.getPlayer() != null &&
                source.hasPermission(4)
            )
            .then(argument("name", StringArgumentType.string())
                .executes(context -> {
                    final String name = StringArgumentType.getString(context, "name");
                    final ServerPlayer player = context.getSource().getPlayerOrException();

                    try {
                        SetWarp(player, name);

                    } catch (Exception e) {
                        Constants.LOGGER.error("Error while setting the warp!", e);
                        player.displayClientMessage(translator.getTranslation("commands.teleport_commands.warp.setError", player).withStyle(ChatFormatting.RED, ChatFormatting.BOLD), true);
                        throw new com.mojang.brigadier.exceptions.SimpleCommandExceptionType(net.minecraft.network.chat.Component.literal("Teleport command failed; see server log.")).create();
                    }
                    return 0;
                })
            )
        );

        commandDispatcher.register(Commands.literal("warp")
            .requires(source -> source.getPlayer() != null)
            .then(argument("name", StringArgumentType.string())
                .suggests(new WarpSuggestionProvider(teleportCommands))
                .executes(context -> {
                    final String name = StringArgumentType.getString(context, "name");
                    final ServerPlayer player = context.getSource().getPlayerOrException();

                    try {
                        GoToWarp(player, name, teleportCommands);

                    } catch (Exception e) {
                        Constants.LOGGER.error("Error while going to the warp!",e);
                        player.displayClientMessage(translator.getTranslation("commands.teleport_commands.warp.goError", player).withStyle(ChatFormatting.RED, ChatFormatting.BOLD), true);
                        throw new com.mojang.brigadier.exceptions.SimpleCommandExceptionType(net.minecraft.network.chat.Component.literal("Teleport command failed; see server log.")).create();
                    }
                    return 0;
                })
            )
        );

        commandDispatcher.register(Commands.literal("delwarp")
                .requires(source ->
                    source.getPlayer() != null &&
                    source.hasPermission(4)
                )
                .then(argument("name", StringArgumentType.string()).suggests(new WarpSuggestionProvider(teleportCommands))
                    .executes(context -> {
                        final String name = StringArgumentType.getString(context, "name");
                        final ServerPlayer player = context.getSource().getPlayerOrException();

                        try {
                            DeleteWarp(player, name, teleportCommands);

                        } catch (Exception e) {
                            Constants.LOGGER.error("Error while deleting to the warp!", e);
                            player.displayClientMessage(translator.getTranslation("commands.teleport_commands.warp.deleteError", player).withStyle(ChatFormatting.RED, ChatFormatting.BOLD), true);
                            throw new com.mojang.brigadier.exceptions.SimpleCommandExceptionType(net.minecraft.network.chat.Component.literal("Teleport command failed; see server log.")).create();
                        }
                        return 0;
                    })
                )
        );

        commandDispatcher.register(Commands.literal("renamewarp")
                .requires(source ->
                    source.getPlayer() != null &&
                    source.hasPermission(4)
                )
                .then(argument("name", StringArgumentType.string()).suggests(new WarpSuggestionProvider(teleportCommands))
                    .then(argument("newName", StringArgumentType.string())
                        .executes(context -> {
                            final String name = StringArgumentType.getString(context, "name");
                            final String newName = StringArgumentType.getString(context, "newName");
                            final ServerPlayer player = context.getSource().getPlayerOrException();

                            try {
                                RenameWarp(player, name, newName, teleportCommands);
                            } catch (Exception e) {
                                Constants.LOGGER.error("Error while renaming the warp!", e);
                                player.displayClientMessage(translator.getTranslation("commands.teleport_commands.warp.renameError", player).withStyle(ChatFormatting.RED, ChatFormatting.BOLD), true);
                                throw new com.mojang.brigadier.exceptions.SimpleCommandExceptionType(net.minecraft.network.chat.Component.literal("Teleport command failed; see server log.")).create();
                            }
                            return 0;
                        })
                    )
                ));

        commandDispatcher.register(Commands.literal("warps")
                .requires(source -> source.getPlayer() != null)
                .executes(context -> {
                    final ServerPlayer player = context.getSource().getPlayerOrException();

                    try {
                        PrintWarps(player, teleportCommands);

                    } catch (Exception e) {
                        Constants.LOGGER.error("Error while printing warps!", e);
                        player.displayClientMessage(translator.getTranslation("commands.teleport_commands.warps.error", player).withStyle(ChatFormatting.RED, ChatFormatting.BOLD), true);
                        throw new com.mojang.brigadier.exceptions.SimpleCommandExceptionType(net.minecraft.network.chat.Component.literal("Teleport command failed; see server log.")).create();
                    }
                    return 0;
                })
        );
    }

    private void SetWarp(ServerPlayer player, String warpName) throws Exception {
        warpName = warpName.toLowerCase();

        BlockPos blockPos = new BlockPos(player.getBlockX(), player.getBlockY(), player.getBlockZ());
        String worldString = player.serverLevel().dimension().location().toString();

        // Create the NamedLocation
        NamedLocation warp = new NamedLocation(warpName, blockPos, worldString);

        // Adds the warp, returns true if the warp already exists
        boolean warpExists = teleportCommands.storageManager.storage.addWarp(warp, teleportCommands.storageManager);

        if (warpExists) {
            // Display error message that the warp already exists
            player.displayClientMessage(translator.getTranslation("commands.teleport_commands.warp.exists", player).withStyle(ChatFormatting.RED), true);
        } else {
            // Display message that the home as been set
            player.displayClientMessage(translator.getTranslation("commands.teleport_commands.warp.set", player), true);
        }
    }

    private void GoToWarp(ServerPlayer player, String warpName, TeleportCommands teleportCommands) throws Exception {
        warpName = warpName.toLowerCase();

        // Gets warp
        Optional<NamedLocation> optionalWarp = teleportCommands.storageManager.storage.getWarp(warpName);
        if (optionalWarp.isEmpty()) {
            player.displayClientMessage(translator.getTranslation("commands.teleport_commands.warp.notFound", player).withStyle(ChatFormatting.RED), true);
            return;
        }

        NamedLocation warp = optionalWarp.get();

        // Get the world, otherwise give a warning and error message
        Optional<ServerLevel> optionalWorld = warp.getWorld(teleportCommands.server);

        if (optionalWorld.isEmpty()) {
            Constants.LOGGER.warn("({}) Error while going to the warp \"{}\"! \nCouldn't find a world with the id: \"{}\" \nAvailable worlds: {}",
                    player.getName().getString(),
                    warp.getName(),
                    warp.getWorldString(),
                    Tools.getWorldIds(teleportCommands.server));

            player.displayClientMessage(translator.getTranslation("commands.teleport_commands.common.worldNotFound", player)
                    .withStyle(ChatFormatting.RED, ChatFormatting.BOLD), true);

            return;
        }

        ServerLevel warpWorld = optionalWorld.get();

        BlockPos teleportBlockPos = warp.getBlockPos();

        // Check if the player is already at this location (in the same world)
        if (player.blockPosition().equals(teleportBlockPos) && player.level() == warpWorld) {
            player.displayClientMessage(translator.getTranslation("commands.teleport_commands.warp.goSame", player).withStyle(ChatFormatting.AQUA), true);
        } else {
            // Teleport the player!
            Vec3 teleportPos = new Vec3(teleportBlockPos.getX() + 0.5, teleportBlockPos.getY(), teleportBlockPos.getZ() + 0.5);

            teleportCommands.teleporter.queue(player, warpWorld, teleportPos, "commands.teleport_commands.warp.go");
        }
    }

    private void DeleteWarp(ServerPlayer player, String warpName, TeleportCommands teleportCommands) throws Exception {
        warpName = warpName.toLowerCase();

        // get the existing warp
        Optional<NamedLocation> optionalWarp = teleportCommands.storageManager.storage.getWarp(warpName);

        if (optionalWarp.isPresent()) {
            // Delete the warp
            teleportCommands.storageManager.storage.removeWarp(optionalWarp.get(), teleportCommands.storageManager);

            player.displayClientMessage(translator.getTranslation("commands.teleport_commands.warp.delete", player), true);

        } else {
            // the warp is not found
            player.displayClientMessage(translator.getTranslation("commands.teleport_commands.warp.notFound", player).withStyle(ChatFormatting.RED), true);
        }
    }

    private void RenameWarp(ServerPlayer player, String warpName, String newWarpName, TeleportCommands teleportCommands) throws Exception {
        warpName = warpName.toLowerCase();
        newWarpName = newWarpName.toLowerCase();

        // check if there is no existing warp with the new name
        if (teleportCommands.storageManager.storage.getWarp(newWarpName).isPresent()) {
            player.displayClientMessage(translator.getTranslation("commands.teleport_commands.common.nameExists", player).withStyle(ChatFormatting.RED), true);
            return;
        }

        // get the existing warp
        Optional<NamedLocation> warpToRename = teleportCommands.storageManager.storage.getWarp(warpName);
        if (warpToRename.isPresent()) {
            // set the new name
            warpToRename.get().setName(newWarpName, teleportCommands.storageManager);
            player.displayClientMessage(translator.getTranslation("commands.teleport_commands.warp.rename", player), true);
        } else {
            // the warp is not found
            player.displayClientMessage(translator.getTranslation("commands.teleport_commands.warp.notFound", player).withStyle(ChatFormatting.RED), true);
        }
    }

    private void PrintWarps(ServerPlayer player, TeleportCommands teleportCommands) throws Exception {
        // Get warps
        List<NamedLocation> warps = teleportCommands.storageManager.storage.getWarps();

        // Check if there are any warps lol
        if (warps.isEmpty()) {
            player.displayClientMessage(translator.getTranslation("commands.teleport_commands.warp.homeless", player).withStyle(ChatFormatting.AQUA), true);
            return;
        }

        MutableComponent message = Component.empty();

        // make da message
        message.append(
            translator.getTranslation("commands.teleport_commands.warps.warps", player)
            .withStyle(ChatFormatting.YELLOW, ChatFormatting.BOLD)
        );

        for (NamedLocation currentWarp : warps) {
            String name = String.format("  - %s", currentWarp.getName());
            String coords = String.format("[X%d Y%d Z%d]", currentWarp.getX(), currentWarp.getY(), currentWarp.getZ());
            String dimension = String.format(" [%s]", currentWarp.getWorldString());

            boolean canModify = player.hasPermissions(4);

            // linebreak
            message.append("\n");

            // Name of the warp
            message.append(Component.literal(name)
                    .withStyle(ChatFormatting.AQUA)
            );

            // linebreak
            message.append("\n");

            // Cords and dimension
            message.append(Component.literal("     | ")
                        .withStyle(ChatFormatting.AQUA)
                    )
                    .append(Component.literal(coords)
                        .withStyle(ChatFormatting.LIGHT_PURPLE)
                        .withStyle(style ->
                            style.withClickEvent(
                                new ClickEvent.CopyToClipboard(
                                    String.format("X%d Y%d Z%d", currentWarp.getX(), currentWarp.getY(), currentWarp.getZ())
                                )
                            )
                        )
                        .withStyle(style ->
                            style.withHoverEvent(
                                new HoverEvent.ShowText(
                                    translator.getTranslation("commands.teleport_commands.common.hoverCopy", player)
                                )
                            )
                        )
                    )
                    .append(Component.literal(dimension)
                        .withStyle(ChatFormatting.DARK_PURPLE)
                        .withStyle(style ->
                            style.withClickEvent(
                                new ClickEvent.CopyToClipboard(
                                    currentWarp.getWorldString()
                                )
                            )
                        )
                        .withStyle(style -> style
                            .withHoverEvent(
                                new HoverEvent.ShowText(
                                    translator.getTranslation("commands.teleport_commands.common.hoverCopy", player)
                                )
                            )
                        )
                    );

            // linebreak
            message.append("\n");

            // Teleport button
            message
                .append(Component.literal("     | ").withStyle(ChatFormatting.AQUA))
                .append(translator.getTranslation("commands.teleport_commands.common.tp", player)
                    .withStyle(ChatFormatting.GREEN)
                    .withStyle(style ->
                        style.withClickEvent(
                            new ClickEvent.RunCommand(
                                String.format("/warp \"%s\"", currentWarp.getName())
                            )
                        )
                    )
                )
                .append(" ");

            // Rename and delete buttons if admin
            if (canModify) {
                message.append(translator.getTranslation("commands.teleport_commands.common.rename", player)
                    .withStyle(ChatFormatting.BLUE)
                    .withStyle(style -> style
                        .withClickEvent(
                            new ClickEvent.SuggestCommand(
                                String.format("/renamewarp \"%s\" ", currentWarp.getName())
                            )
                        )
                    )
                )
                .append(" ")
                .append(translator.getTranslation("commands.teleport_commands.common.delete", player)
                    .withStyle(ChatFormatting.RED)
                    .withStyle(style -> style
                        .withClickEvent(
                            new ClickEvent.SuggestCommand(
                                String.format("/delwarp \"%s\"", currentWarp.getName())
                            )
                        )
                    )
                );
            }

            // linebreak
            message.append("\n");
        }

        // send the message
        player.displayClientMessage(message, false);
    }
}
