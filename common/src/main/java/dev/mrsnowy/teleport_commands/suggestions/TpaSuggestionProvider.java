package dev.mrsnowy.teleport_commands.suggestions;

import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import dev.mrsnowy.teleport_commands.Constants;
import dev.mrsnowy.teleport_commands.commands.tpa;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.level.ServerPlayer;

import java.util.*;
import java.util.concurrent.CompletableFuture;


public class TpaSuggestionProvider implements SuggestionProvider<CommandSourceStack> {
    private final tpa tpaInstance;
    private final boolean isIncoming;

    public TpaSuggestionProvider(tpa tpaInstance, boolean isIncoming) {
        this.tpaInstance = tpaInstance;
        this.isIncoming = isIncoming;
    }

    @Override
    public CompletableFuture<Suggestions> getSuggestions(CommandContext<CommandSourceStack> context, SuggestionsBuilder builder) {
        try {
            ServerPlayer player = context.getSource().getPlayerOrException();

            List<tpa.tpaRequest> playerTpaList = null;

            if (isIncoming) {
                playerTpaList = tpaInstance.tpaList.stream()
                    .filter(tpa -> Objects.equals(player.getUUID(), tpa.RecvPlayer))
                    .toList();
            } else {
                playerTpaList = tpaInstance.tpaList.stream()
                    .filter(tpa -> Objects.equals(player.getUUID(), tpa.RequestingPlayer))
                    .toList();
            }

            for (tpa.tpaRequest tpaEntry : playerTpaList) {
                ServerPlayer targetPlayer = null;

                if (isIncoming) {
                    targetPlayer = context.getSource().getServer().getPlayerList().getPlayer(tpaEntry.RequestingPlayer);
                } else {
                    targetPlayer = context.getSource().getServer().getPlayerList().getPlayer(tpaEntry.RecvPlayer);
                }

                if (targetPlayer != null) {
                    builder.suggest(targetPlayer.getName().getString());
                }
            }

            // Build and return the suggestions
            return builder.buildFuture();
        } catch (Exception e) {
            Constants.LOGGER.error("Error getting tpa suggestions! ", e);
            return null;
        }
    }
}
