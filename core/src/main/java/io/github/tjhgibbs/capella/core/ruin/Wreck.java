package io.github.tjhgibbs.capella.core.ruin;

import io.github.tjhgibbs.capella.core.blockstate.BlockState;
import io.github.tjhgibbs.capella.core.hash.Hash;
import io.github.tjhgibbs.capella.core.params.Params.Ruination;
import io.github.tjhgibbs.capella.core.small.ShipPlan;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

/**
 * How a ship goes to pieces. Her rig is not masonry: sails tear upwards from the foot into rags on their yards, and a mast snaps at
 * one height and takes with it everything that hung on it. One of them may lie where it fell, from its stump over the rail and
 * down to the water, which is a way aboard. Her side is stove in at the waterline and never under it: what was dry stays dry.
 * Castles and decks fail as any building's do.
 */
final class Wreck implements RuinProfile.Special {
    private final ShipPlan s;
    private final Ruination state;
    private final double seed;
    /** The level each mast now ends at. */
    private final int[] cut;
    /** Per cell, one more than the mast that carries it; 0 for what is not rigging. */
    private byte[] of;

    Wreck(ShipPlan s, Ruination state, double seed) {
        this.s = s;
        this.state = state;
        this.seed = seed;
        cut = cuts();
    }

    // ---- The rig ------------------------------------------------------------------------------

    /** Where each mast snaps. With several, one goes first and one goes last. */
    private int[] cuts() {
        int n = s.masts().size(), first = n > 1 ? Hash.hashInt(0, n - 1, seed, "wreck-first") : 0;
        int last = n > 1 ? Math.floorMod(first + Hash.hashInt(1, n - 1, seed, "wreck-last"), n) : -1;
        int[] out = new int[n];
        for (int i = 0; i < n; i++) {
            ShipPlan.Mast m = s.masts().get(i);
            double h = Hash.hash(seed, "wreck-mast", i), up = switch (state) {
                case INTACT, WEATHERED -> 2;
                case BREACHED -> n == 1 ? 0.90 : i == first ? 0.28 + 0.2 * h : i == last || h < 0.5 ? 2 : 0.82;
                case RUINED -> i == last ? 0.74 + 0.1 * h : n == 1 ? 0.34 + 0.2 * h : 0.14 + 0.26 * h;
                case REMNANTS -> 0.07 + 0.13 * h;
            };
            int tall = m.top() - m.foot();
            out[i] = up > 1 ? Integer.MAX_VALUE : m.foot() + Math.max(2, (int) Math.round(tall * up));
            // A mast that keeps its yard keeps it for a reason: she still shows a rag of sail.
            if (up > 0.7 && up < 1 && m.crow() > 0) out[i] = Math.max(out[i], m.crow() + 2);
        }
        return out;
    }

    /** What is left of the cloth on a mast that still stands. */
    private double cloth() {
        return switch (state) {
            case INTACT -> 1;
            case WEATHERED -> 0.72;
            case BREACHED -> 0.45;
            case RUINED -> 0.24;
            case REMNANTS -> 0;
        };
    }

    @Override
    public void before(RuinGrid g, RuinProfile r) {
        // A ship has no roofs in steps: her stairs may all be kept, under the sky or not.
        if (state == Ruination.WEATHERED || state == Ruination.BREACHED) Ways.keep(g, true);
        mark(g);
        for (int i = 0; i < of.length; i++) if (of[i] != 0) {
            g.apart[i] = true;
            // Rope and spars hang as far out as they like, so long as they hang on something.
            g.hang[i] = g.braced[i] = RuinGrid.FAR;
        }
        sails(g);
        for (int y = g.ground; y < g.sy; y++) for (int z = 0; z < g.sz; z++) for (int x = 0; x < g.sx; x++) {
            int i = g.at(x, y, z);
            if (of[i] == 0 || g.is[i] == RuinGrid.AIR) continue;
            int up = y + g.v.minY, by = of[i] - 1;
            if (by == s.masts().size()) {
                // The bowsprit goes from its end.
                double left = state == Ruination.REMNANTS ? 0 : state == Ruination.RUINED ? 0.5 * Hash.hash(seed, "wreck-sprit") : 2;
                if (x + g.atX - s.length() > left * (g.sx + g.atX - s.length())) g.is[i] = RuinGrid.AIR;
                continue;
            }
            ShipPlan.Mast m = s.masts().get(by);
            if (cut[by] == Integer.MAX_VALUE) continue;
            int bx = x + g.atX, bz = z + g.atZ, off = Math.abs(bx - m.x()) + Math.abs(bz);
            boolean trunk = off <= m.r();
            // The heart of it stands in a splinter over the rest; its shrouds were made fast above the break.
            int end = cut[by] - (off > 0 && trunk ? 1 + Hash.hashInt(0, 2, seed, "wreck-splinter", bx, bz) : 0);
            boolean slack = !trunk && cut[by] < (m.crow() > 0 ? m.crow() : m.foot() + (m.top() - m.foot()) * 0.7) && !g.state(x, y, z).name.endsWith("ladder");
            if (up >= end || slack) g.is[i] = RuinGrid.AIR;
        }
    }

    /** Tells the rigging from the ship, and which mast each piece of it goes with: the one it is nearest to along the rigging itself. */
    private void mark(RuinGrid g) {
        of = new byte[g.is.length];
        ArrayDeque<int[]> q = new ArrayDeque<>();
        for (int n = 0; n < s.masts().size(); n++) {
            ShipPlan.Mast m = s.masts().get(n);
            for (int y = s.decks()[0]; y <= m.top() + 1; y++) for (int dz = -m.r(); dz <= m.r(); dz++) for (int dx = -m.r(); dx <= m.r(); dx++) {
                int x = m.x() + dx - g.atX, up = y - g.v.minY, z = dz - g.atZ;
                if (Math.abs(dx) + Math.abs(dz) > m.r() || g.before(x, up, z) != RuinGrid.TIMBER) continue;
                of[g.at(x, up, z)] = (byte) (n + 1);
                if (y >= m.foot()) q.add(new int[]{x, up, z});
            }
        }
        for (int round = 0; round < 2; round++) {
            while (!q.isEmpty()) {
                int[] c = q.poll();
                byte by = of[g.at(c[0], c[1], c[2])];
                for (int dy = -1; dy <= 1; dy++) for (int dz = -1; dz <= 1; dz++) for (int dx = -1; dx <= 1; dx++) {
                    int x = c[0] + dx, y = c[1] + dy, z = c[2] + dz;
                    if (!g.in(x, y, z) || of[g.at(x, y, z)] != 0 || !rigging(g, x, y, z)) continue;
                    of[g.at(x, y, z)] = by;
                    q.add(new int[]{x, y, z});
                }
            }
            // Whatever is left over hangs on the bowsprit.
            if (round == 0) for (int y = 0; y < g.sy; y++) for (int z = 0; z < g.sz; z++) for (int x = 0; x < g.sx; x++)
                if (x + g.atX >= s.length() + 2 && of[g.at(x, y, z)] == 0 && rigging(g, x, y, z)) {
                    of[g.at(x, y, z)] = (byte) (s.masts().size() + 1);
                    q.add(new int[]{x, y, z});
                }
        }
    }

    private boolean rigging(RuinGrid g, int x, int y, int z) {
        if (g.before(x, y, z) == RuinGrid.AIR) return false;
        int bx = x + g.atX, up = y + g.v.minY, deck = s.deckAt().applyAsInt(Math.max(0, Math.min(s.length() - 1, bx)));
        if (bx > s.length()) return up > s.weather();
        if (up >= deck + 3) return true;
        String n = g.state(x, y, z).name;
        if (up > deck && n.endsWith("ladder")) for (ShipPlan.Mast m : s.masts()) if (bx == m.x() - m.r() - 1 && z + g.atZ == 0 && up >= m.foot()) return true;
        // Shrouds come down outside the rail.
        return up > s.weather() && n.endsWith("_fence") && Math.abs(z + g.atZ) > s.side().applyAsInt(Math.max(0, Math.min(s.length() - 1, bx)), s.weather());
    }

    private static boolean cloth(BlockState b) {
        return b.name.contains("wool") || b.name.endsWith("terracotta") || b.name.contains("granite");
    }

    /** Tears each sail into strips that hang from its yard, or takes it whole when the yard has gone with the mast. */
    private void sails(RuinGrid g) {
        boolean[] seen = new boolean[of.length];
        int count = 0;
        for (int i = 0; i < of.length; i++) {
            if (of[i] == 0 || seen[i] || !cloth(state(g, i))) continue;
            List<int[]> sail = new ArrayList<>();
            ArrayDeque<int[]> q = new ArrayDeque<>();
            int layer = g.sx * g.sz;
            q.add(new int[]{i % g.sx, i / layer, i % layer / g.sx});
            seen[i] = true;
            int x0 = g.sx, x1 = 0, z0 = g.sz, z1 = 0, y0 = g.sy, y1 = 0;
            while (!q.isEmpty()) {
                int[] c = q.poll();
                sail.add(c);
                x0 = Math.min(x0, c[0]);
                x1 = Math.max(x1, c[0]);
                y0 = Math.min(y0, c[1]);
                y1 = Math.max(y1, c[1]);
                z0 = Math.min(z0, c[2]);
                z1 = Math.max(z1, c[2]);
                for (int dy = -1; dy <= 1; dy++) for (int dz = -1; dz <= 1; dz++) for (int dx = -1; dx <= 1; dx++) {
                    int x = c[0] + dx, y = c[1] + dy, z = c[2] + dz;
                    if (!g.in(x, y, z) || seen[g.at(x, y, z)] || of[g.at(x, y, z)] == 0 || !cloth(g.state(x, y, z))) continue;
                    seen[g.at(x, y, z)] = true;
                    q.add(new int[]{x, y, z});
                }
            }
            tear(g, sail, x1 - x0 > z1 - z0, y0, y1, count++);
        }
    }

    private void tear(RuinGrid g, List<int[]> sail, boolean along, int y0, int y1, int n) {
        int by = of[g.at(sail.get(0)[0], sail.get(0)[1], sail.get(0)[2])] - 1;
        boolean streamer = y1 - y0 < 3;
        double left = cloth();
        // Not every sail tears alike, and in time one is gone altogether.
        left *= 0.75 + 0.5 * Hash.hash(seed, "wreck-sail", n);
        boolean gone = by < s.masts().size() && cut[by] <= y1 + 1 + g.v.minY || streamer && state != Ruination.WEATHERED || state == Ruination.REMNANTS;
        int[] top = new int[g.sx + g.sz];
        Arrays.fill(top, -1);
        for (int[] c : sail) {
            int a = along ? c[0] : c[2];
            top[a] = Math.max(top[a], c[1]);
        }
        int high = Math.max(1, y1 - y0 + 1);
        for (int[] c : sail) {
            int a = along ? c[0] : c[2];
            double broad = Scars.spread(Hash.noise2(seed, "wreck-rag", a, n * 50, 5)), fine = Hash.hash(seed, "wreck-strip", a, n);
            double keep = high * Math.max(0, left + 0.30 * broad * Math.min(1, 2 * left)) + 3 * fine - 1;
            // Below the whole cloth it hangs in strips, two of cloth to one of daylight.
            boolean strip = Math.floorMod(a + n, 3) != 0;
            double depth = top[a] - c[1];
            if (gone || !streamer && depth > keep * (strip ? 1 : 0.6)) g.is[g.at(c[0], c[1], c[2])] = RuinGrid.AIR;
        }
    }

    private static BlockState state(RuinGrid g, int i) {
        int layer = g.sx * g.sz;
        return g.state(i % g.sx, i / layer, i % layer / g.sx);
    }

    // ---- The hull -----------------------------------------------------------------------------

    /** Holes in her side from the waterline up, into whatever deck lies there. */
    @Override
    public void broken(RuinGrid g, RuinProfile r, Scars scars) {
        int holes = switch (state) {
            case INTACT, WEATHERED -> 0;
            case BREACHED -> 1;
            case RUINED -> s.length() >= 60 ? 3 : 2;
            case REMNANTS -> s.length() >= 60 ? 4 : 2;
        };
        List<int[]> made = new ArrayList<>();
        int top = s.weather() < 5 ? s.weather() + 2 : s.weather() - 1;
        for (int n = 0; n < 40 && made.size() < holes; n++) {
            int x = (int) (s.length() * (0.16 + 0.66 * Hash.hash(seed, "wreck-hole", n))), side = Hash.hash(seed, "wreck-side", n) < 0.5 ? -1 : 1;
            boolean clear = true;
            for (int[] o : made) clear &= Math.abs(o[0] - x) > Math.max(5, s.length() / 6) || o[1] != side && Math.abs(o[0] - x) > 3;
            if (!clear) continue;
            made.add(new int[]{x, side});
            double half = Math.min(4.5, 1.2 + s.length() / 34.0) * (0.8 + 0.4 * Hash.hash(seed, "wreck-hole-wide", n));
            for (int up = 0; up < top; up++) for (int bx = (int) (x - half - 2); bx <= x + half + 2; bx++) {
                // Wide at the water and ragged above, as a side that was driven on to a rock.
                double e = Math.abs(bx - x + 0.8 * Scars.spread(Hash.noise2(seed, "wreck-edge", bx, up + 40 * n, 2.5))) / half, h = (up + 0.5) / top;
                if (e * e + 0.75 * h * h > 1) continue;
                int out = s.side().applyAsInt(bx, up);
                for (int bz = out + 1; bz >= Math.max(1, out - 2); bz--) g.clear(bx - g.atX, up - g.v.minY, side * bz - g.atZ);
            }
        }
    }

    /** The mast that fell last lies where it went: from its stump over the rail to the water. */
    @Override
    public void fallen(RuinGrid g, RuinProfile r) {
        if (state != Ruination.RUINED && state != Ruination.REMNANTS || s.half() < 3) return;
        for (int n = 0; n < s.masts().size(); n++) {
            ShipPlan.Mast m = s.masts().get(n);
            if (m.foot() != s.weather()) continue;
            int from = Math.min(cut[n] - 1, m.foot() + 3 + s.half() * 2 / 5), side = Hash.hash(seed, "wreck-fall", n) < 0.5 ? -1 : 1;
            double skew = -0.7 + 1.4 * Hash.hash(seed, "wreck-skew", n);
            BlockState log = null;
            for (int y = m.foot(); y <= from; y++) if (g.now(m.x() - g.atX, y - g.v.minY, -g.atZ) == RuinGrid.TIMBER) log = g.state(m.x() - g.atX, y - g.v.minY, -g.atZ);
            if (log == null || !log.name.endsWith("_log")) return;
            while (from > m.foot() && g.now(m.x() - g.atX, from - g.v.minY, -g.atZ) != RuinGrid.TIMBER) from--;
            int rail = s.weather() + 2, breadth = s.side().applyAsInt(m.x(), s.weather());
            // It bears on the stump and on the rail, and slopes on at the same rate until it is under.
            double fall = Math.max(0.35, (from - rail) / (double) Math.max(1, breadth));
            int length = (int) Math.min(m.top() - m.foot(), breadth + (rail + 1) / fall), x = m.x(), y = from, z = 0;
            String axis = g.turns % 2 == 0 ? "z" : "x";
            BlockState spar = new BlockState(log.name, Map.of("axis", axis));
            for (int i = 1; i <= length; i++) {
                int nx = (int) Math.round(m.x() + skew * i), ny = (int) Math.floor(from + 0.5 - fall * i);
                // Every step shares a face with the one before.
                if (!lay(g, x, y, side * i, spar)) return;
                z = i;
                if (nx != x && !lay(g, x = nx, y, side * z, spar)) return;
                if (ny != y && !lay(g, x, y = ny, side * z, spar)) return;
                if (y < 0) return;
            }
            return;
        }
    }

    private boolean lay(RuinGrid g, int bx, int up, int bz, BlockState spar) {
        int x = bx - g.atX, y = up - g.v.minY, z = bz - g.atZ;
        if (!g.in(x, y, z) || y < g.ground) return false;
        if (!RuinGrid.solid(g.now(x, y, z))) g.put(x, y, z, spar);
        return true;
    }
}
