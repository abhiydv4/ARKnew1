package com.abhishekydv.arksurvival.creatures;

import com.abhishekydv.arksurvival.core.MinecraftARK;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import net.kyori.adventure.text.Component;

import java.util.UUID;
import java.util.Map;
import java.util.HashMap;

/**
 * Persistent 27-slot inventory prototype for owned MinecraftARK creatures.
 * Contents are serialized into the creature entity PDC whenever the menu closes.
 */
public final class CreatureInventoryManager implements Listener {
    private static final int SIZE = 27;
    private final MinecraftARK plugin;
    private final NamespacedKey storageKey;
    private final Map<UUID, ItemStack[]> acceptedContents = new HashMap<>();
    private final Map<UUID, UUID> openViewers = new HashMap<>();

    private static final class CreatureHolder implements InventoryHolder {
        private final UUID creatureId;
        private Inventory inventory;
        private CreatureHolder(UUID creatureId) { this.creatureId = creatureId; }
        @Override public Inventory getInventory() { return inventory; }
    }

    public CreatureInventoryManager(MinecraftARK plugin) {
        this.plugin = plugin;
        this.storageKey = new NamespacedKey(plugin, "creature_inventory");
    }

    public boolean openNearest(Player player) {
        Entity nearest = null;
        double best = 16.0 * 16.0;
        for (Entity entity : player.getNearbyEntities(16, 16, 16)) {
            if (!plugin.creatures().isArkCreature(entity)
                    || !player.getUniqueId().equals(plugin.taming().owner(entity))
                    || !entity.getWorld().equals(player.getWorld())) continue;
            double distance = entity.getLocation().distanceSquared(player.getLocation());
            if (distance <= best) { best = distance; nearest = entity; }
        }
        if (nearest == null) {
            player.sendMessage(Component.text("No owned ARK creature found within 16 blocks."));
            return false;
        }
        open(player, nearest);
        return true;
    }

    public void open(Player player, Entity creature) {
        UUID creatureId = creature.getUniqueId();
        if (openViewers.containsKey(creatureId)) {
            player.sendMessage(Component.text("This creature's storage is already open."));
            return;
        }
        openViewers.put(creatureId, player.getUniqueId());
        CreatureHolder holder = new CreatureHolder(creatureId);
        String creatureName = plugin.creatures().creatureId(creature);
        Inventory inventory = Bukkit.createInventory(holder, SIZE,
                Component.text("Creature Storage: " + creatureName));
        holder.inventory = inventory;
        String stored = creature.getPersistentDataContainer().get(storageKey, PersistentDataType.STRING);
        if (stored != null && !stored.isBlank()) {
            try {
                YamlConfiguration yaml = new YamlConfiguration();
                yaml.loadFromString(stored);
                for (int slot = 0; slot < SIZE; slot++) {
                    ItemStack item = yaml.getItemStack("slots." + slot);
                    if (item != null) inventory.setItem(slot, item);
                }
            } catch (Exception exception) {
                plugin.getLogger().warning("Could not load storage for creature " + creature.getUniqueId()
                        + ": " + exception.getMessage());
            }
        }
        acceptedContents.put(creature.getUniqueId(), inventory.getContents().clone());
        player.openInventory(inventory);
        player.sendMessage(Component.text("Opened " + creatureName + " storage. Contents save when you close it."));
    }

    @EventHandler
    public void limitInventoryWeight(InventoryClickEvent event) {
        if (!(event.getView().getTopInventory().getHolder() instanceof CreatureHolder holder)) return;
        checkWeightNextTick(event.getWhoClicked().getUniqueId(), holder, event.getView().getTopInventory(),
                event.getWhoClicked());
    }

    @EventHandler
    public void limitInventoryDrag(InventoryDragEvent event) {
        if (!(event.getView().getTopInventory().getHolder() instanceof CreatureHolder holder)) return;
        checkWeightNextTick(event.getWhoClicked().getUniqueId(), holder, event.getView().getTopInventory(),
                event.getWhoClicked());
    }

    private void checkWeightNextTick(UUID viewer, CreatureHolder holder, Inventory inventory,
                                     org.bukkit.entity.HumanEntity human) {
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            double weight = inventoryWeight(inventory);
            Entity creature = plugin.getServer().getWorld(human.getWorld().getUID()) == null ? null
                    : plugin.getServer().getWorld(human.getWorld().getUID()).getEntity(holder.creatureId);
            double limit = creature == null ? capacityById("dodo") : capacity(creature);
            if (weight > limit + 1.0E-6) {
                ItemStack[] previous = acceptedContents.get(holder.creatureId);
                if (previous != null) inventory.setContents(previous.clone());
                human.sendMessage(Component.text("Creature carry limit exceeded. Storage restored to "
                        + String.format(java.util.Locale.ROOT, "%.1f / %.1f", previousWeight(previous), limit) + "."));
            } else {
                acceptedContents.put(holder.creatureId, inventory.getContents().clone());
            }
        });
    }

    private double previousWeight(ItemStack[] contents) {
        if (contents == null) return 0.0;
        Inventory snapshot = Bukkit.createInventory(null, SIZE);
        snapshot.setContents(contents.clone());
        return inventoryWeight(snapshot);
    }

    private double inventoryWeight(Inventory inventory) {
        double total = 0.0;
        for (ItemStack item : inventory.getContents()) {
            if (item == null || item.getType().isAir()) continue;
            String customId = plugin.items().id(item);
            var definition = customId == null ? null : plugin.settings().items().get(customId);
            double unitWeight = definition == null
                    ? plugin.getConfig().getDouble("vanilla-item-weight", 0.1)
                    : definition.weight();
            total += unitWeight * item.getAmount();
        }
        return total;
    }

    private double capacityById(String id) {
        return plugin.getConfig().getDouble("creature-inventory.species-capacity." + id,
                plugin.getConfig().getDouble("creature-inventory.default-capacity", 100.0));
    }

    @EventHandler
    public void saveOnClose(InventoryCloseEvent event) {
        if (!(event.getInventory().getHolder() instanceof CreatureHolder holder)) return;
        try {
            var world = plugin.getServer().getWorld(event.getPlayer().getWorld().getUID());
            if (world == null) return;
            Entity creature = world.getEntity(holder.creatureId);
            if (creature == null || !creature.isValid()) {
                event.getPlayer().sendMessage(Component.text("Creature storage could not be saved because the creature is no longer loaded."));
                return;
            }
            double limit = capacity(creature);
            if (inventoryWeight(event.getInventory()) > limit + 1.0E-6) {
                ItemStack[] previous = acceptedContents.get(holder.creatureId);
                if (previous != null) event.getInventory().setContents(previous.clone());
                event.getPlayer().sendMessage(Component.text("Over-capacity changes were discarded before storage was saved."));
            }
            YamlConfiguration yaml = new YamlConfiguration();
            for (int slot = 0; slot < SIZE; slot++) {
                ItemStack item = event.getInventory().getItem(slot);
                if (item != null && !item.getType().isAir()) yaml.set("slots." + slot, item);
            }
            creature.getPersistentDataContainer().set(storageKey, PersistentDataType.STRING, yaml.saveToString());
        } finally {
            acceptedContents.remove(holder.creatureId);
            openViewers.remove(holder.creatureId, event.getPlayer().getUniqueId());
        }
    }

    public double storedWeight(Entity creature) {
        String stored = creature.getPersistentDataContainer().get(storageKey, PersistentDataType.STRING);
        if (stored == null || stored.isBlank()) return 0.0;
        try {
            YamlConfiguration yaml = new YamlConfiguration();
            yaml.loadFromString(stored);
            double total = 0.0;
            for (int slot = 0; slot < SIZE; slot++) {
                ItemStack item = yaml.getItemStack("slots." + slot);
                if (item == null || item.getType().isAir()) continue;
                String customId = plugin.items().id(item);
                var definition = customId == null ? null : plugin.settings().items().get(customId);
                double unitWeight = definition == null
                        ? plugin.getConfig().getDouble("vanilla-item-weight", 0.1)
                        : definition.weight();
                total += unitWeight * item.getAmount();
            }
            return total;
        } catch (Exception ignored) {
            return 0.0;
        }
    }

    public double capacity(Entity creature) {
        String id = plugin.creatures().creatureId(creature);
        return capacityById(id == null ? "dodo" : id);
    }
}
