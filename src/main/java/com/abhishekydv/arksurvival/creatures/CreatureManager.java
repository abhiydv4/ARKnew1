package com.abhishekydv.arksurvival.creatures;

import com.abhishekydv.arksurvival.core.MinecraftARK;
import com.abhishekydv.arksurvival.core.Settings;
import org.bukkit.NamespacedKey;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataType;
import java.util.Locale;

public final class CreatureManager {
    private final MinecraftARK plugin;
    private final NamespacedKey creatureKey;
    private final NamespacedKey levelKey;

    public CreatureManager(MinecraftARK plugin) {
        this.plugin = plugin;
        creatureKey = new NamespacedKey(plugin, "creature_id");
        levelKey = new NamespacedKey(plugin, "creature_level");
    }

    public boolean spawn(Player owner, String id, int level) {
        Settings.Creature def = plugin.settings().creatures().get(id.toLowerCase(Locale.ROOT));
        if (def == null || level < 1 || level > def.maxLevel()) return false;
        Entity entity = owner.getWorld().spawnEntity(owner.getLocation(), def.entityType());
        if (!(entity instanceof LivingEntity mob)) {
            entity.remove();
            return false;
        }
        double health = Math.min(1024, def.baseHealth() * (1.0 + (level - 1) * 0.08));
        var attribute = mob.getAttribute(Attribute.MAX_HEALTH);
        if (attribute != null) attribute.setBaseValue(health);
        mob.setHealth(health);
        mob.customName(net.kyori.adventure.text.Component.text(def.name() + " Lv. " + level));
        mob.setCustomNameVisible(true);
        mob.getPersistentDataContainer().set(creatureKey, PersistentDataType.STRING, def.id());
        mob.getPersistentDataContainer().set(levelKey, PersistentDataType.INTEGER, level);
        return true;
    }
}
