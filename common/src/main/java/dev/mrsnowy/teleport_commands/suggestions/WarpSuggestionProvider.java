package dev.mrsnowy.teleport_commands.suggestions;

import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;

import dev.mrsnowy.teleport_commands.Constants;
import dev.mrsnowy.teleport_commands.storage.StorageManager;
import dev.mrsnowy.teleport_commands.common.NamedLocation;

import net.minecraft.commands.suggestions.ServerOnlyCustomSuggestion;
import net.minecraft.commands.suggestions.SuggestionContext;
import net.minecraft.server.MinecraftServer;

import java.util.List;
import java.util.concurrent.CompletableFuture;


public class WarpSuggestionProvider implements ServerOnlyCustomSuggestion {
    @Override
    public CompletableFuture<Suggestions> generate(MinecraftServer server, CommandContext<? extends SuggestionContext> context, SuggestionsBuilder builder) {
        try {
            List<NamedLocation> WarpStorage = StorageManager.STORAGE.getWarps();

            for (NamedLocation currentWarp : WarpStorage) {
                builder.suggest(currentWarp.getName());
            }

            return builder.buildFuture();
        } catch (Exception e) {
            Constants.LOGGER.error("Error getting warp suggestions! ", e);
            return Suggestions.empty();
        }
    }
}
