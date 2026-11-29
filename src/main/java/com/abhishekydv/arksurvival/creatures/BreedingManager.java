package com.abhishekydv.arksurvival.creatures;

import com.abhishekydv.arksurvival.core.MinecraftARK;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * First breeding gameplay slice: owned opposite-sex creatures of the same
 * species can produce a tagged fertilized egg after a configurable cooldown.
 * Values are MinecraftARK prototype rules, not official ARK balance.
 */
public final class BreedingManager implements Listener {
    private final MinecraftARK plugin;
    private final NamespacedKey cooldownKey;
    private final NamespacedKey eggSpeciesKey;
    private final NamespacedKey eggParentAKey;
    private final NamespacedKey eggParentBKey;
    private final NamespacedKey eggLevelAKey;
    private final NamespacedKey eggLevelBKey;
    private final NamespacedKey eggOwnerKey;

    public BreedingManager(MinecraftARK plugin) {
        this.plugin = plugin;
        cooldownKey = new NamespacedKey(plugin, "breeding_cooldown_until");
        eggSpeciesKey = new NamespacedKey(plugin, "fertilized_egg_species");
        eggParentAKey = new NamespacedKey(plugin, "egg_parent_a");
        eggParentBKey = new NamespacedKey(plugin, "egg_parent_b");
        eggLevelAKey = new NamespacedKey(plugin, "egg_parent_level_a");
        eggLevelBKey = new NamespacedKey(plugin, "egg_parent_level_b");
        eggOwnerKey = new NamespacedKey(plugin, "egg_owner");
    }

    /**
     * Sneak + right-click one owned creature to pair it with a nearby compatible
     * creature. The item is a tagged egg token; incubation is a later milestone.
     */
    @EventHandler(ignoreCancelled = true)
    public void tryBreed(PlayerInteractEntityEvent event) {
        if (event.getHand() != EquipmentSlot.HAND || !event.getPlayer().isSneaking()) return;
        Entity first = event.getRightClicked();
        if (!plugin.creatures().isArkCreature(first)) return;

        Player player = event.getPlayer();
        UUID owner = plugin.taming().owner(first);
        if (owner == null || !owner.equals(player.getUniqueId())) return;

        event.setCancelled(true);
        if (!plugin.getConfig().getBoolean("breeding.enabled", true)) {
            player.sendMessage(Component.text("Breeding is currently disabled."));
            return;
        }
        if (!(first instanceof org.bukkit.entity.LivingEntity) || plugin.taming().isKnockedOut(first)) {
            player.sendMessage(Component.text("This creature cannot breed right now."));
            return;
        }

        long now = System.currentTimeMillis();
        long firstReady = cooldownUntil(first);
        if (firstReady > now) {
            player.sendMessage(Component.text("This creature needs " + formatRemaining(firstReady - now) + " before breeding again."));
            return;
        }

        String species = plugin.creatures().creatureId(first);
        String firstSex = plugin.creatures().sex(first);
        double radius = Math.max(1.0, plugin.getConfig().getDouble("breeding.search-radius", 6.0));
        Entity partner = null;
        long partnerReady = 0L;
        for (Entity candidate : first.getNearbyEntities(radius, radius, radius)) {
            if (!plugin.creatures().isArkCreature(candidate) || candidate.getUniqueId().equals(first.getUniqueId())) continue;
            if (!candidate.isValid() || candidate.isDead()
                    || !candidate.getWorld().equals(first.getWorld())
                    || candidate.getLocation().distanceSquared(first.getLocation()) > radius * radius) continue;
            if (!species.equalsIgnoreCase(plugin.creatures().creatureId(candidate))) continue;
            if (!player.getUniqueId().equals(plugin.taming().owner(candidate))) continue;
            if (plugin.taming().isKnockedOut(candidate) || !candidate.getPassengers().isEmpty()) continue;
            if (firstSex.equals(plugin.creatures().sex(candidate))) continue;
            long ready = cooldownUntil(candidate);
            if (ready > now) continue;
            partner = candidate;
            partnerReady = ready;
            break;
        }

        if (partner == null) {
            player.sendMessage(Component.text("No compatible nearby partner found. You need an owned, conscious " +
                    (firstSex.equals("Male") ? "Female" : "Male") + " " + species + " within " + radius + " blocks, off cooldown."));
            return;
        }

        ItemStack egg = createEgg(player, first, partner, species);
        var leftovers = player.getInventory().addItem(egg);
        if (!leftovers.isEmpty()) {
            player.sendMessage(Component.text("Make one free inventory slot before breeding. No cooldown was applied."));
            return;
        }

        long cooldownMillis = (long) (Math.max(0.0,
                plugin.getConfig().getDouble("breeding.cooldown-hours", 24.0)) * 3_600_000L);
        long readyAt = now + cooldownMillis;
        first.getPersistentDataContainer().set(cooldownKey, PersistentDataType.LONG, readyAt);
        partner.getPersistentDataContainer().set(cooldownKey, PersistentDataType.LONG, readyAt);
        player.sendMessage(Component.text("Breeding successful! A fertilized " + species + " egg was added to your inventory."));
        player.sendMessage(Component.text("Both parents are on cooldown for " + formatRemaining(cooldownMillis) + "."));
    }

    private ItemStack createEgg(Player player, Entity a, Entity b, String species) {
        ItemStack egg = new ItemStack(Material.TURTLE_EGG, 1);
        ItemMeta meta = egg.getItemMeta();
        meta.displayName(Component.text("Fertilized " + species + " Egg"));
        List<Component> lore = new ArrayList<>();
        lore.add(Component.text("Species: " + species));
        lore.add(Component.text("Parent A: " + plugin.creatures().sex(a) + " Lv. " + plugin.creatures().level(a)));
        lore.add(Component.text("Parent B: " + plugin.creatures().sex(b) + " Lv. " + plugin.creatures().level(b)));
        lore.add(Component.text("Owner: " + player.getName()));
        lore.add(Component.text("Incubation: not yet implemented"));
        meta.lore(lore);
        var data = meta.getPersistentDataContainer();
        data.set(eggSpeciesKey, PersistentDataType.STRING, species);
        data.set(eggParentAKey, PersistentDataType.STRING, a.getUniqueId().toString());
        data.set(eggParentBKey, PersistentDataType.STRING, b.getUniqueId().toString());
        data.set(eggLevelAKey, PersistentDataType.INTEGER, plugin.creatures().level(a));
        data.set(eggLevelBKey, PersistentDataType.INTEGER, plugin.creatures().level(b));
        data.set(eggOwnerKey, PersistentDataType.STRING, player.getUniqueId().toString());
        egg.setItemMeta(meta);
        return egg;
    }

    private long cooldownUntil(Entity entity) {
        Long value = entity.getPersistentDataContainer().get(cooldownKey, PersistentDataType.LONG);
        return value == null ? 0L : value;
    }

    private String formatRemaining(long millis) {
        long totalMinutes = Math.max(0L, (millis + 59_999L) / 60_000L);
        long hours = totalMinutes / 60L;
        long minutes = totalMinutes % 60L;
        return hours + "h " + minutes + "m";
    }
}
