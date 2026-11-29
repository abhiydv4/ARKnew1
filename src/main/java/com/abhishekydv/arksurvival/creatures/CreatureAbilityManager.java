package com.abhishekydv.arksurvival.creatures;

import com.abhishekydv.arksurvival.core.MinecraftARK;
import com.abhishekydv.arksurvival.player.PlayerProfile;
import com.abhishekydv.arksurvival.stats.Stat;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Animals;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Monster;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerAnimationEvent;
import org.bukkit.event.player.PlayerAnimationType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * First mounted creature-ability slice. Abilities trigger when the rider swings
 * their main hand. Values are configurable MinecraftARK prototype balance.
 */
public final class CreatureAbilityManager implements Listener {
    private final MinecraftARK plugin;
    private final Map<UUID, Long> cooldownUntil = new HashMap<>();
    private final Map<UUID, Long> attackCooldownUntil = new HashMap<>();

    public CreatureAbilityManager(MinecraftARK plugin) {
        this.plugin = plugin;
    }

    @EventHandler(ignoreCancelled = true)
    public void onRiderAbility(PlayerAnimationEvent event) {
        if (event.getAnimationType() != PlayerAnimationType.ARM_SWING) return;
        Player player = event.getPlayer();
        Entity mount = player.getVehicle();
        if (mount == null || !plugin.creatures().isArkCreature(mount)
                || !player.getUniqueId().equals(plugin.taming().owner(mount))
                || (!plugin.taming().isSaddled(mount) && !isBarebackCreature(plugin.creatures().creatureId(mount)))) return;

        String creatureId = plugin.creatures().creatureId(mount);
        if (!player.isSneaking()) {
            basicAttack(player, mount, creatureId);
            return;
        }
        String path = "abilities." + creatureId + ".";
        double staminaCost = Math.max(0, plugin.getConfig().getDouble(path + "stamina-cost", 10.0));
        PlayerProfile profile = plugin.players().get(player);
        if (profile == null) return;
        double maximum = plugin.players().value(player, Stat.STAMINA);
        profile.stamina = Math.min(profile.stamina, maximum);

        long now = System.currentTimeMillis();
        long readyAt = cooldownUntil.getOrDefault(mount.getUniqueId(), 0L);
        if (now < readyAt) {
            player.sendActionBar(Component.text("Ability cooldown: " + ((readyAt - now + 999) / 1000) + "s"));
            return;
        }
        if (profile.stamina < staminaCost) {
            player.sendMessage(Component.text("Not enough Stamina. Need " + (int) Math.ceil(staminaCost) + "."));
            return;
        }

        boolean used = switch (creatureId == null ? "" : creatureId.toLowerCase(java.util.Locale.ROOT)) {
            case "parasaur" -> parasaurScan(player, mount, path);
            case "raptor" -> raptorPounce(player, mount, path);
            case "trike" -> trikeCharge(player, mount, path);
            case "rex" -> rexRoar(player, mount, path);
            case "rock_drake" -> rockDrakeMobility(player, mount, path);
            case "managarmr" -> managarmrFreeze(player, mount, path);
            case "pteranodon", "argentavis" -> flyerAbility(player, mount, path, creatureId);
            case "spino", "stegosaurus", "ankylosaurus", "doedicurus", "brontosaurus", "giganotosaurus", "therizinosaurus" -> dinosaurAbility(player, mount, path, creatureId);
            case "fire_wyvern", "brute_fire_wyvern", "alpha_fire_wyvern", "lightning_fire_wyvern",
                    "corrupted_wyvern", "forest_wyvern", "bone_fire_wyvern", "zombie_fire_wyvern" ->
                    wyvernBreath(player, mount, path, creatureId);
            case "lightning_wyvern", "zombie_lightning_wyvern" -> wyvernBreath(player, mount, path, creatureId);
            case "poison_wyvern", "zombie_poison_wyvern" -> wyvernBreath(player, mount, path, creatureId);
            case "ice_wyvern" -> wyvernBreath(player, mount, path, creatureId);
            case "tropical_crystal_wyvern", "blood_crystal_wyvern", "ember_crystal_wyvern",
                    "alpha_blood_crystal_wyvern" -> wyvernBreath(player, mount, path, creatureId);
            case "voidwyrm", "water_wyvern" -> wyvernBreath(player, mount, path, creatureId);
            default -> false;
        };
        if (!used) return;

        profile.stamina = Math.max(0, profile.stamina - staminaCost);
        long cooldownMillis = Math.max(1, plugin.getConfig().getLong(path + "cooldown-seconds", 10L)) * 1000L;
        cooldownUntil.put(mount.getUniqueId(), now + cooldownMillis);
    }

    /** Normal mounted attack. Sneak + swing is reserved for the species ability. */
    private void basicAttack(Player player, Entity mount, String creatureId) {
        String path = "combat." + creatureId + ".";
        long now = System.currentTimeMillis();
        long readyAt = attackCooldownUntil.getOrDefault(mount.getUniqueId(), 0L);
        if (now < readyAt) return;

        PlayerProfile profile = plugin.players().get(player);
        if (profile == null) return;
        double cost = Math.max(0.0, plugin.getConfig().getDouble(path + "stamina-cost", 4.0));
        double maximum = plugin.players().value(player, Stat.STAMINA);
        profile.stamina = Math.min(profile.stamina, maximum);
        if (profile.stamina < cost) {
            player.sendActionBar(Component.text("Not enough Stamina to attack."));
            return;
        }

        double reach = Math.max(1.0, plugin.getConfig().getDouble(path + "reach", 3.5));
        double damage = Math.max(0.0, plugin.getConfig().getDouble(path + "damage", 4.0));
        Vector forward = player.getLocation().getDirection().setY(0).normalize();
        if (forward.lengthSquared() < 0.01) return;
        int hits = 0;
        for (Entity nearby : mount.getNearbyEntities(reach, 2.0, reach)) {
            if (!(nearby instanceof LivingEntity target) || target.isDead()
                    || target.equals(mount) || target instanceof Player) continue;
            boolean wildArkCreature = plugin.creatures().isArkCreature(target)
                    && plugin.taming().owner(target) == null;
            if (plugin.creatures().isArkCreature(target) && !wildArkCreature) continue;
            if (!(target instanceof Monster) && !(target instanceof Animals) && !wildArkCreature) continue;
            Vector offset = target.getLocation().toVector().subtract(mount.getLocation().toVector());
            Vector flat = new Vector(offset.getX(), 0, offset.getZ());
            double distanceSquared = flat.lengthSquared();
            if (distanceSquared < 0.01 || distanceSquared > reach * reach) continue;
            if (forward.dot(flat.normalize()) < 0.25) continue;
            target.damage(damage, player);
            target.setVelocity(forward.clone().multiply(0.45).setY(0.12));
            hits++;
        }
        if (hits == 0) return;
        profile.stamina = Math.max(0.0, profile.stamina - cost);
        long cooldown = Math.max(1, plugin.getConfig().getLong(path + "cooldown-ms", 900L));
        attackCooldownUntil.put(mount.getUniqueId(), now + cooldown);
        player.sendActionBar(Component.text(creatureId + " attack hit " + hits + " target(s)."));
    }

    private boolean isBarebackCreature(String creatureId) {
        if (creatureId == null) return false;
        String id = creatureId.toLowerCase(java.util.Locale.ROOT);
        return id.contains("wyvern") || id.equals("voidwyrm");
    }

    /** Pteranodon barrel-roll and Argentavis dive-attack prototype. */
    private boolean flyerAbility(Player player, Entity mount, String path, String creatureId) {
        Vector direction = player.getLocation().getDirection().normalize();
        double power = Math.max(0.1, plugin.getConfig().getDouble(path + "dash-power", 1.4));
        mount.setVelocity(direction.multiply(power));
        double radius = Math.max(1.5, plugin.getConfig().getDouble(path + "radius", 4.0));
        double damage = Math.max(0.0, plugin.getConfig().getDouble(path + "dive-damage", 12.0));
        int hits = 0;
        for (Entity nearby : mount.getNearbyEntities(radius, radius, radius)) {
            if (!(nearby instanceof LivingEntity target) || target.isDead()
                    || target.equals(mount) || target instanceof Player) continue;
            boolean wildArkCreature = plugin.creatures().isArkCreature(target)
                    && plugin.taming().owner(target) == null;
            if (plugin.creatures().isArkCreature(target) && !wildArkCreature) continue;
            if (!(target instanceof Monster) && !(target instanceof Animals) && !wildArkCreature) continue;
            target.damage(damage, player);
            target.setVelocity(direction.clone().multiply(0.7).setY(0.25));
            hits++;
        }
        String name = creatureId.equalsIgnoreCase("pteranodon") ? "Pteranodon Barrel Roll" : "Argentavis Dive Attack";
        player.sendMessage(Component.text(name + " hit " + hits + " target(s)."));
        return true;
    }

    /** Distinct mounted area attacks for the first expanded dinosaur roster. */
    private boolean dinosaurAbility(Player player, Entity mount, String path, String creatureId) {
        String id = creatureId.toLowerCase(java.util.Locale.ROOT);
        double radius = Math.max(1.5, plugin.getConfig().getDouble(path + "radius", 4.0));
        double damage = Math.max(0.0, plugin.getConfig().getDouble(path + "damage", 8.0));
        Vector forward = player.getLocation().getDirection().setY(0).normalize();
        int hits = 0;
        for (Entity nearby : mount.getNearbyEntities(radius, 2.5, radius)) {
            if (!(nearby instanceof LivingEntity target) || target.isDead()
                    || target.equals(mount) || target instanceof Player) continue;
            boolean wildArkCreature = plugin.creatures().isArkCreature(target)
                    && plugin.taming().owner(target) == null;
            if (plugin.creatures().isArkCreature(target) && !wildArkCreature) continue;
            if (!(target instanceof Monster) && !(target instanceof Animals) && !wildArkCreature) continue;
            Vector offset = target.getLocation().toVector().subtract(mount.getLocation().toVector());
            Vector flat = new Vector(offset.getX(), 0, offset.getZ());
            if (flat.lengthSquared() < 0.01 || flat.lengthSquared() > radius * radius) continue;
            if ((id.equals("spino") || id.equals("giganotosaurus")) && forward.dot(flat.clone().normalize()) < 0.25) continue;
            target.damage(damage, player);
            Vector knockback = (id.equals("spino") || id.equals("giganotosaurus")) ? forward.clone() : flat.normalize();
            double knockbackPower = id.equals("doedicurus") || id.equals("brontosaurus") ? 0.95
                    : id.equals("giganotosaurus") ? 1.05 : 0.55;
            target.setVelocity(knockback.multiply(knockbackPower).setY(0.22));
            hits++;
        }
        String abilityName = switch (id) {
            case "spino" -> "Spinosaurus Water Surge";
            case "stegosaurus" -> "Stegosaurus Tail Sweep";
            case "ankylosaurus" -> "Ankylosaurus Ground Slam";
            case "doedicurus" -> "Doedicurus Rolling Bash";
            case "brontosaurus" -> "Brontosaurus Tail Stomp";
            case "giganotosaurus" -> "Giganotosaurus Rage Bite";
            case "therizinosaurus" -> "Therizinosaurus Claw Swipe";
            default -> "Dinosaur Special Attack";
        };
        player.sendMessage(Component.text(abilityName + " hit " + hits + " target(s)."));
        return true;
    }

    /** Rock Drake mobility prototype: a forward launch plus a short camouflage window. */
    private boolean rockDrakeMobility(Player player, Entity mount, String path) {
        Vector direction = player.getLocation().getDirection().normalize();
        double dash = Math.max(0.1, plugin.getConfig().getDouble(path + "dash-power", 1.25));
        double lift = Math.max(0.0, plugin.getConfig().getDouble(path + "dash-upward-power", 0.42));
        mount.setVelocity(direction.multiply(dash).setY(Math.max(direction.getY() * dash, lift)));
        int duration = Math.max(1, plugin.getConfig().getInt(path + "camouflage-seconds", 8)) * 20;
        if (mount instanceof LivingEntity living) {
            living.addPotionEffect(new PotionEffect(PotionEffectType.INVISIBILITY, duration, 0, false, false, true));
        }
        player.addPotionEffect(new PotionEffect(PotionEffectType.INVISIBILITY, duration, 0, false, false, true));
        player.sendMessage(Component.text("Rock Drake: glide dash and camouflage activated."));
        return true;
    }

    /** Managarmr freeze breath prototype: a forward cone that slows and damages wild targets. */
    private boolean managarmrFreeze(Player player, Entity mount, String path) {
        Vector forward = player.getLocation().getDirection().setY(0).normalize();
        if (forward.lengthSquared() < 0.01) return false;
        double radius = Math.max(2.0, plugin.getConfig().getDouble(path + "freeze-radius", 9.0));
        double damage = Math.max(0.0, plugin.getConfig().getDouble(path + "freeze-damage", 8.0));
        int duration = Math.max(1, plugin.getConfig().getInt(path + "freeze-duration-ticks", 100));
        int hits = 0;
        for (Entity nearby : mount.getNearbyEntities(radius, radius * 0.6, radius)) {
            if (!(nearby instanceof LivingEntity target) || target.isDead()
                    || target.equals(mount) || target instanceof Player) continue;
            boolean wildArkCreature = plugin.creatures().isArkCreature(target)
                    && plugin.taming().owner(target) == null;
            if (plugin.creatures().isArkCreature(target) && !wildArkCreature) continue;
            if (!(target instanceof Monster) && !(target instanceof Animals) && !wildArkCreature) continue;
            Vector offset = target.getLocation().toVector().subtract(mount.getLocation().toVector());
            Vector flat = new Vector(offset.getX(), 0, offset.getZ());
            if (flat.lengthSquared() < 0.01 || flat.lengthSquared() > radius * radius
                    || forward.dot(flat.normalize()) < 0.35) continue;
            target.damage(damage, player);
            target.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, duration, 4, false, true, true));
            hits++;
        }
        Vector dash = forward.multiply(Math.max(0.1, plugin.getConfig().getDouble(path + "dash-power", 1.35)));
        dash.setY(Math.max(0.15, plugin.getConfig().getDouble(path + "dash-upward-power", 0.35)));
        mount.setVelocity(dash);
        player.sendMessage(Component.text("Managarmr frost breath hit " + hits + " target(s)."));
        return true;
    }

    /** Elemental breath prototype shared by the Wyvern family. */
    private boolean wyvernBreath(Player player, Entity mount, String path, String creatureId) {
        Vector forward = player.getLocation().getDirection().setY(0).normalize();
        if (forward.lengthSquared() < 0.01) return false;
        double radius = Math.max(2.0, plugin.getConfig().getDouble(path + "radius", 9.0));
        double damage = Math.max(0.0, plugin.getConfig().getDouble(path + "damage", 12.0));
        int hits = 0;
        String id = creatureId.toLowerCase(java.util.Locale.ROOT);
        for (Entity nearby : mount.getNearbyEntities(radius, radius * 0.6, radius)) {
            if (!(nearby instanceof LivingEntity target) || target.isDead()
                    || target.equals(mount) || target instanceof Player) continue;
            boolean wildArkCreature = plugin.creatures().isArkCreature(target)
                    && plugin.taming().owner(target) == null;
            if (plugin.creatures().isArkCreature(target) && !wildArkCreature) continue;
            if (!(target instanceof Monster) && !(target instanceof Animals) && !wildArkCreature) continue;
            Vector offset = target.getLocation().toVector().subtract(mount.getLocation().toVector());
            Vector flat = new Vector(offset.getX(), 0, offset.getZ());
            if (flat.lengthSquared() < 0.01 || flat.lengthSquared() > radius * radius
                    || forward.dot(flat.normalize()) < 0.35) continue;
            target.damage(damage, player);
            if (id.contains("fire") || id.contains("ember") || id.contains("corrupt")
                    || id.contains("bone") || id.contains("forest")) target.setFireTicks(100);
            else if (id.contains("lightning")) {
                target.addPotionEffect(new PotionEffect(PotionEffectType.WEAKNESS, 100, 1, false, true, true));
                target.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 60, 0, false, true, true));
            } else if (id.contains("poison") || id.contains("blood")) {
                target.addPotionEffect(new PotionEffect(PotionEffectType.POISON, 100, 1, false, true, true));
            } else if (id.contains("ice") || id.contains("water")) {
                target.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 100, 2, false, true, true));
            } else if (id.contains("void")) {
                target.addPotionEffect(new PotionEffect(PotionEffectType.LEVITATION, 40, 0, false, true, true));
            }
            hits++;
        }
        player.sendMessage(Component.text(creatureId.replace('_', ' ') + " breath hit " + hits + " target(s)."));
        return true;
    }

    private boolean parasaurScan(Player player, Entity mount, String path) {
        double radius = Math.max(1.0, plugin.getConfig().getDouble(path + "radius", 20.0));
        int count = 0;
        Monster nearest = null;
        double nearestDistance = Double.MAX_VALUE;
        for (Entity nearby : mount.getNearbyEntities(radius, radius, radius)) {
            if (!(nearby instanceof Monster monster) || monster.isDead()) continue;
            count++;
            double distance = mount.getLocation().distance(monster.getLocation());
            if (distance < nearestDistance) {
                nearest = monster;
                nearestDistance = distance;
            }
        }
        if (count == 0) {
            player.sendMessage(Component.text("Parasaur scan: no hostile creatures detected within " + (int) radius + " blocks."));
        } else {
            player.sendMessage(Component.text("Parasaur scan: " + count + " hostile creature(s) detected. Nearest: "
                    + nearest.getType().name().toLowerCase(java.util.Locale.ROOT) + " (" + String.format(java.util.Locale.ROOT, "%.1f", nearestDistance) + " blocks)."));
        }
        return true;
    }

    private boolean raptorPounce(Player player, Entity mount, String path) {
        double horizontal = Math.max(0.1, plugin.getConfig().getDouble(path + "horizontal-power", 1.15));
        double vertical = Math.max(0.0, plugin.getConfig().getDouble(path + "vertical-power", 0.38));
        Vector direction = player.getLocation().getDirection().setY(0).normalize();
        if (direction.lengthSquared() < 0.01) return false;
        mount.setVelocity(direction.multiply(horizontal).setY(vertical));
        player.sendMessage(Component.text("Raptor Pounce!"));
        return true;
    }

    private boolean trikeCharge(Player player, Entity mount, String path) {
        Vector forward = player.getLocation().getDirection().setY(0).normalize();
        if (forward.lengthSquared() < 0.01) return false;
        double radius = Math.max(1.0, plugin.getConfig().getDouble(path + "radius", 4.0));
        double damage = Math.max(0.0, plugin.getConfig().getDouble(path + "damage", 8.0));
        int hits = 0;
        for (Entity nearby : mount.getNearbyEntities(radius, 2.0, radius)) {
            if (!(nearby instanceof Monster monster) || monster.isDead()) continue;
            Vector offset = monster.getLocation().toVector().subtract(mount.getLocation().toVector());
            Vector flat = new Vector(offset.getX(), 0, offset.getZ());
            if (flat.lengthSquared() > radius * radius || flat.lengthSquared() < 0.01) continue;
            if (forward.dot(flat.normalize()) < 0.35) continue;
            monster.damage(damage, player);
            monster.setVelocity(forward.clone().multiply(0.75).setY(0.18));
            hits++;
        }
        player.sendMessage(Component.text("Trike Charge hit " + hits + " hostile creature(s)."));
        return true;
    }

    private boolean rexRoar(Player player, Entity mount, String path) {
        double radius = Math.max(1.0, plugin.getConfig().getDouble(path + "radius", 8.0));
        int duration = Math.max(1, plugin.getConfig().getInt(path + "duration-ticks", 60));
        int affected = 0;
        for (Entity nearby : mount.getNearbyEntities(radius, radius, radius)) {
            if (!(nearby instanceof Monster monster) || monster.isDead()) continue;
            monster.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, duration, 1, false, true, true));
            monster.addPotionEffect(new PotionEffect(PotionEffectType.WEAKNESS, duration, 0, false, true, true));
            affected++;
        }
        player.sendMessage(Component.text("Rex Roar affected " + affected + " hostile creature(s)."));
        return true;
    }
}
