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
 * Breeding prototype: compatible owned creatures create a tagged egg.
 * Eggs incubate while carried by their owner; this is a simple first
 * implementation and does not yet model ARK temperature or incubation structures.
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
    private final NamespacedKey eggProgressKey;

    public BreedingManager(MinecraftARK plugin) {
        this.plugin = plugin;
        cooldownKey = new NamespacedKey(plugin, "breeding_cooldown_until");
        eggSpeciesKey = new NamespacedKey(plugin, "fertilized_egg_species");
        eggParentAKey = new NamespacedKey(plugin, "egg_parent_a");
        eggParentBKey = new NamespacedKey(plugin, "egg_parent_b");
        eggLevelAKey = new NamespacedKey(plugin, "egg_parent_level_a");
        eggLevelBKey = new NamespacedKey(plugin, "egg_parent_level_b");
        eggOwnerKey = new NamespacedKey(plugin, "egg_owner");
        eggProgressKey = new NamespacedKey(plugin, "egg_incubation_seconds");
    }

    /** Sneak + right-click one owned creature to pair it with a nearby compatible creature. */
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
        if (!first.isValid() || first.isDead() || first.getPassengers().size() > 0
                || plugin.taming().isKnockedOut(first)) {
            player.sendMessage(Component.text("This creature must be alive, conscious, and not mounted to breed."));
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
        for (Entity candidate : first.getNearbyEntities(radius, radius, radius)) {
            if (!plugin.creatures().isArkCreature(candidate) || candidate.getUniqueId().equals(first.getUniqueId())) continue;
            if (!candidate.isValid() || candidate.isDead()
                    || !candidate.getWorld().equals(first.getWorld())
                    || candidate.getLocation().distanceSquared(first.getLocation()) > radius * radius) continue;
            if (!species.equalsIgnoreCase(plugin.creatures().creatureId(candidate))) continue;
            if (!player.getUniqueId().equals(plugin.taming().owner(candidate))) continue;
            if (plugin.taming().isKnockedOut(candidate) || !candidate.getPassengers().isEmpty()) continue;
            if (firstSex.equals(plugin.creatures().sex(candidate))) continue;
            if (cooldownUntil(candidate) > now) continue;
            partner = candidate;
            break;
        }

        if (partner == null) {
            player.sendMessage(Component.text("No compatible nearby partner found. You need an owned, conscious "
                    + (firstSex.equals("Male") ? "Female" : "Male") + " " + species + " within " + radius + " blocks, off cooldown."));
            return;
        }

        ItemStack egg = createEgg(player, first, partner, species);
        if (!player.getInventory().addItem(egg).isEmpty()) {
            player.sendMessage(Component.text("Make one free inventory slot before breeding. No cooldown was applied."));
            return;
        }

        long cooldownMillis = (long) (Math.max(0.0,
                plugin.getConfig().getDouble("breeding.cooldown-hours", 24.0)) * 3_600_000L);
        long readyAt = now + cooldownMillis;
        first.getPersistentDataContainer().set(cooldownKey, PersistentDataType.LONG, readyAt);
        partner.getPersistentDataContainer().set(cooldownKey, PersistentDataType.LONG, readyAt);
        player.sendMessage(Component.text("Breeding successful! A fertilized " + species + " egg was added to your inventory."));
        player.sendMessage(Component.text("Keep the egg in your inventory to incubate it. Incubation takes "
                + formatRemaining((long) (incubationSeconds() * 1000L)) + " of online time."));
    }

    /** Advances carried eggs once per second. Progress is saved in item metadata and pauses offline. */
    public void tickIncubation() {
        if (!plugin.getConfig().getBoolean("breeding.enabled", true)) return;
        for (Player player : plugin.getServer().getOnlinePlayers()) {
            ItemStack[] contents = player.getInventory().getStorageContents();
            for (int slot = 0; slot < contents.length; slot++) {
                ItemStack stack = contents[slot];
                if (stack == null || stack.getType() != Material.TURTLE_EGG || !stack.hasItemMeta()) continue;
                ItemMeta meta = stack.getItemMeta();
                var data = meta.getPersistentDataContainer();
                String species = data.get(eggSpeciesKey, PersistentDataType.STRING);
                String ownerText = data.get(eggOwnerKey, PersistentDataType.STRING);
                if (species == null || ownerText == null) continue;

                UUID eggOwner;
                try { eggOwner = UUID.fromString(ownerText); }
                catch (IllegalArgumentException ignored) { continue; }
                if (!eggOwner.equals(player.getUniqueId())) continue;

                double progress = data.getOrDefault(eggProgressKey, PersistentDataType.DOUBLE, 0.0) + 1.0;
                double required = incubationSeconds();
                if (progress < required) {
                    data.set(eggProgressKey, PersistentDataType.DOUBLE, progress);
                    meta.lore(eggLore(meta, species, progress, required));
                    stack.setItemMeta(meta);
                    player.getInventory().setItem(slot, stack);
                    continue;
                }

                Integer levelA = data.get(eggLevelAKey, PersistentDataType.INTEGER);
                Integer levelB = data.get(eggLevelBKey, PersistentDataType.INTEGER);
                int inheritedLevel = Math.max(1, (int) Math.round(((levelA == null ? 1 : levelA)
                        + (levelB == null ? 1 : levelB)) / 2.0));
                var definition = plugin.settings().creatures().get(species.toLowerCase(java.util.Locale.ROOT));
                if (definition == null) {
                    player.sendMessage(Component.text("This egg refers to an unknown creature species and cannot hatch."));
                    continue;
                }
                inheritedLevel = Math.min(inheritedLevel, definition.maxLevel());
                Entity baby = plugin.creatures().spawnEntity(player, species, inheritedLevel);
                if (baby == null) {
                    player.sendMessage(Component.text("Hatching failed. The egg was kept; try again in a clear location."));
                    continue;
                }
                plugin.taming().setOwner(baby, player.getUniqueId());
                player.getInventory().setItem(slot, null);
                player.sendMessage(Component.text("Your " + species + " egg hatched! A level " + inheritedLevel
                        + " baby has been added to your tamed creatures."));
            }
        }
    }

    private List<Component> eggLore(ItemMeta meta, String species, double progress, double required) {
        List<Component> lore = meta.lore() == null ? new ArrayList<>() : new ArrayList<>(meta.lore());
        lore.removeIf(line -> {
            String plain = net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText().serialize(line);
            return plain.startsWith("Incubation:");
        });
        lore.add(Component.text("Incubation: " + (int) Math.min(100, progress / required * 100) + "%"));
        return lore;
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
        lore.add(Component.text("Incubation: 0%"));
        lore.add(Component.text("Keep in your inventory while online."));
        meta.lore(lore);
        var data = meta.getPersistentDataContainer();
        data.set(eggSpeciesKey, PersistentDataType.STRING, species);
        data.set(eggParentAKey, PersistentDataType.STRING, a.getUniqueId().toString());
        data.set(eggParentBKey, PersistentDataType.STRING, b.getUniqueId().toString());
        data.set(eggLevelAKey, PersistentDataType.INTEGER, plugin.creatures().level(a));
        data.set(eggLevelBKey, PersistentDataType.INTEGER, plugin.creatures().level(b));
        data.set(eggOwnerKey, PersistentDataType.STRING, player.getUniqueId().toString());
        data.set(eggProgressKey, PersistentDataType.DOUBLE, 0.0);
        egg.setItemMeta(meta);
        return egg;
    }

    private double incubationSeconds() {
        return Math.max(1.0, plugin.getConfig().getDouble("breeding.incubation-seconds", 300.0));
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
