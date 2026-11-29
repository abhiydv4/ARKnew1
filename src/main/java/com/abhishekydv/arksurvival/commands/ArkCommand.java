package com.abhishekydv.arksurvival.commands;

import com.abhishekydv.arksurvival.core.MinecraftARK;
import com.abhishekydv.arksurvival.player.PlayerProfile;
import com.abhishekydv.arksurvival.stats.Stat;
import net.kyori.adventure.text.Component;
import org.bukkit.command.*;
import org.bukkit.entity.Player;
import java.util.*;
import java.util.stream.Stream;

public final class ArkCommand implements TabExecutor {
    private static final List<String> OPEN = List.of("help", "version", "menu", "stats", "upgrade", "engrams",
            "learn", "recipes", "craft", "hud", "follow", "stay", "inventory", "tribe");
    private static final Map<String, String> ADMIN = Map.of("reload", "reload", "give", "give",
            "level", "level", "xp", "level", "setstat", "admin", "debug", "debug", "spawn", "spawn", "drop", "debug");


    private final MinecraftARK plugin;
    private final com.abhishekydv.arksurvival.ui.ArkMenu menu;

    public ArkCommand(MinecraftARK plugin, com.abhishekydv.arksurvival.ui.ArkMenu menu) { this.plugin = plugin; this.menu = menu; }

    private boolean allowed(CommandSender s, String sub) {
        return OPEN.contains(sub) || s.hasPermission("minecraftark.admin")
                || s.hasPermission("minecraftark." + ADMIN.get(sub));
    }

    private static void say(CommandSender s, String text) { s.sendMessage(Component.text(text)); }

    @Override
    public boolean onCommand(CommandSender s, Command c, String label, String[] a) {
        String sub = a.length == 0 ? "help" : a[0].toLowerCase(Locale.ROOT);
        if (!OPEN.contains(sub) && !ADMIN.containsKey(sub)) { plugin.tell(s, "unknown-command"); return true; }
        if (!allowed(s, sub)) { plugin.tell(s, "no-permission"); return true; }
        switch (sub) {
            case "help" -> say(s, "/mark " + String.join(" | ", commands(s))
                    + "\\nupgrade <stat>, learn <engram>, craft <recipe>, give <player> <item> [amount]"
                    + "\\nlevel <player> <level>, xp <player> <amount>, setstat <player> <stat> <points>"
                    + "\\nfollow / stay - control your nearest tamed creature"
                    + "\\ntribe create <name> | invite <player> | accept | leave | info | kick <player>");
            case "version" -> say(s, "MinecraftARK " + plugin.getPluginMeta().getVersion());
            case "menu" -> { Player p = self(s); if (p != null) menu.openHome(p); }
            case "reload" -> plugin.tell(s, plugin.reload() ? "reloaded" : "reload-failed");
            case "debug" -> say(s, "online=" + plugin.getServer().getOnlinePlayers().size()
                    + " items=" + plugin.settings().items().size() + " recipes=" + plugin.settings().recipes().size());
            case "give", "level", "xp", "setstat" -> admin(s, sub, a);
            case "spawn" -> spawn(s, a);
            case "drop" -> {
                if (plugin.supplyDrops().spawnNow()) say(s, "Supply drop spawned successfully.");
                else say(s, "Could not find a safe supply drop location. Try again later.");
            }
            case "stats" -> {
                Player t = a.length > 1 && s.hasPermission("minecraftark.admin") ? target(s, a[1])
                        : self(s);
                if (t != null) stats(s, t);
            }
            default -> {
                Player p = self(s);
                if (p != null) player(p, sub, a);
            }
        }
        return true;
    }

    private Player self(CommandSender s) {
        if (s instanceof Player p && plugin.players().get(p) != null) return p;
        plugin.tell(s, "players-only");
        return null;
    }

    private Player target(CommandSender s, String name) {
        Player p = plugin.getServer().getPlayerExact(name);
        if (p == null || plugin.players().get(p) == null) { plugin.tell(s, "player-not-found", name); return null; }
        return p;
    }

    private void stats(CommandSender s, Player t) {
        PlayerProfile d = plugin.players().get(t);
        StringBuilder b = new StringBuilder(t.getName() + ": level " + d.level + ", stat points "
                + d.statPoints + ", engram points " + d.engramPoints);
        for (Stat st : Stat.values())
            b.append("\\n ").append(st.key()).append(": ").append(plugin.players().value(t, st))
                    .append(" (").append(d.points(st)).append(" pts)");
        say(s, b.toString());
    }

    private void player(Player p, String sub, String[] a) {
        PlayerProfile d = plugin.players().get(p);
        switch (sub) {
            case "hud" -> { d.hud = !d.hud; plugin.tell(p, d.hud ? "hud-on" : "hud-off"); }
            case "inventory" -> plugin.creatureInventories().openNearest(p);
            case "tribe" -> tribe(p, a);
            case "follow", "stay" -> {
                boolean follow = sub.equals("follow");
                if (plugin.taming().setFollowMode(p, follow))
                    say(p, follow ? "Your nearest tamed creature is now following you."
                            : "Your nearest tamed creature will stay here.");
                else say(p, "No owned ARK creature found within 16 blocks.");
            }
            case "engrams" -> plugin.settings().engrams().values().forEach(e -> say(p,
                    e.id() + " - level " + e.level() + ", cost " + e.cost()
                            + (d.engrams.contains(e.id()) ? " [learned]" : "")));
            case "recipes" -> plugin.settings().recipes().values().forEach(r -> say(p,
                    r.id() + " - " + r.ingredients() + (r.station() == null ? "" : " near " + r.station())));
            case "upgrade" -> {
                Optional<Stat> st = a.length < 2 ? Optional.empty() : Stat.parse(a[1]);
                if (st.isEmpty()) plugin.tell(p, "usage", "/mark upgrade <stat>");
                else if (d.allocate(st.get(), plugin.settings().stats().get(st.get()))) {
                    plugin.players().apply(p);
                    plugin.tell(p, "upgraded", st.get().key());
                } else plugin.tell(p, "cannot-upgrade");
            }
            case "learn" -> {
                var e = a.length < 2 ? null : plugin.settings().engrams().get(a[1]);
                if (e == null) plugin.tell(p, "usage", "/mark learn <engram>");
                else plugin.tell(p, "unlock-" + d.unlock(e).name().toLowerCase(Locale.ROOT), e.id());
            }
            case "craft" -> {
                if (a.length < 2) plugin.tell(p, "usage", "/mark craft <recipe>");
                else plugin.crafting().start(p, a[1]);
            }
            default -> { }
        }
    }

    private void tribe(Player player, String[] args) {
        if (args.length < 2) {
            say(player, "Usage: /mark tribe create <name> | invite <player> | accept | leave | info | kick <player> | transfer <player> | disband | chat <message>");
            return;
        }
        String action = args[1].toLowerCase(Locale.ROOT);
        String result;
        switch (action) {
            case "create" -> {
                if (args.length < 3) { say(player, "Usage: /mark tribe create <name>"); return; }
                result = plugin.tribes().create(player, args[2]);
            }
            case "invite" -> {
                if (args.length < 3) { say(player, "Usage: /mark tribe invite <player>"); return; }
                Player target = plugin.getServer().getPlayerExact(args[2]);
                if (target == null) { say(player, "That player must be online to receive an invitation."); return; }
                result = plugin.tribes().invite(player, target);
            }
            case "accept" -> result = plugin.tribes().accept(player);
            case "leave" -> result = plugin.tribes().leave(player);
            case "info" -> result = plugin.tribes().info(player);
            case "kick" -> {
                if (args.length < 3) { say(player, "Usage: /mark tribe kick <player>"); return; }
                result = plugin.tribes().kick(player, args[2]);
            }
            case "transfer" -> {
                if (args.length < 3) { say(player, "Usage: /mark tribe transfer <player>"); return; }
                result = plugin.tribes().transferLeadership(player, args[2]);
            }
            case "disband" -> result = plugin.tribes().disband(player);
            case "chat" -> {
                if (args.length < 3) { say(player, "Usage: /mark tribe chat <message>"); return; }
                result = plugin.tribes().chat(player, String.join(" ", Arrays.copyOfRange(args, 2, args.length)));
            }
            default -> { say(player, "Unknown tribe action. Use /mark tribe for help."); return; }
        }
        if (result != null) say(player, result);
    }

    private static Long number(String s) {
        try { return Long.parseLong(s); } catch (NumberFormatException e) { return null; }
    }

    private void spawn(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) { plugin.tell(sender, "players-only"); return; }
        if (args.length < 2 || args.length > 3) {
            plugin.tell(sender, "usage", "/mark spawn <creature> [level]");
            return;
        }
        int level = 1;
        if (args.length == 3) {
            try { level = Integer.parseInt(args[2]); }
            catch (NumberFormatException ex) { plugin.tell(sender, "invalid"); return; }
        }
        if (!plugin.creatures().spawn(player, args[1], level)) {
            plugin.tell(sender, "invalid");
            return;
        }
        say(sender, "Spawned " + args[1] + " at level " + level + ".");
    }

    private void admin(CommandSender s, String sub, String[] a) {
        int need = sub.equals("setstat") ? 4 : 3;
        if (a.length < need) { plugin.tell(s, "usage", "/mark help"); return; }
        Player t = target(s, a[1]);
        if (t == null) return;
        PlayerProfile d = plugin.players().get(t);
        if (sub.equals("give")) {
            Long n = a.length > 3 ? number(a[3]) : Long.valueOf(1);
            if (!plugin.settings().items().containsKey(a[2]) || n == null || n < 1 || n > 2304) {
                plugin.tell(s, "invalid");
                return;
            }
            plugin.items().give(t, a[2], n.intValue());
        } else if (sub.equals("setstat")) {
            Optional<Stat> st = Stat.parse(a[2]);
            Long n = number(a[3]);
            if (st.isEmpty() || n == null || n < 0 || n > 10_000) { plugin.tell(s, "invalid"); return; }
            d.allocated.put(st.get(), n.intValue());
            plugin.players().apply(t);
        } else {
            Long n = number(a[2]);
            if (n == null || n < 1) { plugin.tell(s, "invalid"); return; }
            if (sub.equals("xp")) plugin.addXp(t, n);
            else {
                if (n > plugin.settings().curve().cap()) { plugin.tell(s, "invalid"); return; }
                d.level = n.intValue(); // sets the level only; points are not granted or removed
                d.xp = 0;
            }
        }
        plugin.tell(s, "done");
    }

    private List<String> commands(CommandSender s) {
        return Stream.concat(OPEN.stream(), ADMIN.keySet().stream().sorted()).filter(x -> allowed(s, x)).toList();
    }

    @Override
    public List<String> onTabComplete(CommandSender s, Command c, String label, String[] a) {
        Collection<String> options = List.of();
        String sub = a[0].toLowerCase(Locale.ROOT);
        if (a.length == 1) options = commands(s);
        else if ((OPEN.contains(sub) || ADMIN.containsKey(sub)) && allowed(s, sub)) {
            if (a.length == 2) options = switch (sub) {
                case "upgrade" -> Arrays.stream(Stat.values()).map(Stat::key).toList();
                case "learn" -> plugin.settings().engrams().keySet();
                case "craft" -> plugin.settings().recipes().keySet();
                case "give", "level", "xp", "setstat" ->
                        plugin.getServer().getOnlinePlayers().stream().map(Player::getName).toList();
                case "spawn" -> plugin.settings().creatures().keySet();
                case "tribe" -> List.of("create", "invite", "accept", "leave", "info", "kick", "transfer", "disband", "chat");
                default -> List.<String>of();
            };
            else if (a.length == 3 && sub.equals("give")) options = plugin.settings().items().keySet();
            else if (a.length == 3 && sub.equals("setstat")) options = Arrays.stream(Stat.values()).map(Stat::key).toList();
            else if (a.length == 3 && sub.equals("tribe") && List.of("invite", "kick", "transfer").contains(a[1].toLowerCase(Locale.ROOT)))
                options = plugin.getServer().getOnlinePlayers().stream().map(Player::getName).toList();
        }
        String typed = a[a.length - 1].toLowerCase(Locale.ROOT);
        return options.stream().filter(o -> o.toLowerCase(Locale.ROOT).startsWith(typed)).toList();
    }
}
