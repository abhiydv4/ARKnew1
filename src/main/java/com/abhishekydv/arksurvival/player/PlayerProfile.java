package com.abhishekydv.arksurvival.player;

import com.abhishekydv.arksurvival.engrams.Engram;
import com.abhishekydv.arksurvival.leveling.LevelCurve;
import com.abhishekydv.arksurvival.stats.Stat;
import com.abhishekydv.arksurvival.stats.StatRule;
import java.util.*;

/** One player's state. Only touched on the main thread once loaded. */
public final class PlayerProfile {
    public int level = 1;
    public long xp;
    public int statPoints;
    public int engramPoints;
    public double water = 100;
    public double stamina = 100;
    public boolean hud = true;
    public final Map<Stat, Integer> allocated = new EnumMap<>(Stat.class);
    public final Set<String> engrams = new HashSet<>();

    public int points(Stat s) { return allocated.getOrDefault(s, 0); }

    /** Returns the number of levels gained. */
    public int addXp(long amount, LevelCurve c) {
        if (amount <= 0 || level >= c.cap()) return 0;
        xp += Math.min(amount, 1_000_000_000_000L);
        int gained = 0;
        while (level < c.cap() && xp >= c.required(level)) {
            xp -= c.required(level);
            level++;
            gained++;
            statPoints += c.statPointsPerLevel();
            engramPoints += c.engramPointsPerLevel();
        }
        if (level >= c.cap()) xp = 0;
        return gained;
    }

    public boolean allocate(Stat s, StatRule rule) {
        if (statPoints < 1 || !rule.canIncrease(points(s))) return false;
        allocated.merge(s, 1, Integer::sum);
        statPoints--;
        return true;
    }

    public enum Unlock { OK, ALREADY, LEVEL, POINTS, PREREQUISITE }

    public Unlock unlock(Engram e) {
        if (engrams.contains(e.id())) return Unlock.ALREADY;
        if (level < e.level()) return Unlock.LEVEL;
        if (!engrams.containsAll(e.requires())) return Unlock.PREREQUISITE;
        if (engramPoints < e.cost()) return Unlock.POINTS;
        engramPoints -= e.cost();
        engrams.add(e.id());
        return Unlock.OK;
    }
}
