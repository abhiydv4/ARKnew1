package com.abhishekydv.arksurvival.resources;

import com.abhishekydv.arksurvival.core.MinecraftARK;
import com.abhishekydv.arksurvival.core.Settings;
import org.bukkit.GameMode;
import org.bukkit.NamespacedKey;
import org.bukkit.block.Block;
import org.bukkit.event.*;
import org.bukkit.event.block.*;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.entity.Player;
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
        if (plugin.settings().drops().containsKey(e.getBlock().getType()) || isMountHarvestable(e.getBlock().getType())) mark(e.getBlock());
    }

    // Pistons would move a block away from its mark, so they may not move gatherable blocks.
    @EventHandler(ignoreCancelled = true)
    public void extend(BlockPistonExtendEvent e) {
        if (e.getBlocks().stream().anyMatch(b -> plugin.settings().drops().containsKey(b.getType()) || isMountHarvestable(b.getType()))) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void retract(BlockPistonRetractEvent e) {
        if (e.getBlocks().stream().anyMatch(b -> plugin.settings().drops().containsKey(b.getType()) || isMountHarvestable(b.getType()))) e.setCancelled(true);
    }

    /** Hide is a required saddle ingredient and is awarded for harvesting animal drops. */
    @EventHandler(priority = EventPriority.MONITOR)
    public void harvestHide(EntityDeathEvent event) {
        // ARK creature harvest materials: chitin from arthropods, keratin from shells/horns.
    if (plugin.creatures().isArkCreature(event.getEntity()) && event.getEntity().getKiller() != null) {
        String species = plugin.creatures().creatureId(event.getEntity());
        Player hunter = event.getEntity().getKiller();
        if (hunter.getGameMode() == GameMode.SURVIVAL && plugin.players().get(hunter) != null) {
            if (species != null && java.util.Set.of("arthropleura", "scorpion", "spider", "trilobite", "meganeura").contains(species))
                plugin.items().give(hunter, "chitin", 2 + ThreadLocalRandom.current().nextInt(4));
            if (species != null && java.util.Set.of("carbonemys", "triceratops", "trike", "ankylosaurus", "stegosaurus", "kentro").contains(species))
                plugin.items().give(hunter, "keratin", 2 + ThreadLocalRandom.current().nextInt(4));
        }
    }
    if (!(event.getEntity() instanceof Animals) && !plugin.creatures().isArkCreature(event.getEntity())) return;
        var killer = event.getEntity().getKiller();
        if (killer == null || killer.getGameMode() != GameMode.SURVIVAL
                || plugin.players().get(killer) == null) return;
        int amount = 1 + ThreadLocalRandom.current().nextInt(3);
        plugin.items().give(killer, "hide", amount);
        plugin.items().give(killer, "raw_meat", 2 + ThreadLocalRandom.current().nextInt(3));
        String huntedSpecies = plugin.creatures().isArkCreature(event.getEntity())
                ? plugin.creatures().creatureId(event.getEntity()) : "";
        if (java.util.Set.of("rex", "spino", "brontosaurus", "giganotosaurus", "therizinosaurus",
                "mammoth", "megalosaurus", "wyvern", "fire_wyvern", "lightning_wyvern",
                "poison_wyvern", "ice_wyvern").contains(huntedSpecies)) {
            plugin.items().give(killer, "prime_meat", 1 + ThreadLocalRandom.current().nextInt(3));
        }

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
        var player = e.getPlayer();
        if (plugin.players().get(player) == null
                || player.getGameMode() != GameMode.SURVIVAL || !e.isDropItems()) return;
        mountedHarvestBonus(player, b);

        List<Settings.Drop> drops = plugin.settings().drops().get(b.getType());
        if (drops == null) return;
        for (Settings.Drop d : drops)
            if (ThreadLocalRandom.current().nextDouble() < d.chance()) plugin.items().give(player, d.item(), d.amount());
        plugin.addXp(player, plugin.settings().gatherXp());
    }

    private boolean isMountHarvestable(org.bukkit.Material material) {
        String type = material.name();
        return type.contains("ORE") || type.contains("DEEPSLATE") || type.equals("STONE")
                || type.equals("COBBLESTONE") || type.contains("LEAVES") || type.contains("GRASS")
                || type.contains("FLOWER") || type.endsWith("_LOG") || type.endsWith("_WOOD");
    }

    /** Species-specific resource bonuses while the owner harvests natural blocks from a saddle mount. */
    private void mountedHarvestBonus(org.bukkit.entity.Player player, Block block) {
        var mount = player.getVehicle();
        if (mount == null || !plugin.creatures().isArkCreature(mount)
                || !player.getUniqueId().equals(plugin.taming().owner(mount))
                || !plugin.taming().isSaddled(mount)) return;

        String creature = plugin.creatures().creatureId(mount);
        String type = block.getType().name();
        String item = null;
        int min = 1;
        int max = 2;
        if ("ankylosaurus".equals(creature)) {
            if (type.contains("IRON_ORE") || type.contains("COPPER_ORE") || type.contains("GOLD_ORE")) { item = "metal"; min = 2; max = 4; }
            else if (type.contains("QUARTZ_ORE") || type.contains("AMETHYST")) { item = "crystal"; min = 1; max = 3; }
            else if (type.equals("STONE") || type.contains("DEEPSLATE")) { item = "flint"; min = 1; max = 3; }
        } else if ("doedicurus".equals(creature)) {
            if (type.equals("STONE") || type.equals("COBBLESTONE") || type.contains("DEEPSLATE")) { item = "stone"; min = 2; max = 4; }
        } else if ("stegosaurus".equals(creature)) {
            if (type.contains("GRASS") || type.contains("LEAVES") || type.contains("FLOWER")) { item = "fiber"; min = 2; max = 5; }
        } else if ("therizinosaurus".equals(creature)) {
            if (type.endsWith("_LOG") || type.endsWith("_WOOD")) { item = "wood"; min = 2; max = 4; }
            else if (type.contains("LEAVES") || type.contains("GRASS")) { item = "fiber"; min = 2; max = 4; }
        } else if ("brontosaurus".equals(creature)) {
            if (type.contains("LEAVES") || type.contains("GRASS")) { item = "thatch"; min = 2; max = 5; }
        }
        if (item != null && plugin.settings().items().containsKey(item)) {
            plugin.items().give(player, item, min + ThreadLocalRandom.current().nextInt(max - min + 1));
        }
    }
}
