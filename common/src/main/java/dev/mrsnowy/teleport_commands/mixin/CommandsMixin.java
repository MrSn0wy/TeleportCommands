package dev.mrsnowy.teleport_commands.mixin;

import com.mojang.brigadier.CommandDispatcher;
import dev.mrsnowy.teleport_commands.Constants;
import dev.mrsnowy.teleport_commands.TeleportCommands;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Commands.class)
public class CommandsMixin {

    @Inject(method = "<init>", at = @At("RETURN"))
    private void RegisterTeleportCommands(
        Commands.CommandSelection selection,
        CommandBuildContext context,
        CallbackInfo info)
    {
        // Only register the commands on reload, not during initial startup.
        // The first registration happens in TeleportCommands.initializeMod :P
        if (TeleportCommands.INSTANCE == null || TeleportCommands.INSTANCE.server == null) {
            Constants.LOGGER.info("TeleportCommands is not running. Not registering commands!");
            return;
        }

        Commands self = (Commands) (Object) this;
        CommandDispatcher<CommandSourceStack> dispatcher = self.getDispatcher();

        // This re-registers the commands when the server's reloadable resources get
        // reloaded
        TeleportCommands.INSTANCE.registerCommands(dispatcher);
    }
}
