package io.github.tjhgibbs.capella.core.small;

import io.github.tjhgibbs.capella.core.hash.Hash;
import io.github.tjhgibbs.capella.core.params.BuildingParams;
import io.github.tjhgibbs.capella.core.params.Params;
import io.github.tjhgibbs.capella.core.params.Params.CourtShape;
import io.github.tjhgibbs.capella.core.params.Params.Garth;
import io.github.tjhgibbs.capella.core.raster.Volume;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * A ring of covered walks round an open court: the classic cloister when square and one storey, and the same idea
 * on an octagon, a hexagon or a circle, stacked up to four floors. Walled outside and arcaded within, so it can
 * stand alone or be joined to other buildings on any side. Under a pitched roof there is a loft over the walks, as
 * the libraries over the cloisters of Lincoln and Salisbury were. {@link CourtyardFittings} furnishes it. +x runs east from the west door at the origin; the
 * floor is at y = -1.
 *
 * <p>Nothing here is drawn along lines. Every cell asks where it is ({@link Spot}: how far in from the outer
 * face, on which side, how far along it) and takes the block that belongs there, which is what lets one set of
 * rules serve every plan without gaps on the slanted sides.
 */
public final class Courtyard {
    /**
     * @param d     blocks in from the outer face; negative outside
     * @param u     along the side, from its middle
     * @param half  the side's half length on the arcade line
     * @param outer the same on the outer face
     * @param t     how thick a wall must be at this slant to have no gaps: 1 square-on, 1.41 at 45 degrees
     * @param grow  how much {@code u} shrinks per block here (round plans measure along the arcade)
     */
    record Spot(double d, int side, double u, double half, double outer, double nx, double nz, double t, double grow) {
        /** Whether {@code v} along the side falls in this cell. */
        boolean on(double v) {
            double r = t * grow / 2;
            return u - v >= -r - 1e-6 && u - v < r - 1e-6;
        }
    }

    private static final double EPS = 1e-6;
    private final BuildingParams p;
    final Mason m;
    final Style s;
    final double seed;
    private final CourtShape shape;
    final double hx, hz;
    final int cx, h, floors, walk, top;
    final boolean furnish, terrace;
    /** Where the flights climb, or -1 when the walks are too tight and ladders do. */
    private int stairX = -1;
    /** The second way up: a ladder on the west side, across the court from the stairs. */
    private int ladderZ = Integer.MIN_VALUE;
    /** Outward normals and distances of a polygon's sides, in order round. */
    private final double[] angle, reach;
    private final Map<Long, Spot> spots = new HashMap<>();
    private final Map<Integer, double[]> piers = new HashMap<>();

    private Courtyard(BuildingParams source) {
        p = source.copy();
        Params.clampSizes(p);
        shape = p.get(Params.COURT_SHAPE);
        // Odd both ways, so every side has a middle block.
        int halfX = (p.integer(Params.LENGTH) - 1) / 2, halfZ = (p.integer(Params.WIDTH) - 1) / 2;
        h = p.integer(Params.HEIGHT);
        floors = p.integer(Params.COURT_FLOORS);
        top = floors * h;
        terrace = p.get(Params.COURT_TOP) == Params.CourtTop.TERRACE;
        walk = Math.min(halfX, halfZ) >= 14 ? 5 : 3;
        // A hexagon much longer than it is wide would run out of west side to put the door in.
        if (shape == CourtShape.HEXAGON) halfX = (int) Math.min(halfX, (halfZ - walk - 3) / 0.577);
        hx = halfX;
        hz = halfZ;
        cx = halfX;
        furnish = p.bool(Params.FURNISHINGS);
        m = new Mason(p.seed());
        s = Style.of(p.get(Params.STONE));
        seed = p.seed();
        double k = Math.min(hx, hz), r2 = Math.sqrt(0.5);
        switch (shape) {
            case OCTAGON -> {
                double slant = (hx + hz) * r2 - k * (Math.sqrt(2) - 1);
                angle = new double[]{0, 45, 90, 135, 180, 225, 270, 315};
                reach = new double[]{hx, slant, hz, slant, hx, slant, hz, slant};
            }
            case HEXAGON -> {
                double slant = hz * Math.sin(Math.PI / 3);
                angle = new double[]{0, 60, 120, 180, 240, 300};
                reach = new double[]{hx, slant, slant, hx, slant, slant};
            }
            default -> {
                angle = new double[]{0, 90, 180, 270};
                reach = new double[]{hx, hz, hx, hz};
            }
        }
    }

    public static Volume build(BuildingParams p, int turns) {
        Courtyard c = new Courtyard(p);
        for (int x = -3; x <= 2 * c.hx + 3; x++) for (int z = (int) -c.hz - 3; z <= c.hz + 3; z++) c.column(x, z);
        if (c.terrace) c.parapets();
        else {
            c.roof();
            c.trusses();
            for (String side : new String[]{"west", "north", "east", "south"}) c.dormer(side);
        }
        c.westDoor();
        c.stairs();
        c.ladder();
        c.garth();
        if (c.furnish) new CourtyardFittings(c).furnish();
        c.looseLamps();
        return c.m.toVolume(turns);
    }

    /** Lamps whose vault a taller room has since taken the place of. */
    private void looseLamps() {
        for (int y = top + h; y > 0; y--) for (int x = 0; x <= 2 * hx; x++) for (int z = (int) -hz; z <= hz; z++)
            if (m.air(x, y + 1, z) && (m.is(x, y, z, "minecraft:iron_chain") || m.is(x, y, z, "minecraft:lantern") && "true".equals(m.get(x, y, z).prop("hanging")))) m.clear(x, y, z);
    }

    // ---- Plan ----------------------------------------------------------------------------------

    Spot spot(int x, int z) {
        return spots.computeIfAbsent((long) x << 32 | z & 0xFFFFFFFFL, k -> shape == CourtShape.ROUND ? round(x - cx, z) : polygon(x - cx, z));
    }

    private Spot polygon(double x, double z) {
        int side = 0;
        double d = Double.MAX_VALUE;
        for (int i = 0; i < angle.length; i++) {
            double a = Math.toRadians(angle[i]), e = reach[i] - x * Math.cos(a) - z * Math.sin(a);
            if (e < d - EPS) {
                d = e;
                side = i;
            }
        }
        double a = Math.toRadians(angle[side]), nx = Math.cos(a), nz = Math.sin(a), u = -x * nz + z * nx;
        double[] in = ends(side, walk + 1), out = ends(side, 0);
        double mid = (in[0] + in[1]) / 2;
        return new Spot(d + EPS, side, u - mid, (in[1] - in[0]) / 2, (out[1] - out[0]) / 2, nx, nz, Math.abs(nx) + Math.abs(nz), 1);
    }

    /** Where a side drawn in by {@code inset} meets its neighbours, along itself. */
    private double[] ends(int side, double inset) {
        double[] out = new double[2];
        for (int e = 0; e < 2; e++) {
            int o = Math.floorMod(side + (e == 0 ? -1 : 1), angle.length);
            double turn = Math.toRadians(angle[o] - angle[side]);
            out[e] = (reach[o] - inset - (reach[side] - inset) * Math.cos(turn)) / Math.sin(turn);
        }
        return out;
    }

    /** A circle, or two half circles joined by straight sides. The curve is taken as six sides that bend. */
    private Spot round(double x, double z) {
        double r = Math.min(hx, hz), ex = hx - r, ez = hz - r, line = r - walk - 1;
        double qx = Math.abs(x) <= ex ? 0 : x - Math.copySign(ex, x), qz = Math.abs(z) <= ez ? 0 : z - Math.copySign(ez, z);
        if (ex > 0 && qx == 0) return new Spot(r - Math.abs(z) + EPS, z > 0 ? 10 : 11, x, ex, ex, 0, z > 0 ? 1 : -1, 1, 1);
        if (ez > 0 && qz == 0) return new Spot(r - Math.abs(x) + EPS, x > 0 ? 12 : 13, z, ez, ez, x > 0 ? 1 : -1, 0, 1, 1);
        double dist = Math.hypot(qx, qz), deg = Math.toDegrees(Math.atan2(qz, qx));
        // Sixty-degree sectors centred on east and west, or on north and south where those ends are the round ones.
        double from = ez > 0 ? 90 : 0;
        int sector = (int) Math.floorMod(Math.round((deg - from) / 60), 6L);
        double off = Math.toRadians(deg - from - sector * 60.0);
        off = Math.atan2(Math.sin(off), Math.cos(off));
        double half = line * Math.PI / 6, nx = dist == 0 ? 1 : qx / dist, nz = dist == 0 ? 0 : qz / dist;
        return new Spot(r - dist + EPS, sector, off * line, half, half, nx, nz, Math.abs(nx) + Math.abs(nz), line / Math.max(1, dist));
    }

    private boolean arcade(Spot q) {
        return q.d >= walk + 1 && q.d < walk + 1 + q.t;
    }

    boolean inWalk(Spot q) {
        return q.d >= q.t && q.d < walk + 1;
    }

    /**
     * Pier places along half a side, from the middle out. A bay straddles the middle, so there is always a way
     * through there; the last pier is the corner.
     */
    double[] piers(Spot q) {
        return piers.computeIfAbsent(q.side, k -> {
            double end = Math.rint(q.half), open = Math.min(2, end);
            int n = Math.max(0, (int) Math.round((end - open) / 4.0));
            double[] out = new double[n + 1];
            for (int i = 0; i <= n; i++) out[i] = n == 0 ? end : Math.rint(open + i * (end - open) / n);
            return out;
        });
    }

    /** The pier in this cell counted from the middle, or -1. */
    private int pierAt(Spot q) {
        double[] ps = piers(q);
        for (int i = 0; i < ps.length; i++) if (q.on(ps[i]) || q.on(-ps[i])) return i;
        return Math.abs(q.u) > ps[ps.length - 1] ? ps.length - 1 : -1;
    }

    static String cardinal(double x, double z) {
        return Math.abs(x) >= Math.abs(z) - EPS ? x > 0 ? "east" : "west" : z > 0 ? "south" : "north";
    }

    static String inward(Spot q) {
        return cardinal(-q.nx, -q.nz);
    }

    static String outward(Spot q) {
        return cardinal(q.nx, q.nz);
    }

    private static String along(Spot q, double sign) {
        return cardinal(-q.nz * sign, q.nx * sign);
    }

    private void stone(Style.Mix mix, int x, int y, int z) {
        m.set(x, y, z, mix.block(seed, x, y, z, 0));
    }

    private void stair(Style.Mix mix, int x, int y, int z, String facing, boolean upsideDown) {
        m.stairs(x, y, z, mix.stairs(seed, x, y, z, 0), facing, upsideDown);
    }

    private void rail(int x, int y, int z) {
        m.set(x, y, z, s.trim.wall(seed, x, y, z, 0));
    }

    // ---- The ring ------------------------------------------------------------------------------

    private void column(int x, int z) {
        Spot q = spot(x, z);
        if (q.d >= walk + 1 + q.t || q.d < -q.t) return;
        if (q.d < 0) {
            buttress(q, x, z);
            return;
        }
        boolean wall = q.d < q.t, arcade = arcade(q);
        for (int f = 0; f <= floors; f++) {
            int y = f * h - 1;
            if (f > 0 && timber(f - 1) && !wall) {
                m.set(x, y, z, arcade ? s.timber : s.lining);
                continue;
            }
            boolean border = q.d < q.t + 1 || q.d >= walk;
            Style.Mix mix = wall ? f == 0 ? s.plinth : s.trim : arcade ? s.trim : border ? s.floorBorder
                    : Math.floorMod(x + z, 4) == 0 || Math.floorMod(x - z, 4) == 0 ? s.floorAccent : s.floorField;
            stone(mix, x, y, z);
        }
        for (int f = 0; f < floors; f++) {
            int y0 = f * h;
            if (wall) outerWall(q, x, y0, z, f);
            else if (arcade) arch(q, x, y0, z, f);
            else if (timber(f)) beams(q, x, y0, z);
            else vault(q, x, y0, z);
        }
    }

    /** The top gallery under a roof is carpenter's work: posts, braces and beams over the stone walks below. */
    private boolean timber(int floor) {
        return !terrace && floors > 1 && floor == floors - 1;
    }

    private void buttress(Spot q, int x, int z) {
        stone(s.plinth, x, -1, z);
        int pier = pierAt(q);
        double in = q.outer - Math.abs(q.u);
        boolean square = shape == CourtShape.SQUARE, corner = in <= (square ? 1.5 : 0.9);
        // On a slanting wall every step is an edge already; only the corners and the square-on sides are buttressed between.
        boolean on = corner || q.t < 1.05 && pier >= 0 && pier % 2 == 0 && in > 2.5;
        boolean door = west(q) && Math.abs(q.u) <= 2;
        if (!on || door) {
            if (!door) stair(s.plinth, x, 0, z, inward(q), false);
            return;
        }
        stone(s.plinth, x, 0, z);
        // Two stages: the corners stand broad below and slim down above.
        int end = corner && square && in > 0.6 ? Math.max(2, top / 2) : top - 2;
        for (int y = 1; y < end; y++) stone(y % h == h - 1 ? s.trim : s.wall, x, y, z);
        stair(s.trim, x, end, z, inward(q), false);
    }

    private void outerWall(Spot q, int x, int y0, int z, int floor) {
        double[] ps = piers(q);
        boolean light = Math.abs(q.u) < q.half && (q.on(0) && !(floor == 0 && west(q)));
        for (int k = 0; k + 1 < ps.length; k++) light |= q.on((ps[k] + ps[k + 1]) / 2) || q.on(-(ps[k] + ps[k + 1]) / 2);
        int head = h - 3;
        for (int y = 0; y < h - 1; y++) {
            if (light && y >= 2 && y <= head) m.set(x, y0 + y, z, s.glassPlain.block(seed, x, y0 + y, z, 0));
            else stone(y0 + y == 0 ? s.plinth : light && (y == 1 || y == head + 1) ? s.trim : s.wall, x, y0 + y, z);
        }
    }

    private boolean west(Spot q) {
        return q.nx < -0.999;
    }

    /** Pointed openings on slender shafts over a dwarf wall; on the ground floor the middle bay is a way through. */
    private void arch(Spot q, int x, int y0, int z, int floor) {
        double[] ps = piers(q);
        int pier = pierAt(q), head = h - 2;
        if (timber(floor)) {
            gallery(q, x, y0, z, pier);
            return;
        }
        if (pier >= 0) {
            boolean stout = pier % 2 == 0 || pier == ps.length - 1;
            for (int y = 0; y <= head; y++) {
                if (stout) stone(y == 0 && floor == 0 ? s.plinth : y == head - 1 ? s.trim : s.wall, x, y0 + y, z);
                else if (y == 0 || y == head) stone(s.trim, x, y0 + y, z);
                else rail(x, y0 + y, z);
            }
            return;
        }
        double a = Math.abs(q.u), lo = -ps[0], hi = ps[0];
        boolean middle = a < ps[0];
        for (int k = 0; k + 1 < ps.length; k++) if (a > ps[k] && a < ps[k + 1]) {
            lo = ps[k];
            hi = ps[k + 1];
        }
        // Three sorts of storey: dwarf walls and tracery below, colonnettes and a balustrade, then plain arches on a breastwork.
        boolean colonnettes = floor % 2 == 1;
        double v = middle ? q.u : a, sign = middle || q.u >= 0 ? 1 : -1;
        if (!middle || floor > 0) {
            if (!colonnettes) stone(s.trim, x, y0, z);
            else rail(x, y0, z);
        }
        if (hi - lo > 2.5) {
            if (v - lo < 1.5 * q.t) stair(s.trim, x, y0 + head, z, along(q, -sign), true);
            else if (hi - v < 1.5 * q.t) stair(s.trim, x, y0 + head, z, along(q, sign), true);
        }
        // Tracery: a mullion down the middle of a bay wide enough to divide.
        boolean tracery = hi - lo >= 4 && (colonnettes || floor == 0 && p.get(Params.TRACERY) != Params.Tracery.LANCET && h >= 6 && !middle);
        if (tracery && Math.abs(v - (lo + hi) / 2) < 0.5) {
            for (int y = 1; y < head; y++) rail(x, y0 + y, z);
        }
    }

    /** Oak posts and a rail, braced under the plate. */
    private void gallery(Spot q, int x, int y0, int z, int pier) {
        if (pier >= 0) {
            boolean stout = pier % 2 == 0 || pier == piers(q).length - 1;
            for (int y = 0; y <= h - 2; y++) m.set(x, y0 + y, z, stout ? s.timberLog : s.timberFence);
            return;
        }
        m.set(x, y0, z, s.timberFence);
        double near = nearestPier(q);
        if (Math.abs(near) < 1.5 * q.t) m.stairs(x, y0 + h - 2, z, s.timberStairs, along(q, -near), true);
    }

    /** From the nearest pier line to this cell, signed along the side. */
    double nearestPier(Spot q) {
        double best = 99;
        for (double v : piers(q)) for (int e = -1; e <= 1; e += 2) if (Math.abs(q.u - e * v) < Math.abs(best)) best = q.u - e * v;
        return best;
    }

    /** Whether this is the middle of a bay along its side, where windows and lamps go. */
    private boolean bayMiddle(Spot q, boolean everyOther) {
        double[] ps = piers(q);
        boolean on = q.on(0);
        for (int k = everyOther ? 1 : 0; k + 1 < ps.length; k += everyOther ? 2 : 1) {
            double c = Math.rint((ps[k] + ps[k + 1]) / 2);
            on |= q.on(c) || q.on(-c);
        }
        return on;
    }

    private boolean midWalk(Spot q) {
        return Math.abs(q.d - (walk + 1) / 2.0 - (q.t - 1) / 2) < 0.5;
    }

    /**
     * Groined bays: a transverse arch from each pier to the wall, the web springing from its feet and rising to the
     * crown along both axes, so that windows and arches stand clear in the lunettes. Lamps hang from every other crown.
     */
    private void vault(Spot q, int x, int y0, int z) {
        int crown = y0 + h - 1;
        boolean tall = h >= 7 && walk >= 5;
        // Steps in from the nearer side of the walk.
        boolean outer = q.d - q.t < walk + 1 - q.d;
        int in = (int) Math.floor((outer ? q.d - q.t : walk + 1 - q.d - 2 * EPS) + 0.01);
        String foot = outer ? outward(q) : inward(q);
        if (Math.abs(q.u) >= q.half + 0.6) {
            cornerVault(q, x, crown, z);
            return;
        }
        if (pierAt(q) >= 0) {
            stone(s.trim, x, crown, z);
            if (in == 0) {
                if (tall) stone(s.trim, x, crown - 1, z);
                stair(s.trim, x, tall ? crown - 2 : crown - 1, z, foot, true);
            } else if (in == 1 && tall) stair(s.trim, x, crown - 1, z, foot, true);
            return;
        }
        if (Math.abs(nearestPier(q)) < 1.5 * q.t && in <= (tall ? 1 : 0)) {
            if (tall && in == 0) stair(s.trim, x, crown - 1, z, foot, true);
            else m.slab(x, crown - 1, z, s.trim.slab(seed, x, crown - 1, z, 0), true);
        } else if (midWalk(q) && bayMiddle(q, piers(q).length > 3)) lamp(x, crown - 1, z);
    }

    /** Where two walks meet: on a square plan a groined bay of its own with a lamp at the boss. */
    private void cornerVault(Spot q, int x, int crown, int z) {
        if (q.t > 1.05 || shape != CourtShape.SQUARE) return;
        int a = (int) Math.floor(q.d) - 1, b = (int) Math.floor(hxz(x, z)) - 1;
        if (a < 0 || b < 0 || a >= walk || b >= walk) return;
        int ea = Math.min(a, walk - 1 - a), eb = Math.min(b, walk - 1 - b), mid = walk / 2;
        if (a == mid && b == mid) {
            stone(s.trim, x, crown, z);
            lamp(x, crown - 1, z);
        } else if (ea == 0 && eb == 0) stone(s.trim, x, crown - 1, z);
        else if (ea + eb == 1) m.slab(x, crown - 1, z, s.trim.slab(seed, x, crown - 1, z, 0), true);
        else if (ea == eb) stone(s.trim, x, crown, z);
    }

    /** On a square plan, the distance in from the further of the two faces that meet at the nearest corner. */
    private double hxz(int x, int z) {
        return Math.max(hx - Math.abs(x - cx), hz - Math.abs(z)) + EPS;
    }

    private void lamp(int x, int y, int z) {
        // In a tall walk it comes down on a chain to where it lights the floor.
        for (int drop = y % h - 5; y < top && drop > 0; drop--) m.set(x, y--, z, "minecraft:iron_chain", "axis", "y");
        m.set(x, y, z, "minecraft:lantern", "hanging", "true");
    }

    /** Tie beams on braces from post to wall. */
    private void beams(Spot q, int x, int y0, int z) {
        if (Math.abs(q.u) < q.half + 0.6 && pierAt(q) >= 0) {
            m.set(x, y0 + h - 1, z, s.timber);
            if (q.d < q.t + 1) m.stairs(x, y0 + h - 2, z, s.timberStairs, outward(q), true);
            else if (q.d >= walk) m.stairs(x, y0 + h - 2, z, s.timberStairs, inward(q), true);
        } else if (midWalk(q) && Math.abs(q.u) < q.half + 0.6 && bayMiddle(q, piers(q).length > 3)) lamp(x, y0 + h - 2, z);
    }

    // ---- Top -----------------------------------------------------------------------------------

    /** The roof's own height here over its eaves, which stand one block up the loft's walls; -1 off the roof. */
    int rise(int x, int z) {
        Spot q = spot(x, z);
        double last = walk + 1 + q.t;
        if (q.d < -1 || q.d >= last + 1) return -1;
        // The near half block keeps the ridge in one line on a slant, where cells fall between whole steps.
        return Math.max(0, (int) Math.floor(Math.min(q.d + 1, last - q.d + 2 * EPS) + 0.49));
    }

    /** The side a roof tile climbs towards, or null where nothing beside it stands higher. */
    private int[] climb(int x, int z) {
        int r = rise(x, z);
        Spot q = spot(x, z);
        // Try the way the slope runs first, then across it.
        boolean out = q.d + 1 < walk + 1 + q.t - q.d;
        double nx = out ? -q.nx : q.nx, nz = out ? -q.nz : q.nz;
        boolean xFirst = Math.abs(nx) >= Math.abs(nz) - EPS;
        int[][] tries = {xFirst ? new int[]{sign(nx), 0} : new int[]{0, sign(nz)}, xFirst ? new int[]{0, sign(nz)} : new int[]{sign(nx), 0}};
        for (int[] t : tries) if ((t[0] != 0 || t[1] != 0) && rise(x + t[0], z + t[1]) > r) return t;
        return null;
    }

    /** One pitched roof running round the ring. Each tile leans on whichever neighbour stands higher. */
    private void roof() {
        int base = top + 1;
        for (int x = -3; x <= 2 * hx + 3; x++) for (int z = (int) -hz - 3; z <= hz + 3; z++) {
            int r = rise(x, z);
            if (r < 0) continue;
            Spot q = spot(x, z);
            int y = base + r;
            boolean wall = q.d >= 0 && q.d < q.t;
            if (wall || arcade(q)) {
                for (int yy = top; yy < y; yy++) stone(yy > base ? s.roof : s.wall, x, yy, z);
                // A slit under the eaves at each bay, all the light the loft has but for its dormers.
                if (bayMiddle(q, false)) m.set(x, top, z, s.glassPlain.block(seed, x, top, z, 0));
            }
            int[] up = climb(x, z);
            if (up != null) stair(r == 0 ? s.ridge : s.roof, x, y, z, Mason.dir(up[0], up[1]), false);
            else {
                if (r > 0) stone(s.roof, x, y - 1, z);
                m.slab(x, y, z, (r == 0 ? s.ridge : r >= (walk + 3) / 2 ? s.ridge : s.roof).slab(seed, x, y, z, 0), false);
            }
            // A tile beside this one that leans some other way would leave a gap under it.
            int from = y;
            for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                int n = rise(x + d[0], z + d[1]);
                if (n < 0 || n >= r) continue;
                int[] c = climb(x + d[0], z + d[1]);
                if (c == null || c[0] != -d[0] || c[1] != -d[1] || n < r - 1) from = Math.min(from, base + n);
            }
            for (int yy = Math.max(top, from); yy < y; yy++) if (m.air(x, yy, z)) stone(s.roof, x, yy, z);
        }
    }

    /** Collars on braces at every pier line of the loft, a lamp under every other one. */
    private void trusses() {
        for (int x = 0; x <= 2 * hx; x++) for (int z = (int) -hz; z <= hz; z++) {
            Spot q = spot(x, z);
            if (!inWalk(q) || Math.abs(q.u) >= q.half + 0.6) continue;
            int pier = pierAt(q);
            int beam = top + 3;
            if (pier < 0 || top + 1 + rise(x, z) <= beam) continue;
            if (m.air(x, beam, z)) m.set(x, beam, z, s.timber);
            else if (m.air(x, beam - 1, z)) m.stairs(x, beam - 1, z, s.timberStairs, q.d - q.t < walk + 1 - q.d ? outward(q) : inward(q), true);
            if (pier % 2 == 1 && midWalk(q) && m.is(x, beam, z, s.timber) && m.air(x, beam - 1, z)) lamp(x, beam - 1, z);
        }
    }

    /** {x, z} of a place {@code in} blocks in from a side's outer face and {@code u} along it. */
    private int[] at(String side, int in, int u) {
        return switch (side) {
            case "west" -> new int[]{in, u};
            case "east" -> new int[]{2 * (int) hx - in, u};
            case "north" -> new int[]{cx + u, -(int) hz + in};
            default -> new int[]{cx + u, (int) hz - in};
        };
    }

    /** A gabled dormer over the way out to the garth, in the middle of each side that stands square to it. */
    private void dormer(String side) {
        int[] o = at(side, walk + 1, 0);
        Spot q = spot(o[0], o[1]);
        if (q.t > 1.05 || q.half < 4 || !arcade(q)) return;
        gable(side, walk + 1, -1);
    }

    /**
     * A gable five wide on the line {@code face}, its roof running back ({@code back} blocks a step) into the main one
     * at the same ridge height.
     */
    private void gable(String side, int face, int back) {
        int base = top + 1;
        int[] near = at(side, 0, 0), far = at(side, 1, 0);
        String in = Mason.dir(far[0] - near[0], far[1] - near[1]);
        boolean alongX = near[1] != far[1];
        for (int u = -2; u <= 2; u++) for (int k = -1; k <= (walk + 3) / 2; k++) {
            int d = face + back * k, y = base + 3 - Math.abs(u);
            int[] c = at(side, d, u);
            int main = rise(c[0], c[1]);
            if (k > 0 && main >= 0 && base + main >= y) continue;
            // Clear the main roof out of the dormer, down to the loft floor within.
            for (int yy = k > 0 ? top : base; yy <= base + walk; yy++) if (k != 0 || yy >= base) m.clear(c[0], yy, c[1]);
            if (Math.abs(u) == 2 && k > 0) for (int yy = top; yy < y; yy++) stone(s.wall, c[0], yy, c[1]);
            if (k == 0) for (int yy = top; yy < y; yy++) {
                boolean light = Math.abs(u) <= 1 && yy > top && yy < y - 1 + (u == 0 ? 0 : 1);
                if (light) m.set(c[0], yy, c[1], s.glassPlain.block(seed, c[0], yy, c[1], 0));
                else stone(yy == top ? s.trim : s.wall, c[0], yy, c[1]);
            }
            if (u == 0) {
                if (k == 0) stone(s.trim, c[0], y - 1, c[1]);
                else stone(s.roof, c[0], y - 1, c[1]);
                m.slab(c[0], y, c[1], s.ridge.slab(seed, c[0], y, c[1], 0), false);
            } else stair(s.roof, c[0], y, c[1], alongX ? u < 0 ? "east" : "west" : u < 0 ? "south" : "north", false);
        }
    }

    private static int sign(double v) {
        return v > 0.2 ? 1 : v < -0.2 ? -1 : 0;
    }

    /** A flat top to walk on: battlements outside, a balustrade over the court. */
    private void parapets() {
        for (int x = 0; x <= 2 * hx; x++) for (int z = (int) -hz; z <= hz; z++) {
            Spot q = spot(x, z);
            if (q.d >= 0 && q.d < q.t) {
                stone(s.wall, x, top, z);
                if (Math.floorMod((int) Math.floor(Math.abs(q.u) + 0.5), 4) < 2) {
                    stone(s.wall, x, top + 1, z);
                    m.slab(x, top + 2, z, s.trim.slab(seed, x, top + 2, z, 0), false);
                } else m.slab(x, top + 1, z, s.trim.slab(seed, x, top + 1, z, 0), false);
            } else if (arcade(q)) {
                if (pierAt(q) >= 0) {
                    stone(s.trim, x, top, z);
                    m.slab(x, top + 1, z, s.trim.slab(seed, x, top + 1, z, 0), false);
                } else rail(x, top, z);
            }
        }
    }

    // ---- Ways in and up ------------------------------------------------------------------------

    private void westDoor() {
        // A bay stands forward round the door, between two buttresses, and carries a gable where there is a roof.
        for (int u = -2; u <= 2; u++) {
            stone(s.trim, -1, -1, u);
            boolean jamb = Math.abs(u) == 2;
            for (int y = 0; y <= 3; y++) {
                if (!jamb && y < 3) {
                    m.clear(0, y, u);
                    m.clear(-1, y, u);
                    // A slanting neighbour can put a second block of wall behind the opening.
                    if (spot(1, u).d < spot(1, u).t) m.clear(1, y, u);
                } else {
                    stone(s.trim, 0, y, u);
                    stone(y == 0 ? s.plinth : jamb ? s.wall : s.trim, -1, y, u);
                }
            }
            for (int y = 4; y < top; y++) {
                boolean light = u == 0 && y >= h && y % h >= 2 && y % h <= h - 3;
                if (!light) stone(y % h == h - 1 ? s.trim : s.wall, -1, y, u);
            }
            if (terrace) {
                stone(s.trim, -1, top - 1, u);
                stone(s.wall, -1, top, u);
                if (u % 2 == 0) stone(s.wall, -1, top + 1, u);
                m.slab(-1, u % 2 == 0 ? top + 2 : top + 1, u, s.trim.slab(seed, -1, top, u, 0), false);
                // The wall behind the forward bay is no longer the edge.
                for (int y = top; y <= top + 2; y++) m.clear(0, y, u);
            }
        }
        m.stairs(-1, 2, -1, s.trim.stairs(seed, -1, 2, -1, 0), "north", true);
        m.stairs(-1, 2, 1, s.trim.stairs(seed, -1, 2, 1, 0), "south", true);
        // Lamps on brackets either side.
        for (int u = -2; u <= 2; u += 4) {
            stair(s.trim, -2, 3, u, "east", true);
            lamp(-2, 2, u);
        }
        if (terrace) return;
        gable("west", -1, 1);
        // The gable's window looks out through the old wall line, over its sill.
        for (int u = -1; u <= 1; u++) for (int y = top + 1; y <= top + (u == 0 ? 2 : 1); y++) m.clear(0, y, u);
        for (int u = -1; u <= 1; u++) stone(s.trim, 0, top, u);
    }

    /** Flights stacked one over another against the east side's outer wall; a ladder where there is no room. */
    private void stairs() {
        // Under a roof the last flight is the loft's.
        int flights = floors, z0 = -(h / 2), x = -1;
        for (int tryX = 2 * (int) hx - 1; tryX > 2 * hx - walk && x < 0; tryX--) {
            boolean fits = true;
            for (int z = z0 - 1; z <= z0 + h && fits; z++) {
                fits = inWalk(spot(tryX, z)) && inWalk(spot(tryX - 1, z)) && inWalk(spot(tryX - 2, z));
                fits &= terrace || rise(tryX, z) >= 2 && m.air(tryX, top + 1, z);
            }
            if (fits) x = tryX;
        }
        stairX = x;
        for (int f = 0; f < flights; f++) {
            int y0 = f * h;
            if (x < 0) {
                int lx = 2 * (int) hx - 1;
                for (int y = y0; y < y0 + h; y++) {
                    m.set(lx, y, 0, "minecraft:ladder", "facing", "west");
                    // No window behind the rungs.
                    if (y % h < h - 1) stone(s.wall, lx + 1, y, 0);
                }
                continue;
            }
            for (int i = 0; i < h; i++) {
                int z = z0 + i, y = y0 + i;
                // Upper flights are open beneath, so the one below keeps its headroom.
                for (int yy = f == 0 ? y0 : Math.max(y0, y - 1); yy < y; yy++) stone(s.wall, x, yy, z);
                stair(s.trim, x, y, z, "south", false);
                for (int yy = y + 1; yy <= Math.min(y + 3, y0 + h + 1); yy++) m.clear(x, yy, z);
                // Nothing hangs in the way of someone climbing.
                for (int yy = y + 1; yy <= y + 3; yy++) if (m.is(x - 1, yy, z, "minecraft:lantern") || m.is(x - 1, yy, z, "minecraft:iron_chain")) m.clear(x - 1, yy, z);
                if (i >= h - 4) rail(x - 1, y0 + h, z);
            }
            // The well's near end; where a flight carries on up, its own foot stands there.
            if (f == flights - 1) rail(x, y0 + h, z0 + h - 5);
        }
    }

    /** A ladder up the west wall, so that no floor has only one way off it. */
    private void ladder() {
        for (int z = 4; z <= hz - 2; z++) {
            Spot q = spot(1, z), behind = spot(0, z);
            // Against a pier's blank wall rather than a window.
            if (!west(behind) && shape != CourtShape.ROUND || q.d < q.t || q.d >= q.t + 1 || behind.d < 0 || behind.d >= behind.t) continue;
            if (pierAt(q) < 0 || pierAt(behind) < 0 || !terrace && rise(1, z) < 2) continue;
            ladderZ = z;
            for (int y = 0; y < top; y++) m.set(1, y, z, "minecraft:ladder", "facing", "east");
            return;
        }
    }

    /** Whether furniture here would stand in the door, on the stairs or at a ladder. */
    boolean kept(int x, int z, int floor) {
        if (floor == 0 && x <= 2 && Math.abs(z) <= 2) return true;
        if (x <= 2 && Math.abs(z - ladderZ) <= 1) return true;
        if (stairX < 0) return x >= 2 * hx - 2 && Math.abs(z) <= 1;
        return x >= stairX - 2 && z >= -(h / 2) - 2 && z <= h - h / 2 + 2;
    }

    // ---- Court ---------------------------------------------------------------------------------

    private void garth() {
        double clear = Math.min(hx, hz) - walk - 2;
        int r = (int) clear;
        Garth kind = p.get(Params.GARTH);
        if (kind == Garth.FOUNTAIN && r < 4) kind = Garth.WELL;
        int basin = r >= 14 ? 3 : 2;
        int ring = kind == Garth.LAWN ? 0 : kind == Garth.FOUNTAIN && basin == 3 ? 5 : r >= 5 ? 3 : 2, path = r >= 6 ? 1 : 0;
        for (int x = 0; x <= 2 * hx; x++) for (int z = (int) -hz; z <= hz; z++) {
            Spot q = spot(x, z);
            double in = q.d - (walk + 1 + q.t);
            if (in < 0) continue;
            int a = Math.abs(x - cx), b = Math.abs(z);
            boolean round = Math.hypot(a, b) <= ring + 0.7;
            if (a <= path || b <= path || round) {
                stone(s.floorBorder, x, -1, z);
                continue;
            }
            m.set(x, -1, z, "minecraft:grass_block");
            if (!furnish || in < 1) continue;
            // Clipped hedges edge the beds; flowers grow within.
            if (a == path + 1 || b == path + 1 || Math.hypot(a, b) <= ring + 1.7 || in < 2) {
                m.set(x, 0, z, "minecraft:azalea_leaves", "persistent", "true", "distance", "1");
            } else {
                double n = Hash.hash(seed, "garth", x, 0, z);
                if (n < 0.4) m.set(x, 0, z, FLOWERS[(int) (n / 0.4 * FLOWERS.length)]);
            }
        }
        switch (kind) {
            case WELL -> well();
            case FOUNTAIN -> fountain(basin);
            case TREE -> tree(r);
            case LAWN -> {
            }
        }
        if (furnish && r >= 6) lampPosts(ring, path);
    }

    /** Lamps at the inner corners of the four beds, and along the paths of a long garth. */
    private void lampPosts(int ring, int path) {
        int c = path + 1;
        while (Math.hypot(c, c) <= ring + 0.7) c++;
        for (int i = -1; i <= 1; i += 2) for (int j = -1; j <= 1; j += 2) {
            post(cx + i * c, j * c);
            for (int k = c + 9; k < Math.max(hx, hz); k += 9) {
                post(cx + i * k, j * (path + 1));
                post(cx + i * (path + 1), j * k);
            }
        }
    }

    private void post(int x, int z) {
        Spot q = spot(x, z);
        if (q.d < walk + 3 + q.t || m.air(x, 0, z) && !m.is(x, -1, z, "minecraft:grass_block")) return;
        stone(s.trim, x, 0, z);
        rail(x, 1, z);
        m.set(x, 2, z, "minecraft:lantern", "hanging", "false");
    }

    private static final String[] FLOWERS = {"minecraft:white_tulip", "minecraft:allium", "minecraft:azure_bluet",
            "minecraft:oxeye_daisy", "minecraft:fern", "minecraft:cornflower"};

    private void well() {
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) {
            if (x == 0 && z == 0) m.set(cx, 0, 0, "minecraft:water", "level", "0");
            else stone(s.trim, cx + x, 0, z);
        }
        for (int z = -1; z <= 1; z++) {
            if (z != 0) for (int y = 1; y <= 2; y++) m.set(cx, y, z, s.timberFence);
            m.stairs(cx - 1, 3, z, s.roof.stairs(seed, cx - 1, 3, z, 0), "east", false);
            m.stairs(cx + 1, 3, z, s.roof.stairs(seed, cx + 1, 3, z, 0), "west", false);
            m.set(cx, 3, z, s.timber);
            m.slab(cx, 4, z, s.ridge.slab(seed, cx, 4, z, 0), false);
        }
        m.set(cx, 2, 0, "minecraft:iron_chain", "axis", "y");
    }

    /** An eight-sided basin, and a shaft in it that carries a bowl and a finial. */
    private void fountain(int r) {
        for (int x = -r; x <= r; x++) for (int z = -r; z <= r; z++) {
            int a = Math.abs(x), b = Math.abs(z);
            if (a + b > r + 1) continue;
            if (Math.max(a, b) == r || a + b == r + 1 || r == 2 && a == 1 && b == 1) stone(s.trim, cx + x, 0, z);
            else m.set(cx + x, 0, z, "minecraft:water", "level", "0");
        }
        for (int y = 0; y < r; y++) stone(s.wall, cx, y, 0);
        stone(s.trim, cx, r, 0);
        for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) stair(s.trim, cx + d[0], r, d[1], Mason.dir(-d[0], -d[1]), true);
        rail(cx, r + 1, 0);
        m.slab(cx, r + 2, 0, s.trim.slab(seed, cx, r + 2, 0, 0), false);
    }

    /** An old tree with spreading boughs, and a stone seat round it where there is room. */
    private void tree(int r) {
        int height = Math.min(10, 4 + r / 3), spread = Math.clamp(r / 2, 2, 6);
        boolean old = spread >= 4;
        for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) {
            int a = Math.abs(x), b = Math.abs(z);
            if (a <= 1 && b <= 1) m.set(cx + x, -1, z, "minecraft:grass_block");
            else if (old && a + b < 4) stair(s.trim, cx + x, 0, z, a == 2 ? x > 0 ? "west" : "east" : z > 0 ? "north" : "south", false);
        }
        // A crown of five billows: one over the trunk, one at the end of each bough.
        int[][] billows = old ? new int[][]{{0, 1, 0}, {spread - 2, 0, 1}, {2 - spread, 0, -1}, {-1, 0, spread - 2}, {1, 0, 2 - spread}} : new int[][]{{0, 0, 0}};
        double size = old ? spread * 0.62 : spread;
        for (int[] c : billows) for (int y = -3; y <= 3; y++) for (int x = -spread; x <= spread; x++) for (int z = -spread; z <= spread; z++) {
            double d = Math.sqrt(x * x + z * z + y * y * 2.4) + Hash.hash(seed, "tree", x + c[0], y + c[1], z + c[2]) * 0.9;
            if (d <= size + 0.5 && height + y + c[1] > 3) m.set(cx + x + c[0], height + y + c[1], z + c[2], "minecraft:dark_oak_leaves", "persistent", "true", "distance", "1");
        }
        if (old) for (int i = 1; i <= spread - 2; i++) {
            m.set(cx + i, height - 1, 0, "minecraft:dark_oak_log", "axis", "x");
            m.set(cx - i, height - 1, 0, "minecraft:dark_oak_log", "axis", "x");
            m.set(cx, height - 1, i, "minecraft:dark_oak_log", "axis", "z");
            m.set(cx, height - 1, -i, "minecraft:dark_oak_log", "axis", "z");
        }
        for (int y = 0; y <= height; y++) m.set(cx, y, 0, "minecraft:dark_oak_log", "axis", "y");
        // Roots buttress the trunk.
        if (old) for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) for (int y = 0; y <= (d[0] + d[1] > 0 ? 1 : 0); y++) m.set(cx + d[0], y, d[1], "minecraft:dark_oak_wood", "axis", "y");
    }

    /** The floor levels, the loft or the terrace last, for tests. */
    static List<Integer> levels(BuildingParams p) {
        List<Integer> out = new ArrayList<>();
        for (int f = 0; f <= p.integer(Params.COURT_FLOORS); f++) out.add(f * p.integer(Params.HEIGHT));
        return out;
    }
}
