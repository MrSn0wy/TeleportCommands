package dev.mrsnowy.teleport_commands.utils;

import dev.mrsnowy.teleport_commands.Constants;
import dev.mrsnowy.teleport_commands.storage.ConfigManager;
import dev.mrsnowy.teleport_commands.storage.ConfigManager.ConfigClass.Teleporting;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

import org.jetbrains.annotations.Nullable;
import java.util.*;

import static net.minecraft.sounds.SoundEvents.ENDERMAN_TELEPORT;

public class Teleporter {
    private final MinecraftServer server;
    private final ConfigManager configManager;
    private final Translator translator;
    private final Map<UUID, PlayerData> players = new HashMap<>();

    private static class PlayerData {
        /// This value is set to when the teleport cooldown expires (note this is the *cooldown* between teleports, not the delay before teleporting!).
        int teleportCooldownUntil = 0;
        boolean teleportOnCooldown = false;

        /// This value is set to when the fight cooldown expires.
        int fightCooldownUntil = 0;
        boolean fightOnCooldown = false;

        /// A pending teleport, is null when nothing is pending.
        @Nullable
        pendingTeleport pendingTeleport = null;
    }

    private static class pendingTeleport {
        ServerLevel destinationWorld;
        BlockPos startingCoords;
        Vec3 destinationCoords;
        int teleportDelayUntil;
        /// The tps that will be upheld until the teleport is finished (for displaying purposes)
        /// TODO maybe get rid of this....
        float tps;
        /// Message that gets sent when the teleportation happens
        String completionMessage;
        MutableComponent[] completionArgs;
        Runnable onComplete;

        pendingTeleport(
            ServerLevel destinationWorld,
            Vec3 destinationCoords,
            BlockPos startingCoords,
            int teleportDelayUntil,
            float tps,
            String completionMessage,
            MutableComponent[] completionArgs,
            Runnable onComplete
        ) {
            this.destinationWorld = destinationWorld;
            this.destinationCoords = destinationCoords;
            this.startingCoords = startingCoords;
            this.teleportDelayUntil = teleportDelayUntil;
            this.tps = tps;
            this.completionMessage = completionMessage;
            this.completionArgs = completionArgs;
            this.onComplete = onComplete;
        }
    }

    // ----

    public Teleporter(ConfigManager configManager, Translator translator, MinecraftServer server) {
        this.configManager = configManager;
        this.server = server;
        this.translator = translator;
    }

    /// This function checks if any of the timers/cooldowns/delays have expired of each player in the "players" hashmap.
    /// This gets ran every tick.
    public void tick(MinecraftServer server) {
        int currentTick = server.getTickCount();

        players.entrySet().removeIf(entry -> {
            PlayerData data = entry.getValue();
            boolean wasOnCooldown = data.teleportOnCooldown || data.fightOnCooldown;

            if (data.teleportOnCooldown && (currentTick >= data.teleportCooldownUntil)) {
                data.teleportOnCooldown = false;
            }

            if (data.fightOnCooldown && (currentTick >= data.fightCooldownUntil)) {
                data.fightOnCooldown = false;
            }

            // Let the player know when the cooldowns are expired and that they are cool to teleport again
            if (wasOnCooldown && !data.teleportOnCooldown && !data.fightOnCooldown) {
                ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
                if (player != null) {
                    player.displayClientMessage(translator.getTranslation("commands.teleport_commands.teleport.ready", player).withStyle(ChatFormatting.WHITE), true);
                }
            }

            // Check if there is a pending teleport request (and if the delay is over)
            if (data.pendingTeleport != null) {
                ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());

                /// delay is over
                if (currentTick >= data.pendingTeleport.teleportDelayUntil) {
                    pendingTeleport pending = data.pendingTeleport;
                    data.pendingTeleport = null;
                    if (player != null) {
                        teleport(player, pending.destinationWorld, pending.destinationCoords, pending.completionMessage,
                                pending.completionArgs);
                        pending.onComplete.run();
                    }
                } else {
                    // check if this is a whole number
                    int ticksLeft = data.pendingTeleport.teleportDelayUntil - currentTick;
                    float secondsLeft = (float) ticksLeft / data.pendingTeleport.tps;
                    if ((secondsLeft % 1) == 0 && player != null) {
                        player.displayClientMessage(
                            translator.getTranslation("commands.teleport_commands.teleport.progress", player,
                                Component.literal(String.valueOf((int) Math.ceil(secondsLeft))),
                                Component.literal(String.valueOf(ticksLeft))).withStyle(ChatFormatting.AQUA),
                            true);
                    }
                }
            }

            // remove the entry if there is no cooldowns and no teleports happening
            return (!data.teleportOnCooldown && !data.fightOnCooldown && data.pendingTeleport == null);
        });
    }

    public void queue(ServerPlayer player, ServerLevel world, Vec3 coords) {
        queue(player, world, coords, "commands.teleport_commands.teleport.go", new MutableComponent[]{});
    }

    public void queue(ServerPlayer player, ServerLevel world, Vec3 coords, String completionMessage) {
        queue(player, world, coords, completionMessage, new MutableComponent[]{});
    }

    public void queue(ServerPlayer player, ServerLevel world, Vec3 coords, String completionMessage, MutableComponent[] completionArgs) {
        queue(player, world, coords, completionMessage, completionArgs, () -> { });
    }

    /// Adds the player to the teleportation queue
    public boolean queue(
        ServerPlayer player,
        ServerLevel world,
        Vec3 coords,
        String completionMessage,
        MutableComponent[] completionArgs, Runnable onComplete
    ) {
        // Check if user is allowed to teleport by config settings

        PlayerData data = players.computeIfAbsent(player.getUUID(), k -> new PlayerData());

        int currentTick = server.getTickCount();
        int tps = Math.max(1, Math.round(server.tickRateManager().tickrate()));

        // Check if we are already teleporting
        if (data.pendingTeleport != null) {
            int ticksLeft = data.pendingTeleport.teleportDelayUntil - currentTick;
            float secondsLeft = (float) ticksLeft / data.pendingTeleport.tps;

            player.displayClientMessage(translator.getTranslation("commands.teleport_commands.teleport.delay", player,
                    Component.literal(String.valueOf(secondsLeft)),
                    Component.literal(String.valueOf(ticksLeft))
            ).withStyle(ChatFormatting.RED), false);

            // TODO maybe unneeded
            return false;
        }

        // Check if we are still on cooldown
        if (data.teleportOnCooldown || data.fightOnCooldown) {
            int cooldownUntil = Math.max(data.teleportCooldownUntil, data.fightCooldownUntil);
            int ticksLeft = cooldownUntil - currentTick;
            float secondsLeft = (float) ticksLeft / tps;

            player.displayClientMessage(translator.getTranslation("commands.teleport_commands.teleport.onCooldown", player,
                    Component.literal(String.valueOf(secondsLeft)),
                    Component.literal(String.valueOf(ticksLeft))
            ).withStyle(ChatFormatting.RED), false);

            return false;
        }

        // teleport
        int teleportingDelay = configManager.config.teleporting.getDelay();

        if (teleportingDelay >= 0) {
            BlockPos currentPos = player.blockPosition();

            // Add 1 tick delay. Since this code runs at the end of the current tick.
            data.pendingTeleport = new pendingTeleport(world, coords, currentPos,
                currentTick + 1 + teleportingDelay, tps,
                completionMessage, completionArgs, onComplete);
        } else {
            // bypass the delay
            teleport(player, world, coords, completionMessage, completionArgs);
            onComplete.run();
        }
        return true;
    }

    ///  Teleports the player :P
    private void teleport(
        ServerPlayer player,
        ServerLevel to_world,
        Vec3 to_coords,
        String completionMessage,
        MutableComponent[] completionArgs
    ) {
        // teleportation effects & sounds before teleporting
        ServerLevel from_world = player.serverLevel();
        from_world.sendParticles(ParticleTypes.SNOWFLAKE, player.getX(), player.getY() + 1, player.getZ(), 20, 0.0D, 0.0D, 0.0D, 0.01);
        from_world.sendParticles(ParticleTypes.WHITE_SMOKE, player.getX(), player.getY(), player.getZ(), 15, 0.0D, 1.0D, 0.0D, 0.03);
        from_world.playSound(null, player.blockPosition(), SoundEvent.createVariableRangeEvent(ENDERMAN_TELEPORT.location()), SoundSource.PLAYERS, 0.4f, 1.0f);

        PlayerData data = players.computeIfAbsent(player.getUUID(), ignored -> new PlayerData());
        int cooldown = configManager.config.teleporting.getCooldown();
        data.teleportCooldownUntil = server.getTickCount() + Math.max(0, cooldown);
        data.teleportOnCooldown = cooldown > 0;

        boolean flying = player.getAbilities().flying;

        if (completionMessage != null) {
            player.displayClientMessage(
                    translator.getTranslation(completionMessage, player, completionArgs).withStyle(ChatFormatting.WHITE), true);
        }
        player.teleportTo(to_world, to_coords.x, to_coords.y, to_coords.z, Set.of(), player.getYRot(), player.getXRot(), false);

        // Restore flying when teleporting trough dimensions
        if (flying) {
            player.getAbilities().flying = true;
            player.onUpdateAbilities();
        }

        // teleportation sound && effects after teleport
        to_world.playSound(null, player.blockPosition(), SoundEvent.createVariableRangeEvent(ENDERMAN_TELEPORT.location()), SoundSource.PLAYERS, 0.4f, 1.0f);
        to_world.sendParticles(ParticleTypes.SNOWFLAKE, player.getX(), player.getY() , player.getZ(), 20, 0.0D, 1.0D, 0.0D, 0.01);
        to_world.sendParticles(ParticleTypes.WHITE_SMOKE, player.getX(), player.getY(), player.getZ(), 15, 0.0D, 0.0D, 0.0D, 0.03);
    }

    /// This function gets called by the mixin to notify that the player has moved
    public void reportPlayerMoved(ServerPlayer player) {
        if (configManager.config.teleporting.isAllowMoving()) {
            return; // The config option is disabled
        }

        PlayerData data = players.get(player.getUUID());

        if (data != null && data.pendingTeleport != null) {
            BlockPos pos = player.blockPosition();
            boolean tooFar = !data.pendingTeleport.startingCoords.closerThan(pos, configManager.config.teleporting.getAllowedMovingRadius()); // Checks if they moved more than one block (1.5 for diagonals)

            if (tooFar) {
                player.displayClientMessage(translator.getTranslation("commands.teleport_commands.teleport.moving", player).withStyle(ChatFormatting.RED), true);
                data.pendingTeleport = null;
            }
        }
    }

    /// This function gets called by the mixin to notify that the player died.
    public void reportPlayerDied(ServerPlayer player) {
        if (configManager.config.teleporting.isAllowCombat()) {
            return; // The config option is disabled
        }

        PlayerData data = players.computeIfAbsent(player.getUUID(), ignored -> new PlayerData());

        // Reset fight cooldown on death
        if (data != null) {
            data.fightOnCooldown = false;
            data.fightCooldownUntil = 0;
        }
    }

    /// This function gets called by the mixin to notify that the player got damaged
    public void reportPlayerHurt(ServerPlayer player, boolean gotDamaged, boolean byPlayer, boolean byEnvironment) {
        Teleporting tpConfig = configManager.config.teleporting;

        if (tpConfig.isAllowCombat()) { return; } // Main switch
        if (tpConfig.isIgnoreMobDamage() && !byPlayer) { return; }
        if (tpConfig.isIgnoreEnvironmentDamage() && byEnvironment) { return; }
        if (tpConfig.isIgnoreUnmeaningfulDamage() && !gotDamaged) { return; }

        PlayerData data = players.computeIfAbsent(player.getUUID(), ignored -> new PlayerData());
        if (data != null) {
            int currentTick = server.getTickCount();

            data.fightCooldownUntil = currentTick + tpConfig.getCombatCooldown();
            data.fightOnCooldown = true;

            Constants.LOGGER.info("Setting fight cooldown! byplayer? {} cooldown? {} cooldown until? {} until: {}",
                    byPlayer, tpConfig.getCombatCooldown(),
                    data.fightOnCooldown, data.fightCooldownUntil);

            if (data.pendingTeleport != null) {
                Constants.LOGGER.info("FIGHTING, pendingTeleport set to null!");
                player.displayClientMessage(translator.getTranslation("commands.teleport_commands.teleport.fighting", player).withStyle(ChatFormatting.WHITE), true);
                data.pendingTeleport = null;
            }
        }
    }
}
