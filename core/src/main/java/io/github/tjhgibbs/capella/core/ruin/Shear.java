package io.github.tjhgibbs.capella.core.ruin;

import io.github.tjhgibbs.capella.core.hash.Hash;
import io.github.tjhgibbs.capella.core.params.Params.Ruination;

/**
 * How a tower goes: one side is struck, the crown over it falls away, and the break climbs from there to the far side, which stands
 * highest. Given as the share of the tower's height left at each place, so walls and floors end on one slant and each floor
 * is a shelf standing further back than the one below.
 */
record Shear(double cx, double cz, double ex, double ez, double dx, double dz, double high, double low, double bend) {
    /**
     * @param worse 0 for a tower on its own; more for one that goes before its neighbour, less for the one that outlasts it
     */
    static Shear of(Ruination state, double seed, String key, double cx, double cz, double ex, double ez, double dx, double dz, double worse) {
        double a = Hash.hash(seed, "shear-high", key) - 0.5, b = Hash.hash(seed, "shear-low", key), high, low, bend;
        switch (state) {
            case BREACHED -> {
                high = 1.02;
                low = 0.38 - 0.16 * b - 0.12 * worse;
                bend = 1.15;
            }
            case RUINED -> {
                high = 0.92 + 0.14 * a - 0.30 * worse;
                low = 0.02;
                bend = 0.75;
            }
            case REMNANTS -> {
                high = 0.50 + 0.16 * a - 0.20 * worse;
                low = 0.02;
                bend = 0.5;
            }
            default -> {
                high = 1.2;
                low = 0.92 - 0.05 * b - 0.08 * worse;
                bend = 2.2;
            }
        }
        return new Shear(cx, cz, ex, ez, dx, dz, Math.max(low + 0.05, high), Math.max(0.02, low), bend);
    }

    /** -1 at the side left standing to 1 at the side that was struck. */
    double toward(double x, double z) {
        return Math.max(-1, Math.min(1, ((x - cx) / ex * dx + (z - cz) / ez * dz) / (Math.abs(dx) + Math.abs(dz))));
    }

    /** The share of the height left standing. A bend over 1 keeps the shoulders up and goes suddenly; under 1, most of it is low. */
    double share(double t) {
        double away = Math.min(1, (1 - t) / 1.8);
        return low + (high - low) * (bend >= 1 ? 1 - Math.pow(1 - away, 2 * bend) : Math.pow(away, 1 / bend));
    }
}
