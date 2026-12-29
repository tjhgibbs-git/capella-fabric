package io.github.tjhgibbs.capella.core.small;

/**
 * The shape of a medieval hull, laid down as a shipwright would: every height has its own waterline, a smooth curve
 * from the sternpost out to the greatest beam and in again to the stem, and the ends and the width of those curves
 * change gently from keel to deck. So she is round in all three directions: flat-floored and full amidships, hollow
 * under the quarters where the planking runs in to the sternpost, bluff at the shoulders of the bow, with a stem that
 * sweeps up and forward. Shared by the ships and by the hulls on a building slip. Frame: x from the transom (0) to
 * the stem ({@code length - 1}), z = 0 the centreline, y = {@code -draught} the lowest strake.
 */
final class HullLines {
    /** Families of hull. */
    enum Form {
        /** Carracks and whatever lies on a slip: a curved stem, a flat transom above a hollow run. */
        ROUND(0.17, 2.1, 0.035, 0.66, 0.36, 2.7, 0.60),
        /** Straight raking posts at both ends, and bulging sides between them. */
        COG(0.17, 1.0, 0.10, 0.50, 0.30, 2.5, 0.62),
        /** Finer ends and a long run. */
        LEAN(0.20, 1.7, 0.05, 0.56, 0.22, 2.1, 0.72),
        /** An open boat, sharp at both ends. */
        BOAT(0.16, 1.5, 0.12, 0.30, 0.50, 2.2, 0.66);

        final double rakeFore, stemCurve, rakeAft, transom, floor, bluff, shoulder;

        Form(double rakeFore, double stemCurve, double rakeAft, double transom, double floor, double bluff, double shoulder) {
            this.rakeFore = rakeFore;
            this.stemCurve = stemCurve;
            this.rakeAft = rakeAft;
            this.transom = transom;
            this.floor = floor;
            this.bluff = bluff;
            this.shoulder = shoulder;
        }
    }

    final int length, beam, draught, freeboard;
    private final Form form;

    /**
     * @param beam      greatest outside width, odd
     * @param draught   blocks of hull below y = 0
     * @param freeboard level of the weather deck amidships: its planks are the blocks at {@code freeboard - 1}
     */
    HullLines(int length, int beam, int draught, int freeboard) {
        this(length, beam, draught, freeboard, Form.ROUND);
    }

    HullLines(int length, int beam, int draught, int freeboard, Form form) {
        this.length = length;
        this.beam = beam | 1;
        this.draught = draught;
        this.freeboard = freeboard;
        this.form = form;
    }

    /** How far the sheer lifts above its lowest point at {@code x}. */
    int sheer(int x) {
        return (int) Math.round(lift(x));
    }

    /** The sheer before it is rounded to blocks. It is lowest a little abaft the middle and lifts most at the bow. */
    double lift(double x) {
        double t = Math.max(0, Math.min(1, x / (length - 1.0))) - 0.46;
        double e = t < 0 ? -t / 0.46 * 0.94 : t / 0.54;
        return (1.2 + length / 28.0) * (form == Form.COG ? 0.4 : 1) * Math.pow(e, 2.1);
    }

    /** 0 at the keel, 1 at the weather deck and all above it. */
    private double rise(int y) {
        return Math.max(0, Math.min(1, (y + draught) / Math.max(1.0, draught + freeboard - 1.0)));
    }

    /** Where the stem stands at this height; the last x of the hull is this, rounded down. */
    double stem(int y) {
        return length - 1 - form.rakeFore * length * Math.pow(1 - rise(y), form.stemCurve);
    }

    /** Where the sternpost stands at this height. */
    double sternpost(int y) {
        return form.rakeAft * length * (1 - rise(y));
    }

    /**
     * Outermost z of the hull's skin at this station and height: the hull fills {@code -half..half}. Negative where
     * there is no hull. Above the deck line it keeps the deck's width, for bulwarks and castles to stand on.
     */
    int half(int x, int y) {
        if (y < -draught) return -1;
        double fore = stem(y), aft = sternpost(y);
        if (x < Math.round(aft) || x > Math.round(fore)) return -1;
        double u = rise(y), full = (beam - 1) / 2.0;
        // Amidships: a flat floor, a round bilge, and the greatest beam a little below the deck.
        double bilge = Math.min(1, (u + 0.05) / 0.72);
        double section = form.floor + (1 - form.floor) * Math.pow(1 - Math.pow(1 - bilge, 2.3), 1 / 2.3);
        double wide = full * section;
        if (full >= 8 && u > 0.93) wide -= 0.8;
        double s = Math.max(0, Math.min(1, (x - aft) / (fore - aft))), plan = 1;
        if (s > 0.56) {
            double e = (s - 0.56) / 0.44;
            plan = Math.pow(1 - Math.pow(e, 1.5 + (form.bluff - 1.5) * u), 1.15 + (form.shoulder - 1.15) * u);
        } else if (s < 0.44) {
            double r = (0.44 - s) / 0.44, open = Math.max(0, Math.min(1, (u - 0.25) / 0.6));
            open = open * open * (3 - 2 * open);
            plan = 1 - (1 - form.transom * open) * Math.pow(r, 1.35 + 0.75 * u);
        }
        return (int) Math.round(wide * plan);
    }
}
