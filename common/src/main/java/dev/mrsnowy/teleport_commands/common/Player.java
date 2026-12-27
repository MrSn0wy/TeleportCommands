package dev.mrsnowy.teleport_commands.common;

import dev.mrsnowy.teleport_commands.storage.StorageManager;
import lombok.Getter;

import java.util.ArrayList;
import java.util.Objects;
import java.util.Optional;

// Any changes here are not adviced and will break the storage file.
public class Player {
    @Getter
    private final String UUID;
    @Getter
    private String DefaultHome = "";
    @Getter
    private final ArrayList<NamedLocation> Homes = new ArrayList<>();

    public Player(String uuid) {
        this.UUID = uuid;
    }

    // returns a specific home based on the name (if there is one)
    public Optional<NamedLocation> getHome(String name)  {
        return Homes.stream()
                .filter( home -> Objects.equals( home.getName(), name ))
                .findFirst();
    }

    // -----

    public void setDefaultHome(String defaultHome, StorageManager storageManager) {
        this.DefaultHome = defaultHome;
        storageManager.anyChanges = true;
    }

    // Adds a NamedLocation to the home list, returns true if it already exists
    public boolean addHome(NamedLocation home, StorageManager storageManager) {
        if (getHome(home.getName()).isPresent()) {
            // Home with same name found!
            return true;
        } else {
            Homes.add(home);
            storageManager.anyChanges = true;
            return false;
        }
    }

    // -----

    public void deleteHome(NamedLocation home, StorageManager storageManager) {
        Homes.remove(home);
        storageManager.anyChanges = true;
    }
}
