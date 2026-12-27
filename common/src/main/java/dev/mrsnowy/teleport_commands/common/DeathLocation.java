package dev.mrsnowy.teleport_commands.common;

import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;

import java.util.Objects;
import java.util.Optional;
import java.util.stream.StreamSupport;

import lombok.Getter;
import lombok.Setter;

public class DeathLocation {
    // note to self: we use @setter here since these aren't gonna be saved :3
    @Getter @Setter
    private BlockPos blockPos;
    @Getter @Setter
    private String worldString;

    public DeathLocation(BlockPos pos, String world) {
        this.blockPos = pos;
        this.worldString = world;
    }

    // -----

    // function to quickly filter the worlds and get the ServerLevel for the string
    public Optional<ServerLevel> getWorld(MinecraftServer server) {
        return StreamSupport.stream(server.getAllLevels().spliterator(), false ) // woa, this looks silly
            .filter(level -> Objects.equals( level.dimension().location().toString(), this.worldString ))
            .findFirst();
    }
}
