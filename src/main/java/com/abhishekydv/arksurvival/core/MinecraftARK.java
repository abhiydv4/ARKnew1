package com.abhishekydv.arksurvival.core;

import com.abhishekydv.arksurvival.commands.ArkCommand;
import com.abhishekydv.arksurvival.creatures.CreatureManager;
import com.abhishekydv.arksurvival.creatures.CreatureAbilityManager;
import com.abhishekydv.arksurvival.creatures.TamingManager;
import com.abhishekydv.arksurvival.creatures.BreedingManager;
import com.abhishekydv.arksurvival.creatures.WyvernNestManager;
import com.abhishekydv.arksurvival.creatures.CreatureInventoryManager;
import com.abhishekydv.arksurvival.tribes.TribeManager;
import com.abhishekydv.arksurvival.world.SupplyDropManager;
import com.abhishekydv.arksurvival.world.CaveArtifactBossManager;
import com.abhishekydv.arksurvival.crafting.CraftingManager;
import com.abhishekydv.arksurvival.database.ProfileStore;
import com.abhishekydv.arksurvival.hud.HudTask;
import com.abhishekydv.arksurvival.items.ItemService;
import com.abhishekydv.arksurvival.player.PlayerManager;
import com.abhishekydv.arksurvival.resources.GatherListener;
import com.abhishekydv.arksurvival.survival.SurvivalTask;
import com.abhishekydv.arksurvival.ui.ArkMenu;
import net.kyori.adventure.text.Component;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.Listener;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;
import java.util.List;
import java.util.Objects;
import java.util.logging.Level;

public final class MinecraftARK extends JavaPlugin {
    private Settings settings;
    private PlayerManager players;
    private ItemService items;
    private CraftingManager crafting;
    private CreatureManager creatures;
    private TamingManager taming;
    private CreatureInventoryManager creatureInventories;
    private TribeManager tribes;
    private SupplyDropManager supplyDrops;
    private BukkitTask hudTask;

    @Override
    public void onEnable() {
        if (!reload()) {
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        items = new ItemService(this);
        players = new PlayerManager(this, new ProfileStore(getDataFolder().toPath().resolve("players"), getLogger()));
        crafting = new CraftingManager(this);
        creatures = new CreatureManager(this);
        taming = new TamingManager(this);
        CreatureAbilityManager abilities = new CreatureAbilityManager(this);
        BreedingManager breeding = new BreedingManager(this);
        WyvernNestManager wyvernNests = new WyvernNestManager(this);
        creatureInventories = new CreatureInventoryManager(this);
        tribes = new TribeManager(this);
        supplyDrops = new SupplyDropManager(this);
        CaveArtifactBossManager caveBosses = new CaveArtifactBossManager(this);
        SurvivalTask survival = new SurvivalTask(this);
        for (Listener l : List.of(items, players, crafting, survival, breeding, wyvernNests, taming, abilities, creatureInventories, supplyDrops, caveBosses, new GatherListener(this)))
            getServer().getPluginManager().registerEvents(l, this);
        ArkMenu menu = new ArkMenu(this);
        getServer().getPluginManager().registerEvents(menu, this);
        ArkCommand command = new ArkCommand(this, menu);
        var mark = Objects.requireNonNull(getCommand("mark"));
        mark.setExecutor(command);
        mark.setTabCompleter(command);
        getServer().getOnlinePlayers().forEach(players::loadOnline);
        getServer().getScheduler().runTaskTimer(this, survival, 20, 20);
        getServer().getScheduler().runTaskTimer(this, taming::tick, 20, 20);
        getServer().getScheduler().runTaskTimer(this, taming::tickFollow, 5, 5);
        getServer().getScheduler().runTaskTimer(this, taming::tickRiding, 1, 1);
        getServer().getScheduler().runTaskTimer(this, breeding::tickIncubation, 20, 20);
        getServer().getScheduler().runTaskTimer(this, breeding::tickGrowth, 20, 20);
        getServer().getScheduler().runTaskTimer(this, supplyDrops::tick, 20, 20);
        getServer().getScheduler().runTaskTimer(this, caveBosses::tick, 200, 200);
        getServer().getScheduler().runTaskTimer(this, players::saveAll, 6000, 6000);
        startHud();
    }

    @Override
    public void onDisable() {
        if (crafting != null) crafting.shutdown();
        if (players != null) players.shutdown();
    }

    /** Admin-only and rare, so the small config files are read on the main thread. */
    public boolean reload() {
        try {
            Settings next = Settings.load(this);
            // Keep JavaPlugin#getConfig() in sync with the YAML loaded by Settings.
            reloadConfig();
            // Refund active crafts while the old item definitions still exist.
            if (crafting != null) crafting.shutdown();
            settings = next;
        } catch (Exception e) {
            getLogger().log(Level.SEVERE, "Configuration error: " + e.getMessage(), e);
            return false;
        }
        if (players != null) {
            getServer().getOnlinePlayers().stream().filter(p -> players.get(p) != null).forEach(players::apply);
            startHud();
        }
        return true;
    }

    private void startHud() {
        if (hudTask != null) hudTask.cancel();
        hudTask = getServer().getScheduler().runTaskTimer(this, new HudTask(this), 20, settings.hudTicks());
    }

    public void addXp(Player p, long amount) {
        var profile = players.get(p);
        if (profile != null && profile.addXp(amount, settings.curve()) > 0)
            tell(p, "level-up", String.valueOf(profile.level));
    }

    public void tell(CommandSender s, String key, String... value) {
        s.sendMessage(Component.text(settings.message(key).replace("{value}", value.length > 0 ? value[0] : "")));
    }

    public Settings settings() { return settings; }
    public PlayerManager players() { return players; }
    public ItemService items() { return items; }
    public CraftingManager crafting() { return crafting; }
    public CreatureManager creatures() { return creatures; }
    public TamingManager taming() { return taming; }
    public CreatureInventoryManager creatureInventories() { return creatureInventories; }
    public TribeManager tribes() { return tribes; }
    public SupplyDropManager supplyDrops() { return supplyDrops; }
}
