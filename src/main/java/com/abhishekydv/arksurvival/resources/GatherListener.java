package com.abhishekydv.arksurvival.resources;

import com.abhishekydv.arksurvival.core.MinecraftARK;
import com.abhishekydv.arksurvival.core.Settings;
import org.bukkit.GameMode;
import org.bukkit.NamespacedKey;
import org.bukkit.block.Block;
import org.bukkit.event.*;
import org.bukkit.event.block.*;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.entity.Animals;
import org.bukkit.persistence.PersistentDataType;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/** Bonus ARK resources from natural blocks. Player-placed blocks are marked in chunk data. */
public final class GatherListener implements Listener {
    private final MinecraftARK plugin;

    public GatherListener(MinecraftARK plugin) { this.plugin = plugin; }

    private NamespacedKey key(Block b) {
        return new NamespacedKey(plugin, "placed_" + (b.getX() & 15) + "_" + b.getY() + "_" + (b.getZ() & 15));
    }

    private void mark(Block b) {
        b.getChunk().getPersistentDataContainer().set(key(b), PersistentDataType.BYTE, (byte) 1);
    }

    private boolean marked(Block b) {
        return b.getChunk().getPersistentDataContainer().has(key(b), PersistentDataType.BYTE);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void place(BlockPlaceEvent e) {
        if (plugin.settings().drops().containsKey(e.getBlock().getType())) mark(e.getBlock());
    }

    // Pistons would move a block away from its mark, so they may not move gatherable blocks.
    @EventHandler(ignoreCancelled = true)
    public void extend(BlockPistonExtendEvent e) {
        if (e.getBlocks().stream().anyMatch(b -> plugin.settings().drops().containsKey(b.getType()))) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void retract(BlockPistonRetractEvent e) {
        if (e.getBlocks().stream().anyMatch(b -> plugin.settings().drops().containsKey(b.getType()))) e.setCancelled(true);
    }

    /** Hide is a required saddle ingredient and is awarded for harvesting animal drops. */
    @EventHandler(priority = EventPriority.MONITOR)
    public void harvestHide(EntityDeathEvent event) {
        if (!(event.getEntity() instanceof Animals)) return;
        var killer = event.getEntity().getKiller();
        if (killer == null || killer.getGameMode() != GameMode.SURVIVAL
                || plugin.players().get(killer) == null) return;
        int amount = 1 + ThreadLocalRandom.current().nextInt(3);
        plugin.items().give(killer, "hide", amount);

        // A mounted owner harvests additional meat from an animal kill.
        var mount = killer.getVehicle();
        if (mount != null && plugin.creatures().isArkCreature(mount)
                && killer.getUniqueId().equals(plugin.taming().owner(mount))
                && plugin.taming().isSaddled(mount)) {
            int meat = 1 + ThreadLocalRandom.current().nextInt(3);
            plugin.items().give(killer, "raw_meat", meat);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void broke(BlockBreakEvent e) {
        Block b = e.getBlock();
        if (marked(b)) {
            b.getChunk().getPersistentDataContainer().remove(key(b));
            return;
        }
        List<Settings.Drop> drops = plugin.settings().drops().get(b.getType());
        var player = e.getPlayer();
        if (drops == null || plugin.players().get(player) == null
                || player.getGameMode() != GameMode.SURVIVAL || !e.isDropItems()) return;
        for (Settings.Drop d : drops)
            if (ThreadLocalRandom.current().nextDouble() < d.chance()) plugin.items().give(player, d.item(), d.amount());
        plugin.addXp(player, plugin.settings().gatherXp());
    }
}
