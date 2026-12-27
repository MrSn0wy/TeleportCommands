package dev.mrsnowy.teleport_commands;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;

@Mod(Constants.MOD_ID)
public class neoforgeInit {

    public neoforgeInit(IEventBus eventBus) {
        // This method is invoked by the NeoForge mod loader when it is ready
        // to load your mod. You can access NeoForge and Common code in this
        // project.
        // Only set the mod loader now. The actual mod object is created in
        // MinecraftServerMixin.runServer when the server starts, so we can safely
        // tear it down (null it) when the server stops.
        Constants.modLoader = "NeoForge";
        if (TeleportCommands.INSTANCE == null) {
            TeleportCommands.INSTANCE = new TeleportCommands();
        }
    }
}
