package com.abhishekydv.arksurvival.hud;

import com.abhishekydv.arksurvival.core.MinecraftARK;
import com.abhishekydv.arksurvival.player.PlayerProfile;
import com.abhishekydv.arksurvival.stats.Stat;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.Player;

/** Compact ARK-style survival HUD rendered in the action bar. */
public final class HudTask implements Runnable {
    private final MinecraftARK plugin;

    public HudTask(MinecraftARK plugin) { this.plugin = plugin; }

    @Override
    public void run() {
        for (Player player : plugin.getServer().getOnlinePlayers()) {
            PlayerProfile profile = plugin.players().get(player);
            if (profile == null || !profile.hud) continue;

            double maxHealth = player.getAttribute(Attribute.MAX_HEALTH) == null
                    ? 20.0 : player.getAttribute(Attribute.MAX_HEALTH).getValue();
            double maxStamina = Math.max(1.0, plugin.players().value(player, Stat.STAMINA));
            double maxOxygen = Math.max(1.0, player.getMaximumAir());
            double maxWeight = Math.max(1.0, plugin.players().value(player, Stat.WEIGHT));
            double weight = plugin.items().carriedWeight(player);
            String xp = profile.level >= plugin.settings().curve().cap() ? "MAX"
                    : profile.xp + "/" + plugin.settings().curve().required(profile.level);

            Component hud = Component.text("Lv " + profile.level + " ", NamedTextColor.GOLD)
                    .append(Component.text("XP " + xp + "  ", NamedTextColor.YELLOW))
                    .append(stat("♥", player.getHealth(), maxHealth, NamedTextColor.RED))
                    .append(Component.text("  "))
                    .append(stat("⚡", profile.stamina, maxStamina, NamedTextColor.GREEN))
                    .append(Component.text("  "))
                    .append(stat("◉", Math.max(0, player.getRemainingAir()), maxOxygen, NamedTextColor.AQUA))
                    .append(Component.text("  "))
                    .append(stat("FOOD", player.getFoodLevel(), 20.0, NamedTextColor.GOLD))
                    .append(Component.text("  "))
                    .append(stat("WATER", profile.water, 100.0, NamedTextColor.BLUE))
                    .append(Component.text("  "))
                    .append(Component.text("WT " + Math.round(weight) + "/" + Math.round(maxWeight),
                            weight > maxWeight ? NamedTextColor.RED : NamedTextColor.WHITE));
            player.sendActionBar(hud);
        }
    }

    private Component stat(String label, double value, double maximum, NamedTextColor color) {
        double ratio = Math.max(0.0, Math.min(1.0, value / Math.max(1.0, maximum)));
        int filled = (int) Math.round(ratio * 5.0);
        Component bar = Component.text(label + " ", color);
        for (int i = 0; i < 5; i++) {
            bar = bar.append(Component.text(i < filled ? "▰" : "▱",
                    i < filled ? color : NamedTextColor.DARK_GRAY));
        }
        return bar;
    }
}
