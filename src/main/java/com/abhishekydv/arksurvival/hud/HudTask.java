package com.abhishekydv.arksurvival.hud;

import com.abhishekydv.arksurvival.core.MinecraftARK;
import com.abhishekydv.arksurvival.player.PlayerProfile;
import com.abhishekydv.arksurvival.stats.Stat;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;

/** Action-bar HUD. Nothing to clean up on quit. */
public final class HudTask implements Runnable {
    private final MinecraftARK plugin;

    public HudTask(MinecraftARK plugin) { this.plugin = plugin; }

    @Override
    public void run() {
        for (Player p : plugin.getServer().getOnlinePlayers()) {
            PlayerProfile d = plugin.players().get(p);
            if (d == null || !d.hud) continue;
            String xp = d.level >= plugin.settings().curve().cap() ? "MAX"
                    : d.xp + "/" + plugin.settings().curve().required(d.level);
            p.sendActionBar(Component.text(String.format(
                    "Lv %d XP %s | HP %.0f | STA %.0f | O2 %d | Food %d | H2O %.0f | Wt %.0f/%.0f",
                    d.level, xp, p.getHealth(), d.stamina, Math.max(0, p.getRemainingAir() / 3),
                    p.getFoodLevel(), d.water, plugin.items().carriedWeight(p),
                    plugin.players().value(p, Stat.WEIGHT))));
        }
    }
}
