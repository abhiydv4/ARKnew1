package com.abhishekydv.arksurvival.creatures;

import com.abhishekydv.arksurvival.core.MinecraftARK;
import net.kyori.adventure.text.Component;
import org.bukkit.NamespacedKey;
import org.bukkit.block.Barrel;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.inventory.ItemStack;

import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/** A configurable, player-placeable nest that yields a Wyvern egg on a persistent cooldown. */
public final class WyvernNestManager implements Listener {
    private final MinecraftARK plugin;
    private final NamespacedKey nestKey;
    private final NamespacedKey readyAtKey;
    private final NamespacedKey rockDrakeNestKey;

    public WyvernNestManager(MinecraftARK plugin) {
        this.plugin = plugin;
        nestKey = new NamespacedKey(plugin, "wyvern_nest");
        readyAtKey = new NamespacedKey(plugin, "wyvern_nest_ready_at");
        rockDrakeNestKey = new NamespacedKey(plugin, "rock_drake_nest");
    }

    @EventHandler(ignoreCancelled = true)
    public void collectEgg(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK || event.getClickedBlock() == null) return;
        if (!(event.getClickedBlock().getState() instanceof Barrel barrel)) return;
        Byte wyvernTagged = barrel.getPersistentDataContainer().get(nestKey, PersistentDataType.BYTE);
        Byte drakeTagged = barrel.getPersistentDataContainer().get(rockDrakeNestKey, PersistentDataType.BYTE);
        boolean rockDrakeNest = drakeTagged != null && drakeTagged == (byte) 1;
        if (!rockDrakeNest && (wyvernTagged == null || wyvernTagged != (byte) 1)) return;

        event.setCancelled(true);
        long now = System.currentTimeMillis();
        Long readyAt = barrel.getPersistentDataContainer().get(readyAtKey, PersistentDataType.LONG);
        if (readyAt != null && readyAt > now) {
            event.getPlayer().sendMessage(Component.text("This nest will produce another egg in "
                    + ((readyAt - now + 59_999L) / 60_000L) + " minute(s)."));
            return;
        }

        String configPath = rockDrakeNest ? "rock-drake-nest" : "wyvern-nest";
        List<String> configured = plugin.getConfig().getStringList(configPath + ".egg-types");
        List<String> available = configured.stream()
                .filter(id -> id.endsWith("_egg") && plugin.settings().items().containsKey(id))
                .toList();
        if (available.isEmpty()) {
            event.getPlayer().sendMessage(Component.text("No valid egg types are configured for this nest."));
            return;
        }

        String eggId = available.get(ThreadLocalRandom.current().nextInt(available.size()));
        ItemStack egg = plugin.items().stacks(eggId, 1).get(0);
        if (!event.getPlayer().getInventory().addItem(egg).isEmpty()) {
            event.getPlayer().sendMessage(Component.text("Free one inventory slot before collecting this egg."));
            return;
        }

        long cooldownMillis = Math.max(60L,
                plugin.getConfig().getLong(configPath + ".cooldown-seconds", 3600L)) * 1000L;
        barrel.getPersistentDataContainer().set(readyAtKey, PersistentDataType.LONG, now + cooldownMillis);
        barrel.update(true, false);
        event.getPlayer().sendMessage(Component.text("You collected a " + eggId.replace('_', ' ') + ". Take it to an Egg Incubator."));
    }
}
