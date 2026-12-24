package com.example.autofarmer;

import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.List;

public class HarvesterItem {

    public static final Material BLOCK_MATERIAL = Material.LODESTONE;
    public static final String PDC_KEY = "harvester";
    /** Must match resourcepack/assets/autofarmer/items/auto_harvester.json. */
    public static final String MODEL_KEY = "auto_harvester";

    private HarvesterItem() {}

    // The String-based name and lore methods are deprecated on Paper, but Spigot has no replacement
    @SuppressWarnings("deprecation")
    public static ItemStack create(AutoFarmer plugin) {
        ItemStack item = new ItemStack(BLOCK_MATERIAL);
        ItemMeta meta = item.getItemMeta();
        if (meta == null) return item;

        Settings settings = plugin.getSettings();
        meta.setDisplayName("§6§lAuto Harvester");
        meta.setLore(List.of(
                "§7Place this Lodestone to automatically",
                "§7harvest and replant nearby crops.",
                " ",
                "§8Radius: §f" + settings.radius() + " blocks",
                "§8[AutoFarmer Plugin]"
        ));
        if (settings.customTexture()) meta.setItemModel(new NamespacedKey(plugin, MODEL_KEY));

        NamespacedKey key = new NamespacedKey(plugin, PDC_KEY);
        meta.getPersistentDataContainer().set(key, PersistentDataType.BYTE, (byte) 1);

        item.setItemMeta(meta);
        return item;
    }

    public static boolean isHarvesterItem(ItemStack item, AutoFarmer plugin) {
        if (item == null || item.getType() != BLOCK_MATERIAL) return false;
        ItemMeta meta = item.getItemMeta();
        if (meta == null) return false;
        NamespacedKey key = new NamespacedKey(plugin, PDC_KEY);
        return meta.getPersistentDataContainer().has(key, PersistentDataType.BYTE);
    }
}
