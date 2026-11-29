package com.abhishekydv.arksurvival.world;

import com.abhishekydv.arksurvival.core.MinecraftARK;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.block.Barrel;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.persistence.PersistentDataType;

import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Placeable cave-cache and boss-altar prototype.
 * Caches are hand-placed structures; this manager does not generate caves or terrain.
 */
public final class CaveArtifactBossManager implements Listener {
    private final MinecraftARK plugin;
    private final NamespacedKey cacheKey;
    private final NamespacedKey cacheReadyKey;
    private final NamespacedKey altarKey;
    private final NamespacedKey altarReadyKey;
    private final NamespacedKey bossKey;
    private final NamespacedKey bossTierKey;
    private final NamespacedKey bossExpiryKey;

    public CaveArtifactBossManager(MinecraftARK plugin) {
        this.plugin = plugin;
        cacheKey = new NamespacedKey(plugin, "artifact_cache");
        cacheReadyKey = new NamespacedKey(plugin, "cave_cache_ready_at");
        altarKey = new NamespacedKey(plugin, "boss_altar");
        altarReadyKey = new NamespacedKey(plugin, "boss_altar_ready_at");
        bossKey = new NamespacedKey(plugin, "ark_boss_encounter");
        bossTierKey = new NamespacedKey(plugin, "ark_boss_tier");
        bossExpiryKey = new NamespacedKey(plugin, "ark_boss_expires_at");
    }

    @EventHandler(ignoreCancelled = true)
    public void interact(PlayerInteractEvent event) {
        if (event.getHand() != org.bukkit.inventory.EquipmentSlot.HAND
                || event.getAction() != Action.RIGHT_CLICK_BLOCK || event.getClickedBlock() == null) return;
        Block block = event.getClickedBlock();
        if (!(block.getState() instanceof Barrel barrel)) return;
        var data = barrel.getPersistentDataContainer();
        if (data.has(cacheKey, PersistentDataType.BYTE)) {
            event.setCancelled(true);
            openCache(event.getPlayer(), barrel);
        } else if (data.has(altarKey, PersistentDataType.BYTE)) {
            event.setCancelled(true);
            summon(event.getPlayer(), barrel);
        }
    }

    private void openCache(Player player, Barrel barrel) {
        if (!plugin.getConfig().getBoolean("cave-artifacts.enabled", true)) {
            player.sendMessage(Component.text("Cave artifact caches are disabled."));
            return;
        }
        long now = System.currentTimeMillis();
        Long readyValue = barrel.getPersistentDataContainer().get(cacheReadyKey, PersistentDataType.LONG);
        long ready = readyValue == null ? 0L : readyValue;
        if (ready > now) {
            player.sendMessage(Component.text("This cave cache is empty for another "
                    + Math.max(1, (ready - now + 59_999) / 60_000) + " minute(s)."));
            return;
        }
        List<String> loot = plugin.getConfig().getStringList("cave-artifacts.cache-loot").stream()
                .filter(id -> plugin.settings().items().containsKey(id)).toList();
        if (loot.isEmpty()) {
            player.sendMessage(Component.text("No valid artifact loot is configured."));
            return;
        }
        String artifact = loot.get(ThreadLocalRandom.current().nextInt(loot.size()));
        long cooldown = Math.max(60L, plugin.getConfig().getLong("cave-artifacts.cache-cooldown-seconds", 1800L));
        barrel.getPersistentDataContainer().set(cacheReadyKey, PersistentDataType.LONG, now + cooldown * 1000L);
        barrel.update(true, false);
        plugin.items().give(player, artifact, 1);
        player.sendMessage(Component.text("You recovered " + plugin.settings().items().get(artifact).name() + " from the cave cache."));
    }

    private void summon(Player player, Barrel altar) {
        if (!plugin.getConfig().getBoolean("bosses.enabled", true)) {
            player.sendMessage(Component.text("Boss encounters are disabled."));
            return;
        }
        long now = System.currentTimeMillis();
        Long readyValue = altar.getPersistentDataContainer().get(altarReadyKey, PersistentDataType.LONG);
        long ready = readyValue == null ? 0L : readyValue;
        if (ready > now) {
            player.sendMessage(Component.text("This altar is recovering for another "
                    + Math.max(1, (ready - now + 59_999) / 60_000) + " minute(s)."));
            return;
        }
        World world = altar.getWorld();
        if (world.getEntities().stream().anyMatch(e ->
                e.getPersistentDataContainer().has(bossKey, PersistentDataType.BYTE))) {
            player.sendMessage(Component.text("A MinecraftARK boss encounter is already active in this world."));
            return;
        }

        String tier = selectedTier(player);
        if (tier == null) {
            player.sendMessage(Component.text("You do not have enough artifacts. Required sets: Gamma 3, Beta 6, Alpha 10."));
            return;
        }
        String path = "bosses.tiers." + tier + ".";
        String creatureId = plugin.getConfig().getString(path + "creature", "dragon_boss_" + tier);
        if (!plugin.settings().creatures().containsKey(creatureId)) {
            player.sendMessage(Component.text("Boss creature '" + creatureId + "' is not registered in creatures.yml."));
            return;
        }

        Entity spawned = plugin.creatures().spawnEntity(player, creatureId, 1);
        if (!(spawned instanceof LivingEntity boss)) {
            player.sendMessage(Component.text("The boss could not be spawned. Your artifacts were not consumed."));
            return;
        }
        Location spawnAt = altar.getLocation().add(0.5, 3.0, 0.5);
        if (!boss.teleport(spawnAt)) {
            boss.remove();
            player.sendMessage(Component.text("The boss could not reach the altar. Your artifacts were not consumed."));
            return;
        }

        var bossData = boss.getPersistentDataContainer();
        bossData.set(bossKey, PersistentDataType.BYTE, (byte) 1);
        bossData.set(bossTierKey, PersistentDataType.STRING, tier);
        long timeout = Math.max(60L, plugin.getConfig().getLong("bosses.active-timeout-seconds", 3600L));
        bossData.set(bossExpiryKey, PersistentDataType.LONG, now + timeout * 1000L);

        for (String artifact : requirements(tier)) plugin.items().take(player, artifact, 1);
        long cooldown = Math.max(60L, plugin.getConfig().getLong("bosses.altar-cooldown-seconds", 1800L));
        altar.getPersistentDataContainer().set(altarReadyKey, PersistentDataType.LONG, now + cooldown * 1000L);
        altar.update(true, false);
        world.getPlayers().forEach(p -> p.sendMessage(Component.text(player.getName() + " has summoned the "
                + tier.toUpperCase() + " " + creatureId.replace('_', ' ') + "!")));
        player.sendMessage(Component.text("Boss encounter started. Defeat it before the encounter timeout."));
    }

    private String selectedTier(Player player) {
        for (String tier : List.of("alpha", "beta", "gamma")) {
            List<String> required = requirements(tier);
            if (!required.isEmpty() && required.stream().allMatch(id ->
                    plugin.settings().items().containsKey(id) && plugin.items().count(player, id) >= 1))
                return tier;
        }
        return null;
    }

    private List<String> requirements(String tier) {
        return plugin.getConfig().getStringList("bosses.tiers." + tier + ".required");
    }

    /** Remove encounters that exceed their persisted time limit. */
    public void tick() {
        long now = System.currentTimeMillis();
        for (World world : Bukkit.getWorlds()) {
            for (Entity entity : world.getEntities()) {
                if (!entity.getPersistentDataContainer().has(bossKey, PersistentDataType.BYTE)) continue;
                Long expiresValue = entity.getPersistentDataContainer().get(bossExpiryKey, PersistentDataType.LONG);
                if (expiresValue != null && expiresValue <= now) {
                    entity.remove();
                    world.getPlayers().forEach(p -> p.sendMessage(Component.text(
                            "The boss encounter timed out and the creature vanished.")));
                }
            }
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void defeated(EntityDeathEvent event) {
        Entity entity = event.getEntity();
        var data = entity.getPersistentDataContainer();
        if (!data.has(bossKey, PersistentDataType.BYTE)) return;
        String tier = data.getOrDefault(bossTierKey, PersistentDataType.STRING, "gamma");
        Player killer = event.getEntity().getKiller();
        String path = "bosses.tiers." + tier + ".";
        List<String> rewards = plugin.getConfig().getStringList(path + "rewards");
        int rolls = Math.max(1, plugin.getConfig().getInt(path + "reward-rolls", 4));
        for (int i = 0; i < rolls && !rewards.isEmpty(); i++) {
            String id = rewards.get(ThreadLocalRandom.current().nextInt(rewards.size()));
            if (!plugin.settings().items().containsKey(id)) continue;
            int amount = ThreadLocalRandom.current().nextInt(1, 4);
            event.getDrops().addAll(plugin.items().stacks(id, amount));
        }
        int xp = Math.max(0, plugin.getConfig().getInt(path + "xp-reward", 1000));
        if (killer != null) {
            plugin.addXp(killer, xp);
            killer.sendMessage(Component.text("Boss defeated! You earned " + xp
                    + " survivor XP and the encounter rewards."));
        }
        entity.getWorld().getPlayers().forEach(p -> p.sendMessage(Component.text(
                "The " + tier.toUpperCase() + " boss has been defeated.")));
    }
}
