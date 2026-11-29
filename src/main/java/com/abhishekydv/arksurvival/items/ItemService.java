package com.abhishekydv.arksurvival.items;

import com.abhishekydv.arksurvival.core.MinecraftARK;
import com.abhishekydv.arksurvival.core.Settings;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.block.Barrel;
import org.bukkit.block.BlockState;
import org.bukkit.event.*;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.inventory.*;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import java.util.*;

/** The only place custom items are created or identified (by persistent data, never by name). */
public final class ItemService implements Listener {
    private final MinecraftARK plugin;
    private final NamespacedKey key;
    private final NamespacedKey incubatorKey;
    private final NamespacedKey wyvernNestKey;
    private final NamespacedKey rockDrakeNestKey;
    private final NamespacedKey artifactCacheKey;
    private final NamespacedKey bossAltarKey;
    private static final Set<String> STATION_ITEMS = Set.of(
            "mortar_and_pestle", "campfire", "cooking_pot", "preserving_bin", "refining_forge", "smithy",
            "fabricator", "industrial_forge", "chemistry_bench", "industrial_grill",
            "industrial_cooker", "industrial_grinder", "tek_replicator");

    public ItemService(MinecraftARK plugin) {
        this.plugin = plugin;
        this.key = new NamespacedKey(plugin, "item_id");
        this.incubatorKey = new NamespacedKey(plugin, "egg_incubator");
        this.wyvernNestKey = new NamespacedKey(plugin, "wyvern_nest");
        this.rockDrakeNestKey = new NamespacedKey(plugin, "rock_drake_nest");
        this.artifactCacheKey = new NamespacedKey(plugin, "artifact_cache");
        this.bossAltarKey = new NamespacedKey(plugin, "boss_altar");
    }

    public String id(ItemStack s) {
        if (s == null || !s.hasItemMeta()) return null;
        return s.getItemMeta().getPersistentDataContainer().get(key, PersistentDataType.STRING);
    }

    private ItemStack create(Settings.Item def, int amount) {
        ItemStack s = new ItemStack(def.material(), amount);
        ItemMeta m = s.getItemMeta();
        m.getPersistentDataContainer().set(key, PersistentDataType.STRING, def.id());
        m.displayName(Component.text(def.name(), NamedTextColor.GOLD));
        // The resource pack maps this stable item model key to the item's ARK-inspired icon.
        m.setItemModel(new NamespacedKey("minecraftark", def.id()));
        m.lore(List.of(Component.text(def.description(), NamedTextColor.GRAY),
                Component.text(def.rarity() + " " + def.category() + " | weight " + def.weight(), NamedTextColor.DARK_GRAY)));
        m.setMaxStackSize(def.stackSize());
        s.setItemMeta(m);
        return s;
    }

    /** New custom item stacks totalling the given amount. */
    public List<ItemStack> stacks(String id, int amount) {
        Settings.Item def = plugin.settings().items().get(id);
        if (def == null) throw new IllegalArgumentException("Unknown item " + id);
        List<ItemStack> out = new ArrayList<>();
        for (int left = amount; left > 0; left -= def.stackSize())
            out.add(create(def, Math.min(left, def.stackSize())));
        return out;
    }

    /** Adds items; anything that does not fit is dropped at the player's feet. */
    public void give(Player p, String id, int amount) {
        for (ItemStack s : stacks(id, amount))
            p.getInventory().addItem(s).values()
                    .forEach(rest -> p.getWorld().dropItemNaturally(p.getLocation(), rest));
    }

    public int count(Player p, String id) {
        int n = 0;
        for (ItemStack s : p.getInventory().getStorageContents()) if (id.equals(id(s))) n += s.getAmount();
        return n;
    }

    /** Caller must check count() first, in the same tick. */
    public void take(Player p, String id, int amount) {
        ItemStack[] all = p.getInventory().getStorageContents();
        for (int i = 0; i < all.length && amount > 0; i++) {
            if (!id.equals(id(all[i]))) continue;
            int n = Math.min(amount, all[i].getAmount());
            all[i].setAmount(all[i].getAmount() - n);
            amount -= n;
        }
        p.getInventory().setStorageContents(all);
    }

    public double carriedWeight(Player p) {
        double total = 0;
        for (ItemStack s : p.getInventory().getContents()) {
            if (s == null || s.getType().isAir()) continue;
            String id = id(s);
            Settings.Item def = id == null ? null : plugin.settings().items().get(id);
            total += s.getAmount() * (def == null ? plugin.settings().vanillaWeight() : def.weight());
        }
        return total;
    }

    // Custom items must not be usable as their underlying vanilla material.
    @EventHandler(ignoreCancelled = true)
    public void place(BlockPlaceEvent e) {
        String itemId = id(e.getItemInHand());
        if (itemId == null) return;
        // Crafting stations place as their configured vanilla block stand-ins.
        // CraftingManager recognizes these block types as station requirements.
        if (STATION_ITEMS.contains(itemId)) return;
        if (!itemId.equals("egg_incubator") && !itemId.equals("wyvern_nest") && !itemId.equals("rock_drake_nest") && !itemId.equals("artifact_cache") && !itemId.equals("boss_altar")) {
            e.setCancelled(true);
            return;
        }
        BlockState state = e.getBlockPlaced().getState();
        if (!(state instanceof Barrel barrel)) {
            e.setCancelled(true);
            return;
        }
        NamespacedKey structureKey = switch (itemId) {
            case "egg_incubator" -> incubatorKey;
            case "rock_drake_nest" -> rockDrakeNestKey;
            case "artifact_cache" -> artifactCacheKey;
            case "boss_altar" -> bossAltarKey;
            default -> wyvernNestKey;
        };
        barrel.getPersistentDataContainer().set(structureKey, PersistentDataType.BYTE, (byte) 1);
        barrel.update(true, false);
    }

    @EventHandler(ignoreCancelled = true)
    public void eat(PlayerItemConsumeEvent e) {
        String itemId = id(e.getItem());
        if (itemId == null) return;
        // Custom cooked meats use ARK-style food values rather than their vanilla material behavior.
        int food = switch (itemId) {
            case "cooked_meat" -> 4;
            case "cooked_prime_meat" -> 8;
            default -> 0;
        };
        e.setCancelled(true);
        if (food <= 0) return;
        Player player = e.getPlayer();
        take(player, itemId, 1);
        player.setFoodLevel(Math.min(20, player.getFoodLevel() + food));
        player.setSaturation(Math.min(20.0f, player.getSaturation() + food * 0.6f));
    }

    @EventHandler
    public void craft(PrepareItemCraftEvent e) {
        for (ItemStack s : e.getInventory().getMatrix())
            if (id(s) != null) { e.getInventory().setResult(null); return; }
    }

    @EventHandler
    public void smithing(PrepareSmithingEvent e) {
        for (ItemStack s : e.getInventory().getContents())
            if (id(s) != null) { e.setResult(null); return; }
    }

    @EventHandler
    public void anvil(PrepareAnvilEvent e) {
        if (id(e.getInventory().getFirstItem()) != null || id(e.getInventory().getSecondItem()) != null)
            e.setResult(null);
    }

    @EventHandler(ignoreCancelled = true)
    public void smelt(FurnaceSmeltEvent e) { if (id(e.getSource()) != null) e.setCancelled(true); }

    @EventHandler(ignoreCancelled = true)
    public void burn(FurnaceBurnEvent e) { if (id(e.getFuel()) != null) e.setCancelled(true); }
}
