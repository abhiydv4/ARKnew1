package com.abhishekydv.arksurvival.stats;

import java.util.Locale;
import java.util.Optional;

public enum Stat {
    HEALTH, STAMINA, OXYGEN, FOOD, WATER, WEIGHT, MELEE, SPEED, CRAFTING;

    public String key() { return name().toLowerCase(Locale.ROOT); }

    public static Optional<Stat> parse(String s) {
        for (Stat v : values()) if (v.key().equalsIgnoreCase(s)) return Optional.of(v);
        return Optional.empty();
    }
}
