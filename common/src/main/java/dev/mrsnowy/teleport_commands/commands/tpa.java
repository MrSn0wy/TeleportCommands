package dev.mrsnowy.teleport_commands.commands;

import java.util.*;

import com.mojang.brigadier.CommandDispatcher;
import dev.mrsnowy.teleport_commands.Constants;
import dev.mrsnowy.teleport_commands.TeleportCommands;
import dev.mrsnowy.teleport_commands.common.TeleportCommand;
import dev.mrsnowy.teleport_commands.storage.ConfigManager;
import dev.mrsnowy.teleport_commands.suggestions.TpaSuggestionProvider;
import dev.mrsnowy.teleport_commands.utils.Translator;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

import static dev.mrsnowy.teleport_commands.utils.Tools.*;

public class tpa implements TeleportCommand {
    TeleportCommands teleportCommands;
    Translator translator;
    MinecraftServer server;

    public final ArrayList<tpaRequest> tpaList = new ArrayList<>();

    public class tpaRequest {
        public final UUID RequestingPlayer;
        public final UUID RecvPlayer;

        final boolean here;
        final int createdTick;

        public final UUID destPlayer;
        public final UUID teleportingPlayer;

        public tpaRequest(UUID RequestingPlayer, UUID RecvPlayer, boolean here, int currentTick) {
            this.RequestingPlayer = RequestingPlayer;
            this.RecvPlayer = RecvPlayer;
            this.here = here;
            this.createdTick = currentTick;

            if (here) {
                this.destPlayer = RequestingPlayer;
                this.teleportingPlayer = RecvPlayer;
            } else {
                this.destPlayer = RecvPlayer;
                this.teleportingPlayer = RequestingPlayer;
            }
        }
    }

   	@Override
	public String getName() {
		return "tpa";
	}

	@Override
	public String getDescription() {
		return "With tpa you can teleport to other players or make them teleport to you.";
	}

	@Override
	public boolean isEnabled(ConfigManager configManager) {
	    return configManager.config.commands.tpa.isEnabled();
	}

	@Override
	public void setEnabled(boolean enabled, ConfigManager configManager, MinecraftServer server) {
	    configManager.config.commands.tpa.setEnabled(enabled, configManager, server);
	}

	@Override
    public void tick(MinecraftServer server) {
        int currentTick = server.getTickCount();

        tpaList.removeIf(tpa -> {
            if ((tpa.createdTick + teleportCommands.configManager.config.commands.tpa.getRequestTimeout()) <= currentTick) {
                String hereText = tpa.here ? "Here" : "";
                ServerPlayer RequestingPlayer = server.getPlayerList().getPlayer(tpa.RequestingPlayer);
                ServerPlayer RecvPlayer = server.getPlayerList().getPlayer(tpa.RecvPlayer);

                if (RequestingPlayer != null) {
                    RequestingPlayer.displayClientMessage(translator.getTranslation("commands.teleport_commands.tpa.expired", RequestingPlayer, Component.literal(hereText)).withStyle(ChatFormatting.RED, ChatFormatting.BOLD),true);
                }

                if (RecvPlayer != null) {
                    RecvPlayer.displayClientMessage(translator.getTranslation("commands.teleport_commands.tpa.expired", RecvPlayer, Component.literal(hereText)).withStyle(ChatFormatting.WHITE),true);
                }

                return true;
            }
            return false;
        });
    }

	@Override
	public void register(CommandDispatcher<CommandSourceStack> commandDispatcher) {
        commandDispatcher.register(Commands.literal( teleportCommands.configManager.config.commands.tpa.getTpaCommand() )
                .requires(source -> source.getPlayer() != null)
                .then(Commands.argument("player", EntityArgument.player())
                        .executes(context -> {
                            final ServerPlayer aboutPlayer = EntityArgument.getPlayer(context, "player");
                            final ServerPlayer player = context.getSource().getPlayerOrException();

                            try {
                                tpaCommandHandler(player, aboutPlayer, false);

                            } catch (Exception e) {
                                // this shouldn't happen with any of these commands, but if it does happen I am at least printing it to the logs and catching it.
                                // if it appears that this can happen then I'll add error messages for the client, for now the default minecraft ones will do
                                Constants.LOGGER.error("Error while sending a tpa request! => ", e);
                                throw new com.mojang.brigadier.exceptions.SimpleCommandExceptionType(net.minecraft.network.chat.Component.literal("Teleport command failed; see server log.")).create();
                            }
                            return 0;
                        })));

        commandDispatcher.register(Commands.literal(teleportCommands.configManager.config.commands.tpa.getTpaHereCommand())
                .requires(source -> source.getPlayer() != null)
                .then(Commands.argument("player", EntityArgument.player())
                        .executes(context -> {
                            final ServerPlayer aboutPlayer = EntityArgument.getPlayer(context, "player");
                            final ServerPlayer player = context.getSource().getPlayerOrException();

                            try {
                                tpaCommandHandler(player, aboutPlayer, true);

                            } catch (Exception e) {
                                Constants.LOGGER.error("Error while sending a tpahere request! => ", e);
                                throw new com.mojang.brigadier.exceptions.SimpleCommandExceptionType(net.minecraft.network.chat.Component.literal("Teleport command failed; see server log.")).create();
                            }
                            return 0;
                        })));

        commandDispatcher.register(Commands.literal(teleportCommands.configManager.config.commands.tpa.getTpaCancelCommand())
                .requires(source -> source.getPlayer() != null)
                .then(Commands.argument("player", EntityArgument.player()).suggests(new TpaSuggestionProvider(this, false))
                        .executes(context -> {
                            final ServerPlayer aboutPlayer = EntityArgument.getPlayer(context, "player");
                            final ServerPlayer player = context.getSource().getPlayerOrException();

                            try {
                                tpaCancel(player, aboutPlayer);

                            } catch (Exception e) {
                                Constants.LOGGER.error("Error while sending a tpahere request! => ", e);
                                throw new com.mojang.brigadier.exceptions.SimpleCommandExceptionType(net.minecraft.network.chat.Component.literal("Teleport command failed; see server log.")).create();
                            }
                            return 0;
                        })));

        commandDispatcher.register(Commands.literal(teleportCommands.configManager.config.commands.tpa.getTpaAcceptCommand())
                .requires(source -> source.getPlayer() != null)
                .then(Commands.argument("player", EntityArgument.player()).suggests(new TpaSuggestionProvider(this, true))
                        .executes(context -> {
                            final ServerPlayer aboutPlayer = EntityArgument.getPlayer(context, "player");
                            final ServerPlayer player = context.getSource().getPlayerOrException();

                            try {
                                tpaAccept(player, aboutPlayer);

                            } catch (Exception e) {
                                Constants.LOGGER.error("Error while accepting a tpa(here) request! => ", e);
                                player.displayClientMessage(
                                        translator.getTranslation("commands.teleport_commands.common.executionError", player)
                                                .withStyle(ChatFormatting.RED, ChatFormatting.BOLD),
                                        true);
                                throw new com.mojang.brigadier.exceptions.SimpleCommandExceptionType(net.minecraft.network.chat.Component.literal("Teleport command failed; see server log.")).create();
                            }

                            return 0;
                        })));

        commandDispatcher.register(Commands.literal(teleportCommands.configManager.config.commands.tpa.getTpaDenyCommand())
                .requires(source -> source.getPlayer() != null)
                .then(Commands.argument("player", EntityArgument.player()).suggests(new TpaSuggestionProvider(this, true))
                        .executes(context -> {
                            final ServerPlayer aboutPlayer = EntityArgument.getPlayer(context, "player");
                            final ServerPlayer player = context.getSource().getPlayerOrException();

                            try {
                                tpaDeny(player, aboutPlayer);

                            } catch (Exception e) {
                                Constants.LOGGER.error("Error while denying a tpa(here) request! => ", e);
                                player.displayClientMessage(
                                        translator.getTranslation("commands.teleport_commands.common.executionError", player)
                                                .withStyle(ChatFormatting.RED, ChatFormatting.BOLD),
                                        true);
                                throw new com.mojang.brigadier.exceptions.SimpleCommandExceptionType(net.minecraft.network.chat.Component.literal("Teleport command failed; see server log.")).create();
                            }

                            return 0;
                        })));

	}

    //  ---

    public tpa(TeleportCommands teleportCommands, MinecraftServer server) {
        this.teleportCommands = teleportCommands;
        this.server = server;
        this.translator = teleportCommands.translator;
    }

    private void tpaCommandHandler(ServerPlayer RequestingPlayer, ServerPlayer RecvPlayer, boolean here) throws NullPointerException {
        long matchingTpaList = tpaList.stream()
            .filter(tpa -> Objects.equals(RequestingPlayer.getUUID(), tpa.RequestingPlayer))
            .filter(tpa -> Objects.equals(RecvPlayer.getUUID(), tpa.RecvPlayer))
            .count();

        long requestingPlayerTpaList = tpaList.stream()
            .filter(tpa -> Objects.equals(RequestingPlayer.getUUID(), tpa.RequestingPlayer))
            .count();

        if (RequestingPlayer == RecvPlayer) {
            RequestingPlayer.displayClientMessage(translator.getTranslation("commands.teleport_commands.tpa.self", RequestingPlayer).withStyle(ChatFormatting.AQUA), true);

        } else if (matchingTpaList >= 1) {
            RequestingPlayer.displayClientMessage(translator.getTranslation("commands.teleport_commands.tpa.alreadySent", RequestingPlayer, RecvPlayer.getName().copy().withStyle(ChatFormatting.BOLD)).withStyle(ChatFormatting.AQUA), true);

        } else if (requestingPlayerTpaList >= 1 && !teleportCommands.configManager.config.commands.tpa.isAllowMultipleRequests()) {
            RequestingPlayer.displayClientMessage(
                translator.getTranslation("commands.teleport_commands.tpa.noMoreRequests",
                    RequestingPlayer,
                    Component.literal(teleportCommands.configManager.config.commands.tpa.getTpaCancelCommand()).withStyle(ChatFormatting.BOLD)
                ).withStyle(ChatFormatting.AQUA), false);

        } else {
            tpaRequest tpaRequest = new tpaRequest(RequestingPlayer.getUUID(), RecvPlayer.getUUID(), here, server.getTickCount());
            tpaList.add(tpaRequest);

            String RequestingPlayerName = RequestingPlayer.getName().getString();
            String RecvPlayerName = RecvPlayer.getName().getString();

            String hereText = here ? "Here" : "";

            RequestingPlayer.displayClientMessage(translator.getTranslation("commands.teleport_commands.tpa.sent", RequestingPlayer, Component.literal(hereText), Component.literal(RecvPlayerName).withStyle(ChatFormatting.BOLD))
                .append("\n")
                .append(translator.getTranslation("commands.teleport_commands.tpa.cancel", RequestingPlayer)
                    .withStyle(ChatFormatting.BLUE, ChatFormatting.BOLD)
                    .withStyle(style -> style
                        .withClickEvent(
                            new ClickEvent.RunCommand(
                                String.format("/%s %s", teleportCommands.configManager.config.commands.tpa.getTpaCancelCommand(), RecvPlayerName)
                            )
                        )
                    )
                )
                ,false
            );

            RecvPlayer.displayClientMessage(translator.getTranslation("commands.teleport_commands.tpa.received", RecvPlayer, Component.literal(hereText), Component.literal(RequestingPlayerName).withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD)).withStyle(ChatFormatting.AQUA)
                    .append("\n")
                    .append(translator.getTranslation("commands.teleport_commands.tpa.accept", RecvPlayer)
                        .withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD)
                        .withStyle(style -> style
                            .withClickEvent(
                                new ClickEvent.RunCommand(
                                    String.format("/%s %s", teleportCommands.configManager.config.commands.tpa.getTpaAcceptCommand(), RequestingPlayerName)
                                )
                            )
                        )
                    )
                    .append(" ")
                    .append(translator.getTranslation("commands.teleport_commands.tpa.deny", RecvPlayer)
                        .withStyle(ChatFormatting.RED, ChatFormatting.BOLD)
                        .withStyle(style -> style
                            .withClickEvent(
                                new ClickEvent.RunCommand(
                                    String.format("/%s %s", teleportCommands.configManager.config.commands.tpa.getTpaDenyCommand(), RequestingPlayerName)
                                )
                            )
                        )
                    ),
                    false
            );
        }
    }

    private void tpaAccept(ServerPlayer fromPlayer, ServerPlayer aboutPlayer) {
        if (fromPlayer == aboutPlayer) {
            fromPlayer.displayClientMessage(translator.getTranslation("commands.teleport_commands.tpa.self", fromPlayer).withStyle(ChatFormatting.AQUA), true);
            return;
        }

        // Check if there is a request
        Optional<tpaRequest> tpaStorage = tpaList.stream()
                .filter(tpa -> Objects.equals(aboutPlayer.getUUID(), tpa.RequestingPlayer))
                .filter(tpa -> Objects.equals(fromPlayer.getUUID(), tpa.RecvPlayer))
                .findFirst();

        if (tpaStorage.isPresent()) {
            ServerPlayer destPlayer = server.getPlayerList().getPlayer(tpaStorage.get().destPlayer);
            ServerPlayer teleportingPlayer = server.getPlayerList().getPlayer(tpaStorage.get().teleportingPlayer);

            if (destPlayer == null || teleportingPlayer == null) {
                fromPlayer.displayClientMessage(translator.getTranslation("commands.teleport_commands.tpa.playerLeft", fromPlayer).withStyle(ChatFormatting.RED),false);

                tpaList.remove(tpaStorage.get());
                return;
            }

            Optional<BlockPos> optSafeBlockPos = getSafeBlockPos(destPlayer.blockPosition(), destPlayer.serverLevel());

            if (optSafeBlockPos.isPresent()) {
                BlockPos safeBlockPos = optSafeBlockPos.get();
                Vec3 teleportPos = new Vec3(safeBlockPos.getX() + 0.5, safeBlockPos.getY(), safeBlockPos.getZ() + 0.5);

                teleportCommands.teleporter.queue(teleportingPlayer, destPlayer.serverLevel(), teleportPos, "commands.teleport_commands.tpa.accepted");
            } else {
                // if no safe location then just teleport to the player
                teleportCommands.teleporter.queue(teleportingPlayer, destPlayer.serverLevel(), destPlayer.position(), "commands.teleport_commands.tpa.accepted");
            }

            // TODO ! if the teleport request gets cancelled, then destPlayer will never know.

            destPlayer.displayClientMessage(translator.getTranslation("commands.teleport_commands.tpa.accepted", destPlayer).withStyle(ChatFormatting.WHITE),true);
            tpaList.remove(tpaStorage.get());
        } else {
            // No request found
            fromPlayer.displayClientMessage(translator.getTranslation("commands.teleport_commands.tpa.notFound", fromPlayer).withStyle(ChatFormatting.RED),true);
        }
    }

    private void tpaDeny(ServerPlayer fromPlayer, ServerPlayer aboutPlayer) {
        if (fromPlayer == aboutPlayer) {
            fromPlayer.displayClientMessage(translator.getTranslation("commands.teleport_commands.tpa.self", fromPlayer).withStyle(ChatFormatting.AQUA),true);

        } else {
            Optional<tpaRequest> tpaStorage = tpaList.stream()
                    .filter(tpa -> Objects.equals(aboutPlayer.getUUID(), tpa.RequestingPlayer))
                    .filter(tpa -> Objects.equals(fromPlayer.getUUID(), tpa.RecvPlayer))
                    .findFirst();

            if (tpaStorage.isPresent()) {
                tpaList.remove(tpaStorage.get());

                aboutPlayer.displayClientMessage(translator.getTranslation("commands.teleport_commands.tpa.denied", aboutPlayer).withStyle(ChatFormatting.RED, ChatFormatting.BOLD),true);
                fromPlayer.displayClientMessage(translator.getTranslation("commands.teleport_commands.tpa.denied", fromPlayer).withStyle(ChatFormatting.WHITE),true);

            } else {
                fromPlayer.displayClientMessage(translator.getTranslation("commands.teleport_commands.tpa.notFound", fromPlayer).withStyle(ChatFormatting.RED),true);
            }
        }
    }

    private void tpaCancel(ServerPlayer fromPlayer, ServerPlayer aboutPlayer) {
        if (fromPlayer == aboutPlayer) {
            fromPlayer.displayClientMessage(translator.getTranslation("commands.teleport_commands.tpa.self", fromPlayer).withStyle(ChatFormatting.AQUA),true);

        } else {
            Optional<tpaRequest> tpaStorage = tpaList.stream()
                    .filter(tpa -> Objects.equals(aboutPlayer.getUUID(), tpa.RecvPlayer))
                    .filter(tpa -> Objects.equals(fromPlayer.getUUID(), tpa.RequestingPlayer))
                    .findFirst();

            if (tpaStorage.isPresent()) {
                String hereText = tpaStorage.get().here ? "Here" : "";
                tpaList.remove(tpaStorage.get());

                fromPlayer.displayClientMessage(translator.getTranslation("commands.teleport_commands.tpa.cancelled", fromPlayer, Component.literal(hereText), Component.literal(fromPlayer.getName().getString())).withStyle(ChatFormatting.AQUA),true);
                aboutPlayer.displayClientMessage(translator.getTranslation("commands.teleport_commands.tpa.cancelled", aboutPlayer, Component.literal(hereText), Component.literal(fromPlayer.getName().getString())).withStyle(ChatFormatting.AQUA),true);

            } else {
                fromPlayer.displayClientMessage(translator.getTranslation("commands.teleport_commands.tpa.notFound", fromPlayer).withStyle(ChatFormatting.RED),true);
            }
        }
    }
}
