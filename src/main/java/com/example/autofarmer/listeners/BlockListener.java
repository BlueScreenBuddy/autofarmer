package com.example.autofarmer.listeners;

import com.example.autofarmer.AutoFarmer;
import com.example.autofarmer.CropHarvester;
import com.example.autofarmer.HarvesterItem;
import com.example.autofarmer.HarvesterManager;
import com.example.autofarmer.Settings;
import org.bukkit.Chunk;
import org.bukkit.ExplosionResult;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPistonRetractEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.Inventory;

import java.util.Iterator;
import java.util.List;

/** Runs at HIGHEST priority so protection plugins get to cancel an event before we act on it. */
public class BlockListener implements Listener {

    private final AutoFarmer plugin;

    public BlockListener(AutoFarmer plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBlockPlace(BlockPlaceEvent event) {
        HarvesterManager manager = plugin.getHarvesterManager();
        Block block = event.getBlockPlaced();

        if (!HarvesterItem.isHarvesterItem(event.getItemInHand(), plugin)) {
            // An ordinary block now stands where a harvester vanished without us noticing
            if (manager.isHarvester(block)) manager.removeHarvester(block);
            return;
        }

        Player player = event.getPlayer();
        Settings settings = plugin.getSettings();
        if (!player.hasPermission("autofarmer.use")) {
            event.setCancelled(true);
            player.sendMessage(settings.message("no-permission-place"));
            return;
        }

        int limit = settings.maxPerPlayer();
        if (limit > 0 && !player.hasPermission("autofarmer.limit.bypass")
                && manager.countPlacedBy(player.getUniqueId()) >= limit) {
            event.setCancelled(true);
            player.sendMessage(settings.message("limit-reached", "limit", limit));
            return;
        }

        manager.addHarvester(block, player.getUniqueId());
        player.sendMessage(settings.message("placed",
                "radius", settings.radius(), "interval", settings.intervalTicks() / 20));
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBlockBreak(BlockBreakEvent event) {
        HarvesterManager manager = plugin.getHarvesterManager();
        Block block = event.getBlock();
        if (!manager.isHarvester(block)) return;

        Player player = event.getPlayer();
        if (!player.hasPermission("autofarmer.use")) {
            event.setCancelled(true);
            player.sendMessage(plugin.getSettings().message("no-permission-break"));
            return;
        }

        manager.removeHarvester(block);
        if (block.getType() != HarvesterItem.BLOCK_MATERIAL) return;
        event.setDropItems(false);
        manager.dropItem(block);
        player.sendMessage(plugin.getSettings().message("removed"));
    }

    // -------------------------------------------------------------------------
    // Explosions and pistons
    // -------------------------------------------------------------------------

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onEntityExplode(EntityExplodeEvent event) {
        handleExplosion(event.blockList(), event.getExplosionResult());
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBlockExplode(BlockExplodeEvent event) {
        handleExplosion(event.blockList(), event.getExplosionResult());
    }

    private void handleExplosion(List<Block> blocks, ExplosionResult result) {
        // Wind charges, for example, list blocks without destroying them
        if (result != ExplosionResult.DESTROY && result != ExplosionResult.DESTROY_WITH_DECAY) return;

        HarvesterManager manager = plugin.getHarvesterManager();
        for (Iterator<Block> it = blocks.iterator(); it.hasNext(); ) {
            Block block = it.next();
            if (!manager.isHarvester(block)) continue;
            manager.removeHarvester(block);
            if (block.getType() != HarvesterItem.BLOCK_MATERIAL) continue;
            // Taken off the list so it drops as a harvester instead of a plain lodestone
            it.remove();
            block.setType(Material.AIR);
            manager.dropItem(block);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPistonExtend(BlockPistonExtendEvent event) {
        if (containsHarvester(event.getBlocks())) event.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPistonRetract(BlockPistonRetractEvent event) {
        if (containsHarvester(event.getBlocks())) event.setCancelled(true);
    }

    private boolean containsHarvester(List<Block> blocks) {
        return blocks.stream().anyMatch(plugin.getHarvesterManager()::isHarvester);
    }

    // -------------------------------------------------------------------------
    // Right-click status
    // -------------------------------------------------------------------------

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onInteract(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK || event.getHand() != EquipmentSlot.HAND) return;
        Block block = event.getClickedBlock();
        // Someone holding a block is building, for example putting a chest on top
        if (block == null || event.isBlockInHand() || !plugin.getHarvesterManager().isHarvester(block)) return;

        Player player = event.getPlayer();
        if (!player.hasPermission("autofarmer.use")) return;

        Settings settings = plugin.getSettings();
        List<Inventory> outputs = CropHarvester.findOutputs(block);
        String output = outputs.isEmpty() ? "status-output-none"
                : outputs.stream().allMatch(inventory -> inventory.firstEmpty() < 0) ? "status-output-full"
                : "status-output-ok";
        String input = CropHarvester.findInput(block) == null ? "status-input-none" : "status-input-ok";

        player.sendMessage(settings.message("status-title"));
        player.sendMessage(settings.message("status-radius", "radius", settings.radius()));
        player.sendMessage(settings.message("status-next",
                "seconds", plugin.getHarvesterManager().secondsUntilHarvest(block)));
        player.sendMessage(settings.message(output, "count", outputs.size()));
        player.sendMessage(settings.message(input));
    }

    // -------------------------------------------------------------------------
    // Custom texture
    // -------------------------------------------------------------------------

    @EventHandler
    public void onChunkLoad(ChunkLoadEvent event) {
        if (!plugin.getSettings().customTexture()) return;
        Chunk chunk = event.getChunk();
        String world = event.getWorld().getName();
        int x = chunk.getX();
        int z = chunk.getZ();
        // Next tick: the chunk isn't ready for new entities during the event itself
        plugin.getServer().getScheduler().runTask(plugin,
                () -> plugin.getHarvesterManager().showDisplaysInChunk(world, x, z));
    }
}
