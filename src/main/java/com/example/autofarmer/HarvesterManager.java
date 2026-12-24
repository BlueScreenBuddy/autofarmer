package com.example.autofarmer;

import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.scheduler.BukkitTask;

import java.io.File;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** Keeps track of placed harvesters and runs each of them once per interval. */
public class HarvesterManager {

    private final AutoFarmer plugin;
    private final HarvesterStore store;
    private final HarvesterDisplay display;
    private final Map<BlockPos, Optional<UUID>> harvesters = new LinkedHashMap<>();
    private BukkitTask task;
    private long tick;

    public HarvesterManager(AutoFarmer plugin) {
        this.plugin = plugin;
        this.store = new HarvesterStore(new File(plugin.getDataFolder(), "harvesters.yml"), plugin.getLogger());
        this.display = new HarvesterDisplay(plugin);
    }

    // -------------------------------------------------------------------------
    // Registration — every change is saved right away, so a crash loses nothing
    // -------------------------------------------------------------------------

    public void load() {
        harvesters.clear();
        harvesters.putAll(store.load());
    }

    public void addHarvester(Block block, UUID placer) {
        BlockPos pos = BlockPos.of(block);
        harvesters.put(pos, Optional.of(placer));
        store.save(harvesters);
        if (plugin.getSettings().customTexture()) {
            // Next tick: the block isn't final until the place event has finished
            plugin.getServer().getScheduler().runTask(plugin, () -> showIfValid(pos));
        }
    }

    public void removeHarvester(Block block) {
        remove(BlockPos.of(block));
    }

    private void remove(BlockPos pos) {
        display.hide(pos);
        if (harvesters.remove(pos) != null) store.save(harvesters);
    }

    public boolean isHarvester(Block block) {
        return harvesters.containsKey(BlockPos.of(block));
    }

    public int countPlacedBy(UUID player) {
        int count = 0;
        for (Optional<UUID> placer : harvesters.values()) {
            if (placer.isPresent() && placer.get().equals(player)) count++;
        }
        return count;
    }

    public int size() {
        return harvesters.size();
    }

    // -------------------------------------------------------------------------
    // Harvest task
    // -------------------------------------------------------------------------

    /** Starts the task, or restarts it with the current settings. */
    public void start() {
        stop();
        refreshDisplays();
        task = plugin.getServer().getScheduler().runTaskTimer(plugin, this::runTick, 1L, 1L);
    }

    public void stop() {
        if (task != null) task.cancel();
        task = null;
        display.hideAll();
    }

    private void runTick() {
        tick++;
        Settings settings = plugin.getSettings();
        int interval = settings.intervalTicks();

        List<BlockPos> due = new ArrayList<>();
        for (BlockPos pos : harvesters.keySet()) {
            if (ticksUntilDue(pos, tick, interval) == 0) due.add(pos);
        }

        for (BlockPos pos : due) {
            Block block = pos.blockIfLoaded();
            if (block == null) continue;
            if (block.getType() != HarvesterItem.BLOCK_MATERIAL) {
                // Removed by something that fires no event we handle, such as /setblock
                remove(pos);
                continue;
            }
            if (settings.customTexture()) display.show(pos, block);
            CropHarvester.harvestAround(block, settings);
        }
    }

    /** Each harvester gets its own slot within the interval, so they don't all run on the same tick. */
    static int ticksUntilDue(BlockPos pos, long tick, int interval) {
        int hash = pos.hashCode();
        hash ^= hash >>> 16;
        return (int) Math.floorMod(hash - tick, (long) interval);
    }

    public int secondsUntilHarvest(Block block) {
        int ticks = ticksUntilDue(BlockPos.of(block), tick, plugin.getSettings().intervalTicks());
        return Math.ceilDiv(ticks, 20);
    }

    // -------------------------------------------------------------------------
    // Custom texture
    // -------------------------------------------------------------------------

    private void refreshDisplays() {
        if (!plugin.getSettings().customTexture()) return;
        for (BlockPos pos : harvesters.keySet()) showIfValid(pos);
    }

    public void showDisplaysInChunk(String world, int chunkX, int chunkZ) {
        for (BlockPos pos : harvesters.keySet()) {
            if (pos.x() >> 4 == chunkX && pos.z() >> 4 == chunkZ && pos.world().equals(world)) showIfValid(pos);
        }
    }

    private void showIfValid(BlockPos pos) {
        if (!harvesters.containsKey(pos)) return;
        Block block = pos.blockIfLoaded();
        if (block != null && block.getType() == HarvesterItem.BLOCK_MATERIAL) display.show(pos, block);
    }

    /** Drops a harvester item where a harvester used to be. */
    public void dropItem(Block block) {
        Location location = block.getLocation();
        block.getWorld().dropItemNaturally(location, HarvesterItem.create(plugin));
    }
}
