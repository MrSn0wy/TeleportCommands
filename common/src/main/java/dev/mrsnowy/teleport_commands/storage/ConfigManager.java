package dev.mrsnowy.teleport_commands.storage;

import java.io.FileReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;

import dev.mrsnowy.teleport_commands.Constants;
import dev.mrsnowy.teleport_commands.utils.Tools;
import lombok.Getter;
import net.minecraft.server.MinecraftServer;

public class ConfigManager {
    public Path configFile;
    public ConfigClass config;

    private final Gson gson = new GsonBuilder().setPrettyPrinting().create();
    private final int defaultVersion = new ConfigClass().getVersion();
    private final Path configDir;
    /// This gets set to true whenever a change gets made in the config
    public boolean anyChanges = false;

    public ConfigManager(Path configDir) {
        this.configDir = configDir;
        configFile = configDir.resolve("teleport_commands.json");

        try {
            configLoader();

        } catch (Exception e) {
            // crashing is probably better here, otherwise the whole mod will be broken
            Constants.LOGGER.error("Error while initializing the config file! Exiting! => ", e);
            throw new RuntimeException("Error while initializing the config file! Exiting! => ", e);
        }
    }

    /// This function loads the config from disk
    public void configLoader() throws Exception {
        if (!configFile.toFile().exists() || configFile.toFile().length() == 0) {
            Files.createDirectories(configDir);

            Constants.LOGGER.warn("Config file was not found or was empty! Initializing config");
            config = new ConfigClass();
            configSaver(true);
            Constants.LOGGER.info("Config created successfully!");
        }

        configMigrator();

        FileReader reader = new FileReader(configFile.toFile());
        config = gson.fromJson(reader, ConfigClass.class);
        if (config == null) {
            Constants.LOGGER.warn("Config file was empty! Loading defaults...");
            config = new ConfigClass();
            configSaver(true);
        }

        configSaver(true); // Save it so any missing values get added to the file.
        Constants.LOGGER.info("Config loaded successfully!");
    }

    /// This function checks what version the config file is and migrates it to the
    /// current version of the mod.
    public void configMigrator() throws Exception {
        FileReader reader = new FileReader(configFile.toFile());
        JsonObject jsonObject = gson.fromJson(reader, JsonObject.class);

        int version = jsonObject.has("version") ? jsonObject.get("version").getAsInt() : 0;

        if (version < defaultVersion) {
            Constants.LOGGER.warn("Config file is v{}, migrating to v{}!", version, defaultVersion);

            // Make a backup before migrating
            Files.copy(configFile, configDir.resolve("teleport_commands_v" + version + ".json.bak"));

            // // Save the storage :3
            // byte[] json = GSON.toJson(jsonObject, JsonArray.class).getBytes();
            // Files.write(CONFIG_FILE, json, StandardOpenOption.WRITE,
            // StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.CREATE);

            // Constants.LOGGER.info("Config file migrated to v{} successfully!", defaultVersion);
        } else if (version > defaultVersion) {
            String message = String.format(
                    "Teleport Commands: The config file's version is newer than the supported version, found v%s, expected <= v%s.\n" +
                    "If you intentionally backported then you can attempt to downgrade the config file located at this location: \"%s\".\n",
                    version, defaultVersion, configFile.toAbsolutePath());

            throw new IllegalStateException(message);
        }
    }

    /// Saves the config to disk
    public void configSaver(boolean force) throws Exception {
        if (force || anyChanges) {
            Constants.LOGGER.info("Saving config!");
            byte[] json = gson.toJson(config).getBytes();

            Files.write(configFile, json,
                    StandardOpenOption.WRITE,
                    StandardOpenOption.TRUNCATE_EXISTING,
                    StandardOpenOption.CREATE);
        } else {
            Constants.LOGGER.debug("No changes to config, not saving!");
        }
    }

    // GSON requires it to be static :P
    public static class ConfigClass {
        @Getter
        private final int version = 0;
        public General main = new General();
        public Teleporting teleporting = new Teleporting();
        public Commands commands = new Commands();

        public static final class General {
            /// For how many ticks the translation file should be cached in memory.
            /// Defaults to 5 minutes
            @Getter
            private int translationTimeoutTicks = 6000;
        }

        public static final class Teleporting {
            /// Delay (in ticks) before teleporting
            @Getter
            private int delay = 60;
            /// Cooldown (in ticks) before a player can teleport again
            @Getter
            private int cooldown = 100;
            /// Allow moving while teleporting
            @Getter
            private boolean allowMoving = true;
            /// How many blocks can the player move
            /// (from their starting position) before it cancels
            @Getter
            private double allowedMovingRadius = 1.5;
            /// Allow fighting while teleporting
            @Getter
            private boolean allowCombat = false;
            /// Ignore damage done by mobs
            @Getter
            private boolean ignoreMobDamage = true;
            /// Ignore damage done by the environment (fall damage, fire, etc)
            @Getter
            private boolean ignoreEnvironmentDamage = true;
            /// Ignore any damage that the player is immume from.
            /// (creative mode, shield blocking, fire resistance)
            @Getter
            private boolean ignoreUnmeaningfulDamage = true;
            /// Cooldown (in ticks) after combat before a player can teleport again
            @Getter
            private int combatCooldown = 200;

            public void setDelay(int delay, ConfigManager configManager) {
                this.delay = delay;
                configManager.anyChanges = true;
            }

            public void setAllowMoving(boolean allowMoving, ConfigManager configManager) {
                this.allowMoving = allowMoving;
                configManager.anyChanges = true;
            }

            public void setAllowCombat(boolean allowFighting, ConfigManager configManager) {
                this.allowCombat = allowFighting;
                configManager.anyChanges = true;
            }

            public void setIgnoreMobDamage(boolean ignoreMobDamage, ConfigManager configManager) {
                this.ignoreMobDamage = ignoreMobDamage;
                configManager.anyChanges = true;
            }

            public void setCombatCooldown(int combatCooldown, ConfigManager configManager) {
                this.combatCooldown = combatCooldown;
                configManager.anyChanges = true;
            }

            public void setCooldown(int cooldown, ConfigManager configManager) {
                this.cooldown = cooldown;
                configManager.anyChanges = true;
            }
        }

        public static final class Commands {
            public MainCommand teleportCommands = new MainCommand();
            public Back back = new Back();
            public Home home = new Home();
            public Tpa tpa = new Tpa();
            public Warp warp = new Warp();
            public WorldSpawn worldSpawn = new WorldSpawn();

            public static final class MainCommand {
                @Getter
                private boolean enabled = true;
				/// Allow the config to be edited trough the '/teleportcommands' command.
                @Getter
                private boolean allowModifyingConfigInGame = true;
                /// Required persmission level for editing in game.
                /// This is not allowed to be edited in-game for obvious reasons :P
                @Getter
                private int requiredPermissionLevel = 4;


                public void setEnabled(boolean enabled, ConfigManager configManager) {
					this.enabled = enabled;
					configManager.anyChanges = true;
				}

                public void setAllowModifyingConfigInGame(boolean allowModifyingConfigInGame, ConfigManager configManager) {
                    this.allowModifyingConfigInGame = allowModifyingConfigInGame;
                    configManager.anyChanges = true;
                }

                public void setRequiredPermissionLevel(int requiredPermissionLevel, ConfigManager configManager) {
                    this.requiredPermissionLevel = requiredPermissionLevel;
                    configManager.anyChanges = true;
                }
            }

            public static final class Back {
                @Getter
                private boolean enabled = true;
                @Getter
                private String command = "back";

                /// Deletes the /back after teleporting, so you cant call /back twice.
                @Getter
                private boolean deleteAfterTeleport = false;

                public void setEnabled(boolean enabled, ConfigManager configManager, MinecraftServer server) {
                    this.enabled = enabled;
                    configManager.anyChanges = true;
                    Tools.reloadResources(server); // Reload the commands
                }

                public void setCommand(String command, ConfigManager configManager, MinecraftServer server) {
                    this.command = command;
                    configManager.anyChanges = true;
                    Tools.reloadResources(server); // Reload the commands
                }

                public void setDeleteAfterTeleport(boolean deleteAfterTeleport, ConfigManager configManager) throws Exception {
                    this.deleteAfterTeleport = deleteAfterTeleport;
                    configManager.anyChanges = true;
                }
            }

            public static final class Home {
                @Getter
                private boolean enabled = true;
                @Getter
                private String command = "home"; // TODO also add the sub-options (home set, home delete, home rename, ...)

                /// The maximum amount of homes a player can have
                @Getter
                private int playerMaximum = 20;

                /// If a home with an invalid dimension should get automatically deleted
                @Getter
                private boolean deleteInvalid = false;

                public void setEnabled(boolean enabled, ConfigManager configManager, MinecraftServer server) {
                    this.enabled = enabled;
                    configManager.anyChanges = true;
                    Tools.reloadResources(server); // Reload the commands
                }

                public void setCommand(String command, ConfigManager configManager, MinecraftServer server) {
                    this.command = command;
                    configManager.anyChanges = true;
                    Tools.reloadResources(server); // Reload the commands
                }

                public void setPlayerMaximum(int playerMaximum, ConfigManager configManager) {
                    this.playerMaximum = playerMaximum;
                    configManager.anyChanges = true;
                }

                public void setDeleteInvalid(boolean deleteInvalid, ConfigManager configManager) {
                    this.deleteInvalid = deleteInvalid;
                    configManager.anyChanges = true;
                }
            }

            public static final class Tpa {
                @Getter
                private boolean enabled = true;
                /// Timeout (in ticks) until a request times out
                @Getter
                private int requestTimeout = 600;
                @Getter
                private boolean allowMultipleRequests = false;
                @Getter
                private String tpaCommand = "tpa";
                @Getter
                private String tpaHereCommand = "tpahere";
                @Getter
                private String tpaCancelCommand = "tpacancel";
                @Getter
                private String tpaAcceptCommand = "tpaaccept";
                @Getter
                private String tpaDenyCommand = "tpadeny";

                public void setEnabled(boolean enabled, ConfigManager configManager, MinecraftServer server) {
                    this.enabled = enabled;
                    configManager.anyChanges = true;
                    Tools.reloadResources(server); // Reload the commands
                }

                public void setAllowMultipleRequests (boolean allowMultipleRequests, ConfigManager configManager, MinecraftServer server) {
                    this.allowMultipleRequests = allowMultipleRequests;
                    configManager.anyChanges = true;
                    Tools.reloadResources(server); // Reload the commands
                }

                public void setRequestTimeout(int timeout, ConfigManager configManager, MinecraftServer server) {
                    this.requestTimeout = timeout;
                    configManager.anyChanges = true;
                    Tools.reloadResources(server); // Reload the commands
                }

                public void setTpaCommand(String command, ConfigManager configManager, MinecraftServer server) {
                    this.tpaCommand = command;
                    configManager.anyChanges = true;
                    Tools.reloadResources(server); // Reload the commands
                }
                public void setTpaHereCommand(String command, ConfigManager configManager, MinecraftServer server) {
                    this.tpaHereCommand = command;
                    configManager.anyChanges = true;
                    Tools.reloadResources(server); // Reload the commands
                }
                public void setTpaCancelCommand(String command, ConfigManager configManager, MinecraftServer server) {
                    this.tpaCancelCommand = command;
                    configManager.anyChanges = true;
                    Tools.reloadResources(server); // Reload the commands
                }
                public void setTpaAcceptCommand(String command, ConfigManager configManager, MinecraftServer server) {
                    this.tpaAcceptCommand = command;
                    configManager.anyChanges = true;
                    Tools.reloadResources(server); // Reload the commands
                }
                public void setTpaDenyCommand(String command, ConfigManager configManager, MinecraftServer server) {
                    this.tpaDenyCommand = command;
                    configManager.anyChanges = true;
                    Tools.reloadResources(server); // Reload the commands
                }
            }

            public static final class Warp {
                @Getter
                private boolean enabled = true;
                @Getter
                private String warpCommand = "warp";

                /// If a warp with an invalid dimension should get automatically deleted
                @Getter
                private boolean deleteInvalid = false;

                public void setEnabled(boolean enabled, ConfigManager configManager, MinecraftServer server) {
                    this.enabled = enabled;
                    configManager.anyChanges = true;
                    Tools.reloadResources(server); // Reload the commands
                }

                public void setCommand(String command, ConfigManager configManager, MinecraftServer server) {
                    this.warpCommand = command;
                    configManager.anyChanges = true;
                    Tools.reloadResources(server); // Reload the commands
                }

                public void setDeleteInvalid(boolean deleteInvalid, ConfigManager configManager) {
                    this.deleteInvalid = deleteInvalid;
                    configManager.anyChanges = true;
                }
            }

            public static final class WorldSpawn {
                @Getter
                private boolean enabled = true;
                @Getter
                private String command = "worldspawn";
                @Getter
                private String world_id = "minecraft:overworld";

                public void setEnabled(boolean enabled, ConfigManager configManager, MinecraftServer server) {
                    this.enabled = enabled;
                    configManager.anyChanges = true;
                    Tools.reloadResources(server); // Reload the commands
                }

                public void setWorld_id(String world_id, ConfigManager configManager) {
                    this.world_id = world_id;
                    configManager.anyChanges = true;
                }

                public void setCommand(String command, ConfigManager configManager, MinecraftServer server) {
                    this.command = command;
                    configManager.anyChanges = true;
                    Tools.reloadResources(server); // Reload the commands
                }
            }
        }
    }

    // --- Ideas! ---
    // Make config options for renaming certain commands
    // Make config option for changing required permission level for certain
    // commands
    // Make config for setting max homes
    // Make config that adds a delay between teleports and when fighting. (in
    // teleport function?)
    // Make config that automatically deletes namedLocations (warps/homes) with
    // invalid world id's
    // Make config for setting the world_id for /worldspawn ?
}
