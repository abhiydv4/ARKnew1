package com.abhishekydv.arksurvival.stats;

/** Value = base + perPoint * allocated points, capped at max. */
public record StatRule(double base, double perPoint, double max) {
    public StatRule {
        if (!Double.isFinite(base) || !Double.isFinite(perPoint) || !Double.isFinite(max)
                || base <= 0 || perPoint < 0 || max < base)
            throw new IllegalArgumentException("need base > 0, per-point >= 0, max >= base");
    }
    public double value(int points) { return Math.min(max, base + perPoint * points); }
    public boolean canIncrease(int points) { return perPoint > 0 && value(points) < max; }
}
