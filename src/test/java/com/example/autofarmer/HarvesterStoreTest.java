package com.example.autofarmer;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.*;

class HarvesterStoreTest {

    @TempDir Path dir;

    private HarvesterStore store() {
        return new HarvesterStore(new File(dir.toFile(), "harvesters.yml"), Logger.getLogger("test"));
    }

    private void write(String text) throws Exception {
        Files.writeString(dir.resolve("harvesters.yml"), text);
    }

    @Test
    void savesAndLoads() {
        Map<BlockPos, Optional<UUID>> data = Map.of(
                new BlockPos("world", 1, -60, -3), Optional.of(UUID.randomUUID()),
                new BlockPos("nether", 4, 5, 6), Optional.empty());
        store().save(data);
        assertEquals(data, store().load());
    }

    @Test
    void readsTheOldFormat() throws Exception {
        write("harvesters:\n- world,10,64,-20\n");
        assertEquals(Map.of(new BlockPos("world", 10, 64, -20), Optional.empty()), store().load());
    }

    @Test
    void unreadableEntriesSurviveASave() throws Exception {
        write("harvesters:\n- world,1,2\n- world,1,2,3\n");
        HarvesterStore store = store();
        store.save(store.load());
        assertTrue(Files.readString(dir.resolve("harvesters.yml")).contains("- world,1,2\n"));
    }

    @Test
    void brokenFileIsBackedUp() throws Exception {
        write("harvesters: [unclosed");
        assertTrue(store().load().isEmpty());
        String[] backups = dir.toFile().list((d, name) -> name.contains(".broken-"));
        assertEquals(1, backups.length);
    }
}
