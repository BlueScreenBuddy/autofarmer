package com.example.autofarmer;

import org.bukkit.configuration.ConfigurationSection;

import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

/** Validated, immutable view of autofarmer.yml. */
public final class Settings {

    static final int DEFAULT_INTERVAL = 1200;
    static final int DEFAULT_RADIUS = 4;
    static final int MIN_INTERVAL = 20;
    static final int MAX_INTERVAL = 1_728_000; // one real-time day
    static final int MAX_RADIUS = 16;

    private final int intervalTicks;
    private final int radius;
    private final int maxPerPlayer;
    private final boolean customTexture;
    private final Set<Crop> enabledCrops;
    private final Map<String, String> messages;

    private Settings(int intervalTicks, int radius, int maxPerPlayer, boolean customTexture,
                     Set<Crop> enabledCrops, Map<String, String> messages) {
        this.intervalTicks = intervalTicks;
        this.radius = radius;
        this.maxPerPlayer = maxPerPlayer;
        this.customTexture = customTexture;
        this.enabledCrops = enabledCrops;
        this.messages = messages;
    }

    /** Reads the settings, reporting each bad value to {@code warn} and replacing it with a safe one. */
    public static Settings from(ConfigurationSection config, Consumer<String> warn) {
        int interval = readInt(config, "harvest-interval-ticks", DEFAULT_INTERVAL, MIN_INTERVAL, MAX_INTERVAL, warn);
        int radius   = readInt(config, "harvest-radius", DEFAULT_RADIUS, 1, MAX_RADIUS, warn);
        int limit    = readInt(config, "max-harvesters-per-player", 0, 0, Integer.MAX_VALUE, warn);
        boolean texture = readBoolean(config, "custom-texture", false, warn);

        Set<Crop> crops = EnumSet.noneOf(Crop.class);
        for (Crop crop : Crop.values()) {
            if (readBoolean(config, "crops." + crop.configKey(), true, warn)) crops.add(crop);
        }

        Map<String, String> messages = new HashMap<>();
        ConfigurationSection section = config.getConfigurationSection("messages");
        if (section != null) {
            for (String key : section.getKeys(false)) {
                // Not getString(key, ""): an explicit fallback would win over the defaults from the jar
                String text = section.getString(key);
                if (text != null) messages.put(key, text);
            }
        }
        return new Settings(interval, radius, limit, texture, crops, messages);
    }

    private static int readInt(ConfigurationSection config, String path, int fallback, int min, int max,
                               Consumer<String> warn) {
        Object raw = config.get(path);
        if (raw == null) return fallback;
        if (!(raw instanceof Integer value)) {
            warn.accept(path + " must be a whole number, but is '" + raw + "'. Using " + fallback + ".");
            return fallback;
        }
        int clamped = Math.clamp(value, min, max);
        if (clamped != value) {
            warn.accept(path + " must be between " + min + " and " + max + ", but is " + value
                    + ". Using " + clamped + ".");
        }
        return clamped;
    }

    private static boolean readBoolean(ConfigurationSection config, String path, boolean fallback,
                                       Consumer<String> warn) {
        Object raw = config.get(path);
        if (raw == null) return fallback;
        if (raw instanceof Boolean value) return value;
        warn.accept(path + " must be true or false, but is '" + raw + "'. Using " + fallback + ".");
        return fallback;
    }

    public int intervalTicks()            { return intervalTicks; }
    public int radius()                   { return radius; }
    /** Maximum harvesters per player; 0 means unlimited. */
    public int maxPerPlayer()             { return maxPerPlayer; }
    public boolean customTexture()        { return customTexture; }
    public boolean isEnabled(Crop crop)   { return enabledCrops.contains(crop); }

    /**
     * Returns a message with the prefix, placeholders and colour codes filled in.
     *
     * @param placeholders alternating names and values, e.g. {@code "radius", 4}
     */
    public String message(String key, Object... placeholders) {
        // Colour first, so an '&' inside a placeholder value is left as typed
        String text = colour(messages.getOrDefault(key, key)
                .replace("{prefix}", messages.getOrDefault("prefix", "")));
        for (int i = 0; i + 1 < placeholders.length; i += 2) {
            text = text.replace("{" + placeholders[i] + "}", String.valueOf(placeholders[i + 1]));
        }
        return text;
    }

    private static String colour(String text) {
        return text.replaceAll("&([0-9a-fk-orA-FK-OR])", "§$1");
    }
}
