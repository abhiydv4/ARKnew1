package com.abhishekydv.arksurvival.world;

import com.abhishekydv.arksurvival.core.MinecraftARK;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.Chest;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.Listener;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;

import java.io.File;
import java.io.IOException;
import java.util.*;
import java.util.concurrent.ThreadLocalRandom;

/** Timed, persistent world supply crates using custom MinecraftARK items. */
public final class SupplyDropManager implements Listener {
    private record Drop(String world, int x, int y, int z, long expiresAt) {
        Location location() {
            World w = Bukkit.getWorld(world);
            return w == null ? null : new Location(w, x, y, z);
        }
    }

    private final MinecraftARK plugin;
    private final NamespacedKey markerKey;
    private final File file;
    private final List<Drop> active = new ArrayList<>();
    private long nextSpawnAt;

    public SupplyDropManager(MinecraftARK plugin) {
        this.plugin = plugin;
        this.markerKey = new NamespacedKey(plugin, "supply_drop");
        this.file = new File(plugin.getDataFolder(), "supply-drops.yml");
        load();
        nextSpawnAt = System.currentTimeMillis() + intervalMillis();
    }

    private long intervalMillis() {
        return Math.max(60L, plugin.getConfig().getLong("supply-drops.interval-seconds", 900L)) * 1000L;
    }

    private void load() {
        if (!file.exists()) return;
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        for (Map<?, ?> row : yaml.getMapList("active")) {
            Object worldName = row.get("world"), ox = row.get("x"), oy = row.get("y"), oz = row.get("z"), oe = row.get("expires-at");
            if (!(worldName instanceof String world) || !(ox instanceof Number x) || !(oy instanceof Number y)
                    || !(oz instanceof Number z) || !(oe instanceof Number expires)) continue;
            Drop drop = new Drop(world, x.intValue(), y.intValue(), z.intValue(), expires.longValue());
            Location loc = drop.location();
            if (loc == null) { active.add(drop); continue; }
            Block block = loc.getBlock();
            if (drop.expiresAt() > System.currentTimeMillis() && isSupplyChest(block)) active.add(drop);
            else if (isSupplyChest(block)) block.setType(Material.AIR, false);
        }
        save();
    }

    private boolean isSupplyChest(Block block) {
        if (block.getType() != Material.CHEST) return false;
        if (!(block.getState() instanceof Chest chest)) return false;
        Byte marker = chest.getPersistentDataContainer().get(markerKey, PersistentDataType.BYTE);
        return marker != null && marker == (byte) 1;
    }

    private void save() {
        YamlConfiguration yaml = new YamlConfiguration();
        List<Map<String, Object>> rows = new ArrayList<>();
        for (Drop d : active) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("world", d.world()); row.put("x", d.x()); row.put("y", d.y()); row.put("z", d.z());
            row.put("expires-at", d.expiresAt()); rows.add(row);
        }
        yaml.set("active", rows);
        try {
            if (!plugin.getDataFolder().exists() && !plugin.getDataFolder().mkdirs())
                throw new IOException("Could not create plugin data folder");
            yaml.save(file);
        } catch (IOException ex) {
            plugin.getLogger().severe("Could not save supply-drops.yml: " + ex.getMessage());
        }
    }

    /** Run every second from the main server thread. */
    public void tick() {
        long now = System.currentTimeMillis();
        boolean changed = active.removeIf(drop -> {
            if (drop.expiresAt() > now) return false;
            Location loc = drop.location();
            if (loc != null && isSupplyChest(loc.getBlock())) loc.getBlock().setType(Material.AIR, false);
            return true;
        });
        if (changed) save();
        if (!plugin.getConfig().getBoolean("supply-drops.enabled", true) || now < nextSpawnAt) return;
        nextSpawnAt = now + (spawn() ? intervalMillis() : 30_000L);
    }

    public boolean spawnNow() { return spawn(); }

    private boolean spawn() {
        List<Player> players = new ArrayList<>(plugin.getServer().getOnlinePlayers());
        if (players.isEmpty()) return false;
        Player target = players.get(ThreadLocalRandom.current().nextInt(players.size()));
        World world = target.getWorld();
        int min = Math.max(16, plugin.getConfig().getInt("supply-drops.radius-min", 48));
        int max = Math.max(min, plugin.getConfig().getInt("supply-drops.radius-max", 96));
        for (int attempt = 0; attempt < 12; attempt++) {
            double angle = ThreadLocalRandom.current().nextDouble(0.0, Math.PI * 2.0);
            int radius = ThreadLocalRandom.current().nextInt(min, max + 1);
            int x = target.getLocation().getBlockX() + (int) Math.round(Math.cos(angle) * radius);
            int z = target.getLocation().getBlockZ() + (int) Math.round(Math.sin(angle) * radius);
            if (!world.isChunkLoaded(x >> 4, z >> 4)) world.getChunkAt(x >> 4, z >> 4).load();
            int y = world.getHighestBlockYAt(x, z);
            Block ground = world.getBlockAt(x, y, z);
            Block site = world.getBlockAt(x, y + 1, z);
            if (!ground.getType().isSolid() || ground.isLiquid() || !site.isEmpty()
                    || !world.getBlockAt(x, y + 2, z).isEmpty()) continue;
            site.setType(Material.CHEST, false);
            if (!(site.getState() instanceof Chest chest)) { site.setType(Material.AIR, false); continue; }
            chest.getPersistentDataContainer().set(markerKey, PersistentDataType.BYTE, (byte) 1);
            chest.update(true, false);
            fill(chest);
            long expires = System.currentTimeMillis()
                    + Math.max(60L, plugin.getConfig().getLong("supply-drops.lifetime-seconds", 1800L)) * 1000L;
            active.add(new Drop(world.getName(), x, y + 1, z, expires));
            save();
            String message = "A supply drop has landed near " + target.getName() + " at "
                    + x + ", " + (y + 1) + ", " + z + ".";
            plugin.getServer().broadcastMessage(message);
            return true;
        }
        return false;
    }

    private void fill(Chest chest) {
        List<String> loot = plugin.getConfig().getStringList("supply-drops.loot");
        if (loot.isEmpty()) loot = List.of("metal", "metal_ingot", "crystal", "obsidian", "polymer", "narcotic");
        int rolls = ThreadLocalRandom.current().nextInt(4, 8);
        for (int i = 0; i < rolls; i++) {
            String id = loot.get(ThreadLocalRandom.current().nextInt(loot.size()));
            if (!plugin.settings().items().containsKey(id)) continue;
            int amount = ThreadLocalRandom.current().nextInt(2, 9);
            for (ItemStack stack : plugin.items().stacks(id, amount)) {
                Map<Integer, ItemStack> overflow = chest.getBlockInventory().addItem(stack);
                overflow.values().forEach(item -> chest.getWorld().dropItemNaturally(chest.getLocation(), item));
            }
        }
    }
}
