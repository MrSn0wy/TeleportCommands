package dev.mrsnowy.teleport_commands.common;

import com.mojang.brigadier.CommandDispatcher;

import dev.mrsnowy.teleport_commands.storage.ConfigManager;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.MinecraftServer;

public interface TeleportCommand {
    String getName();
    String getDescription();

    boolean isEnabled(ConfigManager configManager);
    void setEnabled(boolean enabled, ConfigManager configManager, MinecraftServer server) throws Exception;
    void register(CommandDispatcher<CommandSourceStack> commandDispatcher);

    default void tick(MinecraftServer server) {}
}
