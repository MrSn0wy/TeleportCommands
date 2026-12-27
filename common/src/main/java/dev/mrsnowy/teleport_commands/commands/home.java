package dev.mrsnowy.teleport_commands.commands;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;

import dev.mrsnowy.teleport_commands.Constants;
import dev.mrsnowy.teleport_commands.TeleportCommands;
import dev.mrsnowy.teleport_commands.storage.ConfigManager;
import dev.mrsnowy.teleport_commands.storage.StorageManager;
import dev.mrsnowy.teleport_commands.common.NamedLocation;
import dev.mrsnowy.teleport_commands.common.Player;
import dev.mrsnowy.teleport_commands.common.TeleportCommand;
import dev.mrsnowy.teleport_commands.suggestions.HomeSuggestionProvider;

import java.util.List;
import java.util.Optional;

import dev.mrsnowy.teleport_commands.utils.Tools;
import dev.mrsnowy.teleport_commands.utils.Translator;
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

import static net.minecraft.commands.Commands.argument;

public class home implements TeleportCommand {
    TeleportCommands teleportCommands;
    StorageManager storageManager;
    Translator translator;

   	@Override
	public String getName() {
		return "home";
	}

	@Override
	public String getDescription() {
		return "Homes are player specific locations that only that player can teleport to.";
	}

	@Override
	public boolean isEnabled(ConfigManager configManager) {
	    return configManager.config.commands.home.isEnabled();
	}

	@Override
	public void setEnabled(boolean enabled, ConfigManager configManager, MinecraftServer server) {
	    configManager.config.commands.home.setEnabled(enabled, configManager, server);
	}

	@Override
	public void register(CommandDispatcher<CommandSourceStack> commandDispatcher) {
        commandDispatcher.register(Commands.literal("sethome")
                .requires(source -> source.getPlayer() != null)
                .then(argument("name", StringArgumentType.string())
                        .executes(context -> {
                            final String name = StringArgumentType.getString(context, "name");
                            final ServerPlayer player = context.getSource().getPlayerOrException();

                            try {
                                SetHome(player, name);

                            } catch (Exception e) {
                                Constants.LOGGER.error("Error while setting a home! => ", e);
                                player.displayClientMessage(translator.getTranslation("commands.teleport_commands.home.setError", player).withStyle(ChatFormatting.RED, ChatFormatting.BOLD), true);
                                throw new com.mojang.brigadier.exceptions.SimpleCommandExceptionType(net.minecraft.network.chat.Component.literal("Teleport command failed; see server log.")).create();
                            }
                            return 0;
                        })));


        commandDispatcher.register(Commands.literal("home")
                .requires(source -> source.getPlayer() != null)
                .executes(context -> {
                    final ServerPlayer player = context.getSource().getPlayerOrException();

                    try {
                        GoHome(player, "");

                    } catch (Exception e) {
                        Constants.LOGGER.error("Error while going home! => ", e);
                        player.displayClientMessage(translator.getTranslation("commands.teleport_commands.home.goError", player).withStyle(ChatFormatting.RED, ChatFormatting.BOLD), true);
                        throw new com.mojang.brigadier.exceptions.SimpleCommandExceptionType(net.minecraft.network.chat.Component.literal("Teleport command failed; see server log.")).create();
                    }
                    return 0;
                })
                .then(argument("name", StringArgumentType.string())
                        .suggests(new HomeSuggestionProvider(teleportCommands))
                        .requires(source -> source.getPlayer() != null)
                        .executes(context -> {
                            final String name = StringArgumentType.getString(context, "name");
                            final ServerPlayer player = context.getSource().getPlayerOrException();

                            try {
                                GoHome(player, name);

                            } catch (Exception e) {
                                Constants.LOGGER.error("Error while going to a specific home! => ", e);
                                player.displayClientMessage(translator.getTranslation("commands.teleport_commands.home.goError", player).withStyle(ChatFormatting.RED, ChatFormatting.BOLD), true);
                                throw new SimpleCommandExceptionType(translator.getTranslation("commands.teleport_commands.common.executionError", player)).create();
                            }
                            return 0;
                        })));

        commandDispatcher.register(Commands.literal("delhome")
                .requires(source -> source.getPlayer() != null)
                .then(argument("name", StringArgumentType.string())
                        .suggests(new HomeSuggestionProvider(teleportCommands))
                        .executes(context -> {
                            final String name = StringArgumentType.getString(context, "name");
                            final ServerPlayer player = context.getSource().getPlayerOrException();

                            try {
                                DeleteHome(player, name);

                            } catch (Exception e) {
                                Constants.LOGGER.error("Error while deleting a home! => ", e);
                                player.displayClientMessage(translator.getTranslation("commands.teleport_commands.home.deleteError", player).withStyle(ChatFormatting.RED, ChatFormatting.BOLD), true);
                                throw new SimpleCommandExceptionType(translator.getTranslation("commands.teleport_commands.common.executionError", player)).create();
                            }
                            return 0;
                        })));

        commandDispatcher.register(Commands.literal("renamehome")
                .requires(source -> source.getPlayer() != null)
                .then(argument("name", StringArgumentType.string())
                        .suggests(new HomeSuggestionProvider(teleportCommands))
                        .then(argument("newName", StringArgumentType.string())
                                .executes(context -> {
                                    final String name = StringArgumentType.getString(context, "name");
                                    final String newName = StringArgumentType.getString(context, "newName");
                                    final ServerPlayer player = context.getSource().getPlayerOrException();

                                    try {
                                        RenameHome(player, name, newName);

                                    } catch (Exception e) {
                                        Constants.LOGGER.error("Error while renaming a home! => ", e);
                                        player.displayClientMessage(translator.getTranslation("commands.teleport_commands.home.renameError", player).withStyle(ChatFormatting.RED, ChatFormatting.BOLD), true);
                                        throw new SimpleCommandExceptionType(translator.getTranslation("commands.teleport_commands.common.executionError", player)).create();
                                    }
                                    return 0;
                                }))));


        commandDispatcher.register(Commands.literal("defaulthome")
                .requires(source -> source.getPlayer() != null)
                .then(argument("name", StringArgumentType.string()).suggests(new HomeSuggestionProvider(teleportCommands))
                        .executes(context -> {
                            final String name = StringArgumentType.getString(context, "name");
                            final ServerPlayer player = context.getSource().getPlayerOrException();

                            try {
                                SetDefaultHome(player, name);

                            } catch (Exception e) {
                                Constants.LOGGER.error("Error while setting the default home! => ", e);
                                player.displayClientMessage(translator.getTranslation("commands.teleport_commands.home.defaultError", player).withStyle(ChatFormatting.RED, ChatFormatting.BOLD), true);
                                throw new SimpleCommandExceptionType(translator.getTranslation("commands.teleport_commands.common.executionError", player)).create();
                            }
                            return 0;
                        })));

        commandDispatcher.register(Commands.literal("homes")
                .requires(source -> source.getPlayer() != null)
                .executes(context -> {
                    final ServerPlayer player = context.getSource().getPlayerOrException();
                    try {
                        PrintHomes(player);

                    } catch (Exception e) {
                        Constants.LOGGER.error("Error while printing the homes! => ", e);
                        player.displayClientMessage(translator.getTranslation("commands.teleport_commands.homes.error", player).withStyle(ChatFormatting.RED, ChatFormatting.BOLD), true);
                        throw new SimpleCommandExceptionType(translator.getTranslation("commands.teleport_commands.common.executionError", player)).create();
                    }
                    return 0;
                }));
	}


	// -----

    public home(TeleportCommands teleportCommands) {
        this.teleportCommands = teleportCommands;
        this.translator = teleportCommands.translator;
        this.storageManager = teleportCommands.storageManager;
    }

    // Adds a new home to the homeList of a player
    private void SetHome(ServerPlayer player, String homeName ) throws Exception {
        homeName = homeName.toLowerCase();
        BlockPos blockPos = player.blockPosition();
        String worldString = player.serverLevel().dimension().location().toString();

        // Gets the player's storage and creates it if it doesn't exist
        Player playerStorage = storageManager.storage.addPlayer(player.getStringUUID());

        if (playerStorage.getHomes().size() >= teleportCommands.configManager.config.commands.home.getPlayerMaximum()) {
            player.displayClientMessage(translator.getTranslation("commands.teleport_commands.home.tooMany", player).withStyle(ChatFormatting.RED), true);
            return;
        }

        // Create the NamedLocation
        NamedLocation warp = new NamedLocation(homeName, blockPos, worldString);

        // Adds the home, returns true if the home already exists
        boolean homeExists = playerStorage.addHome(warp, storageManager);

        if (homeExists) {
            // Display error message that the home already exists
            player.displayClientMessage(translator.getTranslation("commands.teleport_commands.home.exists", player).withStyle(ChatFormatting.RED), true);

        } else {
            // Set it as the default if there are no other homes
            if (playerStorage.getHomes().size() == 1) {
                playerStorage.setDefaultHome(homeName, storageManager);
            }

            // Display message that the home has been set
            player.displayClientMessage(translator.getTranslation("commands.teleport_commands.home.set", player), true);
        }
    }

    // Teleports the player to the home. It will go to the defaultHome if homeName is empty
    private void GoHome(ServerPlayer player, String homeName) throws Exception {
        homeName = homeName.toLowerCase();

        // Get player storage
        Optional<Player> optionalPlayerStorage = storageManager.storage.getPlayer(player.getStringUUID());
        if (optionalPlayerStorage.isEmpty()) {
            player.displayClientMessage(translator.getTranslation("commands.teleport_commands.home.homeless", player).withStyle(ChatFormatting.AQUA), true);
            return;
        }

        Player playerStorage = optionalPlayerStorage.get();

        // If homeName is empty, get the default home
        if (homeName.isEmpty()) {
            String defaultHome = playerStorage.getDefaultHome();

            if (defaultHome.isEmpty()) {
                // No default home set!
                player.displayClientMessage(translator.getTranslation("commands.teleport_commands.home.defaultNone", player).withStyle(ChatFormatting.AQUA), true);

                return;
            } else {
                homeName = defaultHome;
            }
        }

        // Get the home (if it exists)
        Optional<NamedLocation> optionalHome = playerStorage.getHome(homeName);
        if (optionalHome.isEmpty()) {
            player.displayClientMessage(translator.getTranslation("commands.teleport_commands.home.notFound", player).withStyle(ChatFormatting.AQUA), true);
            return;
        }

        NamedLocation home = optionalHome.get();

        // Get the world, otherwise give a warning and error message
        Optional<ServerLevel> optionalWorld = home.getWorld(teleportCommands.server);

        if (optionalWorld.isEmpty()) {
            Constants.LOGGER.warn("({}) Error while going to the home \"{}\"! \nCouldn't find a world with the id: \"{}\" \nAvailable worlds: {}",
                    player.getName().getString(),
                    home.getName(),
                    home.getWorldString(),
                    Tools.getWorldIds(teleportCommands.server));

            player.displayClientMessage(translator.getTranslation("commands.teleport_commands.common.worldNotFound", player)
                    .withStyle(ChatFormatting.RED, ChatFormatting.BOLD), true);

            return;
        }

        ServerLevel homeWorld = optionalWorld.get();

        BlockPos teleportBlockPos = home.getBlockPos();

        // Check if the player is already at this location (in the same world)
        if (player.blockPosition().equals(teleportBlockPos) && player.level() == homeWorld) {
            player.displayClientMessage(translator.getTranslation("commands.teleport_commands.home.goSame", player).withStyle(ChatFormatting.AQUA), true);

        } else {
            // Teleport the player!
            Vec3 teleportPos = new Vec3(teleportBlockPos.getX() + 0.5, teleportBlockPos.getY(), teleportBlockPos.getZ() + 0.5);

            teleportCommands.teleporter.queue(player, homeWorld, teleportPos, "commands.teleport_commands.home.go");
        }
    }

    private void DeleteHome(ServerPlayer player, String homeName) throws Exception {
        homeName = homeName.toLowerCase();

        // Gets player storage
        Optional<Player> optionalPlayerStorage = storageManager.storage.getPlayer(player.getStringUUID());
        if (optionalPlayerStorage.isEmpty()) {
            player.displayClientMessage(translator.getTranslation("commands.teleport_commands.home.homeless", player).withStyle(ChatFormatting.AQUA), true);
            return;
        }

        Player playerStorage = optionalPlayerStorage.get();

        // Get the home from the player
        Optional<NamedLocation> optionalHome = playerStorage.getHome(homeName);
        if (optionalHome.isEmpty()) {
            player.displayClientMessage(translator.getTranslation("commands.teleport_commands.home.notFound", player).withStyle(ChatFormatting.RED), true);
            return;
        }

        // delete the home
        playerStorage.deleteHome(optionalHome.get(), storageManager);

        // check if it's the default home, if it is set it to the default value
        if (playerStorage.getDefaultHome().equals(homeName)) {
            playerStorage.setDefaultHome("", storageManager);

            // todo! maybe ask the player if they want to set a new default home? :3
        }

        player.displayClientMessage(translator.getTranslation("commands.teleport_commands.home.delete", player), true);
    }

    private void RenameHome(ServerPlayer player, String homeName, String newHomeName ) throws Exception {
        homeName = homeName.toLowerCase();
        newHomeName = newHomeName.toLowerCase();

        // Gets player storage
        Optional<Player> optionalPlayerStorage = storageManager.storage.getPlayer(player.getStringUUID());
        if (optionalPlayerStorage.isEmpty()) {
            player.displayClientMessage(translator.getTranslation("commands.teleport_commands.home.homeless", player).withStyle(ChatFormatting.AQUA), true);
            return;
        }

        Player playerStorage = optionalPlayerStorage.get();

        // Check if there already is a home with the new name
        if (playerStorage.getHome(newHomeName).isPresent()) {
            player.displayClientMessage(translator.getTranslation("commands.teleport_commands.common.nameExists", player).withStyle(ChatFormatting.RED), true);
            return;
        }

        // Get the home that needs to be renamed
        Optional<NamedLocation> optionalHome = playerStorage.getHome(homeName);
        if (optionalHome.isEmpty()) {
            player.displayClientMessage(translator.getTranslation("commands.teleport_commands.home.notFound", player).withStyle(ChatFormatting.RED), true);
            return;
        }

        // Rename home
        optionalHome.get().setName(newHomeName, storageManager);

        // check if the current home is the default, then change it to the new name
        if (playerStorage.getDefaultHome().equals(homeName)) {
            playerStorage.setDefaultHome(newHomeName, storageManager);
        }

        player.displayClientMessage(translator.getTranslation("commands.teleport_commands.home.rename", player), true);
    }

    private void SetDefaultHome(ServerPlayer player, String homeName ) throws Exception {
        homeName = homeName.toLowerCase();

        // Gets player storage
        Optional<Player> optionalPlayerStorage = storageManager.storage.getPlayer(player.getStringUUID());
        if (optionalPlayerStorage.isEmpty()) {
            player.displayClientMessage(translator.getTranslation("commands.teleport_commands.home.homeless", player).withStyle(ChatFormatting.AQUA), true);
            return;
        }

        Player playerStorage = optionalPlayerStorage.get();

        // Check if the new default home exists
        if ( playerStorage.getHome(homeName).isEmpty() ) {
            player.displayClientMessage(translator.getTranslation("commands.teleport_commands.home.notFound", player).withStyle(ChatFormatting.RED), true);
            return;
        }

        // Check if the home is already the default
        if (playerStorage.getDefaultHome().equals(homeName)) {
            player.displayClientMessage(translator.getTranslation("commands.teleport_commands.home.defaultSame", player).withStyle(ChatFormatting.AQUA), true);
            return;
        }

        // set the new default
        playerStorage.setDefaultHome(homeName, storageManager);
        player.displayClientMessage(translator.getTranslation("commands.teleport_commands.home.default", player), true);
    }

    private void PrintHomes(ServerPlayer player ) throws Exception {
        // Gets player storage, if no storage then the player is homeless!
        Optional<Player> optionalPlayerStorage = storageManager.storage.getPlayer(player.getStringUUID());
        if (optionalPlayerStorage.isEmpty()) {
            player.displayClientMessage(translator.getTranslation("commands.teleport_commands.home.homeless", player).withStyle(ChatFormatting.AQUA), true);
            return;
        }

        Player playerStorage = optionalPlayerStorage.get();

        List<NamedLocation> homes = playerStorage.getHomes();

        // Check if there are any homes lol
        if (homes.isEmpty()) {
            player.displayClientMessage(translator.getTranslation("commands.teleport_commands.home.homeless", player).withStyle(ChatFormatting.AQUA), true);
            return;
        }

        MutableComponent message = Component.empty();

        // make da message
        message.append(
            translator.getTranslation("commands.teleport_commands.homes.homes", player)
            .withStyle(ChatFormatting.YELLOW, ChatFormatting.BOLD)
        );


        for (NamedLocation currentHome : homes) {
            String name = String.format("  - %s", currentHome.getName());
            String coords = String.format("[X%d Y%d Z%d]", currentHome.getX(), currentHome.getY(), currentHome.getZ());
            String dimension = String.format(" [%s]", currentHome.getWorldString());

            // linebreak
            message.append("\n");

            // Name of the home
            message.append(Component.literal(name)
                .withStyle(ChatFormatting.AQUA)
            );

            // If it is the default home, show that it is
            if (playerStorage.getDefaultHome().equals(currentHome.getName())) {

                message
                    .append(" ")
                    .append(translator.getTranslation("commands.teleport_commands.common.default", player)
                        .withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD)
                    );
            }

            // linebreak
            message.append("\n");

            // Cords and dimension
            message
                .append(Component.literal("     | ")
                    .withStyle(ChatFormatting.AQUA)
                )
                .append(Component.literal(coords)
                    .withStyle(ChatFormatting.LIGHT_PURPLE)
                    .withStyle(style ->
                        style.withClickEvent(
                            new ClickEvent.CopyToClipboard(
                                String.format("X%d Y%d Z%d", currentHome.getX(), currentHome.getY(), currentHome.getZ())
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
                                currentHome.getWorldString()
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
                );

            // linebreak
            message.append("\n");

            // Teleport, rename, set default and delete buttons
            message
                .append(Component.literal("     | ")
                    .withStyle(ChatFormatting.AQUA)
                )
                .append(translator.getTranslation("commands.teleport_commands.common.tp", player)
                    .withStyle(ChatFormatting.GREEN)
                    .withStyle(style ->
                        style.withClickEvent(
                            new ClickEvent.RunCommand(
                                String.format("/home \"%s\"", currentHome.getName())
                            )
                        )
                    )
                )
                .append(" ")
                .append(translator.getTranslation("commands.teleport_commands.common.rename", player)
                    .withStyle(ChatFormatting.BLUE)
                    .withStyle(style ->
                        style.withClickEvent(
                            new ClickEvent.SuggestCommand(
                                String.format("/renamehome \"%s\" ", currentHome.getName())
                            )
                        )
                    )
                )
                .append(" ");

            // add set default button if it isn't the default home
            if (!playerStorage.getDefaultHome().equals(currentHome.getName())) {
                message
                    .append(
                        translator.getTranslation("commands.teleport_commands.common.defaultPrompt", player)
                        .withStyle(ChatFormatting.DARK_AQUA)
                        .withStyle(style ->
                            style.withClickEvent(
                                new ClickEvent.RunCommand(
                                    String.format("/defaulthome \"%s\"", currentHome.getName())
                                )
                            )
                        )
                    )
                    .append(" ");
            }

            message
                .append(
                    translator.getTranslation("commands.teleport_commands.common.delete", player)
                    .withStyle(ChatFormatting.RED)
                    .withStyle(style ->
                        style.withClickEvent(
                            new ClickEvent.SuggestCommand(
                                String.format("/delhome \"%s\"", currentHome.getName())
                            )
                        )
                    )
            );

            // linebreak
            message.append("\n");
        }

        // send the message
        player.displayClientMessage(message, false);
    }
}
