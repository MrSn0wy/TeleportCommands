package dev.mrsnowy.teleport_commands.suggestions;

import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import dev.mrsnowy.teleport_commands.Constants;

import java.util.Optional;
import java.util.concurrent.CompletableFuture;

import dev.mrsnowy.teleport_commands.common.NamedLocation;
import dev.mrsnowy.teleport_commands.common.Player;
import net.minecraft.commands.suggestions.ServerOnlyCustomSuggestion;
import net.minecraft.commands.suggestions.SuggestionContext;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import static dev.mrsnowy.teleport_commands.storage.StorageManager.STORAGE;

public class HomeSuggestionProvider implements ServerOnlyCustomSuggestion {
    @Override
    public CompletableFuture<Suggestions> generate(MinecraftServer server, CommandContext<? extends SuggestionContext> context, SuggestionsBuilder builder) {
        try {
            if (context.getSource().entity() instanceof ServerPlayer player) {
                Optional<Player> optionalPlayerStorage = STORAGE.getPlayer(player.getStringUUID());

                if (optionalPlayerStorage.isPresent()) {
                    Player playerStorage = optionalPlayerStorage.get();

                    for (NamedLocation currentHome : playerStorage.getHomes()) {
                        builder.suggest(currentHome.getName());
                    }
                }
            }

            return builder.buildFuture();
        } catch (Exception e) {
            Constants.LOGGER.error("Error getting home suggestions! ", e);
            return Suggestions.empty();
        }
    }
}
