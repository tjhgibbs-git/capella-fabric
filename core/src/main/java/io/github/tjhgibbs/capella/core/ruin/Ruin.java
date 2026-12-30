package io.github.tjhgibbs.capella.core.ruin;

import io.github.tjhgibbs.capella.core.blockstate.BlockState;
import io.github.tjhgibbs.capella.core.hash.Hash;
import io.github.tjhgibbs.capella.core.params.BuildingParams;
import io.github.tjhgibbs.capella.core.params.Params;
import io.github.tjhgibbs.capella.core.params.Params.Ruination;
import io.github.tjhgibbs.capella.core.raster.Volume;

import java.util.Arrays;
import java.util.BitSet;

/**
 * Brings a finished building down by as much as {@link Params#RUINATION} asks. It works on the placed blocks, so every
 * generator gets it, and reads the structure back out of them: what carries, what spans, where masses meet.
 *
 * <ol>
 *   <li>{@link Scars}: walls lose their tops in bites from the joins; roofs, vaults and floors open in the middle of their spans.</li>
 *   <li>{@link Breaches}: ways in through the outer wall.</li>
 *   <li>Glass, lamps and furniture go, first of all near the scars.</li>
 *   <li>{@link #settle}: whatever has lost its support falls, and stray crumbs with it ({@link Shards}). Nothing is left floating.</li>
 *   <li>{@link Rubble}: a little of what fell lies on the floor, low enough to walk over. The rest is gone.</li>
 *   <li>{@link Wear}: the broken edges are cracked and worn.</li>
 * </ol>
 *
 * <p>The same settings and seed always fall the same way, whichever way the building faces. Run before the volume is
 * normalised: stairs, walls and panes along a break need their shapes worked out again.
 */
public final class Ruin {
    private Ruin() {
    }

    /**
     * @param ground feet level of the ground floor; nothing below it is touched
     * @return whether any block changed
     */
    public static boolean apply(Volume v, BuildingParams p, int turns, int ground) {
        if (p.get(Params.RUINATION) == Ruination.INTACT) return false;
        RuinProfile r = RuinProfile.of(p, ground);
        RuinGrid g = new RuinGrid(v, turns, r.ground, r.foot, r.feet, r.edges || r.composed, r.edges);
        if (r.special != null) r.special.before(g, r);
        Scars scars = new Scars(g, r, p.seed());
        scars.walls();
        if (r.fall != null) r.fall.carve(scars);
        if (r.keepRoute) Route.keep(g);
        scars.spans();
        Breaches.open(g, r, scars, p.seed());
        if (r.special != null) r.special.broken(g, r, scars);
        contents(g, r, scars, p.seed());
        Shards.scraps(g, r);
        settle(g, r);
        if (Shards.shafts(g, r)) settle(g, r);
        g.unhung();
        g.commit();
        if (r.special != null) r.special.fallen(g, r);
        Rubble.lay(g, r, scars, p.seed());
        Wear.apply(g, r, p.seed());
        return true;
    }

    /** Takes out glass, fittings and furniture, in clusters and by preference near a scar. */
    private static void contents(RuinGrid g, RuinProfile r, Scars scars, double seed) {
        for (int y = g.ground; y < g.sy; y++) for (int z = 0; z < g.sz; z++) for (int x = 0; x < g.sx; x++) {
            byte k = g.now(x, y, z);
            if (k == RuinGrid.AIR || k == RuinGrid.STONE || k == RuinGrid.WATER) continue;
            if (g.kept[g.at(x, y, z)]) continue;
            double near = 0.35 * scars.scar[z * g.sx + x];
            double luck = 0.5 + 0.5 * Scars.spread(Hash.noise3(seed, "ruin-things", x, y, z, 4));
            if (k == RuinGrid.GLASS) {
                if (luck < r.glassLoss + near) g.clear(x, y, z);
            } else if (k == RuinGrid.FITTING) {
                boolean upper = "upper".equals(g.state(x, y, z).prop("half")) && g.state(x, y, z).name.endsWith("_door");
                double door = Hash.hash(seed, "ruin-door", x, upper ? y - 1 : y, z);
                if ((g.state(x, y, z).name.endsWith("_door") ? door : luck) < r.fittingLoss + near) g.clear(x, y, z);
            } else if (y >= g.foot && furniture(g, x, y, z) && luck < r.furnitureLoss + near) g.clear(x, y, z);
        }
    }

    /** Low timber standing on a floor with nothing on it: pews, tables, crates. */
    private static boolean furniture(RuinGrid g, int x, int y, int z) {
        int top = y, low = y;
        while (g.before(x, top + 1, z) == RuinGrid.TIMBER) top++;
        while (low > 0 && g.before(x, low - 1, z) == RuinGrid.TIMBER) low--;
        // The first steps of a stair look the same, but lead on up.
        for (int d = 0; d < 4; d++) if (g.before(x + RuinGrid.SIDES[d][0], top + 1, z + RuinGrid.SIDES[d][2]) == RuinGrid.TIMBER) return false;
        return top - low < 2 && low > 0 && g.before(x, low - 1, z) == RuinGrid.STONE && g.hang[g.at(x, low, z)] == 0
                && !RuinGrid.blocks(g.before(x, top + 1, z)) && !RuinGrid.blocks(g.before(x, top + 2, z));
    }

    /** Drops what nothing holds, until nothing more falls. */
    static void settle(RuinGrid g, RuinProfile r) {
        crumbs(g);
        // Mostly one look is enough: what leaned on a fallen block hangs further still, and falls with it. But what was built on
        // bare posts has no measure of its own for those, and is only found adrift once its neighbour has gone: so look again.
        int from = g.ground * g.sx * g.sz, fell = 1, n = 0;
        while (fell > 0) {
            fell = 0;
            short[] now = g.hang(g.is, false), braced = g.hang(g.is, true);
            for (int i = from; i < now.length; i++)
                if (RuinGrid.solid(g.is[i]) && (now[i] == RuinGrid.FAR || now[i] > g.hang[i] + r.slack
                        || g.braced[i] != RuinGrid.FAR && braced[i] > g.braced[i] + r.slack)) {
                    g.is[i] = RuinGrid.AIR;
                    fell++;
                }
            if (r.slack == 0) fell += ridges(g, now);
        }
        // Panes and fittings carry nothing, so they go last.
        int[] light = new int[1024];
        for (int i = from; i < g.is.length; i++) if (g.is[i] == RuinGrid.GLASS || g.is[i] == RuinGrid.FITTING) {
            if (n == light.length) light = Arrays.copyOf(light, n * 2);
            light[n++] = i;
        }
        light = Arrays.copyOf(light, n);
        while (loose(g, light) + adrift(g, light) > 0) ;
    }

    /** A light roof's ridge lies on the slopes at both sides of it. With those gone it does not reach out into the open. */
    private static int ridges(RuinGrid g, short[] hang) {
        int fell = 0;
        for (int y = g.foot + 1; y < g.sy; y++) for (int z = 0; z < g.sz; z++) for (int x = 0; x < g.sx; x++) {
            int i = g.at(x, y, z);
            if (!RuinGrid.solid(g.is[i]) || g.apart[i] || g.kept[i] || hang[i] <= 2 || RuinGrid.solid(g.now(x, y - 1, z))) continue;
            boolean roof = true, leans = false;
            for (int up = y + 2; roof && up < g.sy; up++) roof = !RuinGrid.solid(g.before(x, up, z));
            boolean[] side = new boolean[4];
            for (int s = 0; s < 4; s++) {
                int nx = x + RuinGrid.SIDES[s][0], nz = z + RuinGrid.SIDES[s][2];
                side[s] = RuinGrid.solid(g.now(nx, y, nz));
                leans |= RuinGrid.solid(g.now(nx, y - 1, nz));
            }
            if (!roof || leans || side[0] && side[1] || side[2] && side[3]) continue;
            g.is[i] = RuinGrid.AIR;
            fell++;
        }
        return fell;
    }

    /** Single blocks left sticking out of a break, which read as noise, and pinholes in what is left. */
    private static void crumbs(RuinGrid g) {
        for (int round = 0; round < 3; round++) {
            byte[] was = g.is.clone();
            for (int y = g.ground; y < g.sy; y++) for (int z = 0; z < g.sz; z++) for (int x = 0; x < g.sx; x++) {
                int i = g.at(x, y, z), held = 0, before = 0;
                if (!RuinGrid.solid(g.was[i]) || g.kept[i]) continue;
                for (int[] s : RuinGrid.SIDES) {
                    int nx = x + s[0], ny = y + s[1], nz = z + s[2];
                    if (!g.in(nx, ny, nz)) continue;
                    if (RuinGrid.solid(was[g.at(nx, ny, nz)])) held++;
                    if (RuinGrid.solid(g.before(nx, ny, nz))) before++;
                }
                if (RuinGrid.solid(was[i])) {
                    if (held <= 1 && before >= 3) g.is[i] = RuinGrid.AIR;
                } else if (held >= 5) g.is[i] = g.was[i];
            }
        }
    }

    /** Glass and fittings that have lost what they were fixed to. */
    private static int loose(RuinGrid g, int[] light) {
        int n = 0;
        for (int i : light) {
            byte k = g.is[i];
            if (k == RuinGrid.AIR) continue;
            int x = i % g.sx, z = i / g.sx % g.sz, y = i / (g.sx * g.sz);
            if (k == RuinGrid.GLASS ? !framed(g, x, y, z) : !fixed(g, x, y, z)) {
                g.is[i] = RuinGrid.AIR;
                n++;
            }
        }
        return n;
    }

    /** Panes and fittings that hold on to nothing but each other. */
    private static int adrift(RuinGrid g, int[] light) {
        BitSet held = new BitSet(g.is.length);
        int[] q = new int[light.length];
        int tail = 0;
        for (int i : light) if (g.is[i] != RuinGrid.AIR && touches(g, i)) {
            held.set(i);
            q[tail++] = i;
        }
        for (int head = 0; head < tail; head++) {
            int i = q[head], x = i % g.sx, z = i / g.sx % g.sz, y = i / (g.sx * g.sz);
            for (int[] s : RuinGrid.SIDES) {
                byte k = g.now(x + s[0], y + s[1], z + s[2]);
                if (k != RuinGrid.GLASS && k != RuinGrid.FITTING) continue;
                int o = g.at(x + s[0], y + s[1], z + s[2]);
                if (o < g.ground * g.sx * g.sz || held.get(o)) continue;
                held.set(o);
                q[tail++] = o;
            }
        }
        int n = 0;
        for (int i : light) if (g.is[i] != RuinGrid.AIR && !held.get(i)) {
            g.is[i] = RuinGrid.AIR;
            n++;
        }
        return n;
    }

    private static boolean touches(RuinGrid g, int i) {
        int x = i % g.sx, z = i / g.sx % g.sz, y = i / (g.sx * g.sz);
        for (int[] s : RuinGrid.SIDES) if (g.stands(x + s[0], y + s[1], z + s[2])) return true;
        return false;
    }

    /** A pane needs something left on two sides, or it is a shard in the air. */
    private static boolean framed(RuinGrid g, int x, int y, int z) {
        int n = 0;
        for (int[] s : RuinGrid.SIDES) if (RuinGrid.blocks(g.now(x + s[0], y + s[1], z + s[2]))) n++;
        return n >= 2;
    }

    private static boolean fixed(RuinGrid g, int x, int y, int z) {
        BlockState s = g.state(x, y, z);
        String n = s.name;
        boolean below = y == 0 || g.now(x, y - 1, z) != RuinGrid.AIR, above = g.now(x, y + 1, z) != RuinGrid.AIR;
        if (n.endsWith("lantern")) return "true".equals(s.prop("hanging")) ? above : below;
        if (n.endsWith("chain")) return above && (g.now(x, y + 1, z) != RuinGrid.FITTING || g.state(x, y + 1, z).name.endsWith("chain")) || sides(g, x, y, z) >= 1 && !"y".equals(s.prop("axis"));
        if (n.endsWith("ladder") || n.contains("wall_") || n.endsWith("_button") || n.endsWith("lever") || n.endsWith("tripwire_hook")) return sides(g, x, y, z) >= 1;
        if (n.endsWith("_door")) return "upper".equals(s.prop("half")) ? g.now(x, y - 1, z) == RuinGrid.FITTING : below && g.now(x, y + 1, z) == RuinGrid.FITTING;
        if (n.endsWith("trapdoor") || n.endsWith("_leaves") || n.endsWith("_shelf") || n.endsWith("_rod")) return below || above || sides(g, x, y, z) >= 1;
        return below;
    }

    private static int sides(RuinGrid g, int x, int y, int z) {
        int n = 0;
        for (int i = 0; i < 4; i++) if (g.stands(x + RuinGrid.SIDES[i][0], y, z + RuinGrid.SIDES[i][2])) n++;
        return n;
    }
}
