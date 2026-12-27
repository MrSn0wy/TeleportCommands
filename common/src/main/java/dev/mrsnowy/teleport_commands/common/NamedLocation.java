package dev.mrsnowy.teleport_commands.common;

import dev.mrsnowy.teleport_commands.storage.StorageManager;
import lombok.Getter;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;

import java.util.Objects;
import java.util.Optional;
import java.util.stream.StreamSupport;

// We dont use blockpos here, since this one gets serialized to json.
// Any changes here are not adviced and will break the storage file.
public class NamedLocation {
    @Getter
    private String name;
    @Getter
    private final int x;
    @Getter
    private final int y;
    @Getter
    private final int z;
    private final String world;

    public NamedLocation(String name, BlockPos pos, String world) {
        this.name = name;
        this.x = pos.getX();
        this.y = pos.getY();
        this.z = pos.getZ();
        this.world = world;
    }

    // -----

    public BlockPos getBlockPos() {
         return new BlockPos(this.x, this.y, this.z);
    }

    // Return the world id as a string
    public String getWorldString() {
        return this.world;
    }

    // function to quickly filter the worlds and get the ServerLevel for the string
    public Optional<ServerLevel> getWorld(MinecraftServer server) {
        return StreamSupport.stream(server.getAllLevels().spliterator(), false ) // woa, this looks silly
            .filter(level -> Objects.equals( level.dimension().location().toString(), this.world ))
            .findFirst();
    }

    // -----

    public void setName(String name, StorageManager storageManager) {
        this.name = name;
        storageManager.anyChanges = true;
    }
}
