package com.abhishekydv.arksurvival.ui;

import com.abhishekydv.arksurvival.core.MinecraftARK;
import com.abhishekydv.arksurvival.player.PlayerProfile;
import com.abhishekydv.arksurvival.stats.Stat;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.entity.Entity;
import org.bukkit.NamespacedKey;
import org.bukkit.persistence.PersistentDataType;
import java.util.UUID;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** First playable ARK-style menu milestone using inventories supported by Java and Geyser clients. */
public final class ArkMenu implements Listener {
    private final MinecraftARK plugin;

    private static final class MenuHolder implements InventoryHolder {
        private final String page;
        private Inventory inventory;
        private UUID targetId;

        private MenuHolder(String page) {
            this.page = page;
        }

        @Override
        public Inventory getInventory() {
            return inventory;
        }
    }

    public ArkMenu(MinecraftARK plugin) {
        this.plugin = plugin;
    }

    public void openHome(Player player) {
        MenuHolder holder = new MenuHolder("home");
        Inventory inv = Bukkit.createInventory(holder, 36, Component.text("ARK  |  SURVIVOR MENU", NamedTextColor.DARK_AQUA));
        holder.inventory = inv;
        inv.setItem(10, item(Material.PLAYER_HEAD, "Survivor Stats", List.of("View your level and attributes")));
        inv.setItem(12, item(Material.BOOK, "Engrams", List.of("Unlock survival knowledge")));
        inv.setItem(14, item(Material.CRAFTING_TABLE, "Crafting", List.of("Browse and start recipes")));
        inv.setItem(16, item(Material.BONE, "Creatures", List.of("Browse configured creatures")));
        inv.setItem(22, item(Material.LEAD, "Nearby Taming", List.of("View nearby creature torpor and taming progress")));
        inv.setItem(8, item(Material.CHEST, "Survivor Inventory", List.of("View backpack, hotbar, equipment and carry weight")));
        player.openInventory(inv);
    }

    private void openStats(Player p) {
        PlayerProfile profile = plugin.players().get(p);
        MenuHolder holder = new MenuHolder("stats");
        Inventory inv = Bukkit.createInventory(holder, 36, Component.text("SURVIVOR  |  ATTRIBUTES", NamedTextColor.DARK_AQUA));
        holder.inventory = inv;
        inv.setItem(4, item(Material.PLAYER_HEAD, "Level " + profile.level,
                List.of("XP: " + profile.xp, "Stat points: " + profile.statPoints,
                        "Engram points: " + profile.engramPoints)));
        Map<Stat, Material> icons = Map.of(
                Stat.HEALTH, Material.GOLDEN_APPLE, Stat.STAMINA, Material.SUGAR,
                Stat.OXYGEN, Material.WATER_BUCKET, Stat.FOOD, Material.COOKED_BEEF,
                Stat.WATER, Material.POTION, Stat.WEIGHT, Material.ANVIL,
                Stat.MELEE, Material.IRON_SWORD, Stat.SPEED, Material.FEATHER,
                Stat.CRAFTING, Material.CRAFTING_TABLE);
        int slot = 10;
        for (Stat stat : Stat.values()) {
            inv.setItem(slot++, item(icons.getOrDefault(stat, Material.PAPER),
                    stat.key() + ": " + plugin.players().value(p, stat),
                    List.of("Allocated points: " + profile.points(stat))));
        }
        inv.setItem(31, item(Material.ARROW, "Back", List.of("Return to the main menu")));
        p.openInventory(inv);
    }

    /**
     * ARK-inspired survivor inventory. The lower 36 slots are the real Bukkit player
     * inventory, so players can move items normally. The upper panel is a safe UI layer.
     */
    private void openPlayerInventory(Player p) {
        MenuHolder holder = new MenuHolder("player-inventory");
        Inventory inv = Bukkit.createInventory(holder, 54, Component.text("SURVIVOR  |  INVENTORY", NamedTextColor.DARK_AQUA));
        holder.inventory = inv;
        ItemStack panel = item(Material.BLACK_STAINED_GLASS_PANE, " ", List.of());
        ItemStack accent = item(Material.CYAN_STAINED_GLASS_PANE, " ", List.of());
        for (int slot = 0; slot < 45; slot++) {
            int row = slot / 9, col = slot % 9;
            if (row == 0 || col == 0 || col == 8) inv.setItem(slot, accent);
            else inv.setItem(slot, panel);
        }
        for (int slot = 45; slot < 54; slot++) inv.setItem(slot, item(Material.GRAY_STAINED_GLASS_PANE, " ", List.of()));

        double weight = plugin.items().carriedWeight(p);
        double capacity = Math.max(1.0, plugin.players().value(p, Stat.WEIGHT));
        PlayerProfile profile = plugin.players().get(p);

        // Left column: survivor inventory categories, as in ARK's inventory tabs.
        inv.setItem(10, item(Material.CHEST, "INVENTORY", List.of("Your carried items are shown below",
                "Drag items between slots in your real inventory")));
        inv.setItem(19, item(Material.IRON_CHESTPLATE, "ARMOR", List.of("Manage armor in your player equipment slots")));
        inv.setItem(28, item(Material.POTION, "CONSUMABLES", List.of("Food, water, medical brews and buffs")));
        inv.setItem(37, item(Material.COMPASS, "RESOURCES", List.of("Crafting materials and gathered resources")));

        // Center: survivor preview and equipment summary.
        inv.setItem(13, survivorHead(p, List.of(
                "SURVIVOR  |  LEVEL " + profile.level,
                "XP: " + profile.xp,
                "Stat points: " + profile.statPoints,
                "Engram points: " + profile.engramPoints)));
        ItemStack[] armor = p.getInventory().getArmorContents();
        Material[] armorIcons = {Material.LEATHER_BOOTS, Material.LEATHER_LEGGINGS,
                Material.LEATHER_CHESTPLATE, Material.LEATHER_HELMET};
        String[] armorNames = {"BOOTS", "LEGGINGS", "CHESTPLATE", "HELMET"};
        for (int i = 0; i < armor.length; i++) {
            ItemStack equipped = armor[i];
            String detail = equipped == null || equipped.getType().isAir()
                    ? "Empty equipment slot" : equipped.getAmount() + " x " + equipped.getType().name();
            inv.setItem(20 + i, item(armorIcons[i], armorNames[i], List.of(detail,
                    "Equip or remove using your normal player equipment controls")));
        }
        ItemStack offhand = p.getInventory().getItemInOffHand();
        inv.setItem(24, item(Material.SHIELD, "OFF-HAND", List.of(offhand.getType().isAir()
                ? "Empty" : offhand.getType().name())));
        inv.setItem(31, item(Material.GOLDEN_APPLE, "SURVIVOR STATUS", List.of(
                "Health: " + Math.round(p.getHealth()) + " / " + Math.round(p.getMaxHealth()),
                "Food: " + p.getFoodLevel() + " / 20",
                "Water: " + Math.round(profile.water) + " / 100",
                "Stamina: " + Math.round(profile.stamina))));

        // Right column: carry weight and quick access to core ARK screens.
        int percent = (int) Math.min(100, Math.round(weight / capacity * 100));
        inv.setItem(16, item(weight > capacity ? Material.RED_DYE : Material.FEATHER,
                "CARRY WEIGHT", List.of(String.format(java.util.Locale.ROOT, "%.1f / %.1f", weight, capacity),
                        percent + "% capacity", weight > capacity ? "OVERWEIGHT" : "Within weight limit")));
        inv.setItem(25, item(Material.BOOK, "ENGRAMS", List.of("Unlock recipes and technology")));
        inv.setItem(34, item(Material.CRAFTING_TABLE, "CRAFTING", List.of("Open the ARK crafting catalogue")));
        inv.setItem(43, item(Material.BARRIER, "CLOSE", List.of("Close survivor inventory")));
        inv.setItem(49, item(Material.ARROW, "BACK", List.of("Return to survivor menu")));
        p.openInventory(inv);
    }

    private void openInventoryCategory(Player p, String category) {
        MenuHolder holder = new MenuHolder("inventory-category:" + category);
        Inventory inv = Bukkit.createInventory(holder, 54, Component.text("SURVIVOR  |  " + category.toUpperCase(java.util.Locale.ROOT)));
        holder.inventory = inv;
        ItemStack frame = item(Material.BLACK_STAINED_GLASS_PANE, " ", List.of());
        for (int i = 45; i < 54; i++) inv.setItem(i, frame);
        if (category.equals("armor")) {
            int slot = 0;
            for (int inventorySlot = 0; inventorySlot < 36; inventorySlot++) {
                ItemStack carried = p.getInventory().getItem(inventorySlot);
                if (carried == null || carried.getType().isAir() || armorIndex(carried.getType()) < 0) continue;
                ItemStack display = carried.clone();
                ItemMeta meta = display.getItemMeta();
                List<Component> lore = new ArrayList<>(meta.lore() == null ? List.of() : meta.lore());
                lore.add(Component.text("Click to equip / swap", net.kyori.adventure.text.format.NamedTextColor.AQUA));
                meta.lore(lore);
                meta.getPersistentDataContainer().set(new NamespacedKey(plugin, "ark_equipment_slot"), PersistentDataType.INTEGER, inventorySlot);
                display.setItemMeta(meta);
                inv.setItem(slot++, display);
                if (slot >= 45) break;
            }
            if (slot == 0) inv.setItem(22, item(Material.BARRIER, "No armor in backpack", List.of("Place wearable armor in your inventory, then return here")));
            inv.setItem(49, item(Material.ARROW, "BACK TO INVENTORY", List.of("Return to survivor inventory")));
            p.openInventory(inv);
            return;
        }
        int slot = 0;
        for (var definition : plugin.settings().items().values()) {
            boolean matches = switch (category) {
                case "armor" -> List.of("armor", "saddle", "tool", "ammunition").contains(definition.category().toLowerCase(java.util.Locale.ROOT));
                case "consumable" -> List.of("food", "taming", "creature-care").contains(definition.category().toLowerCase(java.util.Locale.ROOT));
                case "resource" -> List.of("resource", "component", "fuel").contains(definition.category().toLowerCase(java.util.Locale.ROOT));
                default -> definition.category().equalsIgnoreCase(category);
            };
            if (!matches) continue;
            inv.setItem(slot++, item(definition.material(), definition.name(), List.of(
                    definition.description(), "Rarity: " + definition.rarity(),
                    "Weight: " + definition.weight(), "Stack size: " + definition.stackSize(),
                    "Item ID: " + definition.id())));
            if (slot >= 45) break;
        }
        if (slot == 0) inv.setItem(22, item(Material.BARRIER, "No items in this category", List.of("More ARK items will appear here as the catalogue expands")));
        inv.setItem(49, item(Material.ARROW, "BACK TO INVENTORY", List.of("Return to survivor inventory")));
        p.openInventory(inv);
    }

    private void openEngrams(Player p) {
        PlayerProfile profile = plugin.players().get(p);
        MenuHolder holder = new MenuHolder("engrams");
        Inventory inv = Bukkit.createInventory(holder, 54, Component.text("ARK  |  ENGRAMS", NamedTextColor.DARK_AQUA));
        holder.inventory = inv;
        int slot = 0;
        for (var engram : plugin.settings().engrams().values()) {
            boolean learned = profile.engrams.contains(engram.id());
            inv.setItem(slot++, item(learned ? Material.ENCHANTED_BOOK : Material.BOOK,
                    engram.id(), List.of("Required level: " + engram.level(),
                            "Point cost: " + engram.cost(),
                            learned ? "UNLOCKED" : "Click to unlock")));
            if (slot >= 45) break;
        }
        inv.setItem(49, item(Material.ARROW, "Back", List.of("Return to the main menu")));
        p.openInventory(inv);
    }

    private void openCreatures(Player p) {
        MenuHolder holder = new MenuHolder("creatures");
        Inventory inv = Bukkit.createInventory(holder, 54, Component.text("ARK  |  CREATURES", NamedTextColor.DARK_AQUA));
        holder.inventory = inv;
        int slot = 0;
        for (var creature : plugin.settings().creatures().values()) {
            inv.setItem(slot++, item(Material.BONE, creature.name(), List.of(
                    "Class: " + creature.entityType(),
                    "Base health: " + creature.baseHealth(),
                    "Maximum level: " + creature.maxLevel(),
                    "Taming: " + switch (creature.tamingMethod()) {
                        case "KNOCKOUT" -> "knockout + food (prototype implemented)";
                        case "PASSIVE" -> "passive feeding (implemented)";
                        case "EGG_RAISE" -> "egg theft + raising (planned, not implemented)";
                        case "SPECIAL" -> "special mechanic (planned, not implemented)";
                        case "BOSS" -> "boss encounter (not tameable)";
                        default -> "unknown";
                    },
                    "Visual: vanilla Minecraft entity stand-in",
                    "Saddle: " + (creature.id().contains("wyvern") || creature.id().equals("voidwyrm")
                            ? "bareback mount after raising" : "species saddle where configured"),
                    "Attack: normal swing while mounted",
                    "Ability: sneak + swing while mounted")));
            if (slot >= 45) break;
        }
        inv.setItem(49, item(Material.ARROW, "Back", List.of("Return to the main menu")));
        p.openInventory(inv);
    }

    private void openTaming(Player p) {
        MenuHolder holder = new MenuHolder("taming");
        Inventory inv = Bukkit.createInventory(holder, 54, Component.text("ARK  |  NEARBY TAMING", NamedTextColor.DARK_AQUA));
        holder.inventory = inv;
        int slot = 0;
        for (var entity : p.getNearbyEntities(16, 16, 16)) {
            if (!plugin.creatures().isArkCreature(entity) || !(entity instanceof org.bukkit.entity.LivingEntity living)
                    || entity.getLocation().distanceSquared(p.getLocation()) > 16.0 * 16.0) continue;
            double torpor = plugin.taming().torpor(entity);
            double progress = plugin.taming().progress(entity);
            boolean knockedOut = plugin.taming().isKnockedOut(entity);
            java.util.UUID owner = plugin.taming().owner(entity);
            String state = owner != null ? "Tamed" : knockedOut ? "Unconscious" : "Wild";
            List<String> lore = new ArrayList<>();
            lore.add("Level: " + plugin.creatures().level(entity));
            lore.add("Sex: " + plugin.creatures().sex(entity));
            lore.add("State: " + state);
            lore.add("Torpor: " + String.format(java.util.Locale.ROOT, "%.1f", torpor));
            lore.add("Taming progress: " + String.format(java.util.Locale.ROOT, "%.1f", progress) + "%");
            lore.add("Taming effectiveness: " + String.format(java.util.Locale.ROOT, "%.1f", plugin.taming().effectiveness(entity)) + "%");
            lore.add("Health: " + String.format(java.util.Locale.ROOT, "%.1f", living.getHealth()));
            if (owner != null) lore.add("Owner UUID: " + owner);
            inv.setItem(slot++, creatureItem(entity, knockedOut ? Material.RED_BED : Material.LEAD,
                    plugin.creatures().creatureId(entity), lore));
            if (slot >= 45) break;
        }
        if (slot == 0) inv.setItem(22, item(Material.BARRIER, "No nearby ARK creatures",
                List.of("Move within 16 blocks of a configured creature")));
        inv.setItem(49, item(Material.ARROW, "Back", List.of("Return to the main menu")));
        p.openInventory(inv);
    }

    private ItemStack creatureItem(Entity entity, Material material, String name, List<String> lore) {
        ItemStack stack = item(material, name, lore);
        ItemMeta meta = stack.getItemMeta();
        meta.getPersistentDataContainer().set(new NamespacedKey(plugin, "menu_creature_id"),
                PersistentDataType.STRING, entity.getUniqueId().toString());
        stack.setItemMeta(meta);
        return stack;
    }

    private void openTamingDetail(Player p, Entity entity) {
        if (!plugin.creatures().isArkCreature(entity) || !entity.isValid()
                || !entity.getWorld().equals(p.getWorld())
                || entity.getLocation().distanceSquared(p.getLocation()) > 24.0 * 24.0) {
            p.sendMessage(Component.text("That creature is no longer nearby."));
            openTaming(p);
            return;
        }
        MenuHolder holder = new MenuHolder("taming-detail");
        holder.targetId = entity.getUniqueId();
        Inventory inv = Bukkit.createInventory(holder, 54, Component.text("Creature: " + plugin.creatures().creatureId(entity)));
        holder.inventory = inv;
        boolean knockedOut = plugin.taming().isKnockedOut(entity);
        UUID owner = plugin.taming().owner(entity);
        boolean ownedByPlayer = plugin.taming().canControl(p, entity);
        boolean wild = owner == null;
        var definition = plugin.settings().creatures().get(plugin.creatures().creatureId(entity));
        boolean knockoutTameable = definition != null && "KNOCKOUT".equals(definition.tamingMethod());
        boolean passiveTameable = definition != null && "PASSIVE".equals(definition.tamingMethod());
        boolean canFeed = wild && ((knockoutTameable && knockedOut) || (passiveTameable && !knockedOut));
        List<String> info = new ArrayList<>();
        info.add("Level: " + plugin.creatures().level(entity));
        info.add("Sex: " + plugin.creatures().sex(entity));
        info.add("State: " + (owner != null ? "Tamed" : knockedOut ? "Unconscious" : "Wild"));
        info.add("Torpor: " + String.format(java.util.Locale.ROOT, "%.1f", plugin.taming().torpor(entity)));
        info.add("Taming: " + String.format(java.util.Locale.ROOT, "%.1f", plugin.taming().progress(entity)) + "%");
        info.add("Effectiveness: " + String.format(java.util.Locale.ROOT, "%.1f", plugin.taming().effectiveness(entity)) + "%");
        if (owner != null) {
            info.add("Owner: " + owner);
            double carried = plugin.creatureInventories().storedWeight(entity);
            double capacity = plugin.creatureInventories().capacity(entity);
            info.add("Carry weight: " + String.format(java.util.Locale.ROOT, "%.1f / %.1f", carried, capacity));
        }
        inv.setItem(4, item(Material.BOOK, "Creature Status", info));
        inv.setItem(20, item(canFeed ? Material.GOLDEN_CARROT : Material.BARRIER,
                "Feed Preferred Food", List.of(canFeed ? (passiveTameable
                        ? "Passive taming: feed one preferred item from your inventory"
                        : "Knockout taming: feed one preferred item from your inventory")
                        : "Not available for this creature's current state or taming method")));
        inv.setItem(22, item(!knockedOut && wild && knockoutTameable ? Material.POTION : Material.BARRIER,
                "Apply Narcotic", List.of(!knockoutTameable ? "Only knockout-tameable species accept Narcotics"
                        : !knockedOut && wild ? "Uses one Narcotic from your inventory" : "Requires a conscious wild creature")));
        inv.setItem(24, item(ownedByPlayer ? (plugin.taming().isFollowing(entity) ? Material.LEAD : Material.NAME_TAG) : Material.BARRIER,
                "Toggle Follow / Stay", List.of(ownedByPlayer ? "Click to switch this creature's movement mode" : "Only the creature's owner can use this control")));
        inv.setItem(31, item(Material.CLOCK, "Refresh", List.of("Refresh creature status")));
        if (ownedByPlayer) {
            double carried = plugin.creatureInventories().storedWeight(entity);
            double capacity = plugin.creatureInventories().capacity(entity);
            inv.setItem(26, item(Material.CHEST, "Creature Inventory", List.of(
                    "Open this creature's persistent storage",
                    "Current weight: " + String.format(java.util.Locale.ROOT, "%.1f / %.1f", carried, capacity),
                    "Movement slows as the creature approaches its limit")));
        }
        inv.setItem(49, item(Material.ARROW, "Back", List.of("Return to Nearby Taming")));
        p.openInventory(inv);
    }

    private Entity findTarget(Player p, MenuHolder holder) {
        if (holder.targetId == null) return null;
        for (Entity entity : p.getWorld().getEntities())
            if (entity.getUniqueId().equals(holder.targetId)) return entity;
        return null;
    }

    private void openRecipes(Player p) {
        MenuHolder holder = new MenuHolder("recipes");
        Inventory inv = Bukkit.createInventory(holder, 54, Component.text("ARK  |  CRAFTING", NamedTextColor.DARK_AQUA));
        holder.inventory = inv;
        int slot = 0;
        for (var recipe : plugin.settings().recipes().values()) {
            var output = plugin.settings().items().get(recipe.output());
            if (output == null) continue;
            List<String> lore = new ArrayList<>();
            lore.add("Output: " + recipe.amount() + " x " + output.name());
            lore.add("Ingredients: " + recipe.ingredients());
            lore.add("Craft time: " + recipe.seconds() + " seconds");
            lore.add("Click to craft");
            inv.setItem(slot++, item(output.material(), recipe.id(), lore));
            if (slot >= 45) break;
        }
        inv.setItem(49, item(Material.ARROW, "Back", List.of("Return to the main menu")));
        p.openInventory(inv);
    }

    private boolean canStore(Player player, ItemStack stack) {
        int remaining = stack.getAmount();
        int max = Math.min(stack.getMaxStackSize(), player.getInventory().getMaxStackSize());
        for (ItemStack existing : player.getInventory().getStorageContents()) {
            if (existing == null || existing.getType().isAir()) {
                remaining -= max;
            } else if (existing.isSimilar(stack)) {
                remaining -= Math.max(0, max - existing.getAmount());
            }
            if (remaining <= 0) return true;
        }
        return false;
    }

    private static int armorIndex(Material material) {
        String name = material.name();
        if (name.endsWith("_BOOTS")) return 0;
        if (name.endsWith("_LEGGINGS")) return 1;
        if (name.endsWith("_CHESTPLATE")) return 2;
        if (name.endsWith("_HELMET")) return 3;
        return -1;
    }

    @EventHandler
    public void click(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player p)
                || !(event.getView().getTopInventory().getHolder() instanceof MenuHolder holder)) return;
        // The lower inventory is the player's real inventory, not a decorative copy.
        // Permit normal clicks there, but block shift-click transfers into the ARK panel.
        if (event.getClickedInventory() != event.getView().getTopInventory()) {
            if (event.isShiftClick()) event.setCancelled(true);
            return;
        }
        event.setCancelled(true);
        ItemStack clicked = event.getCurrentItem();
        if (clicked == null || !clicked.hasItemMeta()) return;
        String name = clicked.getItemMeta().getDisplayName();
        switch (holder.page) {
            case "home" -> {
                switch (event.getSlot()) {
                    case 10 -> openStats(p);
                    case 12 -> openEngrams(p);
                    case 14 -> openRecipes(p);
                    case 16 -> openCreatures(p);
                    case 22 -> openTaming(p);
                    case 8 -> openPlayerInventory(p);
                    default -> { }
                }
            }
            case "stats" -> {
                if (event.getSlot() == 31) { openHome(p); return; }
                int statIndex = event.getSlot() - 10;
                if (statIndex >= 0 && statIndex < Stat.values().length) {
                    Stat stat = Stat.values()[statIndex];
                    PlayerProfile profile = plugin.players().get(p);
                    if (profile != null && profile.allocate(stat, plugin.settings().stats().get(stat))) {
                        plugin.players().apply(p);
                        p.sendMessage(Component.text("Increased " + stat.key() + "."));
                    } else p.sendMessage(Component.text("No stat points available or attribute is maxed."));
                    openStats(p);
                }
            }
            case "player-inventory" -> {
                if (event.getSlot() >= 20 && event.getSlot() <= 23) {
                    int armorIndex = event.getSlot() - 20;
                    ItemStack[] armor = p.getInventory().getArmorContents();
                    ItemStack equipped = armor[armorIndex];
                    if (equipped != null && !equipped.getType().isAir()) {
                        if (!canStore(p, equipped)) p.sendMessage(Component.text("Your backpack is full."));
                        else {
                            p.getInventory().addItem(equipped.clone());
                            armor[armorIndex] = null;
                            p.getInventory().setArmorContents(armor);
                        }
                    }
                    openPlayerInventory(p);
                    return;
                }
                if (event.getSlot() == 24) {
                    ItemStack offhand = p.getInventory().getItemInOffHand();
                    if (!offhand.getType().isAir()) {
                        if (!canStore(p, offhand)) p.sendMessage(Component.text("Your backpack is full."));
                        else {
                            p.getInventory().addItem(offhand.clone());
                            p.getInventory().setItemInOffHand(null);
                        }
                    }
                    openPlayerInventory(p);
                    return;
                }
                switch (event.getSlot()) {
                    case 10 -> openInventoryCategory(p, "resource");
                    case 19 -> openInventoryCategory(p, "armor");
                    case 28 -> openInventoryCategory(p, "consumable");
                    case 37 -> openInventoryCategory(p, "resource");
                    case 25 -> openEngrams(p);
                    case 34 -> openRecipes(p);
                    case 43 -> p.closeInventory();
                    case 49 -> openHome(p);
                    default -> { }
                }
            }
            case "inventory-category:resource", "inventory-category:consumable" -> {
                if (event.getSlot() == 49) openPlayerInventory(p);
            }
            case "inventory-category:armor" -> {
                if (event.getSlot() == 49) { openPlayerInventory(p); return; }
                Integer inventorySlot = clicked.getItemMeta().getPersistentDataContainer().get(
                        new NamespacedKey(plugin, "ark_equipment_slot"), PersistentDataType.INTEGER);
                if (inventorySlot == null || inventorySlot < 0 || inventorySlot >= 36) return;
                ItemStack carried = p.getInventory().getItem(inventorySlot);
                if (carried == null || armorIndex(carried.getType()) < 0) {
                    p.sendMessage(Component.text("That armor item is no longer in that slot."));
                    openInventoryCategory(p, "armor");
                    return;
                }
                int armorIndex = armorIndex(carried.getType());
                ItemStack[] armor = p.getInventory().getArmorContents();
                ItemStack previous = armor[armorIndex];
                armor[armorIndex] = carried.clone();
                p.getInventory().setArmorContents(armor);
                p.getInventory().setItem(inventorySlot, previous == null || previous.getType().isAir() ? null : previous);
                openInventoryCategory(p, "armor");
            }
            case "engrams" -> {
                if (event.getSlot() == 49) {
                    openHome(p);
                    return;
                }
                var engram = plugin.settings().engrams().get(name);
                if (engram != null) {
                    var result = plugin.players().get(p).unlock(engram);
                    plugin.tell(p, "unlock-" + result.name().toLowerCase(java.util.Locale.ROOT), name);
                    openEngrams(p);
                }
            }
            case "creatures" -> {
                if (event.getSlot() == 49) openHome(p);
            }
            case "taming" -> {
                if (event.getSlot() == 49) {
                    openHome(p);
                    return;
                }
                String rawId = clicked.getItemMeta().getPersistentDataContainer().get(
                        new NamespacedKey(plugin, "menu_creature_id"), PersistentDataType.STRING);
                if (rawId != null) {
                    try {
                        UUID id = UUID.fromString(rawId);
                        for (Entity entity : p.getWorld().getEntities()) {
                            if (entity.getUniqueId().equals(id)) {
                                openTamingDetail(p, entity);
                                return;
                            }
                        }
                    } catch (IllegalArgumentException ignored) { }
                    p.sendMessage(Component.text("That creature could not be found. Refresh the list."));
                    openTaming(p);
                }
            }
            case "taming-detail" -> {
                if (event.getSlot() == 49) {
                    openTaming(p);
                    return;
                }
                Entity target = findTarget(p, holder);
                if (target == null || !target.isValid()
                        || target.getLocation().distanceSquared(p.getLocation()) > 24.0 * 24.0) {
                    p.sendMessage(Component.text("Creature unavailable or too far away."));
                    openTaming(p);
                    return;
                }
                String result = null;
                if (event.getSlot() == 20) result = plugin.taming().feedPreferred(p, target);
                else if (event.getSlot() == 22) result = plugin.taming().applyNarcotic(p, target);
                else if (event.getSlot() == 24) {
                    if (plugin.taming().owner(target) != null
                            && plugin.taming().owner(target).equals(p.getUniqueId())) {
                        boolean follow = !plugin.taming().isFollowing(target);
                        if (plugin.taming().setFollowMode(p, target, follow))
                            result = follow ? "This creature is now following you." : "This creature will stay here.";
                    } else result = "Only the owner can change this creature's movement mode.";
                } else if (event.getSlot() == 26) {
                    if (plugin.taming().canControl(p, target)) {
                        plugin.creatureInventories().open(p, target);
                        return;
                    }
                    result = "Only the creature owner can open its storage.";
                } else if (event.getSlot() == 31) {
                    openTamingDetail(p, target);
                    return;
                }
                if (result != null) p.sendMessage(Component.text(result));
                openTamingDetail(p, target);
            }
            case "recipes" -> {
                if (event.getSlot() == 49) {
                    openHome(p);
                    return;
                }
                if (plugin.settings().recipes().containsKey(name)) plugin.crafting().start(p, name);
            }
            default -> { }
        }
    }

    private ItemStack survivorHead(Player player, List<String> lore) {
        ItemStack head = new ItemStack(Material.PLAYER_HEAD);
        SkullMeta meta = (SkullMeta) head.getItemMeta();
        meta.setOwningPlayer(player);
        meta.displayName(Component.text(player.getName()));
        meta.lore(lore.stream().map(Component::text).toList());
        head.setItemMeta(meta);
        return head;
    }

    private static ItemStack item(Material material, String name, List<String> lore) {
        ItemStack stack = new ItemStack(material);
        ItemMeta meta = stack.getItemMeta();
        meta.displayName(Component.text(name, NamedTextColor.AQUA));
        meta.lore(lore.stream().map(line -> Component.text(line, NamedTextColor.GRAY)).toList());
        stack.setItemMeta(meta);
        return stack;
    }
}