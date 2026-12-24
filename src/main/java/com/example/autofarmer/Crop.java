package com.example.autofarmer;

import org.bukkit.Material;

import java.util.EnumMap;
import java.util.Map;
import java.util.Set;

/** Every crop the harvester supports, and how each one is harvested. */
public enum Crop {

    WHEAT("wheat", Material.WHEAT, Material.WHEAT_SEEDS, 0),
    CARROTS("carrots", Material.CARROTS, Material.CARROT, 0),
    POTATOES("potatoes", Material.POTATOES, Material.POTATO, 0),
    BEETROOTS("beetroots", Material.BEETROOTS, Material.BEETROOT_SEEDS, 0),
    NETHER_WART("nether-wart", Material.NETHER_WART, Material.NETHER_WART, 0),
    COCOA("cocoa", Material.COCOA, Material.COCOA_BEANS, 0),
    // Picked rather than broken: the bush stays, so no seed is needed
    SWEET_BERRIES("sweet-berries", Material.SWEET_BERRY_BUSH, null, 1),

    SUGAR_CANE("sugar-cane", Kind.COLUMN, Material.SUGAR_CANE),
    BAMBOO("bamboo", Kind.COLUMN, Material.BAMBOO),
    CACTUS("cactus", Kind.COLUMN, Material.CACTUS),
    // The growing tip is KELP, everything below it is KELP_PLANT
    KELP("kelp", Kind.COLUMN, Material.KELP, Material.KELP_PLANT),

    PUMPKIN("pumpkin", Kind.FRUIT, Material.PUMPKIN),
    MELON("melon", Kind.FRUIT, Material.MELON);

    public enum Kind { AGEABLE, COLUMN, FRUIT }

    private static final Map<Material, Crop> BY_BLOCK = new EnumMap<>(Material.class);

    static {
        for (Crop crop : values()) {
            for (Material block : crop.blocks) BY_BLOCK.put(block, crop);
        }
    }

    private final String configKey;
    private final Kind kind;
    private final Set<Material> blocks;
    private final Material seed;
    private final int replantAge;

    Crop(String configKey, Material block, Material seed, int replantAge) {
        this.configKey = configKey;
        this.kind = Kind.AGEABLE;
        this.blocks = Set.of(block);
        this.seed = seed;
        this.replantAge = replantAge;
    }

    Crop(String configKey, Kind kind, Material... blocks) {
        this.configKey = configKey;
        this.kind = kind;
        this.blocks = Set.of(blocks);
        this.seed = null;
        this.replantAge = 0;
    }

    /** Returns the crop this block type belongs to, or null if it isn't one. */
    public static Crop fromBlock(Material block) {
        return BY_BLOCK.get(block);
    }

    public String configKey()            { return configKey; }
    public Kind kind()                   { return kind; }
    public boolean matches(Material m)   { return blocks.contains(m); }
    /** The item consumed from the input chest to replant, or null if none is needed. */
    public Material seed()               { return seed; }
    public int replantAge()              { return replantAge; }
}
