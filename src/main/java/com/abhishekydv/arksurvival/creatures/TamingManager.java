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
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDismountEvent;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.projectiles.ProjectileSource;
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
    private final MinecraftARK plugin;
    private final NamespacedKey torporKey;
    private final NamespacedKey tameProgressKey;
    private final NamespacedKey tameEffectivenessKey;
    private final NamespacedKey ownerKey;
    private final NamespacedKey followKey;
    private final NamespacedKey followTargetKey;
    private final NamespacedKey saddleKey;
    private final NamespacedKey passiveFeedReadyKey;

    public TamingManager(MinecraftARK plugin) {
        this.plugin = plugin;
        this.torporKey = new NamespacedKey(plugin, "torpor");
        this.tameProgressKey = new NamespacedKey(plugin, "tame_progress");
        this.tameEffectivenessKey = new NamespacedKey(plugin, "tame_effectiveness");
        this.ownerKey = new NamespacedKey(plugin, "tamed_by");
        this.followKey = new NamespacedKey(plugin, "follow_owner");
        this.followTargetKey = new NamespacedKey(plugin, "follow_target");
        this.saddleKey = new NamespacedKey(plugin, "saddle_equipped");
        this.passiveFeedReadyKey = new NamespacedKey(plugin, "passive_feed_ready_at");
    }

    @EventHandler(ignoreCancelled = true)
    public void protectTamedFromOtherPlayers(EntityDamageByEntityEvent event) {
        UUID ownerId = owner(event.getEntity());
        if (ownerId == null) return;
        Player attacker = event.getDamager() instanceof Player p ? p : null;
        if (event.getDamager() instanceof Projectile projectile) {
            ProjectileSource shooter = projectile.getShooter();
            if (shooter instanceof Player p) attacker = p;
        }
        if (attacker != null && !canControl(attacker, event.getEntity())) event.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onCreatureDamaged(EntityDamageEvent event) {
        Entity entity = event.getEntity();
        if (!plugin.creatures().isArkCreature(entity) || !(entity instanceof LivingEntity living)) return;
        if (!isTameable(entity) || isKnockedOut(entity) || owner(entity) != null) return;

        double torpor = Math.max(0, get(entity, torporKey) + event.getFinalDamage() * plugin.getConfig().getDouble("taming.torpor-per-damage", 1.5));
        set(entity, torporKey, torpor);
        if (torpor >= knockoutTorpor()) {
            living.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, Integer.MAX_VALUE, 10, false, true, true));
            if (living instanceof Mob mob) mob.setAI(false);
            living.setVelocity(new org.bukkit.util.Vector(0, 0, 0));
            living.customName(net.kyori.adventure.text.Component.text("Unconscious " + plugin.creatures().creatureId(entity)));
            living.setCustomNameVisible(true);
        }
    }

    /** Equips the matching species saddle or mounts an owned saddled creature. */
    @EventHandler(ignoreCancelled = true)
    public void handleSaddleAndMount(PlayerInteractEntityEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) return;
        Entity entity = event.getRightClicked();
        if (!plugin.creatures().isArkCreature(entity)) return;
        UUID ownerId = owner(entity);
        if (ownerId == null) return;
        Player player = event.getPlayer();
        // Sneak + right-click is reserved for the breeding interaction.
        if (player.isSneaking()) return;
        if (!canControl(player, entity)) {
            event.setCancelled(true);
            return;
        }

        String creatureId = plugin.creatures().creatureId(entity);
        String requiredSaddle = saddleFor(creatureId);
        boolean bareback = isBarebackMount(creatureId);
        if (requiredSaddle == null && !bareback) return;
        String heldItem = plugin.items().id(player.getInventory().getItemInMainHand());
        if (requiredSaddle != null && requiredSaddle.equals(heldItem)) {
            event.setCancelled(true);
            if (isSaddled(entity)) {
                player.sendMessage(net.kyori.adventure.text.Component.text("This creature already has its saddle equipped."));
                return;
            }
            plugin.items().take(player, requiredSaddle, 1);
            entity.getPersistentDataContainer().set(saddleKey, PersistentDataType.BYTE, (byte) 1);
            player.sendMessage(net.kyori.adventure.text.Component.text("Equipped " + requiredSaddle.replace('_', ' ') + ". Empty-hand right-click to ride."));
            return;
        }

        if (!player.getInventory().getItemInMainHand().getType().isAir()) return;
        event.setCancelled(true);
        if (!bareback && !isSaddled(entity)) {
            player.sendMessage(net.kyori.adventure.text.Component.text("This creature needs its " + requiredSaddle.replace('_', ' ') + "."));
            return;
        }
        if (player.isInsideVehicle() || !entity.getPassengers().isEmpty()) {
            player.sendMessage(net.kyori.adventure.text.Component.text("The player or creature is already riding."));
            return;
        }
        if (entity instanceof Mob mob) mob.setAI(false);
        if (!entity.addPassenger(player)) {
            if (entity instanceof Mob mob) mob.setAI(isFollowing(entity));
            player.sendMessage(net.kyori.adventure.text.Component.text("This creature cannot be mounted right now."));
            return;
        }
        player.sendMessage(net.kyori.adventure.text.Component.text("Mounted " + plugin.creatures().creatureId(entity) + (bareback ? " without a saddle. Sneak to dismount." : ". Sneak to dismount.")));
    }

    @EventHandler(ignoreCancelled = true)
    public void restoreCreatureAfterDismount(EntityDismountEvent event) {
        Entity mount = event.getEntity();
        if (!plugin.creatures().isArkCreature(mount) || !(event.getDismounted() instanceof Player rider)) return;
        if (!canControl(rider, mount)) return;
        if (mount instanceof Mob mob) mob.setAI(isFollowing(mount));
    }

    private boolean isBarebackMount(String creatureId) {
        if (creatureId == null) return false;
        String id = creatureId.toLowerCase(java.util.Locale.ROOT);
        return id.contains("wyvern") || id.equals("voidwyrm");
    }

    private boolean isTameable(Entity entity) {
        String id = plugin.creatures().creatureId(entity);
        var definition = id == null ? null : plugin.settings().creatures().get(id);
        return definition != null && "KNOCKOUT".equals(definition.tamingMethod());
    }

    private String saddleFor(String creatureId) {
        if (creatureId == null) return null;
        return switch (creatureId.toLowerCase(java.util.Locale.ROOT)) {
            case "parasaur" -> "parasaur_saddle";
            case "raptor" -> "raptor_saddle";
            case "trike" -> "trike_saddle";
            case "rex" -> "rex_saddle";
            case "rock_drake" -> "rock_drake_saddle";
            case "managarmr" -> "managarmr_saddle";
            case "spino" -> "spino_saddle";
            case "stegosaurus" -> "stego_saddle";
            case "ankylosaurus" -> "ankylosaurus_saddle";
            case "doedicurus" -> "doedicurus_saddle";
            case "brontosaurus" -> "bronto_saddle";
            case "giganotosaurus" -> "giga_saddle";
            case "therizinosaurus" -> "therizino_saddle";
            case "pteranodon" -> "pteranodon_saddle";
            case "argentavis" -> "argentavis_saddle";
            default -> null;
        };
    }

    public boolean isSaddled(Entity entity) {
        Byte value = entity.getPersistentDataContainer().get(saddleKey, PersistentDataType.BYTE);
        return value != null && value == (byte) 1;
    }

    @EventHandler(ignoreCancelled = true)
    public void onFeed(PlayerInteractEntityEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) return;
        Entity entity = event.getRightClicked();
        if (!plugin.creatures().isArkCreature(entity)) return;
        if (!isTameable(entity)) return;
        UUID ownerId = owner(entity);
        if (ownerId != null) {
            if (!canControl(event.getPlayer(), entity)) event.setCancelled(true);
            return;
        }
        if (!(entity instanceof LivingEntity living)) return;

        var hand = event.getPlayer().getInventory().getItemInMainHand();
        String customItem = plugin.items().id(hand);

        // Narcotic is a custom MinecraftARK item. It raises torpor on a wild creature.
        if ("narcotic".equals(customItem) && !isKnockedOut(entity)) {
            event.setCancelled(true);
            plugin.items().take(event.getPlayer(), "narcotic", 1);
            set(entity, torporKey, Math.min(knockoutTorpor(), get(entity, torporKey) + plugin.getConfig().getDouble("taming.narcotic-torpor", 20.0)));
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

        if (!isKnockedOut(entity)) return;
        java.util.List<String> preferred = plugin.getConfig().getStringList(
                "taming.food-preferences." + plugin.creatures().creatureId(entity));
        boolean accepted = customItem != null && preferred.contains(customItem);
        if (!accepted && preferred.isEmpty()) accepted = hand.getType() == Material.SWEET_BERRIES;
        if (!accepted) return;
        event.setCancelled(true);
        if (hand.getAmount() == 1) event.getPlayer().getInventory().setItemInMainHand(null);
        else hand.setAmount(hand.getAmount() - 1);

        double progress = Math.min(100.0, get(entity, tameProgressKey) + plugin.getConfig().getDouble("taming.food-progress", 10.0));
        set(entity, tameProgressKey, progress);
        double effectiveness = get(entity, tameEffectivenessKey);
        if (!entity.getPersistentDataContainer().has(tameEffectivenessKey, PersistentDataType.DOUBLE)) effectiveness = 100.0;
        effectiveness = Math.max(0.0, effectiveness - plugin.getConfig().getDouble("taming.effectiveness-loss-per-feed", 0.5));
        set(entity, tameEffectivenessKey, effectiveness);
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

    /** Passive feeding for species whose ARK taming method does not use torpor. */
    @EventHandler(ignoreCancelled = true)
    public void onPassiveFeed(PlayerInteractEntityEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) return;
        Entity entity = event.getRightClicked();
        if (!plugin.creatures().isArkCreature(entity) || !isPassiveTameable(entity)) return;
        event.setCancelled(true);
        Player player = event.getPlayer();
        if (owner(entity) != null) {
            if (!canControl(player, entity)) player.sendMessage(net.kyori.adventure.text.Component.text("This creature belongs to another player."));
            return;
        }
        if (!(entity instanceof LivingEntity living) || entity.isDead()) return;
        if (isKnockedOut(entity)) {
            player.sendMessage(net.kyori.adventure.text.Component.text("This species must be conscious for passive taming."));
            return;
        }
        String species = plugin.creatures().creatureId(entity);
        java.util.List<String> preferred = plugin.getConfig().getStringList("taming.food-preferences." + species);
        String selected = plugin.items().id(player.getInventory().getItemInMainHand());
        if (selected == null || !preferred.contains(selected)) {
            player.sendMessage(net.kyori.adventure.text.Component.text("Preferred food: " + String.join(", ", preferred)));
            return;
        }
        long readyAt = entity.getPersistentDataContainer().getOrDefault(passiveFeedReadyKey, PersistentDataType.LONG, 0L);
        long now = System.currentTimeMillis();
        if (readyAt > now) {
            player.sendMessage(net.kyori.adventure.text.Component.text("Wait " + ((readyAt - now + 999) / 1000) + "s before feeding this creature again."));
            return;
        }
        plugin.items().take(player, selected, 1);
        double progress = Math.min(100.0, get(entity, tameProgressKey)
                + plugin.getConfig().getDouble("taming.food-progress", 10.0));
        set(entity, tameProgressKey, progress);
        set(entity, tameEffectivenessKey, Math.max(0.0, effectiveness(entity)
                - plugin.getConfig().getDouble("taming.effectiveness-loss-per-feed", 0.5)));
        double cooldown = Math.max(0.0, plugin.getConfig().getDouble("taming.passive-feed-cooldown-seconds", 10.0));
        entity.getPersistentDataContainer().set(passiveFeedReadyKey, PersistentDataType.LONG,
                now + (long) (cooldown * 1000.0));
        player.sendMessage(net.kyori.adventure.text.Component.text("Passive taming " + species + ": "
                + String.format(java.util.Locale.ROOT, "%.1f", progress) + "%"));
        if (progress >= 100.0) {
            entity.getPersistentDataContainer().set(ownerKey, PersistentDataType.STRING, player.getUniqueId().toString());
            living.customName(net.kyori.adventure.text.Component.text(species + " - " + player.getName()));
            living.setCustomNameVisible(true);
            player.sendMessage(net.kyori.adventure.text.Component.text("Creature tamed! Owner: " + player.getName()));
        }
    }

    private String creatureTamingMethod(Entity entity) {
        String id = plugin.creatures().creatureId(entity);
        var definition = id == null ? null : plugin.settings().creatures().get(id);
        return definition == null ? "BOSS" : definition.tamingMethod();
    }

    private boolean isPassiveTameable(Entity entity) {
        String id = plugin.creatures().creatureId(entity);
        var definition = id == null ? null : plugin.settings().creatures().get(id);
        return definition != null && "PASSIVE".equals(definition.tamingMethod());
    }

    /** Applies one configured Narcotic from the player's inventory to a nearby wild creature. */
    public String applyNarcotic(Player player, Entity entity) {
        if (!canUseTamingAction(player, entity)) return "You must be alive and within 16 blocks of the creature.";
        if (!plugin.creatures().isArkCreature(entity) || !(entity instanceof LivingEntity living)) return "That is not a MinecraftARK creature.";
        if (!isTameable(entity)) return "This species cannot be tamed with the current knockout method.";
        if (owner(entity) != null) return "Tamed creatures cannot receive taming Narcotics.";
        if (isKnockedOut(entity)) return "This creature is already unconscious.";
        if (plugin.items().count(player, "narcotic") < 1) return "You need one Narcotic in your inventory.";
        plugin.items().take(player, "narcotic", 1);
        set(entity, torporKey, Math.min(knockoutTorpor(),
                get(entity, torporKey) + plugin.getConfig().getDouble("taming.narcotic-torpor", 20.0)));
        if (isKnockedOut(entity)) knockOut(entity, living);
        return "Narcotic applied. Torpor: " + String.format(java.util.Locale.ROOT, "%.1f", torpor(entity));
    }

    /** Feeds one preferred food item from inventory to an unconscious wild creature. */
    public String feedPreferred(Player player, Entity entity) {
        if (!canUseTamingAction(player, entity)) return "You must be alive and within 16 blocks of the creature.";
        if (!plugin.creatures().isArkCreature(entity) || !(entity instanceof LivingEntity living)) return "That is not a MinecraftARK creature.";
        String method = creatureTamingMethod(entity);
        boolean passive = "PASSIVE".equals(method);
        if (!passive && !"KNOCKOUT".equals(method)) return "This species does not use food-based taming.";
        if (owner(entity) != null) return "This creature is already tamed.";
        if (passive && isKnockedOut(entity)) return "This species must be conscious for passive taming.";
        if (!passive && !isKnockedOut(entity)) return "The creature must be unconscious before feeding.";
        long readyAt = entity.getPersistentDataContainer().getOrDefault(passiveFeedReadyKey, PersistentDataType.LONG, 0L);
        if (passive && readyAt > System.currentTimeMillis()) return "Wait "
                + ((readyAt - System.currentTimeMillis() + 999) / 1000) + "s before feeding again.";
        java.util.List<String> preferred = plugin.getConfig().getStringList(
                "taming.food-preferences." + plugin.creatures().creatureId(entity));
        String selected = null;
        for (String id : preferred) {
            if (plugin.items().count(player, id) > 0) { selected = id; break; }
        }
        boolean sweetBerry = false;
        if (selected == null && preferred.isEmpty()
                && player.getInventory().contains(Material.SWEET_BERRIES)) sweetBerry = true;
        if (selected == null && !sweetBerry) return preferred.isEmpty()
                ? "You need Sweet Berries." : "You do not have this creature's preferred food.";
        if (sweetBerry) consumeMaterial(player, Material.SWEET_BERRIES, 1);
        else plugin.items().take(player, selected, 1);

        double progress = Math.min(100.0, get(entity, tameProgressKey)
                + plugin.getConfig().getDouble("taming.food-progress", 10.0));
        if (passive) {
            double cooldown = Math.max(0.0, plugin.getConfig().getDouble("taming.passive-feed-cooldown-seconds", 10.0));
            entity.getPersistentDataContainer().set(passiveFeedReadyKey, PersistentDataType.LONG,
                    System.currentTimeMillis() + (long) (cooldown * 1000.0));
        }
        set(entity, tameProgressKey, progress);
        double effectiveness = effectiveness(entity);
        effectiveness = Math.max(0.0, effectiveness
                - plugin.getConfig().getDouble("taming.effectiveness-loss-per-feed", 0.5));
        set(entity, tameEffectivenessKey, effectiveness);
        if (progress >= 100.0) {
            entity.getPersistentDataContainer().set(ownerKey, PersistentDataType.STRING, player.getUniqueId().toString());
            living.removePotionEffect(PotionEffectType.SLOWNESS);
            if (living instanceof Mob mob) mob.setAI(true);
            living.customName(net.kyori.adventure.text.Component.text(
                    plugin.creatures().creatureId(entity) + " - " + player.getName()));
            living.setCustomNameVisible(true);
            return "Creature tamed! Owner: " + player.getName();
        }
        return "Fed " + plugin.creatures().creatureId(entity) + ". Taming: "
                + String.format(java.util.Locale.ROOT, "%.1f", progress) + "%";
    }

    private boolean canUseTamingAction(Player player, Entity entity) {
        return player != null && player.isOnline() && !player.isDead()
                && entity != null && entity.isValid()
                && player.getWorld().equals(entity.getWorld())
                && entity.getLocation().distanceSquared(player.getLocation()) <= 16.0 * 16.0;
    }

    private void consumeMaterial(Player player, Material material, int amount) {
        for (int i = 0; i < player.getInventory().getStorageContents().length && amount > 0; i++) {
            var stack = player.getInventory().getItem(i);
            if (stack == null || stack.getType() != material) continue;
            int take = Math.min(amount, stack.getAmount());
            stack.setAmount(stack.getAmount() - take);
            amount -= take;
        }
    }

    private void knockOut(Entity entity, LivingEntity living) {
        living.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, Integer.MAX_VALUE, 10, false, true, true));
        if (living instanceof Mob mob) mob.setAI(false);
        living.setVelocity(new org.bukkit.util.Vector(0, 0, 0));
        living.customName(net.kyori.adventure.text.Component.text("Unconscious " + plugin.creatures().creatureId(entity)));
        living.setCustomNameVisible(true);
    }

    public boolean isFollowing(Entity entity) {
        Byte mode = entity.getPersistentDataContainer().get(followKey, PersistentDataType.BYTE);
        return mode != null && mode == (byte) 1;
    }

    public boolean setFollowMode(Player player, Entity entity, boolean follow) {
        if (!plugin.creatures().isArkCreature(entity) || !canControl(player, entity)) return false;
        entity.getPersistentDataContainer().set(followKey, PersistentDataType.BYTE, (byte) (follow ? 1 : 0));
        if (follow) entity.getPersistentDataContainer().set(followTargetKey, PersistentDataType.STRING, player.getUniqueId().toString());
        else entity.getPersistentDataContainer().remove(followTargetKey);
        if (entity instanceof Mob mob) mob.setAI(follow);
        entity.customName(net.kyori.adventure.text.Component.text(
                plugin.creatures().creatureId(entity) + (follow ? " - Following" : " - Staying")));
        entity.setCustomNameVisible(true);
        return true;
    }

    /** Called once per second by the plugin scheduler. */
    public void tick() {
        for (var world : plugin.getServer().getWorlds()) {
            for (var entity : world.getEntities()) {
                if (!plugin.creatures().isArkCreature(entity) || owner(entity) != null) continue;
                double previous = get(entity, torporKey);
                double torpor = Math.max(0, previous - plugin.getConfig().getDouble("taming.torpor-drain-per-second", 0.25));
                set(entity, torporKey, torpor);
                if (previous >= knockoutTorpor() && torpor < knockoutTorpor()
                        && entity instanceof LivingEntity living) {
                    living.removePotionEffect(PotionEffectType.SLOWNESS);
                    if (living instanceof Mob mob) mob.setAI(true);
                    living.customName(net.kyori.adventure.text.Component.text(
                            "Creature " + plugin.creatures().creatureId(entity)));
                }
            }
        }
    }

    /**
     * Sets follow/stay mode on the nearest creature owned by this player.
     * Only creatures within 16 blocks are considered.
     */
    public boolean setFollowMode(Player player, boolean follow) {
        Entity nearest = null;
        double nearestDistance = 16.0 * 16.0;
        for (Entity entity : player.getNearbyEntities(16, 16, 16)) {
            if (!plugin.creatures().isArkCreature(entity) || !canControl(player, entity)) continue;
            double distance = entity.getLocation().distanceSquared(player.getLocation());
            if (distance < nearestDistance) {
                nearest = entity;
                nearestDistance = distance;
            }
        }
        return nearest != null && setFollowMode(player, nearest, follow);
    }

    /**
     * Applies the rider's current Paper input to their mounted ARK creature.
     * Called every server tick; input is read from the player, not guessed from chat or key events.
     */
    public void tickRiding() {
        for (Player player : plugin.getServer().getOnlinePlayers()) {
            Entity mount = player.getVehicle();
            if (mount == null || !plugin.creatures().isArkCreature(mount)
                    || !canControl(player, mount)
                    || (!isSaddled(mount) && !isBarebackMount(plugin.creatures().creatureId(mount)))) continue;
            if (!(mount instanceof Mob mob)) continue;

            mob.setAI(false);
            org.bukkit.Input input = player.getCurrentInput();
            double forward = (input.isForward() ? 1.0 : 0.0) - (input.isBackward() ? 1.0 : 0.0);
            double sideways = (input.isRight() ? 1.0 : 0.0) - (input.isLeft() ? 1.0 : 0.0);
            double yaw = Math.toRadians(player.getLocation().getYaw());
            double x = (-Math.sin(yaw) * forward) + (Math.cos(yaw) * sideways);
            double z = (Math.cos(yaw) * forward) + (Math.sin(yaw) * sideways);
            var profile = plugin.players().get(player);
            if (profile == null) continue;

            double maxStamina = plugin.players().value(player, com.abhishekydv.arksurvival.stats.Stat.STAMINA);
            profile.stamina = Math.min(profile.stamina, maxStamina);
            if (player.getTicksLived() % 20 == 0 && (forward != 0 || sideways != 0 || input.isJump())) {
                double drain = plugin.getConfig().getDouble("riding.stamina-per-second", 2.0);
                if (input.isSprint()) drain *= plugin.getConfig().getDouble("riding.sprint-stamina-multiplier", 1.5);
                profile.stamina = Math.max(0.0, profile.stamina - drain);
            }

            double length = Math.sqrt(x * x + z * z);
            String creatureId = plugin.creatures().creatureId(mount);
            String speedPath = "riding.creature-speeds." + creatureId + ".";
            double speed = plugin.getConfig().getDouble(speedPath + (input.isSprint() ? "sprint" : "walk"),
                    input.isSprint() ? 0.42 : 0.30);

            // Stored cargo slows a mount as it approaches its species carry limit.
            // This is a configurable MinecraftARK prototype mechanic, not official ARK balance.
            double carriedWeight = plugin.creatureInventories().storedWeight(mount);
            double carryCapacity = Math.max(1.0, plugin.creatureInventories().capacity(mount));
            double encumbranceStart = Math.max(0.0, Math.min(0.99,
                    plugin.getConfig().getDouble("riding.encumbrance.start-ratio", 0.50)));
            double maximumPenalty = Math.max(0.0, Math.min(0.90,
                    plugin.getConfig().getDouble("riding.encumbrance.maximum-speed-penalty", 0.40)));
            double loadRatio = Math.max(0.0, carriedWeight / carryCapacity);
            if (loadRatio > encumbranceStart) {
                double encumbrance = Math.min(1.0,
                        (loadRatio - encumbranceStart) / (1.0 - encumbranceStart));
                speed *= 1.0 - maximumPenalty * encumbrance;
            }

            // Flyer controls: look up/down while moving to climb or dive; jump adds lift.
            if ("pteranodon".equals(creatureId) || "argentavis".equals(creatureId)) {
                org.bukkit.util.Vector look = player.getLocation().getDirection();
                double flyForward = (input.isForward() ? 1.0 : 0.0) - (input.isBackward() ? 1.0 : 0.0);
                double flyX = look.getX() * flyForward + (Math.cos(yaw) * sideways);
                double flyZ = look.getZ() * flyForward + (Math.sin(yaw) * sideways);
                double flyY = look.getY() * flyForward;
                if (input.isJump() && profile.stamina > 0.0) flyY = Math.max(flyY, 0.65);
                if (profile.stamina <= 0.0) {
                    flyX = 0.0;
                    flyY = 0.0;
                    flyZ = 0.0;
                    speed = 0.0;
                }
                mount.setVelocity(new org.bukkit.util.Vector(flyX * speed, flyY * speed, flyZ * speed));
                continue;
            }
            if (length > 1.0) {
                x /= length;
                z /= length;
            }
            if (profile.stamina <= 0.0) {
                x = 0.0;
                z = 0.0;
                speed = 0.0;
            }
            org.bukkit.util.Vector current = mount.getVelocity();
            double vertical = current.getY();
            if (input.isJump() && mount.isOnGround() && profile.stamina > 0.0) vertical = 0.48;
            mount.setVelocity(new org.bukkit.util.Vector(x * speed, vertical, z * speed));
        }
    }

    /** Called every five ticks to keep owned followers near their online owner. */
    public void tickFollow() {
        for (var world : plugin.getServer().getWorlds()) {
            for (Entity entity : world.getEntities()) {
                if (!plugin.creatures().isArkCreature(entity) || owner(entity) == null) continue;
                Byte mode = entity.getPersistentDataContainer().get(followKey, PersistentDataType.BYTE);
                if (mode == null || mode != (byte) 1) continue;
                String targetRaw = entity.getPersistentDataContainer().get(followTargetKey, PersistentDataType.STRING);
                UUID targetId = owner(entity);
                if (targetRaw != null) {
                    try { targetId = UUID.fromString(targetRaw); }
                    catch (IllegalArgumentException ignored) { }
                }
                Player ownerPlayer = targetId == null ? null : plugin.getServer().getPlayer(targetId);
                if (ownerPlayer == null || !ownerPlayer.getWorld().equals(world)) continue;
                double distanceSquared = entity.getLocation().distanceSquared(ownerPlayer.getLocation());
                if (distanceSquared <= 9.0 || distanceSquared > 256.0) continue;
                org.bukkit.util.Vector direction = ownerPlayer.getLocation().toVector()
                        .subtract(entity.getLocation().toVector()).normalize();
                direction.setY(Math.max(-0.15, Math.min(0.15, direction.getY())));
                entity.setVelocity(direction.multiply(0.28));
            }
        }
    }

    public double torpor(Entity entity) {
        return get(entity, torporKey);
    }

    public double progress(Entity entity) {
        return get(entity, tameProgressKey);
    }

    /** Prototype quality indicator; food penalties are configurable and are not official ARK balance. */
    public double effectiveness(Entity entity) {
        if (!entity.getPersistentDataContainer().has(tameEffectivenessKey, PersistentDataType.DOUBLE)) return 100.0;
        return Math.max(0.0, Math.min(100.0, get(entity, tameEffectivenessKey)));
    }

    public boolean isKnockedOut(Entity entity) {
        return get(entity, torporKey) >= knockoutTorpor();
    }

    /** Assigns persistent tame ownership to a newly hatched creature. */
    public void setOwner(Entity entity, UUID ownerId) {
        entity.getPersistentDataContainer().set(ownerKey, PersistentDataType.STRING, ownerId.toString());
    }

    /** Tribe members may use one another's tamed creatures; ownership remains with the original tamer. */
    public boolean canControl(Player player, Entity entity) {
        if (player == null || entity == null) return false;
        UUID ownerId = owner(entity);
        return ownerId != null && (ownerId.equals(player.getUniqueId())
                || plugin.tribes().sameTribe(ownerId, player.getUniqueId()));
    }

    public UUID owner(Entity entity) {
        String raw = entity.getPersistentDataContainer().get(ownerKey, PersistentDataType.STRING);
        if (raw == null) return null;
        try { return UUID.fromString(raw); }
        catch (IllegalArgumentException ignored) { return null; }
    }

    private double knockoutTorpor() {
        return Math.max(1.0, plugin.getConfig().getDouble("taming.knockout-torpor", 30.0));
    }

    private double get(Entity entity, NamespacedKey key) {
        Double value = entity.getPersistentDataContainer().get(key, PersistentDataType.DOUBLE);
        return value == null ? 0.0 : value;
    }

    private void set(Entity entity, NamespacedKey key, double value) {
        entity.getPersistentDataContainer().set(key, PersistentDataType.DOUBLE, value);
    }
}
