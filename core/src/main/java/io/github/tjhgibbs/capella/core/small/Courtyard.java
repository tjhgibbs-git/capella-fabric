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
 * stand alone or be joined to other buildings on any side. +x runs east from the west door at the origin; the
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
    private record Spot(double d, int side, double u, double half, double outer, double nx, double nz, double t, double grow) {
        /** Whether {@code v} along the side falls in this cell. */
        boolean on(double v) {
            double r = t * grow / 2;
            return u - v >= -r - 1e-6 && u - v < r - 1e-6;
        }
    }

    private static final double EPS = 1e-6;
    private final BuildingParams p;
    private final Mason m;
    private final Style s;
    private final double seed;
    private final CourtShape shape;
    private final double hx, hz;
    private final int cx, h, floors, walk, top;
    private final boolean furnish, terrace;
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
        else c.roof();
        c.westDoor();
        c.stairs();
        c.garth();
        return c.m.toVolume(turns);
    }

    // ---- Plan ----------------------------------------------------------------------------------

    private Spot spot(int x, int z) {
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

    private boolean inWalk(Spot q) {
        return q.d >= q.t && q.d < walk + 1;
    }

    /**
     * Pier places along half a side, from the middle out. A bay straddles the middle, so there is always a way
     * through there; the last pier is the corner.
     */
    private double[] piers(Spot q) {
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

    private static String cardinal(double x, double z) {
        return Math.abs(x) >= Math.abs(z) - EPS ? x > 0 ? "east" : "west" : z > 0 ? "south" : "north";
    }

    private static String inward(Spot q) {
        return cardinal(-q.nx, -q.nz);
    }

    private static String outward(Spot q) {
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
            if (f == floors && !terrace) {
                m.set(x, y, z, wall || arcade ? s.trim.block(seed, x, y, z, 0) : s.lining);
                break;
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
            else ceiling(q, x, y0, z);
        }
    }

    private void buttress(Spot q, int x, int z) {
        stone(s.plinth, x, -1, z);
        int pier = pierAt(q);
        boolean corner = Math.abs(q.u) >= q.outer - 1.5, on = corner || pier >= 0 && pier % 2 == 0 && Math.abs(q.u) < q.outer - 2.5;
        if (!on) {
            stair(s.plinth, x, 0, z, inward(q), false);
            return;
        }
        stone(s.plinth, x, 0, z);
        for (int y = 1; y < top - 2; y++) stone(y % h == h - 1 ? s.trim : s.wall, x, y, z);
        stair(s.trim, x, top - 2, z, inward(q), false);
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
        double v = middle ? q.u : a, sign = middle || q.u >= 0 ? 1 : -1;
        if (!middle || floor > 0) {
            if (floor == 0) stone(s.trim, x, y0, z);
            else rail(x, y0, z);
        }
        if (hi - lo > 2.5) {
            if (v - lo < 1.5 * q.t) stair(s.trim, x, y0 + head, z, along(q, -sign), true);
            else if (hi - v < 1.5 * q.t) stair(s.trim, x, y0 + head, z, along(q, sign), true);
        }
        // Tracery: a mullion down the middle of a bay wide enough to divide.
        boolean tracery = p.get(Params.TRACERY) != Params.Tracery.LANCET && h >= 6 && !middle && hi - lo >= 4;
        if (tracery && Math.abs(v - (lo + hi) / 2) < 0.5) {
            for (int y = 1; y < head; y++) rail(x, y0 + y, z);
        }
    }

    /** Transverse arches from pier to wall, and a lamp in every other bay. */
    private void ceiling(Spot q, int x, int y0, int z) {
        double[] ps = piers(q);
        int pier = Math.abs(q.u) < q.half + 0.6 ? pierAt(q) : -1;
        if (pier >= 0) {
            stone(s.trim, x, y0 + h - 1, z);
            if (q.d < q.t + 1) stair(s.trim, x, y0 + h - 2, z, outward(q), true);
            else if (q.d >= walk) stair(s.trim, x, y0 + h - 2, z, inward(q), true);
            return;
        }
        double line = (walk + 1) / 2.0;
        if (Math.abs(q.d - line - (q.t - 1) / 2) >= 0.5) return;
        boolean lamp = q.on(0);
        for (int k = 1; k + 1 < ps.length; k += 2) lamp |= q.on(Math.rint((ps[k] + ps[k + 1]) / 2)) || q.on(-Math.rint((ps[k] + ps[k + 1]) / 2));
        if (lamp) m.set(x, y0 + h - 2, z, "minecraft:lantern", "hanging", "true");
    }

    // ---- Top -----------------------------------------------------------------------------------

    private int rise(int x, int z) {
        Spot q = spot(x, z);
        double last = walk + 1 + q.t;
        if (q.d < -1 || q.d >= last + 1) return -1;
        return Math.max(0, (int) Math.floor(Math.min(q.d + 1, last - q.d + 2 * EPS)));
    }

    /** One pitched roof running round the ring. Each tile leans on whichever neighbour stands higher. */
    private void roof() {
        for (int x = -3; x <= 2 * hx + 3; x++) for (int z = (int) -hz - 3; z <= hz + 3; z++) {
            int r = rise(x, z);
            if (r < 0) continue;
            Spot q = spot(x, z);
            int y = top + r;
            if (r > 0 && (q.d < q.t || arcade(q))) for (int yy = top; yy < y; yy++) stone(s.wall, x, yy, z);
            // Try the way the slope runs first, then across it.
            boolean out = q.d + 1 < walk + 1 + q.t - q.d;
            double nx = out ? -q.nx : q.nx, nz = out ? -q.nz : q.nz;
            boolean xFirst = Math.abs(nx) >= Math.abs(nz) - EPS;
            int[][] tries = {xFirst ? new int[]{sign(nx), 0} : new int[]{0, sign(nz)}, xFirst ? new int[]{0, sign(nz)} : new int[]{sign(nx), 0}};
            String up = null;
            for (int[] t : tries) if (up == null && (t[0] != 0 || t[1] != 0) && rise(x + t[0], z + t[1]) > r) up = Mason.dir(t[0], t[1]);
            if (up != null) stair(r == 0 ? s.ridge : s.roof, x, y, z, up, false);
            else {
                if (r > 0) stone(s.roof, x, y - 1, z);
                m.slab(x, y, z, (r == 0 ? s.ridge : r >= (walk + 3) / 2 ? s.ridge : s.roof).slab(seed, x, y, z, 0), false);
            }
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
                    stone(jamb ? s.wall : s.trim, -1, y, u);
                }
            }
            if (h > 5 || floors > 1) m.slab(-1, 4, u, s.trim.slab(seed, -1, 4, u, 0), false);
        }
        m.stairs(-1, 2, -1, s.trim.stairs(seed, -1, 2, -1, 0), "north", true);
        m.stairs(-1, 2, 1, s.trim.stairs(seed, -1, 2, 1, 0), "south", true);
    }

    /** Flights stacked one over another against the east side's outer wall; a ladder where there is no room. */
    private void stairs() {
        int flights = terrace ? floors : floors - 1;
        if (flights == 0) return;
        int z0 = -(h / 2), x = -1;
        for (int tryX = 2 * (int) hx - 1; tryX > 2 * hx - walk && x < 0; tryX--) {
            boolean fits = true;
            for (int z = z0 - 1; z <= z0 + h && fits; z++) fits = inWalk(spot(tryX, z)) && inWalk(spot(tryX - 1, z)) && inWalk(spot(tryX - 2, z));
            if (fits) x = tryX;
        }
        for (int f = 0; f < flights; f++) {
            int y0 = f * h;
            if (x < 0) {
                int lx = 2 * (int) hx - 1;
                for (int y = y0; y < y0 + h; y++) m.set(lx, y, 0, "minecraft:ladder", "facing", "west");
                continue;
            }
            for (int i = 0; i < h; i++) {
                int z = z0 + i, y = y0 + i;
                // Upper flights are open beneath, so the one below keeps its headroom.
                for (int yy = f == 0 ? y0 : Math.max(y0, y - 1); yy < y; yy++) stone(s.wall, x, yy, z);
                stair(s.trim, x, y, z, "south", false);
                for (int yy = y + 1; yy <= Math.min(y + 3, y0 + h + 1); yy++) m.clear(x, yy, z);
                // Nothing hangs in the way of someone climbing.
                for (int yy = y + 1; yy <= y + 3; yy++) if (m.is(x - 1, yy, z, "minecraft:lantern")) m.clear(x - 1, yy, z);
                if (i >= h - 4) rail(x - 1, y0 + h, z);
            }
            // The well's near end; where a flight carries on up, its own foot stands there.
            if (f == flights - 1) rail(x, y0 + h, z0 + h - 5);
        }
    }

    // ---- Court ---------------------------------------------------------------------------------

    private void garth() {
        double clear = Math.min(hx, hz) - walk - 2;
        int r = (int) clear;
        Garth kind = p.get(Params.GARTH);
        if (kind == Garth.FOUNTAIN && r < 4) kind = Garth.WELL;
        int ring = kind == Garth.LAWN ? 0 : r >= 5 ? 3 : 2, path = r >= 6 ? 1 : 0;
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
            case FOUNTAIN -> fountain();
            case TREE -> tree(r);
            case LAWN -> {
            }
        }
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

    /** An eight-sided basin with a capped shaft standing in it. */
    private void fountain() {
        for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) {
            int a = Math.abs(x), b = Math.abs(z);
            if (a + b == 4) continue;
            if (Math.max(a, b) == 2 || a == 1 && b == 1) stone(s.trim, cx + x, 0, z);
            else m.set(cx + x, 0, z, "minecraft:water", "level", "0");
        }
        for (int y = 0; y <= 1; y++) stone(s.trim, cx, y, 0);
        for (int y = 2; y <= 3; y++) rail(cx, y, 0);
        m.set(cx, 4, 0, "minecraft:lantern", "hanging", "false");
    }

    private void tree(int r) {
        int height = Math.min(9, 4 + r / 3), spread = Math.clamp(r / 2, 2, 5);
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) m.set(cx + x, -1, z, "minecraft:grass_block");
        for (int y = -2; y <= 2; y++) for (int x = -spread; x <= spread; x++) for (int z = -spread; z <= spread; z++) {
            double d = Math.sqrt(x * x + z * z + y * y * 2.6) + Hash.hash(seed, "tree", x, y, z) * 0.9;
            if (d <= spread + 0.3 && height + y > 2) m.set(cx + x, height + y, z, "minecraft:dark_oak_leaves", "persistent", "true", "distance", "1");
        }
        for (int y = 0; y <= height; y++) m.set(cx, y, 0, "minecraft:dark_oak_log", "axis", "y");
    }

    /** The floor levels, for tests. */
    static List<Integer> levels(BuildingParams p) {
        List<Integer> out = new ArrayList<>();
        int n = p.integer(Params.COURT_FLOORS) + (p.get(Params.COURT_TOP) == Params.CourtTop.TERRACE ? 1 : 0);
        for (int f = 0; f < n; f++) out.add(f * p.integer(Params.HEIGHT));
        return out;
    }
}
