package com.abhishekydv.arksurvival.leveling;

/** XP needed to go from a level to the next. Custom curve, not official ARK values. */
public record LevelCurve(int cap, double base, double growth,
                         int statPointsPerLevel, int engramPointsPerLevel) {
    public LevelCurve {
        if (cap < 1 || cap > 1000 || !(base >= 1) || !(growth >= 1) || growth > 2
                || statPointsPerLevel < 0 || engramPointsPerLevel < 0)
            throw new IllegalArgumentException("invalid leveling values");
    }
    public long required(int level) {
        return (long) Math.min(1e15, Math.ceil(base * Math.pow(growth, level - 1)));
    }
}
