package dev.mrsnowy.teleport_commands.mixin;

import dev.mrsnowy.teleport_commands.Constants;
import dev.mrsnowy.teleport_commands.TeleportCommands;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.function.BooleanSupplier;

@Mixin(MinecraftServer.class)
public class MinecraftServerMixin {

    @Inject(method = "runServer", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/MinecraftServer;buildServerStatus()Lnet/minecraft/network/protocol/status/ServerStatus;", ordinal = 0))
    private void runServer(CallbackInfo info) {
        TeleportCommands.INSTANCE.initializeMod((MinecraftServer) (Object) this);
    }

    // This gets ran each autosave!
    @Inject(method = "saveEverything", at = @At(value = "RETURN"))
    private void saveEverything(boolean suppressLog, boolean flush, boolean forced, CallbackInfoReturnable<Boolean> cir) {
        MinecraftServer server = (MinecraftServer) (Object) this;

        // checks if "/save-off" is set, important for backups.
        if (!forced) {
            Boolean nosave = false;
            for (ServerLevel serverlevel : server.getAllLevels()) {
                if (serverlevel != null && serverlevel.noSave) {
                    nosave = true;
                    break;
                }
            }

            if (nosave) {
                Constants.LOGGER.info("Not saving, no-save is on!");
                return;
            }
        }

        TeleportCommands.INSTANCE.saveData(forced);
    }

    @Inject(method = "stopServer", at = @At(value = "RETURN"))
    private void stopServer(CallbackInfo info) {
        TeleportCommands.INSTANCE.stopMod();
    }

    @Inject(method = "tickServer", at = @At(value = "TAIL"))
    private void tickServer(BooleanSupplier hasTimeLeft, CallbackInfo info) {
        TeleportCommands.INSTANCE.tickMod((MinecraftServer) (Object) this);
    }
}
