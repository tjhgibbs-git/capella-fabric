package io.github.tjhgibbs.capella.core.small;

/**
 * The shape of a medieval hull: round-bellied, full in the bow, drawn in to a flat transom at the stern, with a deck
 * line (sheer) that lifts towards both ends. Shared by the ships and by the hulls on a building slip. Frame: x from the
 * transom (0) to the stem ({@code length - 1}), z = 0 the centreline, y = {@code -draught} the lowest strake.
 */
final class HullLines {
    final int length, beam, draught, freeboard;

    /**
     * @param beam      greatest outside width, odd
     * @param draught   blocks of hull below y = 0
     * @param freeboard level of the weather deck amidships: its planks are the blocks at {@code freeboard - 1}
     */
    HullLines(int length, int beam, int draught, int freeboard) {
        this.length = length;
        this.beam = beam | 1;
        this.draught = draught;
        this.freeboard = freeboard;
    }

    /** How far the sheer lifts above its lowest point at {@code x}. */
    int sheer(int x) {
        double t = x / (length - 1.0) * 2 - 0.9;
        return (int) Math.round(Math.max(0, t * t * Math.max(1, length / 28.0) - 0.15));
    }

    /**
     * Outermost z of the hull's skin at this station and height: the hull fills {@code -half..half}. Negative where
     * there is no hull. Above the deck line it keeps the deck's width, for bulwarks and castles to stand on.
     */
    int half(int x, int y) {
        if (x < 0 || x >= length || y < -draught) return -1;
        double t = x / (length - 1.0), full = (beam - 1) / 2.0;
        double u = Math.min(1, (y + draught + 0.6) / (draught + freeboard + 0.0));
        // The keel rises to the transom and sweeps up into the stem.
        double run = Math.max(0, 0.22 - t) / 0.22 * 0.55, entry = Math.max(0, t - 0.78) / 0.22;
        double floor = Math.max(run, entry * entry * 0.8);
        if (u < floor) return -1;
        double v = (u - floor) / Math.max(1e-6, 1 - floor);
        double plan = t < 0.3 ? 0.68 + 0.32 * Math.sin(t / 0.3 * Math.PI / 2) : t < 0.62 ? 1 : Math.sqrt(Math.max(0, 1 - Math.pow((t - 0.62) / 0.385, 2.4)));
        double section = Math.pow(v, 0.42);
        return (int) Math.round(full * plan * (0.12 + 0.88 * section));
    }
}
