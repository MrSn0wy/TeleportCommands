package dev.mrsnowy.teleport_commands;

import org.quiltmc.loader.api.ModContainer;
import org.quiltmc.qsl.base.api.entrypoint.ModInitializer;

public class quiltInit implements ModInitializer {

    @Override
    public void onInitialize(ModContainer mod) {
        // Only set the mod loader now. The actual mod object is created in
        // MinecraftServerMixin.runServer when the server starts, so we can safely
        // tear it down (null it) when the server stops.
        Constants.modLoader = "Quilt";
        if (TeleportCommands.INSTANCE == null) {
            TeleportCommands.INSTANCE = new TeleportCommands();
        }
    }
}
