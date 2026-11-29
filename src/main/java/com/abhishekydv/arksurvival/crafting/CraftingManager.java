package com.abhishekydv.arksurvival.crafting;

import com.abhishekydv.arksurvival.core.MinecraftARK;
import com.abhishekydv.arksurvival.core.Settings;
import com.abhishekydv.arksurvival.stats.Stat;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.scheduler.BukkitTask;
import java.util.*;

/** One timed job per player. Ingredients are taken at start and refunded if the job is cancelled. */
public final class CraftingManager implements Listener {
    private record Job(Settings.Recipe recipe, BukkitTask task) {}

    private final MinecraftARK plugin;
    private final Map<UUID, Job> jobs = new HashMap<>();

    public CraftingManager(MinecraftARK plugin) { this.plugin = plugin; }

    public void start(Player p, String id) {
        Settings s = plugin.settings();
        Settings.Recipe r = s.recipes().get(id);
        if (r == null) { plugin.tell(p, "unknown-recipe"); return; }
        if (p.isDead()) return;
        if (jobs.containsKey(p.getUniqueId())) { plugin.tell(p, "craft-busy"); return; }
        if (r.engram() != null && !plugin.players().get(p).engrams.contains(r.engram())) { plugin.tell(p, "engram-locked"); return; }
        if (r.station() != null && !near(p, r)) { plugin.tell(p, "need-station", r.station().name()); return; }
        for (var in : r.ingredients().entrySet())
            if (plugin.items().count(p, in.getKey()) < in.getValue()) {
                plugin.tell(p, "missing", in.getValue() + " x " + in.getKey());
                return;
            }
        r.ingredients().forEach((item, n) -> plugin.items().take(p, item, n));
        double skill = plugin.players().value(p, Stat.CRAFTING) / 100;
        long ticks = Math.max(1, Math.round(r.seconds() * 20 / Math.max(.1, skill)));
        BukkitTask task = plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            jobs.remove(p.getUniqueId());
            plugin.items().give(p, r.output(), r.amount());
            plugin.tell(p, "craft-done", r.id());
        }, ticks);
        jobs.put(p.getUniqueId(), new Job(r, task));
        plugin.tell(p, "craft-start", r.id() + " (" + (ticks / 20) + "s)");
    }

    private boolean near(Player p, Settings.Recipe r) {
        Block c = p.getLocation().getBlock();
        for (int x = -4; x <= 4; x++)
            for (int y = -2; y <= 2; y++)
                for (int z = -4; z <= 4; z++)
                    if (c.getRelative(x, y, z).getType() == r.station()) return true;
        return false;
    }

    private Job cancel(Player p) {
        Job job = jobs.remove(p.getUniqueId());
        if (job != null) job.task().cancel();
        return job;
    }

    private void refund(Player p) {
        Job job = cancel(p);
        if (job != null) job.recipe().ingredients().forEach((item, n) -> plugin.items().give(p, item, n));
    }

    // LOW: refund before the player manager forgets the player and before the inventory is saved.
    @EventHandler(priority = EventPriority.LOW)
    public void quit(PlayerQuitEvent e) { refund(e.getPlayer()); }

    // Refund before death drops are finalised: dropped at the death spot like other items,
    // unless keep-inventory is on.
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void death(PlayerDeathEvent e) {
        Player p = e.getEntity();
        Job job = cancel(p);
        if (job == null) return;
        if (e.getKeepInventory()) {
            job.recipe().ingredients().forEach((item, n) -> plugin.items().give(p, item, n));
        } else {
            job.recipe().ingredients().forEach((item, n) -> e.getDrops().addAll(plugin.items().stacks(item, n)));
        }
    }

    public void shutdown() {
        for (Player p : plugin.getServer().getOnlinePlayers()) refund(p);
        jobs.clear();
    }
}
