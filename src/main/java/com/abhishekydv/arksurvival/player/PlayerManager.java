package com.abhishekydv.arksurvival.player;

import com.abhishekydv.arksurvival.core.MinecraftARK;
import com.abhishekydv.arksurvival.database.ProfileStore;
import com.abhishekydv.arksurvival.stats.Stat;
import com.destroystokyo.paper.event.player.PlayerConnectionCloseEvent;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.player.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;

public final class PlayerManager implements Listener {
    private final MinecraftARK plugin;
    private final ProfileStore store;
    private final Map<UUID, PlayerProfile> pending = new ConcurrentHashMap<>();
    private final Map<UUID, PlayerProfile> online = new HashMap<>();

    public PlayerManager(MinecraftARK plugin, ProfileStore store) {
        this.plugin = plugin;
        this.store = store;
    }

    public PlayerProfile get(Player p) { return online.get(p.getUniqueId()); }

    public double value(Player p, Stat s) {
        return plugin.settings().stats().get(s).value(get(p).points(s));
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void preLogin(AsyncPlayerPreLoginEvent e) {
        if (e.getLoginResult() != AsyncPlayerPreLoginEvent.Result.ALLOWED) return;
        try {
            pending.put(e.getUniqueId(), store.load(e.getUniqueId()).get(10, TimeUnit.SECONDS));
        } catch (Exception ex) {
            plugin.getLogger().log(Level.SEVERE, "Could not load " + e.getUniqueId(), ex);
            e.disallow(AsyncPlayerPreLoginEvent.Result.KICK_OTHER,
                    net.kyori.adventure.text.Component.text("Your ARK data could not be loaded. Contact an admin."));
        }
    }

    @EventHandler
    public void closed(PlayerConnectionCloseEvent e) { pending.remove(e.getPlayerUniqueId()); }

    @EventHandler(priority = EventPriority.LOWEST)
    public void join(PlayerJoinEvent e) {
        PlayerProfile profile = pending.remove(e.getPlayer().getUniqueId());
        if (profile == null) {
            e.getPlayer().kick(net.kyori.adventure.text.Component.text("ARK data missing, please rejoin."));
            return;
        }
        add(e.getPlayer(), profile);
    }

    /** For players already online when the plugin is enabled. */
    public void loadOnline(Player p) {
        try {
            add(p, store.load(p.getUniqueId()).get(10, TimeUnit.SECONDS));
        } catch (Exception ex) {
            plugin.getLogger().log(Level.SEVERE, "Could not load " + p.getName(), ex);
            p.kick(net.kyori.adventure.text.Component.text("Your ARK data could not be loaded."));
        }
    }

    private void add(Player p, PlayerProfile profile) {
        online.put(p.getUniqueId(), profile);
        apply(p);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void quit(PlayerQuitEvent e) {
        Player p = e.getPlayer();
        PlayerProfile profile = online.remove(p.getUniqueId());
        if (profile == null) return;
        store.save(p.getUniqueId(), profile);
        p.setWalkSpeed(0.2f);
    }

    @EventHandler
    public void respawn(PlayerRespawnEvent e) {
        PlayerProfile profile = get(e.getPlayer());
        if (profile == null) return;
        profile.water = 100;
        profile.stamina = value(e.getPlayer(), Stat.STAMINA);
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (e.getPlayer().isOnline()) apply(e.getPlayer());
        });
    }

    @EventHandler(ignoreCancelled = true)
    public void melee(EntityDamageByEntityEvent e) {
        if (e.getDamager() instanceof Player p && get(p) != null
                && e.getCause() == org.bukkit.event.entity.EntityDamageEvent.DamageCause.ENTITY_ATTACK)
            e.setDamage(e.getDamage() * value(p, Stat.MELEE) / 100);
    }

    /** Pushes stats that map onto vanilla attributes. */
    public void apply(Player p) {
        AttributeInstance hp = p.getAttribute(Attribute.MAX_HEALTH);
        if (hp != null) hp.setBaseValue(value(p, Stat.HEALTH));
        p.setMaximumAir((int) (value(p, Stat.OXYGEN) * 3)); // 100 oxygen = vanilla 300 ticks
        PlayerProfile profile = get(p);
        profile.stamina = Math.min(profile.stamina, value(p, Stat.STAMINA));
    }

    public void saveAll() { online.forEach(store::save); }

    public void shutdown() {
        saveAll();
        for (Player p : plugin.getServer().getOnlinePlayers()) if (get(p) != null) p.setWalkSpeed(0.2f); // keep max health so it survives restarts
        online.clear();
        store.close();
    }
}
