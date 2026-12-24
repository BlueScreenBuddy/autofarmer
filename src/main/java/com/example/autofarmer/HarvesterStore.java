package com.example.autofarmer;

import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.logging.Logger;

/**
 * Reads and writes harvesters.yml.
 *
 * Each entry is {@code world,x,y,z} or {@code world,x,y,z,placer-uuid}. The first form is what versions
 * before 1.2.0 wrote. The placer is only used for the per-player limit.
 */
public class HarvesterStore {

    private final File file;
    private final Logger logger;
    /** Entries we couldn't read. Written back unchanged so they can be repaired by hand. */
    private final List<String> unreadable = new ArrayList<>();

    public HarvesterStore(File file, Logger logger) {
        this.file = file;
        this.logger = logger;
    }

    /** Returns every harvester with who placed it, if known. */
    public Map<BlockPos, Optional<UUID>> load() {
        Map<BlockPos, Optional<UUID>> result = new LinkedHashMap<>();
        unreadable.clear();
        if (!file.exists()) return result;

        YamlConfiguration yaml = new YamlConfiguration();
        try {
            yaml.load(file);
        } catch (IOException | InvalidConfigurationException e) {
            logger.severe("Could not read " + file.getName() + ": " + e.getMessage());
            backUpBrokenFile();
            return result;
        }

        for (String entry : yaml.getStringList("harvesters")) {
            try {
                String[] parts = entry.split(",");
                if (parts.length != 4 && parts.length != 5) throw new IllegalArgumentException("wrong field count");
                BlockPos pos = new BlockPos(parts[0].trim(),
                        Integer.parseInt(parts[1].trim()),
                        Integer.parseInt(parts[2].trim()),
                        Integer.parseInt(parts[3].trim()));
                result.put(pos, parts.length == 5
                        ? Optional.of(UUID.fromString(parts[4].trim()))
                        : Optional.empty());
            } catch (IllegalArgumentException e) {
                logger.warning("Ignoring unreadable harvester entry: " + entry);
                unreadable.add(entry);
            }
        }
        return result;
    }

    public void save(Map<BlockPos, Optional<UUID>> harvesters) {
        List<String> entries = new ArrayList<>(unreadable);
        harvesters.forEach((pos, placer) -> entries.add(
                pos.world() + "," + pos.x() + "," + pos.y() + "," + pos.z()
                        + placer.map(id -> "," + id).orElse("")));

        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("harvesters", entries);

        // Write a second file and swap it in, so a crash mid-write can't leave a truncated one
        Path target = file.toPath();
        Path temp = target.resolveSibling(file.getName() + ".tmp");
        try {
            yaml.save(temp.toFile());
            Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            logger.severe("Could not save " + file.getName() + ": " + e.getMessage());
        }
    }

    private void backUpBrokenFile() {
        Path backup = file.toPath().resolveSibling(file.getName() + ".broken-" + System.currentTimeMillis());
        try {
            Files.copy(file.toPath(), backup);
            logger.severe("Starting with no harvesters. The unreadable file was kept as " + backup.getFileName());
        } catch (IOException e) {
            logger.severe("Could not back up " + file.getName() + ": " + e.getMessage());
        }
    }
}
