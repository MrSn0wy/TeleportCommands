package dev.mrsnowy.teleport_commands.commands;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;

import dev.mrsnowy.teleport_commands.Constants;
import dev.mrsnowy.teleport_commands.TeleportCommands;
import dev.mrsnowy.teleport_commands.common.TeleportCommand;
import dev.mrsnowy.teleport_commands.storage.ConfigManager;
import dev.mrsnowy.teleport_commands.utils.Translator;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.net.URI;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;

public class main implements TeleportCommand {
    TeleportCommands teleportCommands;
    ConfigManager configManager;
    Translator translator;

    @Override
	public String getName() {
		return "teleportcommands";
	}

	@Override
	public String getDescription() {
		return "A command for managing this mod and its settings.";
	}

	@Override
	public boolean isEnabled(ConfigManager configManager) {
		return configManager.config.commands.teleportCommands.isEnabled();
	}

	@Override
	public void setEnabled(boolean enabled, ConfigManager configManager, MinecraftServer server) throws Exception {
	    throw new Exception("You can't disable this command in-game. Please change this in the config manually for safety!");
	}

    @Override
	public void register(CommandDispatcher<CommandSourceStack> commandDispatcher) {
	    commandDispatcher.register(Commands.literal("teleportcommands")
                .then(Commands.literal("reloadConfig")
                        .requires(source -> source.hasPermission(4))
                        .executes(context -> {
                            try {
                                configManager.configLoader();
                                context.getSource().sendSuccess(() -> Component.literal("Config reloaded!"), false);
                            } catch (Exception e) {
                                Constants.LOGGER.error("Failed to reload config!", e);
                                throw new SimpleCommandExceptionType(
                                        Component.literal("Failed to reload config: " + e.getMessage())).create();
                            }
                            return 0;
                        }))
                .then(Commands.literal("disable")
                        .then(Commands.argument("command", StringArgumentType.word())
                                .suggests(this::suggestEnabledCommands)
                                .requires(source -> source.hasPermission(4))
                                .requires(source -> source.getPlayer() != null)
                                .executes(context -> {
                                    final ServerPlayer player = context.getSource().getPlayerOrException();
                                    final String command = StringArgumentType.getString(context, "command");

                                    TeleportCommand cmd = teleportCommands.commands.parallelStream()
                                    .filter(item -> Objects.equals(item.getName(), command))
                                    .findFirst().orElse(null);

                                    if (cmd == null) {
                                        throw new SimpleCommandExceptionType(Component.literal("\"" + command + "\" is not a valid command.")
                                            .withStyle(ChatFormatting.RED, ChatFormatting.BOLD))
                                            .create();
                                    } else {
                                        try {
                                            cmd.setEnabled(false, configManager, player.server);
                                            player.displayClientMessage(Component.literal(command + " has been disabled.").withStyle(ChatFormatting.RED), true);
                                        } catch (Exception e) {
                                            Constants.LOGGER.error(String.format("Error while disabling command: \"%s\"! => ", cmd.getName()), e);
                                            throw new SimpleCommandExceptionType(translator.getTranslation("commands.teleport_commands.common.executionError", player)).create();
                                        }
                                    }
                                    return 0;
                                })))
                .then(Commands.literal("enable")
                        .then(Commands.argument("command", StringArgumentType.word())
                                .suggests(this::suggestDisabledCommands)
                                .requires(source -> source.hasPermission(4))
                                .requires(source -> source.getPlayer() != null)
                                .executes(context -> {
                                    final ServerPlayer player = context.getSource().getPlayerOrException();
                                    final String command = StringArgumentType.getString(context, "command");

                                    TeleportCommand cmd = teleportCommands.commands.parallelStream()
                                    .filter(item -> Objects.equals(item.getName(), command))
                                    .findFirst().orElse(null);

                                    if (cmd == null) {
                                        throw new SimpleCommandExceptionType(Component.literal("\"" + command + "\" is not a valid command.")
                                            .withStyle(ChatFormatting.RED, ChatFormatting.BOLD))
                                            .create();
                                    } else {
                                        try {
                                            cmd.setEnabled(true, configManager, player.server);
                                            player.displayClientMessage(Component.literal(command + " has been enabled.").withStyle(ChatFormatting.RED), true);
                                        } catch (Exception e) {
                                            Constants.LOGGER.error(String.format("Error while enabling command: \"%s\"! => ", cmd.getName()), e);
                                            throw new SimpleCommandExceptionType(translator.getTranslation("commands.teleport_commands.common.executionError", player)).create();
                                        }
                                    }
                                    return 0;
                                })))
                .then(Commands.literal("reloadCommands")
                        .requires(source -> source.hasPermission(4)) // Require OP
                        .executes(context -> {
                            teleportCommands.registerCommands(context.getSource().dispatcher());
                            return 0;
                        }))
                .then(Commands.literal("help")
                        .executes(context -> {
                            context.getSource().sendSuccess(() -> printCommands(), false);
                            return 0;
                        })));
	}

	// ---

    public main(TeleportCommands teleportCommands) {
        this.teleportCommands = teleportCommands;
        this.configManager = teleportCommands.configManager;
        this.translator = teleportCommands.translator;
    }

    private CompletableFuture<Suggestions> suggestEnabledCommands(CommandContext<CommandSourceStack> ctx,
            SuggestionsBuilder builder) {
        return suggestCommands(builder, true);
    }

    private CompletableFuture<Suggestions> suggestDisabledCommands(CommandContext<CommandSourceStack> ctx,
            SuggestionsBuilder builder) {
        return suggestCommands(builder, false);
    }

    private CompletableFuture<Suggestions> suggestCommands(SuggestionsBuilder builder, boolean filterEnabled) {
        if (configManager == null || configManager.config == null) {
            return builder.buildFuture();
        }

        for (TeleportCommand item : teleportCommands.commands) {
            if (item.isEnabled(configManager) == filterEnabled) {
                builder.suggest(item.getName());
            }
        }

        return builder.buildFuture();
    }

    private MutableComponent printCommands() {
        MutableComponent message = Component.empty();

        // todo! make prettier

        message.append(Component.literal("Thank you for using Teleport Commands (V" + Constants.VERSION + ")!").withStyle(ChatFormatting.AQUA));
        message.append(Component.literal("\nTeleport Commands is a server-side mod that adds various teleportation related commands.").withStyle(ChatFormatting.AQUA));
        message.append(Component.literal("\nCreated by: MrSnowy").withStyle(ChatFormatting.AQUA));
        message.append(Component.literal("\nDomain: https://teleportcommands.mrsnowy.dev").withStyle(ChatFormatting.AQUA).withStyle(style ->
            style.withClickEvent(new ClickEvent.OpenUrl(URI.create("https://teleportcommands.mrsnowy.dev")))
        ));

        message.append(Component.literal("\n\n----").withStyle(ChatFormatting.AQUA));
        message.append(Component.literal("\nCommands:").withStyle(ChatFormatting.AQUA));


        for (TeleportCommand cmd : teleportCommands.commands) {
            if (cmd.isEnabled(configManager)) {
                 message.append(Component.literal("\n✔ ").withStyle(ChatFormatting.GREEN).withStyle(ChatFormatting.BOLD));
                 message.append(Component.literal(cmd.getName()).withStyle(ChatFormatting.WHITE));
                 message.append(Component.literal("\n  "+ cmd.getDescription()).withStyle(ChatFormatting.GRAY));
            }
        }

        for (TeleportCommand cmd : teleportCommands.commands) {
            if (!cmd.isEnabled(configManager)) {
                message.append(Component.literal("\n❌ ").withStyle(ChatFormatting.RED).withStyle(ChatFormatting.BOLD));
                message.append(Component.literal(cmd.getName()).withStyle(ChatFormatting.DARK_GRAY));
                message.append(Component.literal("\n  "+ cmd.getDescription()).withStyle(ChatFormatting.GRAY));
            }
        }

        return message;
    }
}
