package com.abhishekydv.arksurvival.survival;

import com.abhishekydv.arksurvival.core.MinecraftARK;
import com.abhishekydv.arksurvival.core.Settings;
import com.abhishekydv.arksurvival.player.PlayerProfile;
import com.abhishekydv.arksurvival.stats.Stat;
import com.abhishekydv.arksurvival.weight.WeightRules;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.FoodLevelChangeEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.FluidCollisionMode;
import java.util.*;

/** Runs once per second. */
public final class SurvivalTask implements Runnable, Listener {
    private final MinecraftARK plugin;
    private final Map<UUID, Long> lastDrink = new HashMap<>();

    public SurvivalTask(MinecraftARK plugin) { this.plugin = plugin; }

    @Override
    public void run() {
        Settings.Survival cfg = plugin.settings().survival();
        for (Player p : plugin.getServer().getOnlinePlayers()) {
            PlayerProfile d = plugin.players().get(p);
            if (d == null || p.isDead()) continue;
            if (p.getGameMode() != GameMode.SURVIVAL && p.getGameMode() != GameMode.ADVENTURE) {
                p.setWalkSpeed(0.2f);
                continue;
            }
            d.water = Math.max(0, d.water - cfg.waterDrain() * 100 / plugin.players().value(p, Stat.WATER));
            if (d.water <= 0 && cfg.dehydrationDamage() > 0) p.damage(cfg.dehydrationDamage());

            double max = plugin.players().value(p, Stat.STAMINA);
            boolean ridingArkCreature = p.getVehicle() != null
                    && plugin.creatures().isArkCreature(p.getVehicle());
            if (!ridingArkCreature) {
                d.stamina = p.isSprinting() ? Math.max(0, d.stamina - cfg.sprintCost())
                        : Math.min(max, d.stamina + cfg.staminaRegen());
            }
            if (d.stamina <= 0) p.setSprinting(false);

            double weight = WeightRules.speedFactor(plugin.items().carriedWeight(p),
                    plugin.players().value(p, Stat.WEIGHT), cfg.slowFrom());
            double speed = 0.2 * plugin.players().value(p, Stat.SPEED) / 100 * weight;
            if (d.stamina <= 0) speed *= 0.6;
            p.setWalkSpeed((float) Math.clamp(speed, 0, 1));
        }
        lastDrink.keySet().removeIf(id -> plugin.getServer().getPlayer(id) == null);
    }

    // The Food stat slows vanilla hunger: a higher stat ignores a share of food loss.
    @EventHandler(ignoreCancelled = true)
    public void hunger(FoodLevelChangeEvent e) {
        if (!(e.getEntity() instanceof Player p) || plugin.players().get(p) == null) return;
        if (e.getFoodLevel() >= p.getFoodLevel()) return;
        if (!plugin.settings().survival().vanillaHunger()
                || Math.random() > 100 / plugin.players().value(p, Stat.FOOD)) e.setCancelled(true);
    }

    /** Sneak + right-click the bed or bank beside water with an empty hand, aiming through the water. */
    @EventHandler
    public void drink(PlayerInteractEvent e) {
        Player p = e.getPlayer();
        PlayerProfile d = plugin.players().get(p);
        if (d == null || !p.isSneaking() || e.getItem() != null
                || (e.getAction() != Action.RIGHT_CLICK_AIR && e.getAction() != Action.RIGHT_CLICK_BLOCK)) return;
        var target = p.getTargetBlockExact(4, FluidCollisionMode.SOURCE_ONLY);
        if (target == null || target.getType() != Material.WATER) return;
        long now = System.currentTimeMillis();
        if (now - lastDrink.getOrDefault(p.getUniqueId(), 0L) < 500) return;
        lastDrink.put(p.getUniqueId(), now);
        d.water = Math.min(100, d.water + plugin.settings().survival().drinkAmount());
    }
}
