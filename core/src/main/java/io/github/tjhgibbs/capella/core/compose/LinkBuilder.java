package io.github.tjhgibbs.capella.core.compose;

import io.github.tjhgibbs.capella.core.detail.Floodlight;
import io.github.tjhgibbs.capella.core.params.Params.Floodlights;
import io.github.tjhgibbs.capella.core.small.Style;

import java.util.List;

/**
 * Builds a {@link Link} between two resolved ends at any angle. Every world cell near the line asks how far
 * along and across the link it is, so the deck has no gaps on a diagonal and lands exactly on both ends.
 */
final class LinkBuilder {
    /** Level paving straight out from a doorway before the link turns onto its line. */
    private static final int LANDING = 2;
    private static final int TIER = 26;

    /**
     * An end worked out: the first cell outside the building, feet level, and the way out ({@code dx = dz = 0}
     * for open ground, which takes the link from any direction).
     */
    record Point(double x, int y, double z, int dx, int dz, Socket socket, int piece) {
        double ox() {
            return x + dx * LANDING;
        }

        double oz() {
            return z + dz * LANDING;
        }

        static Point of(Socket s, int piece) {
            return new Point(s.x() + s.dx(), s.y(), s.z() + s.dz(), s.dx(), s.dz(), s, piece);
        }
    }

    /** @param problem why it could not be built, as a message key suffix; empty if it was */
    record Result(Cells cells, String problem, int length, int rise, int[] min, int[] max) {
    }

    private final Link k;
    private final Point a, b;
    private final Cells out = new Cells();
    private final Style style;
    private final long seed;
    private final double ux, uz, length;
    private final int half, rise;
    /** How thick a one-block course must be across, and along, at this angle to have no gaps. */
    private final double thick;
    private Ground ground;
    private Site site = Site.EMPTY;
    private double[] pierAt = {};
    /** The highest building under each bay, which its arch must clear. */
    private int[] under = {};
    private double pierHalf;
    /** Ends with a door or a way under them: the bridge is corbelled off the wall there instead of standing on a pier. */
    private boolean corbelA, corbelB;
    private int[] walls;

    private LinkBuilder(Link k, Point a, Point b) {
        this.k = k;
        this.a = a;
        this.b = b;
        style = Style.of(k.stone).withRoof(k.roofing);
        seed = k.seed;
        double dx = b.ox() - a.ox(), dz = b.oz() - a.oz();
        length = Math.hypot(dx, dz);
        ux = length == 0 ? 1 : dx / length;
        uz = length == 0 ? 0 : dz / length;
        half = k.width / 2;
        rise = b.y - a.y;
        thick = Math.abs(ux) + Math.abs(uz);
    }

    /** Why this kind of link cannot join these ends, or empty. Cheap enough to ask while the mouse moves. */
    static String problem(Link.Kind kind, Point a, Point b) {
        double dx = b.ox() - a.ox(), dz = b.oz() - a.oz(), length = Math.hypot(dx, dz);
        if (length < kind.minLength()) return "short";
        if (length > kind.maxLength()) return "long";
        if (kind != Link.Kind.WALL && Math.abs(b.y - a.y) > kind.maxSlope() * length + 1) return "steep";
        if (kind == Link.Kind.WALL && Math.abs(b.y - a.y) > length) return "steep";
        // Leaving a doorway nearly along the wall, or back through the building.
        if (a.socket != null && (dx * a.dx + dz * a.dz) / length < 0.25) return "angle";
        if (b.socket != null && -(dx * b.dx + dz * b.dz) / length < 0.25) return "angle";
        return "";
    }

    /** The columns a link may touch: x0, z0, x1, z1. */
    static int[] area(Link k, Point a, Point b) {
        int pad = k.width / 2 + 4;
        return new int[]{(int) Math.floor(Math.min(a.x, b.x)) - pad, (int) Math.floor(Math.min(a.z, b.z)) - pad,
                (int) Math.ceil(Math.max(a.x, b.x)) + pad, (int) Math.ceil(Math.max(a.z, b.z)) + pad};
    }

    static Result build(Link k, Point a, Point b, Site site, Ground.Source source) {
        String problem = problem(k.kind, a, b);
        LinkBuilder l = new LinkBuilder(k, a, b);
        int[] none = {0, 0, 0};
        if (!problem.isEmpty()) return new Result(l.out, problem, (int) Math.round(l.length), l.rise, none, none);
        l.site = site;
        return l.run(source);
    }

    private Result run(Ground.Source source) {
        int[] area = area(k, a, b);
        int x0 = area[0], z0 = area[1], x1 = area[2], z1 = area[3];
        ground = source.sample(x0, z0, x1, z1);
        if (k.kind == Link.Kind.WALL) profile();
        else if (k.kind == Link.Kind.PATH) grade();
        else if (k.kind == Link.Kind.STEPS) lead();
        else piers();
        for (int z = z0; z <= z1; z++) for (int x = x0; x <= x1; x++) {
            double t = (x - a.ox()) * ux + (z - a.oz()) * uz, c = -(x - a.ox()) * uz + (z - a.oz()) * ux;
            boolean line = t >= -half - 1 && t <= length + half + 1 && Math.abs(c) <= half + 2.5;
            Point land = landing(a, x, z) ? a : landing(b, x, z) ? b : null;
            if (land != null) {
                landingCell(land, x, z);
                continue;
            }
            if (!line || behind(a, x, z) || behind(b, x, z)) continue;
            // Past an open-ground end the link simply stops.
            if (a.socket == null && t < -0.5 || b.socket == null && t > length + 0.5) continue;
            if (k.kind == Link.Kind.WALL) wall(x, z, t, c);
            else if (k.kind == Link.Kind.STEPS) steps(x, z, t, c);
            else if (k.kind == Link.Kind.PATH) path(x, z, t, c);
            else if (k.kind.timber()) timber(x, z, t, c);
            else bridge(x, z, t, c);
            if (t < 0 || t > length) continue;
            if (k.kind == Link.Kind.STEPS) cutting(x, z, c, stepAt(t));
            else if (k.kind == Link.Kind.PATH) cutting(x, z, c, (int) Math.floor(gradeAt(t)) - 1);
            else if (k.kind != Link.Kind.WALL && !k.kind.timber()) cutting(x, z, c, (int) Math.floor(level(t)) - 1);
        }
        if (k.kind == Link.Kind.GALLERY) {
            roof(x0, z0, x1, z1);
            lanterns();
        }
        doorway(a);
        doorway(b);
        lights();
        int low = Math.min(a.y, b.y) - 1, high = Math.max(a.y, b.y) + (k.kind == Link.Kind.GALLERY ? 9 : 3);
        return new Result(out, "", (int) Math.round(length), rise, new int[]{x0 + 3, low, z0 + 3}, new int[]{x1 - 3, high, z1 - 3});
    }

    // ---- Shape ---------------------------------------------------------------------------------

    private boolean landing(Point p, int x, int z) {
        if (p.socket == null) return false;
        double out = (x - p.x) * p.dx + (z - p.z) * p.dz, side = Math.abs((x - p.x) * p.dz + (z - p.z) * p.dx);
        return out >= -0.5 && out < LANDING && side <= half + 0.25;
    }

    private boolean behind(Point p, int x, int z) {
        return p.socket != null && (x - p.x) * p.dx + (z - p.z) * p.dz < -0.5;
    }

    /** Level walked on, in half blocks, at {@code t}: flat at both ends, an even grade between. */
    private double level(double t) {
        double flat = Math.min(2, length / 6), f = Math.clamp((t - flat) / Math.max(1, length - 2 * flat), 0, 1);
        double y = a.y + rise * f;
        if (k.kind == Link.Kind.ROPE) {
            double sag = Math.clamp(length * 0.07, 1, 5), s = Math.clamp(t / length, 0, 1);
            y -= sag * 4 * s * (1 - s);
        }
        return Math.round(y * 2) / 2.0;
    }

    /** Lays the surface at {@code level}: a full block, or a slab on one. Returns the full block's y. */
    private int deck(int x, int z, double level, Style.Mix mix) {
        int full = (int) Math.floor(level) - 1;
        out.put(x, full, z, mix.block(seed, x, full, z, 0), Layer.LINK);
        if (level - Math.floor(level) > 0.25) {
            out.put(x, full + 1, z, style.trim.slab(seed, x, full + 1, z, 0) + "[type=bottom,waterlogged=false]", Layer.LINK);
            air(x, full + 2, full + 4, z);
        } else air(x, full + 1, full + 3, z);
        return full;
    }

    private void air(int x, int from, int to, int z) {
        for (int y = from; y <= to; y++) out.put(x, y, z, StateIds.AIR, Layer.LINK_AIR);
    }

    private void stone(Style.Mix mix, int x, int y, int z) {
        out.put(x, y, z, mix.block(seed, x, y, z, 0), Layer.LINK);
    }

    private void column(Style.Mix mix, int x, int from, int to, int z) {
        for (int y = from; y <= to; y++) stone(mix, x, y, z);
    }

    /**
     * Where a way is dug through land: masonry down both sides of the cutting, and a vault over it where the
     * hill closes above. {@code foot} is the block walked on.
     */
    private void cutting(int x, int z, double c, int foot) {
        int land = ground.y(x, z);
        if (land - foot < PieceBuilder.CUT_FACE) return;
        boolean tunnel = land > foot + 6;
        if (within(c)) {
            if (tunnel) {
                int crown = foot + 5 - (Math.abs(c) > half - 1 ? 1 : 0);
                for (int y = foot + 4; y < crown; y++) out.put(x, y, z, StateIds.AIR, Layer.LINK_AIR);
                out.put(x, crown, z, style.trim.block(seed, x, crown, z, 0), Layer.MASONRY);
            } else for (int y = foot + 4; y <= land + 1; y++) out.put(x, y, z, StateIds.AIR, Layer.LINK_AIR);
        } else if (Math.abs(c) <= Math.max(half + thick / 2, thick * 1.55) + thick) {
            int top = tunnel ? foot + 5 : land;
            for (int y = foot; y <= top; y++) out.put(x, y, z, (y == top ? style.trim : style.wall).block(seed, x, y, z, 0), Layer.MASONRY);
            if (!tunnel && ground.top(x, z) <= land) {
                out.put(x, land + 1, z, style.trim.slab(seed, x, land + 1, z, 0) + "[type=bottom,waterlogged=false]", Layer.MASONRY);
            }
        }
    }

    /** Whether this is the one cell of its side that carries the lamp for its stretch of nine; on a slant two would fit the line. */
    private boolean lampAt(int x, int z, double t, double c) {
        double at = 9 * Math.rint((t - 4) / 9) + 4, inner = Math.max(half - thick / 2, thick * 0.65), outer = Math.max(half + thick / 2, thick * 1.55);
        double out = Math.signum(c) * (inner + outer) / 2;
        return at <= length && x == Math.round(a.ox() + ux * at - uz * out) && z == Math.round(a.oz() + uz * at + ux * out);
    }

    private boolean edge(double c) {
        return Math.abs(c) > Math.max(half - thick / 2 - 0.01, thick * 0.65) && within(c);
    }

    /** A three-wide link keeps a way through the middle by standing its rails a little further out. */
    private boolean within(double c) {
        return Math.abs(c) <= Math.max(half + thick / 2, thick * 1.55);
    }

    // ---- Masonry bridges -----------------------------------------------------------------------

    /** Sets piers out in whole bays. The deeper the drop, the wider the arches. */
    private void piers() {
        if (k.kind == Link.Kind.STEPS || k.kind == Link.Kind.ROPE || k.kind == Link.Kind.FLYING) return;
        double drop = 0;
        int n = 0;
        for (double t = 0; t <= length; t += 2) {
            drop += Math.max(0, level(t) - ground.y((int) Math.round(a.ox() + ux * t), (int) Math.round(a.oz() + uz * t)));
            n++;
        }
        drop /= Math.max(1, n);
        double span = k.kind == Link.Kind.TRESTLE ? Math.clamp(4 + drop * 0.12, 5, 9) : Math.clamp(6 + drop * 0.35, 8, 17);
        int bays = Math.max(1, (int) Math.round(length / span));
        pierAt = new double[bays + 1];
        for (int i = 0; i <= bays; i++) pierAt[i] = length * i / bays;
        pierHalf = k.kind == Link.Kind.TRESTLE ? 0.5 : drop > 24 ? 2 : 1.5;
        // No pier comes down on a building: it moves along to clear ground, or its two bays become one.
        double[] kept = new double[pierAt.length];
        int m = 1;
        for (int i = 1; i < bays; i++) {
            double t = pierAt[i], room = length / bays * 0.6;
            for (double off = 0; off <= room; off = off > 0 ? -off : -off + 1) {
                if (blocked(t + off)) continue;
                if (t + off - kept[m - 1] >= 5 && length - t - off >= 5) kept[m++] = t + off;
                break;
            }
        }
        kept[m++] = length;
        corbelA = a.socket != null && crossed(0);
        corbelB = b.socket != null && crossed(length);
        pierAt = java.util.Arrays.copyOf(kept, m);
        under = new int[m - 1];
        for (int i = 0; i + 1 < m; i++) {
            under[i] = Integer.MIN_VALUE;
            for (double t = pierAt[i] + pierHalf; t <= pierAt[i + 1] - pierHalf; t++) for (int c = -half; c <= half; c++) {
                int top = site.roof((int) Math.round(a.ox() + ux * t - uz * c), (int) Math.round(a.oz() + uz * t + ux * c), a.piece, b.piece);
                // Only what the bridge passes over; a taller building beside the end is not in the way.
                if (top < level(t) - 3) under[i] = Math.max(under[i], top);
            }
        }
    }

    private boolean crossed(double t) {
        for (double d = -pierHalf - 0.5; d <= pierHalf + 0.5; d++) for (int c = -half - 1; c <= half + 1; c++) {
            int x = (int) Math.round(a.ox() + ux * (t + d) - uz * c), z = (int) Math.round(a.oz() + uz * (t + d) + ux * c);
            if (site.way(x, z, level(t) - 4, ground.y(x, z))) return true;
        }
        return false;
    }

    private boolean blocked(double t) {
        if (crossed(t)) return true;
        for (double d = -pierHalf - 0.5; d <= pierHalf + 0.5; d++) for (int c = -half - 1; c <= half + 1; c++) {
            if (site.inside((int) Math.round(a.ox() + ux * (t + d) - uz * c), (int) Math.round(a.oz() + uz * (t + d) + ux * c))) return true;
        }
        return false;
    }

    private int bay(double t) {
        int i = 0;
        while (i + 2 < pierAt.length && t > pierAt[i + 1]) i++;
        return i;
    }

    private double pierOff(double t) {
        double best = Double.MAX_VALUE;
        for (double p : pierAt) best = Math.min(best, Math.abs(t - p));
        return best;
    }

    private void bridge(int x, int z, double t, double c) {
        double level = level(t);
        int land = ground.y(x, z);
        boolean flying = k.kind == Link.Kind.FLYING;
        double off = flying ? 9 : pierOff(t);
        // Where there is no pier the arch springs from a corbel.
        boolean corbel = corbelA && t < length / 2 && t <= pierHalf || corbelB && t > length / 2 && t >= length - pierHalf;
        boolean pier = off <= pierHalf && !corbel;
        if (!within(c)) {
            // A buttress standing out from each pier, weathered at its head.
            int head = (int) Math.floor(level) - 4;
            if (flying || corbel || off > pierHalf - 0.45 || Math.abs(c) > half + thick / 2 + 1 || head <= land) return;
            column(style.wall, x, land - 1, head - 1, z);
            double side = Math.signum(c);
            out.put(x, head, z, PieceBuilder.stair(style.trim.stairs(seed, x, head, z, 0), cardinal(uz * side, -ux * side)), Layer.LINK);
            return;
        }
        boolean rim = edge(c);
        int full = deck(x, z, level, rim ? style.trim : Math.abs(c) < half - 1.5 && Math.floorMod(x + z, 2) == 0 ? style.floorAccent : style.floorField);
        stone(rim ? style.trim : style.wall, x, full - 1, z);
        if (flying) {
            double s = 2 * Math.clamp(t / length, 0, 1) - 1;
            double deep = Math.clamp(length * 0.3, 3, 22);
            // Two arcs meeting in a slight point over the middle.
            int soffit = full - 2 - (int) Math.round(deep * Math.pow(Math.abs(s), 1.8));
            column(style.wall, x, soffit + 1, full - 2, z);
            stone(style.trim, x, soffit, z);
        } else if (pier) {
            column(style.wall, x, land - 1, full - 2, z);
            if (land + 1 < full - 1) stone(style.plinth, x, land + 1, z);
        } else arches(x, z, t, full, land, rim);
        if (rim) parapet(x, z, t, full, level, off);
    }

    /** One lantern hung in the middle of each bay of a gallery; two or more in a long one. */
    private void lanterns() {
        for (int i = 0; i + 1 < pierAt.length; i++) {
            double wide = pierAt[i + 1] - pierAt[i];
            int n = Math.max(1, (int) Math.round(wide / 12));
            for (int j = 0; j < n; j++) {
                double t = pierAt[i] + wide * (j + 0.5) / n;
                int x = (int) Math.round(a.ox() + ux * t), z = (int) Math.round(a.oz() + uz * t);
                int y = (int) Math.floor(level((x - a.ox()) * ux + (z - a.oz()) * uz)) + 4;
                out.put(x, y, z, "minecraft:lantern[hanging=true,waterlogged=false]", Layer.LINK);
                out.put(x, y + 1, z, style.timberLog + "[axis=" + (Math.abs(ux) > Math.abs(uz) ? "z" : "x") + "]", Layer.LINK);
            }
        }
    }

    /** Lamps at the foot of every pier and up its height, both sides, and one hung in the dark of each arch. */
    private void lights() {
        String lamp = Floodlight.state(k.lights);
        if (lamp == null || pierAt.length < 2) return;
        for (int i = 0; i < pierAt.length; i++) {
            double t = Math.clamp(pierAt[i], 3, Math.max(3, length - 3));
            for (int side = -1; side <= 1; side += 2) {
                double c = side * (half + (k.kind == Link.Kind.WALL ? 1.5 : 2.5));
                int x = (int) Math.round(a.ox() + ux * t - uz * c), z = (int) Math.round(a.oz() + uz * t + ux * c);
                int land = ground.y(x, z), top = (int) level(t) - 5;
                for (int y = land + 1; y <= Math.max(land + 1, top); y += Floodlight.STOREY) {
                    // Only the foot has anything for a lantern to stand on.
                    if (y > land + 1 && k.lights == Floodlights.LANTERNS) break;
                    if (out.get(x, y, z) == 0 && y < level(t) + 1) out.put(x, y, z, lamp, Layer.LINK_AIR);
                }
            }
        }
        if (k.lights != Floodlights.HIDDEN || k.kind == Link.Kind.WALL) return;
        for (int i = 0; i + 1 < pierAt.length; i++) {
            double t = (pierAt[i] + pierAt[i + 1]) / 2, r = (pierAt[i + 1] - pierAt[i]) / 2 - pierHalf;
            int x = (int) Math.round(a.ox() + ux * t), z = (int) Math.round(a.oz() + uz * t), y = (int) level(t) - 5 - (int) (r * 0.6);
            if (y > ground.y(x, z) && out.get(x, y, z) == 0) out.put(x, y, z, lamp, Layer.LINK_AIR);
        }
    }

    private void arches(int x, int z, double t, int full, int land, boolean rim) {
        int i = bay(t);
        double r = (pierAt[i + 1] - pierAt[i]) / 2 - pierHalf, across = Math.min(r, Math.abs(t - (pierAt[i] + pierAt[i + 1]) / 2));
        // An equilateral pointed arch: each side struck from the other's springing.
        double up = Math.sqrt(Math.max(0, 4 * r * r - (across + r) * (across + r)));
        int rise = (int) Math.round(up * 0.95), crown = (int) Math.round(r * 1.73 * 0.95);
        // The arch keeps to a level line although the deck may slope over it.
        double mid = (pierAt[i] + pierAt[i + 1]) / 2;
        int head = (int) Math.floor(Math.min(level(mid - r), level(mid + r))) - 3;
        int clear = under[i] == Integer.MIN_VALUE ? land : Math.max(land, under[i]);
        if (clear > land && head - crown < clear + 3) {
            // Flattened to pass over the roofs below.
            int low = Math.max(2, head - clear - 3);
            rise = (int) Math.round(rise * low / (double) crown);
            crown = low;
        }
        // A bay widened to clear a building is one great arch, with no lesser ones under it.
        boolean great = crown > TIER - 3 || clear > land;
        for (int tier = 0; tier == 0 || !great; tier++) {
            int spring = head - crown, soffit = spring + rise;
            int topOf = tier == 0 ? full - 2 : head + 2;
            if (tier > 0 && !(head - crown > land + 5)) break;
            if (soffit < land) soffit = land;
            for (int y = Math.max(land - 1, soffit + 1); y <= topOf; y++) {
                boolean ring = y == soffit + 1 || tier > 0 && y == topOf;
                stone(ring ? style.trim : style.wall, x, y, z);
            }
            if (k.kind == Link.Kind.TRESTLE) break;
            head -= TIER;
        }
    }

    private void parapet(int x, int z, double t, int full, double level, double off) {
        int base = (int) Math.floor(level);
        if (level > base + 0.25) {
            // The wall stands on the half step itself, not over a slit beside it.
            stone(style.trim, x, base, z);
            base++;
        }
        if (k.kind == Link.Kind.GALLERY) {
            int plate = full + 6;
            // Posts carry the roof; each bay between them is an arched light over a low wall.
            int bay = bay(t);
            double step = pierAt[bay + 1] - pierAt[bay];
            int lights = Math.max(1, (int) Math.round(step / 4));
            double w = step / lights, f = (t - pierAt[bay]) / w, post = Math.abs(f - Math.rint(f)) * w;
            boolean great = off <= 1;
            stone(style.trim, x, base, z);
            stone(style.trim, x, plate, z);
            // Where the level changes the plate laps down to meet the lower one.
            int lap = (int) Math.floor(Math.min(level(t - 1), level(t + 1))) + 5;
            for (int y = base + 1; y < plate; y++) {
                if (y >= lap) {
                    stone(style.trim, x, y, z);
                    continue;
                }
                if (great) stone(style.wall, x, y, z);
                else if (post <= 0.5 + (thick - 1) / 2) out.put(x, y, z, style.trim.wall(seed, x, y, z, 0), Layer.LINK);
                else out.put(x, y, z, StateIds.AIR, Layer.LINK_AIR);
            }
            if (!great && lap >= plate && post > 0.5 && post < 1.6) {
                double toward = f > Math.rint(f) ? -1 : 1;
                out.put(x, plate - 1, z, StateIds.of(style.trim.stairs(seed, x, plate - 1, z, 0) + "[facing=" + cardinal(ux * toward, uz * toward)
                        + ",half=top,shape=straight,waterlogged=false]"), Layer.LINK);
            }
            return;
        }
        stone(style.trim, x, base, z);
        boolean merlon = k.crenellated && Math.floorMod((int) Math.floor(t), 4) < 2;
        if (off <= 1 || merlon) {
            stone(style.wall, x, base + 1, z);
            out.put(x, base + 2, z, style.trim.slab(seed, x, base + 2, z, 0) + "[type=bottom,waterlogged=false]", Layer.LINK);
        } else if (!k.crenellated) {
            out.put(x, base + 1, z, style.trim.slab(seed, x, base + 1, z, 0) + "[type=bottom,waterlogged=false]", Layer.LINK);
        }
    }

    // ---- The gallery's roof ----------------------------------------------------------------------

    /** How far in from the eaves a column is, and which way is up the slope; null off the roof. */
    private record Slope(int rise, int dx, int dz, boolean ridge) {
    }

    private Slope slope(int x, int z) {
        double t = (x - a.ox()) * ux + (z - a.oz()) * uz, c = -(x - a.ox()) * uz + (z - a.oz()) * ux;
        if (behind(a, x, z) || behind(b, x, z)) return null;
        if (t < -half - LANDING - 2 || t > length + half + LANDING + 2) return null;
        if (a.socket == null && t < -1 || b.socket == null && t > length + 1) return null;
        double in = half + thick / 2 + 1 - Math.abs(c), nx = uz * Math.signum(c), nz = -ux * Math.signum(c);
        boolean ridge = Math.abs(c) <= thick / 2;
        for (Point p : new Point[]{a, b}) {
            // Over a landing the roof follows the landing's own square-on line.
            if (p.socket == null || (x - p.x) * p.dx + (z - p.z) * p.dz >= LANDING) continue;
            double side = (x - p.x) * Math.abs(p.dz) + (z - p.z) * Math.abs(p.dx);
            if (half + 1.5 - Math.abs(side) <= in) continue;
            in = half + 1.5 - Math.abs(side);
            nx = -Math.signum(side) * Math.abs(p.dz);
            nz = -Math.signum(side) * Math.abs(p.dx);
            ridge = Math.abs(side) < 0.5;
        }
        if (in < 0) return null;
        boolean alongX = Math.abs(nx) >= Math.abs(nz);
        return new Slope((int) Math.floor(in + 1e-6), alongX ? (int) Math.signum(nx) : 0, alongX ? 0 : (int) Math.signum(nz), ridge);
    }

    private int roofAt(int x, int z, Slope s) {
        return (int) Math.floor(level((x - a.ox()) * ux + (z - a.oz()) * uz)) + 5 + s.rise;
    }

    private void roof(int x0, int z0, int x1, int z1) {
        for (int z = z0; z <= z1; z++) for (int x = x0; x <= x1; x++) {
            Slope s = slope(x, z);
            if (s == null) continue;
            int y = roofAt(x, z, s), floor = y - s.rise - 5, solid = s.ridge ? y - 1 : y;
            // Closed down to the lowest roof beside it, so neither a slope nor a change of level leaves a gap.
            for (int[] d : Sockets.DIRS) {
                Slope o = slope(x + d[0], z + d[1]);
                if (o != null) solid = Math.min(solid, roofAt(x + d[0], z + d[1], o));
            }
            for (int yy = floor + 3; yy < solid; yy++) out.put(x, yy, z, StateIds.AIR, Layer.LINK_AIR);
            for (int yy = s.rise == 0 ? solid : Math.max(solid, floor + 5); yy < y; yy++) stone(style.roof, x, yy, z);
            Slope below = slope(x - s.dx, z - s.dz);
            Style.Mix mix = s.rise == 0 ? style.ridge : style.roof;
            if (s.ridge) out.put(x, y, z, style.ridge.slab(seed, x, y, z, 0) + "[type=bottom,waterlogged=false]", Layer.LINK);
            else if (below != null && roofAt(x - s.dx, z - s.dz, below) >= y) stone(mix, x, y, z);
            else out.put(x, y, z, PieceBuilder.stair(mix.stairs(seed, x, y, z, 0), PieceBuilder.toward(s.dx, s.dz)), Layer.LINK);
            // A gable closes the end against the building, over the door.
            for (Point p : new Point[]{a, b}) {
                if (p.socket == null || Math.abs((x - p.x) * p.dx + (z - p.z) * p.dz) > 0.25) continue;
                if (Math.abs((x - p.x) * p.dz + (z - p.z) * p.dx) > half + 0.25) continue;
                for (int yy = p.y + 4; yy < y; yy++) stone(yy == p.y + 4 ? style.trim : style.wall, x, yy, z);
            }
        }
    }

    // ---- Timber ----------------------------------------------------------------------------------

    private void timber(int x, int z, double t, double c) {
        if (!within(c)) return;
        double level = level(t);
        int full = (int) Math.floor(level) - 1, land = ground.y(x, z);
        boolean rim = edge(c), rope = k.kind == Link.Kind.ROPE;
        String slab = style.timberSlab, log = style.timberLog;
        // A deck one slab thick, on the upper or lower half of its block.
        boolean low = level - Math.floor(level) > 0.25;
        int at = low ? full + 1 : full;
        out.put(x, at, z, rope || !rim ? slab + "[type=" + (low ? "bottom" : "top") + ",waterlogged=false]" : style.timber, Layer.LINK);
        air(x, at + 1, at + 3, z);
        double off = pierOff(t);
        if (rim) {
            boolean post = rope ? t < 0.6 || t > length - 0.6 : off <= 0.5;
            out.put(x, at + 1, z, post ? log + "[axis=y]" : fence(style.timberFence), Layer.LINK);
            if (post) {
                out.put(x, at + 2, z, fence(style.timberFence), Layer.LINK);
                if (rope || Math.floorMod(Math.round(t), 10) < 5) out.put(x, at + 3, z, "minecraft:lantern[hanging=false,waterlogged=false]", Layer.LINK);
            }
        }
        if (rope) return;
        if (off > 0.5) {
            // Girts tie tall bents to one another.
            String girt = log + "[axis=" + (Math.abs(ux) > Math.abs(uz) ? "x" : "z") + "]";
            if (rim) for (int y = at - 12; y > land + 3; y -= 12) out.put(x, y, z, girt, Layer.LINK);
            return;
        }
        if (rim) {
            for (int y = land + 2; y < at; y++) out.put(x, y, z, log + "[axis=y]", Layer.LINK);
            for (int y = land - 1; y <= Math.min(land + 1, at - 1); y++) stone(style.plinth, x, y, z);
        } else {
            String across = log + "[axis=" + (Math.abs(ux) > Math.abs(uz) ? "z" : "x") + "]";
            for (int y = at - 1; y > land; y -= 6) out.put(x, y, z, across, Layer.LINK);
        }
    }

    private static String fence(String name) {
        return name + "[east=false,north=false,south=false,waterlogged=false,west=false]";
    }

    // ---- Curtain wall ----------------------------------------------------------------------------

    /** The wall-walk's level at each block along: the land plus the wall's height, tied to both ends. */
    private void profile() {
        int n = (int) Math.ceil(length) + 1;
        walls = new int[n];
        for (int i = 0; i < n; i++) {
            int high = Integer.MIN_VALUE;
            for (int c = -half; c <= half; c++) {
                high = Math.max(high, ground.y((int) Math.round(a.ox() + ux * i - uz * c), (int) Math.round(a.oz() + uz * i + ux * c)));
            }
            walls[i] = high + 1 + k.height;
        }
        // Steps come in fours, so the walk is landings and short flights rather than a ragged slope.
        for (int i = 0; i < n; i += 5) {
            int high = Integer.MIN_VALUE;
            for (int j = i; j < Math.min(n, i + 5); j++) high = Math.max(high, walls[j]);
            for (int j = i; j < Math.min(n, i + 5); j++) walls[j] = high;
        }
        for (int i = 1; i < n; i++) walls[i] = Math.max(walls[i], walls[i - 1] - 1);
        for (int i = n - 2; i >= 0; i--) walls[i] = Math.max(walls[i], walls[i + 1] - 1);
        for (int i = 0; i < n; i++) {
            // An end on a building must meet its floor; one on open ground stands to full height.
            if (a.socket != null) walls[i] = Math.clamp(walls[i], a.y - i, a.y + i);
            if (b.socket != null) walls[i] = Math.clamp(walls[i], b.y - (n - 1 - i), b.y + (n - 1 - i));
        }
    }

    private int walkAt(double t) {
        return walls[Math.clamp((int) Math.round(t), 0, walls.length - 1)];
    }

    private void wall(int x, int z, double t, double c) {
        if (!within(c)) return;
        int walk = walkAt(t), land = ground.y(x, z);
        boolean rim = edge(c);
        for (int y = land - 1; y < walk; y++) stone(y <= land + 1 ? style.plinth : y == walk - 1 ? style.trim : style.wall, x, y, z);
        air(x, walk, walk + 2, z);
        int next = walkAt(t + 1), prev = walkAt(t - 1);
        if (rim) {
            int high = Math.max(walk, Math.max(next, prev));
            for (int y = walk; y <= high; y++) stone(style.wall, x, y, z);
            if (Math.floorMod((int) Math.floor(t), 4) < 2) {
                stone(style.wall, x, high + 1, z);
                out.put(x, high + 2, z, style.trim.slab(seed, x, high + 2, z, 0) + "[type=bottom,waterlogged=false]", Layer.LINK);
            }
        } else if (next > walk || prev > walk) {
            double s = next > walk ? 1 : -1;
            out.put(x, walk, z, PieceBuilder.stair(style.trim.stairs(seed, x, walk, z, 0), cardinal(ux * s, uz * s)), Layer.LINK);
        }
    }

    // ---- Steps -----------------------------------------------------------------------------------

    private void steps(int x, int z, double t, double c) {
        if (!within(c)) return;
        int here = stepAt(t), land = ground.y(x, z);
        boolean rim = edge(c) && half >= 2;
        for (int y = Math.min(land, here - 1) - (here > land ? 1 : 0); y < here; y++) stone(y == here - 1 ? style.trim : style.wall, x, y, z);
        air(x, here, Math.max(here + 3, Math.min(land + 1, here + 16)), z);
        double s = rise >= 0 ? 1 : -1;
        if (stepAt(t + s) > here) {
            out.put(x, here, z, PieceBuilder.stair(style.trim.stairs(seed, x, here, z, 0), cardinal(ux * s, uz * s)), Layer.LINK);
            if (rim) stone(style.wall, x, here, z);
        }
        int rail = here + (stepAt(t + s) > here ? 1 : 0);
        if (rim && here - land > 2) out.put(x, rail, z, style.trim.wall(seed, x, here, z, 0), Layer.LINK);
        // A lamp on both sides every so often leads the eye up the flight.
        if (rim && lampAt(x, z, t, c)) {
            out.put(x, rail, z, style.trim.block(seed, x, rail, z, 0), Layer.LINK);
            out.put(x, rail + 1, z, "minecraft:lantern[hanging=false,waterlogged=false]", Layer.LINK);
        }
    }

    // ---- Paths -----------------------------------------------------------------------------------

    private double[] grades;

    /** The path's level at each block along: the land, smoothed, never steeper than a slab at a time, and tied to both ends. */
    private void grade() {
        int n = (int) Math.ceil(length) + 1;
        double[] land = new double[n];
        for (int i = 0; i < n; i++) land[i] = ground.y((int) Math.round(a.ox() + ux * i), (int) Math.round(a.oz() + uz * i)) + 1;
        grades = new double[n];
        for (int i = 0; i < n; i++) {
            double sum = 0;
            int m = 0;
            for (int j = Math.max(0, i - 5); j <= Math.min(n - 1, i + 5); j++, m++) sum += land[j];
            double off = Math.max(0, i - 1) * 0.5, left = Math.max(0, n - 2 - i) * 0.5;
            grades[i] = Math.clamp(Math.clamp(sum / m, a.y - off, a.y + off), b.y - left, b.y + left);
        }
        for (int i = 1; i < n; i++) grades[i] = Math.clamp(grades[i], grades[i - 1] - 0.5, grades[i - 1] + 0.5);
        for (int i = n - 2; i >= 0; i--) grades[i] = Math.clamp(grades[i], grades[i + 1] - 0.5, grades[i + 1] + 0.5);
        // Small ups and downs on the way are evened out; a real hill or hollow is followed.
        double[] up = new double[n], down;
        for (int i = 0; i < n; i++) up[i] = Math.clamp(grades[i], Math.min(a.y, b.y), Math.max(a.y, b.y));
        double[] kept = up.clone();
        down = up.clone();
        double s = b.y >= a.y ? 1 : -1, most = 0;
        for (int i = 1; i < n; i++) up[i] = s * Math.max(s * up[i], s * up[i - 1]);
        for (int i = n - 2; i >= 0; i--) down[i] = s * Math.min(s * down[i], s * down[i + 1]);
        for (int i = 0; i < n; i++) most = Math.max(most, Math.max(Math.abs(up[i] - down[i]), Math.abs(kept[i] - grades[i])));
        if (most <= 4) for (int i = 0; i < n; i++) grades[i] = (up[i] + down[i]) / 2;
    }

    private double gradeAt(double t) {
        return Math.round(grades[Math.clamp((int) Math.round(t), 0, grades.length - 1)] * 2) / 2.0;
    }

    private void path(int x, int z, double t, double c) {
        double level = gradeAt(t);
        int land = ground.y(x, z);
        if (!within(c)) {
            // Undergrowth is kept back from the edges; a trunk in the way takes its tree with it.
            for (int y = land + 1; y <= land + 2; y++) out.put(x, y, z, StateIds.AIR, Layer.CUT);
            return;
        }
        boolean rim = edge(c);
        int full = deck(x, z, level, rim ? style.trim : style.floorField);
        column(style.plinth, x, Math.min(land, full), full - 1, z);
        if (rim && lampAt(x, z, t, c)) {
            int at = level > Math.floor(level) + 0.25 ? full + 2 : full + 1;
            out.put(x, at - 1, z, style.trim.block(seed, x, at - 1, z, 0), Layer.LINK);
            out.put(x, at, z, style.trim.wall(seed, x, at, z, 0) + "[east=none,north=none,south=none,up=true,waterlogged=false,west=none]", Layer.LINK);
            out.put(x, at + 1, z, "minecraft:lantern[hanging=false,waterlogged=false]", Layer.LINK);
        }
    }

    /** Level paving at the top of a flight, as far as the yard it leaves goes: the stair opens the yard's edge, not a trench in it. */
    private int lead;

    private void lead() {
        Point top = rise < 0 ? a : b;
        if (rise == 0 || top.socket == null) return;
        int most = (int) (length - Math.abs(rise) - 2);
        for (int i = 0; i <= most; i++) {
            double t = rise < 0 ? i : length - i;
            int high = Integer.MIN_VALUE;
            for (int c = -half; c <= half; c++) {
                high = Math.max(high, ground.y((int) Math.round(a.ox() + ux * t - uz * c), (int) Math.round(a.oz() + uz * t + ux * c)));
            }
            if (high < top.y - 1) return;
            lead = i + 1;
        }
    }

    /** The level of the flight, always worked out from its foot so that both ends meet their floors whichever way it was drawn. */
    private int stepAt(double t) {
        double up = Math.round(rise >= 0 ? t : length - t) + 0.5;
        // One extra level of run, so the last tread is flush with the floor it leads to.
        double n = Math.round(length) + 1 - lead, at = Math.clamp(up, 0, n);
        int tall = Math.abs(rise);
        // A long flight with run to spare rests at a landing every dozen steps.
        int rests = Math.clamp((int) Math.min((tall - 1) / 12, (n - tall) / 5), 0, 9);
        double each = (n - rests * 5) / (rests + 1), whole = Math.floor(at / (each + 5));
        double f = Math.clamp((whole * each + Math.min(each, at - whole * (each + 5))) / (n - rests * 5), 0, 1);
        return Math.min(a.y, b.y) + (int) Math.floor(tall * f + 1e-6);
    }

    // ---- Ends ------------------------------------------------------------------------------------

    private void landingCell(Point p, int x, int z) {
        double side = Math.abs((x - p.x) * p.dz + (z - p.z) * p.dx);
        boolean rim = side > half - 0.5;
        int land = ground.y(x, z), full = p.y - 1;
        if (k.kind.timber()) {
            out.put(x, full, z, style.timber, Layer.LINK);
            air(x, full + 1, full + 3, z);
            if (rim) out.put(x, full + 1, z, fence(style.timberFence), Layer.LINK);
            return;
        }
        stone(rim ? style.trim : style.floorField, x, full, z);
        air(x, full + 1, full + 3, z);
        double off = (x - p.x) * p.dx + (z - p.z) * p.dz;
        boolean solid = k.kind == Link.Kind.WALL || k.kind == Link.Kind.STEPS || k.kind == Link.Kind.PATH || full - land <= 6;
        // Corbelled off the building it meets, or carried down where the ground is close.
        int deep = solid ? full - land + 1 : (int) (6 - 1.5 * off);
        column(style.wall, x, full - deep, full - 1, z);
        if (!rim) return;
        if (k.kind == Link.Kind.GALLERY) {
            stone(style.trim, x, full + 1, z);
            for (int y = full + 2; y < full + 6; y++) stone(style.wall, x, y, z);
            stone(style.trim, x, full + 6, z);
        } else if (k.kind != Link.Kind.STEPS && k.kind != Link.Kind.PATH) {
            stone(style.trim, x, full + 1, z);
            if (k.kind == Link.Kind.WALL || k.crenellated) stone(style.wall, x, full + 2, z);
        }
    }

    /** Opens the building where the link arrives: a pointed doorway through a wall, a gap in a parapet. */
    private void doorway(Point p) {
        Socket s = p.socket;
        if (s == null || s.kind() == Socket.Kind.DOOR) return;
        int w = Math.max(1, Math.min(Math.min(k.width - 2, s.width()), 5) - 1 | 1) / 2, high = w >= 2 ? 4 : 3;
        boolean framed = s.kind() == Socket.Kind.FLOOR && s.depth() > 0;
        for (int in = -1; in < Math.max(1, s.depth()); in++) for (int c = -w - 1; c <= w + 1; c++) {
            int x = s.x() - s.dx() * in + (s.dz() != 0 ? c : 0), z = s.z() - s.dz() * in + (s.dx() != 0 ? c : 0);
            boolean jamb = Math.abs(c) == w + 1;
            if (in < 0) {
                // Clears a sill or buttress standing proud, but leaves the link's own landing be.
                if (!jamb) for (int y = 0; y < 3; y++) out.put(x, s.y() + y, z, StateIds.AIR, Layer.DOORWAY);
                continue;
            }
            for (int y = 0; y <= high; y++) {
                boolean open = !jamb && y < high && !(framed && w > 0 && Math.abs(c) == w && y == high - 1);
                if (open) out.put(x, s.y() + y, z, StateIds.AIR, Layer.DOORWAY);
                else if (framed) out.put(x, s.y() + y, z, style.trim.block(seed, x, s.y() + y, z, 0), Layer.DOORSTEP);
            }
            if (!jamb) out.put(x, s.y() - 1, z, style.trim.block(seed, x, s.y() - 1, z, 0), Layer.DOORSTEP);
        }
    }

    private static String cardinal(double x, double z) {
        return Math.abs(x) >= Math.abs(z) - 1e-6 ? x > 0 ? "east" : "west" : z > 0 ? "south" : "north";
    }

    /** The best pair of places to join two buildings: near level, facing each other, close, and in keeping with the link. */
    static Socket[] pair(List<Socket> from, List<Socket> to, Link.Kind kind) {
        Socket[] best = null;
        double cost = Double.MAX_VALUE;
        for (Socket s : from) for (Socket e : to) {
            Point p = Point.of(s, 1), q = Point.of(e, 2);
            if (!problem(kind, p, q).isEmpty()) continue;
            double dx = q.ox() - p.ox(), dz = q.oz() - p.oz(), l = Math.hypot(dx, dz);
            double facing = (dx * s.dx() + dz * s.dz()) / l - (dx * e.dx() + dz * e.dz()) / l;
            double score = l * 0.5 + Math.abs(e.y() - s.y()) * 1.6 + (2 - facing) * 25 + wants(s, kind) + wants(e, kind)
                    - Math.min(s.width(), e.width()) * 0.4;
            if (score < cost) {
                cost = score;
                best = new Socket[]{s, e};
            }
        }
        return best;
    }

    private static double wants(Socket s, Link.Kind kind) {
        return switch (kind) {
            case WALL -> s.kind() == Socket.Kind.DECK ? 0 : 8;
            case STEPS -> s.kind() == Socket.Kind.DOOR ? 0 : 10;
            // A door somebody has put there is there to be used; one the building came with is its way in from the street.
            default -> s.kind() != Socket.Kind.DOOR ? 0 : s.id().contains(".d") ? -4 : 12;
        };
    }
}
