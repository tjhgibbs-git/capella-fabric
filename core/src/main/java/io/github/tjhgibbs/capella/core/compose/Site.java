package io.github.tjhgibbs.capella.core.compose;

import java.util.List;

/** The land and buildings a link crosses, as the pieces leave them rather than as they found them. */
record Site(List<Plot> plots, List<Way> ways) {
    static final Site EMPTY = new Site(List.of(), List.of());

    /**
     * What one piece did to its surroundings.
     *
     * @param natural  the ground before, over the rectangle from {@code x0, z0}
     * @param finished the ground after
     * @param box      the building's own bounds: x0, z0, x1, z1
     * @param roof     the highest block of the building in each column of its bounds
     */
    record Plot(int piece, int x0, int z0, int w, int l, Ground natural, int[] finished, int[] box, int[] roof) {
        boolean inside(int x, int z) {
            return x >= box[0] && z >= box[1] && x <= box[2] && z <= box[3];
        }

        boolean covers(int x, int z) {
            return x >= x0 && z >= z0 && x < x0 + w && z < z0 + l;
        }

        int ground(int x, int z) {
            return finished[(z - z0) * w + x - x0];
        }
    }

    /** Another link's line, which piers must not stand in. {@code half}: how far it reaches to each side. */
    record Way(double ax, double ay, double az, double bx, double by, double bz, double half) {
        /** The level walked on nearest this column, or NaN if the way does not pass within {@code room} of it. */
        double level(double x, double z, double room) {
            double dx = bx - ax, dz = bz - az, l = dx * dx + dz * dz, f = l == 0 ? 0 : Math.clamp(((x - ax) * dx + (z - az) * dz) / l, 0, 1);
            return Math.hypot(x - ax - dx * f, z - az - dz * f) > half + room ? Double.NaN : ay + (by - ay) * f;
        }
    }

    /** Whether a way passes here below {@code y}, in the open or only just under {@code land}. */
    boolean way(int x, int z, double y, int land) {
        for (Way w : ways) {
            double level = w.level(x, z, 0.5);
            if (level < y && land < level + 9) return true;
        }
        return false;
    }

    boolean inside(int x, int z) {
        for (Plot p : plots) if (p.inside(x, z)) return true;
        return false;
    }

    /** The highest building block in a column, or {@code Integer.MIN_VALUE}; the two buildings a link joins do not count. */
    int roof(int x, int z, int from, int to) {
        int top = Integer.MIN_VALUE;
        for (Plot p : plots) if (p.piece != from && p.piece != to && p.inside(x, z)) top = Math.max(top, p.roof[(z - p.box[1]) * (p.box[2] - p.box[0] + 1) + x - p.box[0]]);
        return top;
    }

    /** The same land with the pieces' yards, banks and cuts made. */
    Ground.Source over(Ground.Source source) {
        return (x0, z0, x1, z1) -> {
            Ground g = source.sample(x0, z0, x1, z1);
            Ground made = new Ground(x0, z0, x1, z1);
            made.copy(g);
            for (int z = z0; z <= z1; z++) for (int x = x0; x <= x1; x++) {
                int y = Integer.MIN_VALUE;
                for (Plot p : plots) if (p.covers(x, z) && p.ground(x, z) != p.natural.y(x, z)) y = Math.max(y, p.ground(x, z));
                if (y != Integer.MIN_VALUE) made.set(x, z, y, y, g.surface(x, z), g.soil(x, z), g.rock(x, z));
            }
            return made;
        };
    }
}
