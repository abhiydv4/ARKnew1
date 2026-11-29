package com.abhishekydv.arksurvival.creatures;

import com.abhishekydv.arksurvival.core.MinecraftARK;
import com.abhishekydv.arksurvival.core.Settings;
import org.bukkit.NamespacedKey;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataType;

import java.util.Locale;
import java.util.UUID;

/** Spawning and identifying server-persistent MinecraftARK creature stand-ins. */
public final class CreatureManager {
    private final MinecraftARK plugin;
    private final NamespacedKey creatureKey;
    private final NamespacedKey levelKey;
    private final NamespacedKey spawnedByKey;
    private final NamespacedKey sexKey;

    public CreatureManager(MinecraftARK plugin) {
        this.plugin = plugin;
        creatureKey = new NamespacedKey(plugin, "creature_id");
        levelKey = new NamespacedKey(plugin, "creature_level");
        spawnedByKey = new NamespacedKey(plugin, "spawned_by");
        sexKey = new NamespacedKey(plugin, "creature_sex");
    }

    public boolean spawn(Player creator, String id, int level) {
        return spawnEntity(creator, id, level) != null;
    }

    /** Spawns a creature and returns its entity so systems such as breeding can assign ownership. */
    public Entity spawnEntity(Player creator, String id, int level) {
        Settings.Creature def = plugin.settings().creatures().get(id.toLowerCase(Locale.ROOT));
        if (def == null || level < 1 || level > def.maxLevel()) return null;

        Entity entity = creator.getWorld().spawnEntity(creator.getLocation(), def.entityType());
        if (!(entity instanceof LivingEntity mob)) {
            entity.remove();
            return null;
        }

        double health = Math.min(1024, def.baseHealth() * (1.0 + (level - 1) * 0.08));
        var attribute = mob.getAttribute(Attribute.MAX_HEALTH);
        if (attribute == null) {
            entity.remove();
            return null;
        }
        attribute.setBaseValue(health);
        mob.setHealth(health);

        mob.customName(net.kyori.adventure.text.Component.text(def.name() + " Lv. " + level));
        mob.setCustomNameVisible(true);
        entity.setPersistent(true);
        if (mob instanceof Mob creatureMob) creatureMob.setRemoveWhenFarAway(false);

        var data = entity.getPersistentDataContainer();
        data.set(creatureKey, PersistentDataType.STRING, def.id());
        data.set(levelKey, PersistentDataType.INTEGER, level);
        data.set(spawnedByKey, PersistentDataType.STRING, creator.getUniqueId().toString());
        data.set(sexKey, PersistentDataType.STRING,
                java.util.concurrent.ThreadLocalRandom.current().nextBoolean() ? "Male" : "Female");
        return entity;
    }

    public boolean isArkCreature(Entity entity) {
        return entity.getPersistentDataContainer().has(creatureKey, PersistentDataType.STRING);
    }

    public String creatureId(Entity entity) {
        return entity.getPersistentDataContainer().get(creatureKey, PersistentDataType.STRING);
    }

    public int level(Entity entity) {
        Integer level = entity.getPersistentDataContainer().get(levelKey, PersistentDataType.INTEGER);
        return level == null ? 1 : level;
    }

    /** Returns persistent sex metadata, assigning it once for legacy creatures if absent. */
    public String sex(Entity entity) {
        var data = entity.getPersistentDataContainer();
        String sex = data.get(sexKey, PersistentDataType.STRING);
        if (sex == null || (!sex.equals("Male") && !sex.equals("Female"))) {
            sex = java.util.concurrent.ThreadLocalRandom.current().nextBoolean() ? "Male" : "Female";
            data.set(sexKey, PersistentDataType.STRING, sex);
        }
        return sex;
    }

    public UUID spawnedBy(Entity entity) {
        String raw = entity.getPersistentDataContainer().get(spawnedByKey, PersistentDataType.STRING);
        if (raw == null) return null;
        try {
            return UUID.fromString(raw);
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }
}
