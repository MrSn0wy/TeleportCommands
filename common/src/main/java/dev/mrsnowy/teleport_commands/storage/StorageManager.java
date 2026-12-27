package dev.mrsnowy.teleport_commands.storage;

import com.google.gson.*;
import dev.mrsnowy.teleport_commands.Constants;
import dev.mrsnowy.teleport_commands.TeleportCommands;
import dev.mrsnowy.teleport_commands.common.NamedLocation;
import dev.mrsnowy.teleport_commands.common.Player;

import java.io.FileReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import static java.util.Collections.unmodifiableList;

public class StorageManager {
    public Path storageDir;
    public Path storageFile;
    public StorageClass storage;

    private final Gson gson = new GsonBuilder().create();
    private final int defaultVersion = new StorageClass().getVersion();
    private final TeleportCommands teleportCommands;
    /// This gets set to true whenever a change gets made in the storage
    public boolean anyChanges = false;

    /// Initializes the StorageManager class and loads the storage from the filesystem.
    public StorageManager(TeleportCommands teleportCommands) {
        Constants.LOGGER.info("Initializing StorageManager!");
        this.teleportCommands = teleportCommands;
        storageDir = teleportCommands.saveDir.resolve("TeleportCommands/");
        storageFile = storageDir.resolve("storage.json");

        try {
            StorageLoader();

        } catch (Exception e) {
            // crashing is probably better here, otherwise the whole mod will be broken
            Constants.LOGGER.error("Error while initializing the storage file! Exiting! => ", e);
            throw new RuntimeException("Error while initializing the storage file! Exiting! => ", e);
        }
    }

    /// Loads the storage from the filesystem
    public void StorageLoader() throws Exception {

        if (!storageFile.toFile().exists() || storageFile.toFile().length() == 0) {
            Constants.LOGGER.warn("Storage file was not found or was empty! Initializing storage");

            Files.createDirectories(storageDir);
            storage = new StorageClass();
            StorageSaver(true);
            Constants.LOGGER.info("Storage created successfully!");
        }

        StorageMigrator();

        FileReader reader = new FileReader(storageFile.toFile());
        storage = gson.fromJson(reader, StorageClass.class);
        if (storage == null) {
            Constants.LOGGER.warn("Storage file was empty! Initializing storage");
            storage = new StorageClass();
            StorageSaver(true);
        }

        storage.cleanup(this, teleportCommands);

        StorageSaver(true); // Save it so any missing values get added to the file.
        Constants.LOGGER.info("Storage loaded successfully!");
    }

    /// This function checks what version the storage file is and migrates it to the current version of the mod.
    public void StorageMigrator() throws Exception {
        FileReader reader = new FileReader(storageFile.toFile());
        JsonObject jsonObject = gson.fromJson(reader, JsonObject.class);

        int version = jsonObject.has("version") ? jsonObject.get("version").getAsInt() : 0;

        if (version < defaultVersion) {
            Constants.LOGGER.warn("Storage file is v{}, migrating to v{}!", version, defaultVersion);

            // Make a backup before migrating
            Files.copy(storageFile, storageDir.resolve("storage_v" + version + ".json.bak"));

            // In v1.1.0 "Player_UUID" got renamed to "UUID". Since the storage file didn't have a version yet, it is set to version 0.
            if (version == 0) {

                if (jsonObject.has("Players") && jsonObject.get("Players").isJsonArray()) {

                    JsonArray players = jsonObject.get("Players").getAsJsonArray();

                    for (JsonElement playerElement : players) {
                        JsonObject player = playerElement.getAsJsonObject();

                        String UUID = player.has("Player_UUID")
                                ? player.get("Player_UUID").getAsString() : (player.has("UUID")
                                ? player.get("UUID").getAsString() : null);

                        if (UUID == null || UUID.isBlank()) {
                            // remove it then, it's an invalid entry O.o
                            players.remove(player); // may return true or false for success, but idc

                        } else {
                            player.remove("Player_UUID");
                            player.addProperty("UUID", UUID);
                        }
                    }
                }

                jsonObject.addProperty("version", 1);
            }

            // Save the storage :3
            byte[] json = gson.toJson(jsonObject, JsonArray.class).getBytes();
            Files.write(storageFile, json, StandardOpenOption.WRITE, StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.CREATE);

            Constants.LOGGER.info("Storage file migrated to v{} successfully!", defaultVersion);
        } else if (version > defaultVersion) {
            String message = String.format("Teleport Commands: The storage file's version is newer than the supported version, found v%s, expected <= v%s.\n" +
                    "If you intentionally backported then you can attempt to downgrade the storage file located at this location: \"%s\".\n",
                    version, defaultVersion, storageFile.toAbsolutePath());

            throw new IllegalStateException(message);
        }
    }

    /// Saves the storage to the filesystem
    public void StorageSaver(boolean force) throws Exception {
        if (force || anyChanges) {
            Constants.LOGGER.info("Saving storage!");
            byte[] json = gson.toJson(this.storage).getBytes();

            Files.write(storageFile, json,
                StandardOpenOption.WRITE,
                StandardOpenOption.TRUNCATE_EXISTING,
                StandardOpenOption.CREATE);
        } else {
            Constants.LOGGER.debug("No changes to storage, not saving!");
        }
    }

    // GSON requires it to be static :P
    public static class StorageClass {
        private final int version = 1;
        private final ArrayList<NamedLocation> Warps = new ArrayList<>();
        private final ArrayList<Player> Players = new ArrayList<>();

        /// Cleans up any values in the storage class
        public void cleanup(StorageManager storageManager, TeleportCommands teleportCommands) throws Exception {
            for (Player player : Players) {
                // Remove players with invalid UUID's
                if (player.getUUID().isBlank()) {
                    Players.remove(player);
                }

                List<NamedLocation> homes = player.getHomes();

                // Delete any homes with an invalid world_id (if enabled in config)
                if (teleportCommands.configManager.config.commands.home.isDeleteInvalid()) {
                    homes.removeIf(home -> home.getWorld(teleportCommands.server).isEmpty());
                }

                // Remove players with no homes
                if (homes.isEmpty()) {
                    Players.remove(player);
                }
            }

            // Delete any warps with an invalid world_id (if enabled in config)
            if (teleportCommands.configManager.config.commands.warp.isDeleteInvalid()) {
                Warps.removeIf(warp -> warp.getWorld(teleportCommands.server).isEmpty());
            }

            storageManager.StorageSaver(true);
        }

        public int getVersion() {
            return version;
        }

        // returns all warps
        public List<NamedLocation> getWarps() {
            return unmodifiableList(Warps);
        }

        // filters the warpList and finds the one with the name (if there is one)
        public Optional<NamedLocation> getWarp(String name) {
            return Warps.stream()
                    .filter(warp -> Objects.equals(warp.getName(), name))
                    .findFirst();
        }

        // filters the playerList and finds the one with the uuid (if there is one)
        public Optional<Player> getPlayer(String uuid) {
            return Players.stream()
                    .filter( player -> Objects.equals( player.getUUID(), uuid ))
                    .findFirst();
        }

        // -----

        // Adds a NamedLocation to the warp list, returns true if a warp with the same name already exists
        public boolean addWarp(NamedLocation warp, StorageManager storageManager) throws Exception {
            if (getWarp(warp.getName()).isPresent()) {
                // Warp with same name found!
                return true;

            } else {
                Warps.add(warp);
                storageManager.anyChanges = true;
                return false;
            }
        }

        // Creates a new player, if there already is a player it will return the existing one. The player won't be saved unless they actually do something lol
        // The name of this function is wack but whatever kewk
        public Player addPlayer(String uuid) {
            final Optional<Player> OptionalPlayer = getPlayer(uuid);

            if (OptionalPlayer.isEmpty()) {
                // create and return new player
                Player player = new Player(uuid);
                Players.add(player);

                return player;
            } else {
                // return existing player
                return OptionalPlayer.get();
            }
        }

        // -----

        // Remove a warp, if the warp isn't found then nothing will happen
        public void removeWarp(NamedLocation warp, StorageManager storageManager) throws Exception {
            Warps.remove(warp);
            storageManager.anyChanges = true;
        }
    }
}
