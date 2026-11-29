package com.abhishekydv.arksurvival.core;

import com.abhishekydv.arksurvival.engrams.Engram;
import com.abhishekydv.arksurvival.leveling.LevelCurve;
import com.abhishekydv.arksurvival.stats.Stat;
import com.abhishekydv.arksurvival.stats.StatRule;
import org.bukkit.Material;
import org.bukkit.entity.EntityType;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.*;

public record Settings(Map<Stat, StatRule> stats, LevelCurve curve, Survival survival,
                       Map<String, Item> items, Map<Material, List<Drop>> drops,
                       Map<String, Recipe> recipes, Map<String, Engram> engrams,
                       Map<String, Creature> creatures, YamlConfiguration messages,
                       long gatherXp, double vanillaWeight, int hudTicks) {
    public record Item(String id, String name, String description, Material material,
                       double weight, int stackSize, String rarity, String category) {}
    public record Drop(String item, int amount, double chance) {}
    public record Recipe(String id, String engram, String output, int amount,
                         Map<String, Integer> ingredients, Material station, int seconds) {}
    public record Creature(String id, String name, EntityType entityType, double baseHealth, int maxLevel, String tamingMethod) {}
    public record Survival(double waterDrain, double dehydrationDamage, double drinkAmount,
                           double sprintCost, double staminaRegen, double slowFrom,
                           boolean vanillaHunger) {}

    private static final List<String> FILES = List.of("config.yml", "messages.yml", "stats.yml",
            "leveling.yml", "survival.yml", "items.yml", "resources.yml", "recipes.yml",
            "engrams.yml", "creatures.yml", "hud.yml");

    public static Settings load(JavaPlugin plugin) throws Exception {
        Map<String, YamlConfiguration> y = new HashMap<>();
        for (String f : FILES) {
            File file = new File(plugin.getDataFolder(), f);
            if (!file.exists()) plugin.saveResource(f, false);
            if (f.equals("config.yml")) migrateLegacyConfig(file);
            if (f.equals("items.yml")) migrateLegacyItemMaterials(file);
            if (f.equals("creatures.yml")) migrateLegacyCreatureHealth(file);
            YamlConfiguration c = new YamlConfiguration();
            c.load(file);
            y.put(f, c);
        }

        Map<Stat, StatRule> stats = new EnumMap<>(Stat.class);
        for (Stat s : Stat.values()) {
            String p = s.key();
            YamlConfiguration c = y.get("stats.yml");
            try {
                stats.put(s, new StatRule(num(c, p + ".base"), num(c, p + ".per-point"), num(c, p + ".max")));
            } catch (IllegalArgumentException e) {
                throw bad("stats.yml " + p + ": " + e.getMessage());
            }
        }
        require(stats.get(Stat.HEALTH).max() <= 1024, "health.max must be <= 1024");
        require(stats.get(Stat.SPEED).max() <= 500, "speed.max must be <= 500 (percent)");

        YamlConfiguration l = y.get("leveling.yml");
        LevelCurve curve = new LevelCurve((int) num(l, "level-cap"), num(l, "xp-base"), num(l, "xp-growth"),
                (int) num(l, "stat-points-per-level"), (int) num(l, "engram-points-per-level"));

        YamlConfiguration s = y.get("survival.yml");
        Survival survival = new Survival(positive(s, "water-drain-per-second"), positive(s, "dehydration-damage"),
                positive(s, "drink-restore"), positive(s, "sprint-stamina-per-second"),
                positive(s, "stamina-regen-per-second"), num(s, "overweight-slow-from"),
                s.getBoolean("vanilla-hunger", true));
        require(survival.slowFrom() >= 0 && survival.slowFrom() < 1, "overweight-slow-from must be in [0,1)");

        Map<String, Item> items = new LinkedHashMap<>();
        ConfigurationSection is = section(y.get("items.yml"), "items");
        for (String id : is.getKeys(false)) {
            ConfigurationSection c = section(is, id);
            int stack = c.getInt("stack-size", 64);
            require(stack >= 1 && stack <= 99, id + ": stack-size must be 1-99");
            items.put(id, new Item(id, c.getString("name", id), c.getString("description", ""),
                    material(c.getString("material")), positive(c, "weight"), stack,
                    c.getString("rarity", "common"), c.getString("category", "resource")));
        }

        Map<Material, List<Drop>> drops = new EnumMap<>(Material.class);
        ConfigurationSection ds = section(y.get("resources.yml"), "blocks");
        for (String block : ds.getKeys(false)) {
            List<Drop> list = new ArrayList<>();
            for (Map<?, ?> m : ds.getMapList(block)) {
                String item = String.valueOf(m.get("item"));
                require(items.containsKey(item), "resources.yml: unknown item " + item);
                require(m.get("amount") instanceof Number && m.get("chance") instanceof Number,
                        "resources.yml " + block + ": amount and chance must be numbers");
                int amount = ((Number) m.get("amount")).intValue();
                double chance = ((Number) m.get("chance")).doubleValue();
                require(amount >= 1 && amount <= 64 && chance > 0 && chance <= 1, "resources.yml: bad drop in " + block);
                list.add(new Drop(item, amount, chance));
            }
            drops.put(material(block), List.copyOf(list));
        }

        Map<String, Engram> engrams = new LinkedHashMap<>();
        ConfigurationSection es = section(y.get("engrams.yml"), "engrams");
        for (String id : es.getKeys(false)) {
            ConfigurationSection c = section(es, id);
            int level = c.getInt("level", 1), cost = c.getInt("cost", 0);
            require(level >= 1 && cost >= 0, "engram " + id + ": bad level or cost");
            engrams.put(id, new Engram(id, level, cost, c.getStringList("requires")));
        }
        for (Engram e : engrams.values())
            require(engrams.keySet().containsAll(e.requires()), "engram " + e.id() + ": unknown prerequisite");

        Map<String, Recipe> recipes = new LinkedHashMap<>();
        ConfigurationSection rs = section(y.get("recipes.yml"), "recipes");
        for (String id : rs.getKeys(false)) {
            ConfigurationSection c = section(rs, id);
            String engram = c.getString("engram"), output = c.getString("output");
            require(engram == null || engram.isBlank() || engram.equalsIgnoreCase("none") || engrams.containsKey(engram),
                    "recipe " + id + ": unknown engram");
            if (engram != null && engram.equalsIgnoreCase("none")) engram = null;
            require(items.containsKey(output), "recipe " + id + ": unknown output");
            Map<String, Integer> in = new LinkedHashMap<>();
            ConfigurationSection ing = section(c, "ingredients");
            for (String k : ing.getKeys(false)) {
                require(items.containsKey(k) && ing.getInt(k) > 0, "recipe " + id + ": bad ingredient " + k);
                in.put(k, ing.getInt(k));
            }
            int amount = c.getInt("amount", 1), seconds = c.getInt("seconds", 0);
            require(!in.isEmpty() && amount >= 1 && amount <= 640 && seconds >= 0 && seconds <= 3600,
                    "recipe " + id + ": bad amount, time or ingredients");
            String station = c.getString("station");
            recipes.put(id, new Recipe(id, engram, output, amount, in,
                    station == null ? null : material(station), seconds));
        }

        Map<String, Creature> creatures = new LinkedHashMap<>();
        ConfigurationSection cs = section(y.get("creatures.yml"), "creatures");
        for (String id : cs.getKeys(false)) {
            ConfigurationSection c = section(cs, id);
            EntityType type;
            try { type = EntityType.valueOf(c.getString("entity-type", "").toUpperCase(Locale.ROOT)); }
            catch (IllegalArgumentException ex) { throw bad("creature " + id + ": unknown entity-type"); }
            require(type.isAlive() && type != EntityType.PLAYER, "creature " + id + ": entity-type must be a living non-player entity");
            double health = positive(c, "base-health");
            int maxLevel = c.getInt("max-level", 150);
            require(health >= 1 && health <= 1024 && maxLevel >= 1 && maxLevel <= 150,
                    "creature " + id + ": base-health 1-1024 and max-level 1-150 required");
            // Validate species taming metadata while preserving legacy tameable: true/false configs.
            String method = c.getString("taming-method", c.getBoolean("tameable", true) ? "KNOCKOUT" : "SPECIAL").toUpperCase(Locale.ROOT);
            require(Set.of("KNOCKOUT", "PASSIVE", "EGG_RAISE", "SPECIAL", "BOSS").contains(method),
                    "creature " + id + ": taming-method must be KNOCKOUT, PASSIVE, EGG_RAISE, SPECIAL or BOSS");
            creatures.put(id, new Creature(id, c.getString("name", id), type, health, maxLevel, method));
        }

        long gatherXp = y.get("config.yml").getLong("gather-xp", 2);
        double vanillaWeight = positive(y.get("config.yml"), "vanilla-item-weight");
        int ticks = y.get("hud.yml").getInt("update-ticks", 20);
        require(gatherXp >= 0 && ticks >= 5 && ticks <= 200, "gather-xp >= 0 and hud update-ticks 5-200");

        return new Settings(stats, curve, survival, items, drops, recipes, engrams, creatures,
                y.get("messages.yml"), gatherXp, vanillaWeight, ticks);
    }

    public String message(String key) { return messages.getString(key, "Missing message: " + key); }
    private static IllegalArgumentException bad(String m) { return new IllegalArgumentException(m); }
    private static void require(boolean ok, String m) { if (!ok) throw bad(m); }
    private static double num(ConfigurationSection c, String path) {
        Object o = c.get(path);
        if (!(o instanceof Number n) || !Double.isFinite(n.doubleValue())) throw bad(path + " must be a number");
        return n.doubleValue();
    }
    private static double positive(ConfigurationSection c, String path) {
        double v = num(c, path);
        require(v >= 0, path + " must not be negative");
        return v;
    }
    private static ConfigurationSection section(ConfigurationSection c, String path) {
        ConfigurationSection s = c.getConfigurationSection(path);
        if (s == null) throw bad("missing section " + path);
        return s;
    }
    private static void migrateLegacyConfig(File file) throws IOException {
        String yaml = Files.readString(file.toPath(), StandardCharsets.UTF_8);
        // Older builds shipped the Rock Drake juvenile food twice. Keep the correct
        // Nameless Venom entry and remove the obsolete raw-meat duplicate.
        String migrated = yaml.replaceAll("(?m)^    rock_drake: \\[raw_meat\\]\\R", "");
        if (!migrated.equals(yaml)) Files.writeString(file.toPath(), migrated, StandardCharsets.UTF_8);
    }


    private static void migrateLegacyCreatureHealth(File file) throws IOException {
        String yaml = Files.readString(file.toPath(), StandardCharsets.UTF_8);
        // CreatureManager clamps effective health to 1024. Normalize older
        // configs that contain higher prototype values before strict validation.
        String migrated = yaml.replaceAll("(?m)^(\\s*base-health:\\s*)(?:102[5-9]|10[3-9]\\d|1[1-9]\\d{2,}|[2-9]\\d{3,})(\\s*)$",
                "${1}1024${2}");
        if (!migrated.equals(yaml)) Files.writeString(file.toPath(), migrated, StandardCharsets.UTF_8);
    }

    private static void migrateLegacyItemMaterials(File file) throws IOException {
        String yaml = Files.readString(file.toPath(), StandardCharsets.UTF_8);
        String migrated = yaml.replace("material: RAW_BEEF", "material: BEEF")
                .replace("material: RAW_PORKCHOP", "material: PORKCHOP");
        if (!migrated.equals(yaml)) Files.writeString(file.toPath(), migrated, StandardCharsets.UTF_8);
    }

    private static Material material(String name) {
        // Accept legacy names from already-installed server configuration files.
        if (name != null) {
            name = switch (name.toUpperCase(Locale.ROOT)) {
                case "RAW_BEEF" -> "BEEF";
                case "RAW_PORKCHOP" -> "PORKCHOP";
                default -> name;
            };
        }
        Material m = name == null ? null : Material.matchMaterial(name);
        if (m == null) throw bad("unknown material " + name);
        return m;
    }
}
