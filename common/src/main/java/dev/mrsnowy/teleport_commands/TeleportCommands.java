package dev.mrsnowy.teleport_commands;

import com.mojang.brigadier.CommandDispatcher;
import dev.mrsnowy.teleport_commands.storage.StorageManager;
import dev.mrsnowy.teleport_commands.commands.*;
import dev.mrsnowy.teleport_commands.common.TeleportCommand;
import dev.mrsnowy.teleport_commands.storage.DeathLocationStorage;
import dev.mrsnowy.teleport_commands.storage.ConfigManager;
import dev.mrsnowy.teleport_commands.utils.Translator;
import dev.mrsnowy.teleport_commands.utils.Teleporter;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.core.BlockPos;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;



public class TeleportCommands {
    public static TeleportCommands INSTANCE;

    public Path saveDir;
    public Path configDir;
    public MinecraftServer server;
    public StorageManager storageManager;
    public ConfigManager configManager;
    public DeathLocationStorage deathLocationStorage;
    public Teleporter teleporter;
    public Translator translator;
    public List<TeleportCommand> commands;

    /// Gets ran when the server starts, initializes the mod :3
    public void initializeMod(MinecraftServer server) {
        Constants.LOGGER.info("Initializing Teleport Commands (V{})! Hello {}!", Constants.VERSION, Constants.modLoader);

        saveDir = server.getWorldPath(LevelResource.ROOT);
        configDir = Paths.get(System.getProperty("user.dir")).resolve("config");
        this.server = server;

        // Race condition if storage is called before config ...
        configManager = new ConfigManager(configDir);
        storageManager = new StorageManager(this);

        translator = new Translator(configManager);
        deathLocationStorage = new DeathLocationStorage();
        teleporter = new Teleporter(configManager, translator, server);

        commands = new ArrayList<>();
        commands.add(new main(this));
        commands.add(new back(this));
        commands.add(new home(this));
        commands.add(new tpa(this, server));
        commands.add(new warp(this));
        commands.add(new worldspawn(this));

        // Register commands for the first time
        registerCommands(server.getCommands().getDispatcher());
    }

    // This gets ran on tickServer().
    public void tickMod(MinecraftServer server) {
        teleporter.tick(server);
        translator.tick(server);

        // Tick any commands
        for (TeleportCommand cmd : commands) {
            if (cmd.isEnabled(configManager)) {
                cmd.tick(server);
            }
        }
    }

    /// initialize commands.
    public void registerCommands(CommandDispatcher<CommandSourceStack> commandDispatcher) {
        Constants.LOGGER.info("Re-registering commands!");

        for (TeleportCommand cmd : commands) {
            if (cmd.isEnabled(configManager)) {
                cmd.register(commandDispatcher);
            }
        }
    }

    /// Saves all the data,
    /// this gets called by the mixin's on every autosave (if saving is turned on),
    /// and always (with force) on server shutdown.
    public void saveData(boolean force) {
        try {
            storageManager.StorageSaver(force);
            storageManager.anyChanges = false;
            configManager.configSaver(force);
            configManager.anyChanges = false;
        } catch (Exception e) {
            Constants.LOGGER.error("An error occured while saving data! => ", e);
        }
    }

    /// Stops da mod.
    public void stopMod() {
        Constants.LOGGER.info("Stopping Teleport Commands!");

        saveData(true);
        this.server = null;
        this.storageManager = null;
        this.configManager = null;
        this.deathLocationStorage = null;
        this.teleporter = null;
        this.translator = null;
        this.commands = null;
    }

    /// Runs when the playerDeath mixin calls it, updates the /back command position
    public void onPlayerDeath(ServerPlayer player) {
        BlockPos pos = player.blockPosition();

        String world = player.serverLevel().dimension().location().toString();
        String uuid = player.getStringUUID();

        this.deathLocationStorage.setDeathLocation(uuid, pos, world);
    }
}
