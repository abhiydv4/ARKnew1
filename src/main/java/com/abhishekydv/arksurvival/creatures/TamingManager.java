package com.abhishekydv.arksurvival.creatures;

import com.abhishekydv.arksurvival.core.MinecraftARK;
import org.bukkit.NamespacedKey;
import org.bukkit.Material;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.UUID;

/**
 * First testable taming slice: damage builds torpor, knocked-out creatures
 * can be fed sweet berries, and a completed tame records its owner UUID.
 * Values are MinecraftARK prototype balance, not official ARK values.
 */
public final class TamingManager implements Listener {
    private static final double KNOCKOUT_TORPOR = 30.0;
    private static final double BERRY_TAMING = 10.0;
    private final MinecraftARK plugin;
    private final NamespacedKey torporKey;
    private final NamespacedKey tameProgressKey;
    private final NamespacedKey ownerKey;

    public TamingManager(MinecraftARK plugin) {
        this.plugin = plugin;
        this.torporKey = new NamespacedKey(plugin, "torpor");
        this.tameProgressKey = new NamespacedKey(plugin, "tame_progress");
        this.ownerKey = new NamespacedKey(plugin, "tamed_by");
    }

    @EventHandler(ignoreCancelled = true)
    public void onCreatureDamaged(EntityDamageEvent event) {
        Entity entity = event.getEntity();
        if (!plugin.creatures().isArkCreature(entity) || !(entity instanceof LivingEntity living)) return;
        if (isKnockedOut(entity) || owner(entity) != null) return;

        double torpor = Math.max(0, get(entity, torporKey) + event.getFinalDamage() * 1.5);
        set(entity, torporKey, torpor);
        if (torpor >= KNOCKOUT_TORPOR) {
            living.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, Integer.MAX_VALUE, 10, false, true, true));
            if (living instanceof Mob mob) mob.setAI(false);
            living.setVelocity(new org.bukkit.util.Vector(0, 0, 0));
            living.customName(net.kyori.adventure.text.Component.text("Unconscious " + plugin.creatures().creatureId(entity)));
            living.setCustomNameVisible(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onFeed(PlayerInteractEntityEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) return;
        Entity entity = event.getRightClicked();
        if (!plugin.creatures().isArkCreature(entity) || owner(entity) != null) return;
        if (!(entity instanceof LivingEntity living)) return;

        var hand = event.getPlayer().getInventory().getItemInMainHand();
        String customItem = plugin.items().id(hand);

        // Narcotic is a custom MinecraftARK item. It raises torpor on a wild creature.
        if ("narcotic".equals(customItem) && !isKnockedOut(entity)) {
            event.setCancelled(true);
            plugin.items().take(event.getPlayer(), "narcotic", 1);
            set(entity, torporKey, Math.min(KNOCKOUT_TORPOR, get(entity, torporKey) + 20.0));
            if (isKnockedOut(entity)) {
                living.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, Integer.MAX_VALUE, 10, false, true, true));
                if (living instanceof Mob mob) mob.setAI(false);
                living.setVelocity(new org.bukkit.util.Vector(0, 0, 0));
                living.customName(net.kyori.adventure.text.Component.text("Unconscious " + plugin.creatures().creatureId(entity)));
                living.setCustomNameVisible(true);
            }
            event.getPlayer().sendMessage(net.kyori.adventure.text.Component.text("Narcotic applied. Torpor: " + (int) get(entity, torporKey)));
            return;
        }

        if (!isKnockedOut(entity) || hand.getType() != Material.SWEET_BERRIES) return;
        event.setCancelled(true);
        if (hand.getAmount() == 1) event.getPlayer().getInventory().setItemInMainHand(null);
        else hand.setAmount(hand.getAmount() - 1);

        double progress = Math.min(100.0, get(entity, tameProgressKey) + BERRY_TAMING);
        set(entity, tameProgressKey, progress);
        event.getPlayer().sendMessage(net.kyori.adventure.text.Component.text(
                "Taming " + plugin.creatures().creatureId(entity) + ": " + (int) progress + "%"));

        if (progress >= 100.0) {
            entity.getPersistentDataContainer().set(ownerKey, PersistentDataType.STRING,
                    event.getPlayer().getUniqueId().toString());
            living.removePotionEffect(PotionEffectType.SLOWNESS);
            if (living instanceof Mob mob) mob.setAI(true);
            living.customName(net.kyori.adventure.text.Component.text(
                    plugin.creatures().creatureId(entity) + " - " + event.getPlayer().getName()));
            event.getPlayer().sendMessage(net.kyori.adventure.text.Component.text("Creature tamed! Owner: " + event.getPlayer().getName()));
        }
    }

    /** Called once per second by the plugin scheduler. */
    public void tick() {
        for (var world : plugin.getServer().getWorlds()) {
            for (var entity : world.getEntities()) {
                if (!plugin.creatures().isArkCreature(entity) || owner(entity) != null) continue;
                double previous = get(entity, torporKey);
                double torpor = Math.max(0, previous - 0.25);
                set(entity, torporKey, torpor);
                if (previous >= KNOCKOUT_TORPOR && torpor < KNOCKOUT_TORPOR
                        && entity instanceof LivingEntity living) {
                    living.removePotionEffect(PotionEffectType.SLOWNESS);
                    if (living instanceof Mob mob) mob.setAI(true);
                    living.customName(net.kyori.adventure.text.Component.text(
                            "Creature " + plugin.creatures().creatureId(entity)));
                }
            }
        }
    }

    public boolean isKnockedOut(Entity entity) {
        return get(entity, torporKey) >= KNOCKOUT_TORPOR;
    }

    public UUID owner(Entity entity) {
        String raw = entity.getPersistentDataContainer().get(ownerKey, PersistentDataType.STRING);
        if (raw == null) return null;
        try { return UUID.fromString(raw); }
        catch (IllegalArgumentException ignored) { return null; }
    }

    private double get(Entity entity, NamespacedKey key) {
        Double value = entity.getPersistentDataContainer().get(key, PersistentDataType.DOUBLE);
        return value == null ? 0.0 : value;
    }

    private void set(Entity entity, NamespacedKey key, double value) {
        entity.getPersistentDataContainer().set(key, PersistentDataType.DOUBLE, value);
    }
}
