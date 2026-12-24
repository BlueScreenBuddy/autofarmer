package com.example.autofarmer;

import com.example.autofarmer.commands.AutoFarmerCommand;
import com.example.autofarmer.listeners.BlockListener;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

public class AutoFarmer extends JavaPlugin {

    private static final String CONFIG_NAME = "autofarmer.yml";

    private HarvesterManager harvesterManager;
    private Settings settings;

    @Override
    public void onEnable() {
        loadSettings();

        harvesterManager = new HarvesterManager(this);
        harvesterManager.load();
        harvesterManager.start();

        getServer().getPluginManager().registerEvents(new BlockListener(this), this);

        AutoFarmerCommand cmd = new AutoFarmerCommand(this);
        getCommand("autofarmer").setExecutor(cmd);
        getCommand("autofarmer").setTabCompleter(cmd);

        registerRecipe();

        getLogger().info("AutoFarmer enabled! Loaded " + harvesterManager.size() + " harvester(s).");
    }

    @Override
    public void onDisable() {
        // Harvesters are saved whenever they change, so there is nothing to write here
        if (harvesterManager != null) harvesterManager.stop();
        getLogger().info("AutoFarmer disabled.");
    }

    public Settings getSettings() {
        return settings;
    }

    public HarvesterManager getHarvesterManager() {
        return harvesterManager;
    }

    /** Applies the current autofarmer.yml without a restart. */
    public void reload() {
        loadSettings();
        harvesterManager.start();
        registerRecipe();
    }

    /** Loads plugins/AutoFarmer/autofarmer.yml, copying the default from the jar if absent. */
    private void loadSettings() {
        File file = new File(getDataFolder(), CONFIG_NAME);
        if (!file.exists()) saveResource(CONFIG_NAME, false);

        YamlConfiguration config = YamlConfiguration.loadConfiguration(file);
        // Options missing from an older file fall back to the defaults in the jar
        try (InputStream in = getResource(CONFIG_NAME)) {
            if (in != null) {
                config.setDefaults(YamlConfiguration.loadConfiguration(
                        new InputStreamReader(in, StandardCharsets.UTF_8)));
                // Without this, sections missing from the file wouldn't list their default keys
                config.options().copyDefaults(true);
            }
        } catch (IOException e) {
            getLogger().warning("Could not read the default " + CONFIG_NAME + ": " + e.getMessage());
        }
        settings = Settings.from(config, message -> getLogger().warning(CONFIG_NAME + ": " + message));
    }

    /**
     * Registers the crafting recipe for the Auto Harvester:
     *
     *   [Gold Block] [Diamond]   [Gold Block]
     *   [Diamond]    [Lodestone] [Diamond]
     *   [Gold Block] [Diamond]   [Gold Block]
     */
    private void registerRecipe() {
        NamespacedKey key = new NamespacedKey(this, "auto_harvester");
        // The result depends on the settings, so a reload has to replace the old recipe
        getServer().removeRecipe(key);

        ShapedRecipe recipe = new ShapedRecipe(key, HarvesterItem.create(this));
        recipe.shape("GDG", "DLD", "GDG");
        recipe.setIngredient('G', Material.GOLD_BLOCK);
        recipe.setIngredient('D', Material.DIAMOND);
        recipe.setIngredient('L', Material.LODESTONE);
        getServer().addRecipe(recipe);
    }
}
