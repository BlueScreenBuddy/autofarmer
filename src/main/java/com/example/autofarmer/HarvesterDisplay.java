package com.example.autofarmer;

import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.Map;

/**
 * Covers placed harvesters with an item display showing the custom model, because all lodestones share
 * one block texture. The displays are never saved with the world, so none can be left behind.
 */
public class HarvesterDisplay {

    /** Slightly bigger than the block, so the two surfaces don't flicker through each other. */
    private static final float SCALE = 1.004f;
    /** The entity sits just above the block, because it takes its light level from where it is. */
    private static final float HEIGHT = 1.01f;

    private final AutoFarmer plugin;
    private final Map<BlockPos, ItemDisplay> displays = new HashMap<>();

    public HarvesterDisplay(AutoFarmer plugin) {
        this.plugin = plugin;
    }

    /** Shows the display unless it is already there. */
    public void show(BlockPos pos, Block block) {
        ItemDisplay existing = displays.get(pos);
        if (existing != null && existing.isValid()) return;

        Location location = new Location(block.getWorld(),
                block.getX() + 0.5, block.getY() + HEIGHT, block.getZ() + 0.5);
        displays.put(pos, block.getWorld().spawn(location, ItemDisplay.class, entity -> {
            entity.setPersistent(false);
            entity.setItemStack(HarvesterItem.create(plugin));
            entity.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
            entity.setTransformation(new Transformation(
                    new Vector3f(0f, 0.5f - HEIGHT, 0f), new Quaternionf(),
                    new Vector3f(SCALE, SCALE, SCALE), new Quaternionf()));
        }));
    }

    public void hide(BlockPos pos) {
        ItemDisplay existing = displays.remove(pos);
        if (existing != null) existing.remove();
    }

    public void hideAll() {
        displays.values().forEach(ItemDisplay::remove);
        displays.clear();
    }
}
