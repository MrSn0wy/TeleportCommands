package dev.mrsnowy.teleport_commands.suggestions;

import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import dev.mrsnowy.teleport_commands.Constants;
import dev.mrsnowy.teleport_commands.commands.tpa;

import net.minecraft.commands.suggestions.ServerOnlyCustomSuggestion;
import net.minecraft.commands.suggestions.SuggestionContext;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.*;
import java.util.concurrent.CompletableFuture;


public class tpaSuggestionProvider implements ServerOnlyCustomSuggestion {
    @Override
    public CompletableFuture<Suggestions> generate(MinecraftServer server, CommandContext<? extends SuggestionContext> context, SuggestionsBuilder builder) {
        try {
            if (context.getSource().entity() instanceof ServerPlayer player) {
                List<tpa.tpaArrayClass> playerTpaList = tpa.tpaList.stream()
                        .filter(tpaEntry -> Objects.equals(player.getStringUUID(), tpaEntry.RecPlayer))
                        .toList();

                for (tpa.tpaArrayClass tpaEntry : playerTpaList) {
                    ServerPlayer initPlayer = server.getPlayerList().getPlayer(UUID.fromString(tpaEntry.InitPlayer));

                    if (initPlayer != null) {
                        builder.suggest(initPlayer.getName().getString());
                    }
                }
            }

            // Build and return the suggestions
            return builder.buildFuture();
        } catch (Exception e) {
            Constants.LOGGER.error("Error getting tpa suggestions! ", e);
            return Suggestions.empty();
        }
    }
}
