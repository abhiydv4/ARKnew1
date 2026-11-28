package com.abhishekydv.arksurvival.weight;

public final class WeightRules {
    private WeightRules() {}

    /** Walk speed multiplier: 1 up to slowFrom, falling to 0 at 100% load. */
    public static double speedFactor(double carried, double capacity, double slowFrom) {
        double load = carried / capacity;
        if (load <= slowFrom) return 1;
        if (load >= 1) return 0;
        return (1 - load) / (1 - slowFrom);
    }
}
