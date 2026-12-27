package dev.mrsnowy.teleport_commands;

import net.fabricmc.api.ModInitializer;

public class fabricInit implements ModInitializer {

    @Override
    public void onInitialize() {
        // Only set the mod loader now. The actual mod object is created in
        // MinecraftServerMixin.runServer when the server starts, so we can safely
        // tear it down (null it) when the server stops.
        Constants.modLoader = "Fabric";
        if (TeleportCommands.INSTANCE == null) {
            TeleportCommands.INSTANCE = new TeleportCommands();
        }
    }
}
