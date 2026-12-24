package com.example.autofarmer;

import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class SettingsTest {

    private final List<String> warnings = new ArrayList<>();

    private Settings parse(String yaml) throws InvalidConfigurationException {
        YamlConfiguration config = new YamlConfiguration();
        config.loadFromString(yaml);
        return Settings.from(config, warnings::add);
    }

    @Test
    void emptyConfigUsesDefaults() throws Exception {
        Settings s = parse("");
        assertEquals(1200, s.intervalTicks());
        assertEquals(4, s.radius());
        assertEquals(0, s.maxPerPlayer());
        assertFalse(s.customTexture());
        for (Crop crop : Crop.values()) assertTrue(s.isEnabled(crop));
        assertTrue(warnings.isEmpty());
    }

    @Test
    void outOfRangeValuesAreClampedWithWarnings() throws Exception {
        Settings s = parse("harvest-interval-ticks: 0\nharvest-radius: 500\nmax-harvesters-per-player: -3");
        assertEquals(Settings.MIN_INTERVAL, s.intervalTicks());
        assertEquals(Settings.MAX_RADIUS, s.radius());
        assertEquals(0, s.maxPerPlayer());
        assertEquals(3, warnings.size());
    }

    @Test
    void wrongTypesFallBackToDefaults() throws Exception {
        Settings s = parse("harvest-radius: big\ncustom-texture: maybe");
        assertEquals(4, s.radius());
        assertFalse(s.customTexture());
        assertEquals(2, warnings.size());
    }

    @Test
    void cropsCanBeTurnedOff() throws Exception {
        Settings s = parse("crops:\n  wheat: false");
        assertFalse(s.isEnabled(Crop.WHEAT));
        assertTrue(s.isEnabled(Crop.CARROTS));
    }

    @Test
    void messagesFillInPrefixColoursAndPlaceholders() throws Exception {
        Settings s = parse("messages:\n  prefix: '&a[X] '\n  hi: '{prefix}Hi &e{player}'");
        assertEquals("§a[X] Hi §eA&b", s.message("hi", "player", "A&b"));
    }
}
