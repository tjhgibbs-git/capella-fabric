package io.github.tjhgibbs.capella.core.small;

import io.github.tjhgibbs.capella.core.blockstate.BlockState;
import io.github.tjhgibbs.capella.core.blockstate.Blockstates;
import io.github.tjhgibbs.capella.core.hash.Hash;
import io.github.tjhgibbs.capella.core.params.BuildingParams;
import io.github.tjhgibbs.capella.core.params.Params;
import io.github.tjhgibbs.capella.core.raster.RasterPass;
import io.github.tjhgibbs.capella.core.raster.Volume;
import io.github.tjhgibbs.capella.core.small.SmallChurch.Face;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * What the larger parish-scale churches ({@link TownChurch}, {@link RoundChurch}, {@link StaveChurch}) are built with: dressed
 * openings, stepped buttresses, walkable low roofs, newel stairs and a plinth. Unlike {@link SmallChurch} they draw all their own
 * detail and are not passed through the detailer, so what is plain wall here is meant to be.
 *
 * <p>Frame: +x east along the nave, +z south, y up; a level {@code y} is where feet go, its floor blocks at {@code y - 1}; the
 * west door's threshold at the origin.
 */
abstract class ChurchKit {
    final BuildingParams p;
    final Style st;
    final Style.Mix masonry;
    private final boolean seams;
    final Mason m;
    final double seed;
    final boolean furnished;
    /** Cells below the floor to be kept as air when pasted into ground. */
    private final List<int[]> dug = new ArrayList<>();
    /** Ground cells the plinth passes by: buttress feet. */
    private final Set<Long> feet = new HashSet<>();

    ChurchKit(BuildingParams p) {
        this.p = p;
        this.st = Style.of(p.get(Params.STONE)).withRoof(p.get(Params.ROOFING));
        // Neighbours in value only: an odd light or brown block in every few is weathering on a small wall and spots on a large one.
        this.masonry = st.wall.without("stone", "mossy_stone_bricks", "mud_bricks", "chiseled_sandstone", "diorite", "packed_ice_bricks", "cobbled_deepslate");
        this.seams = switch (p.get(Params.ROOFING)) {
            case SLATE, RED -> true;
            case MATCH -> p.get(Params.STONE) != Params.Stone.SANDSTONE && p.get(Params.STONE) != Params.Stone.FROST && p.get(Params.STONE) != Params.Stone.DEEPSLATE;
            default -> false;
        };
        this.seed = p.seed();
        this.m = new Mason(p.seed());
        this.furnished = p.bool(Params.FURNISHINGS);
    }

    /** One of the three, turned; the caller finishes and normalises it. */
    static ChurchKit of(BuildingParams p) {
        ChurchKit k = switch (p.get(Params.TYPE)) {
            case TOWN_CHURCH -> new TownChurch(p);
            case ROUND_CHURCH -> new RoundChurch(p);
            case STAVE_CHURCH -> new StaveChurch(p);
            default -> throw new IllegalArgumentException("not one of these churches: " + p.get(Params.TYPE));
        };
        k.build();
        return k;
    }

    static Volume build(BuildingParams p, int turns) {
        ChurchKit k = of(p);
        Volume v = k.m.toVolume(turns);
        BlockState air = Blockstates.makeState("minecraft:cave_air");
        for (int[] c : k.dug) {
            int x = c[0], z = c[2];
            for (int i = 0; i < Math.floorMod(turns, 4); i++) {
                int nx = -z;
                z = x;
                x = nx;
            }
            if (v.contains(x, c[1], z) && v.isAirAt(x, c[1], z)) v.set(x, c[1], z, air, RasterPass.DECORATION);
        }
        return v;
    }

    abstract void build();

    /** Somewhere a visitor should be able to walk to, for the tests: feet at (x, y, z). */
    record Place(String name, int x, int y, int z) {
    }

    final List<Place> places = new ArrayList<>();

    void place(String name, int x, int y, int z) {
        places.add(new Place(name, x, y, z));
    }

    /** The carpet up the middle of a church in this stone. */
    String runner() {
        return p.get(Params.STONE) == Params.Stone.SANDSTONE ? "minecraft:red_carpet" : st.carpet;
    }

    /** A size setting put inside the type's range. */
    int size(io.github.tjhgibbs.capella.core.params.Param.Int which) {
        int[] r = Params.range(which, p.get(Params.TYPE));
        return clamp(p.integer(which), r[0], r[1]);
    }

    static int clamp(int v, int lo, int hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    static int odd(int n) {
        return n % 2 == 0 ? n - 1 : n;
    }

    /** 0 to 1, always the same for the same seed and keys. */
    double roll(String key, int... at) {
        Object[] k = new Object[at.length + 1];
        k[0] = key;
        for (int i = 0; i < at.length; i++) k[i + 1] = at[i];
        return Hash.hash(seed, k);
    }

    // ---- materials ----------------------------------------------------------------------------

    /** Walls darken a little toward the ground. */
    static double grad(int y) {
        return y <= 0 ? 0.18 : y <= 2 ? 0.1 : y <= 4 ? 0.04 : 0;
    }

    void wall(int x, int y, int z) {
        m.set(x, y, z, masonry.block(seed, x, y, z, grad(y)));
    }

    void wallStairs(int x, int y, int z, String facing, boolean top) {
        m.stairs(x, y, z, masonry.stairs(seed, x, y, z, 0), facing, top);
    }

    void trim(int x, int y, int z) {
        m.set(x, y, z, st.trim.block(seed, x, y, z, 0));
    }

    void trimStairs(int x, int y, int z, String facing, boolean top) {
        m.stairs(x, y, z, st.trim.stairs(seed, x, y, z, 0), facing, top);
    }

    void trimSlab(int x, int y, int z, boolean top) {
        m.slab(x, y, z, st.trim.slab(seed, x, y, z, 0), top);
    }

    void trimWall(int x, int y, int z) {
        m.set(x, y, z, st.trim.wall(seed, x, y, z, 0));
    }

    void base(int x, int y, int z) {
        m.set(x, y, z, st.plinth.block(seed, x, y, z, 0));
    }

    void baseStairs(int x, int y, int z, String facing, boolean top) {
        m.stairs(x, y, z, st.plinth.stairs(seed, x, y, z, 0), facing, top);
    }

    void roof(int x, int y, int z) {
        m.set(x, y, z, st.roof.block(seed, x, y, z, 0));
    }

    void roofStairs(int x, int y, int z, String facing, boolean top) {
        m.stairs(x, y, z, st.roof.stairs(seed, x, y, z, 0), facing, top);
    }

    void post(int x, int y, int z) {
        m.set(x, y, z, st.timberLog, "axis", "y");
    }

    void beam(int x, int y, int z, boolean alongX) {
        m.set(x, y, z, st.timberLog, "axis", alongX ? "x" : "z");
    }

    void timberStairs(int x, int y, int z, String facing, boolean top) {
        m.stairs(x, y, z, st.timberStairs, facing, top);
    }

    /** A church floor: a border by the walls, flags within. */
    void flag(int x, int y, int z, boolean border) {
        String quiet = switch (p.get(Params.STONE)) {
            // These stones' accents are bright enough to shout from a whole nave floor.
            case SANDSTONE -> "minecraft:cut_sandstone";
            case BLACKSTONE -> "minecraft:polished_blackstone_bricks";
            default -> null;
        };
        boolean even = Math.floorMod(x + z, 2) == 0;
        if (!border && !even && quiet != null) m.set(x, y, z, quiet);
        else m.set(x, y, z, (border ? st.floorBorder : even ? st.floorField : st.floorAccent).block(seed, x, y, z, 0));
    }

    /** Dug out of the ground. */
    void dig(int x, int y, int z) {
        m.clear(x, y, z);
        dug.add(new int[]{x, y, z});
    }

    // ---- openings -----------------------------------------------------------------------------

    /** The block of a wall face at {@code o} along it and {@code depth} in (0 the outer layer, -1 a block proud). */
    static int fx(Face f, int o, int depth) {
        return f.ox(o) - f.nx() * depth;
    }

    static int fz(Face f, int o, int depth) {
        return f.oz(o) - f.nz() * depth;
    }

    /** The highest open row at {@code o} from the middle of a pointed opening whose crown is open to {@code crown}. */
    static int head(int o, int crown) {
        return crown - Math.max(0, Math.abs(o) - 1);
    }

    /**
     * A pointed opening {@code 2k+1} wide through one layer of a wall, about {@code c}: cleared from {@code y0}, its haunches
     * stepped stairs. The stones round it are dressed where there is wall to dress.
     */
    void arch(Face f, int depth, int c, int k, int y0, int crown, boolean dress) {
        for (int o = -k; o <= k; o++) {
            int x = fx(f, c + o, depth), z = fz(f, c + o, depth), top = head(o, crown);
            for (int y = y0; y <= top; y++) m.clear(x, y, z);
            if (o != 0) trimStairs(x, top, z, f.along(o > 0 ? 1 : -1), true);
            if (dress) dressed(x, top + 1, z);
        }
        if (dress) for (int s : new int[]{-1, 1}) {
            for (int y = y0; y <= head(k, crown) + 1; y++) dressed(fx(f, c + s * (k + 1), depth), y, fz(f, c + s * (k + 1), depth));
        }
    }

    /** Dressed stone in place of whatever full stone is there. */
    void dressed(int x, int y, int z) {
        if (!m.air(x, y, z)) trim(x, y, z);
    }

    /** A drip mould following a pointed head a block out from the wall. */
    void hood(Face f, int c, int k, int crown) {
        for (int o = -k - 1; o <= k + 1; o++) {
            int y = Math.abs(o) == k + 1 ? head(k, crown) + 1 : head(o, crown) + 1;
            int x = fx(f, c + o, -1), z = fz(f, c + o, -1);
            if (m.air(x, y, z)) trimStairs(x, y, z, f.inward(), true);
        }
    }

    /** A sloping ledge a block out, from {@code a} to {@code b} along the face. */
    void ledge(Face f, int a, int b, int y, boolean cornice) {
        for (int o = a; o <= b; o++) {
            int x = fx(f, o, -1), z = fz(f, o, -1);
            if (m.air(x, y, z)) trimStairs(x, y, z, f.inward(), cornice);
        }
    }

    /**
     * A pointed window {@code 2k+1} wide: panes set a block back, stone mullions between the lights, and for a wide one a transom
     * and bars carried up into the head. {@code rich} is coloured glass, laid out the same either side of the middle.
     */
    void window(Face f, int c, int k, int sill, int crown, boolean rich, boolean tracery) {
        arch(f, 0, c, k, sill, crown, true);
        int transom = tracery && k >= 2 && crown - k - sill >= 5 ? sill + (crown - k - sill + 1) / 2 : Integer.MIN_VALUE;
        for (int o = -k; o <= k; o++) {
            int x = fx(f, c + o, 0), z = fz(f, c + o, 0), top = head(o, crown);
            for (int y = sill; y <= top; y++) {
                m.set(fx(f, c + o, 1), y, fz(f, c + o, 1), pane(rich, Math.abs(o), y));
            }
            if (k == 0) continue;
            boolean mullion = k == 1 ? o == 0 : Math.floorMod(o + k, 2) == 1;
            for (int y = sill; y < (o == 0 ? top + 1 : top); y++) {
                if (mullion || y == transom || tracery && k >= 2 && y == head(k, crown) + 1) trimWall(x, y, z);
            }
            if (mullion && o == 0 && k == 1) trim(x, top, z);
        }
        hood(f, c, k, crown);
        ledge(f, c - k - 1, c + k + 1, sill - 1, false);
    }

    /** Two lights side by side from {@code o} to {@code o + 1}. */
    void twoLight(Face f, int o, int sill, int top, boolean rich) {
        for (int i = 0; i < 2; i++) {
            for (int y = sill; y <= top; y++) {
                m.clear(fx(f, o + i, 0), y, fz(f, o + i, 0));
                m.set(fx(f, o + i, 1), y, fz(f, o + i, 1), pane(rich, i, y));
            }
            trimStairs(fx(f, o + i, 0), top, fz(f, o + i, 0), f.along(i == 0 ? -1 : 1), true);
            dressed(fx(f, o + i, 0), top + 1, fz(f, o + i, 0));
        }
        for (int s : new int[]{o - 1, o + 2}) for (int y = sill; y <= top; y++) dressed(fx(f, s, 0), y, fz(f, s, 0));
    }

    /** Plain glass is one pale colour through the building; rich glass is banded, the same either side of the middle. */
    String pane(boolean rich, int o, int y) {
        return rich ? st.glassRich.block(seed, o * 7, Math.floorDiv(y, 2) * 5, 11, 0) : st.glassPlain.block(seed, 0, 0, 0, 0);
    }

    void door(int x, int y, int z, String facing) {
        door(x, y, z, facing, st.door);
    }

    void door(int x, int y, int z, String facing, String block) {
        m.set(x, y, z, block, "facing", facing, "half", "lower", "hinge", "left", "open", "false");
        m.set(x, y + 1, z, block, "facing", facing, "half", "upper", "hinge", "left", "open", "false");
    }

    /** A way one wide and {@code high} tall cut from the floor at {@code y}, sill laid, along {@code n} blocks from (x, z). */
    void passage(int x, int z, int dx, int dz, int n, int y, int high) {
        for (int i = 0; i < n; i++) {
            int px = x + dx * i, pz = z + dz * i;
            for (int k = 0; k < high; k++) m.clear(px, y + k, pz);
            if (m.air(px, y - 1, pz) || !Blockstates.isFullCube(m.get(px, y - 1, pz))) trim(px, y - 1, pz);
        }
    }

    // ---- masonry ------------------------------------------------------------------------------

    void block(int x0, int y0, int z0, int x1, int y1, int z1) {
        for (int x = Math.min(x0, x1); x <= Math.max(x0, x1); x++) for (int z = Math.min(z0, z1); z <= Math.max(z0, z1); z++)
            for (int y = y0; y <= y1; y++) wall(x, y, z);
    }

    void empty(int x0, int y0, int z0, int x1, int y1, int z1) {
        for (int x = Math.min(x0, x1); x <= Math.max(x0, x1); x++) for (int z = Math.min(z0, z1); z <= Math.max(z0, z1); z++)
            for (int y = y0; y <= y1; y++) m.clear(x, y, z);
    }

    /**
     * A buttress out from the wall block (x, z) along (dx, dz): {@code tops[i]} is where the layer {@code i + 1} out stops, under a
     * weathered set-off. Anything already standing there is left.
     */
    void buttress(int x, int z, int dx, int dz, int... tops) {
        String in = Mason.dir(-dx, -dz);
        for (int i = tops.length - 1; i >= 0; i--) {
            int bx = x + dx * (i + 1), bz = z + dz * (i + 1);
            for (int y = 0; y < tops[i]; y++) if (m.air(bx, y, bz)) wall(bx, y, bz);
            if (m.air(bx, tops[i], bz)) trimStairs(bx, tops[i], bz, in, false);
            foot(bx, bz);
        }
    }

    void foot(int x, int z) {
        feet.add((long) x << 32 ^ z & 0xffffffffL);
        if (m.air(x, -1, z)) base(x, -1, z);
    }

    /** A pinnacle standing on (x, y - 1, z): a shaft, a gableted head on four little wings, a spirelet. */
    void pinnacle(int x, int y, int z, int shaft, boolean great) {
        for (int i = 0; i < shaft; i++) trim(x, y + i, z);
        int top = y + shaft;
        if (great) {
            for (int[] d : SIDES) {
                if (m.air(x + d[0], top - 1, z + d[1])) trimStairs(x + d[0], top - 1, z + d[1], Mason.dir(-d[0], -d[1]), true);
                if (m.air(x + d[0], top, z + d[1])) trimStairs(x + d[0], top, z + d[1], Mason.dir(-d[0], -d[1]), false);
            }
            trim(x, top, z);
            trim(x, top + 1, z);
            top += 2;
        }
        trimWall(x, top, z);
        trimWall(x, top + 1, z);
        if (great) m.set(x, top + 2, z, "minecraft:iron_chain", "axis", "y");
    }

    static final int[][] SIDES = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};

    /** A stone cross whose arms run north and south, or east and west. */
    void cross(int x, int y, int z, boolean armsAlongX) {
        for (int i = 0; i < 4; i++) trimWall(x, y + i, z);
        for (int s : new int[]{-1, 1}) trimWall(x + (armsAlongX ? s : 0), y + 2, z + (armsAlongX ? 0 : s));
    }

    // ---- low roofs ----------------------------------------------------------------------------

    /**
     * One block of a low lead roof whose surface is at {@code s} (whole or half), boarded underneath. The seams between the sheets
     * run up the slope every third block along {@code seam}. Half a block at a time, it can be walked all over.
     */
    void lead(int x, int z, double s, int seam) {
        int f = (int) Math.floor(s + 1e-6);
        Style.Mix mix = seams && Math.floorMod(seam, 3) == 0 ? st.ridge : st.roof;
        if (s - f > 0.25) {
            m.slab(x, f, z, mix.slab(seed, x, f, z, 0), false);
            m.set(x, f - 1, z, st.lining);
        } else {
            m.set(x, f - 1, z, mix.block(seed, x, f - 1, z, 0));
            m.set(x, f - 2, z, st.lining);
        }
    }

    /** Battlements along a line of wall whose walk is at {@code y}: {@code merlon} true for a merlon, capped either way. */
    void battlement(int x, int y, int z, boolean merlon) {
        wall(x, y, z);
        if (merlon) {
            wall(x, y + 1, z);
            trimSlab(x, y + 2, z, false);
        } else {
            trimSlab(x, y + 1, z, false);
        }
    }

    // ---- newel stairs -------------------------------------------------------------------------

    /** The eight steps round a newel, clockwise from north. Even places are the middles of the sides, where doors can be. */
    static final int[][] RING = {{0, -1}, {1, -1}, {1, 0}, {1, 1}, {0, 1}, {-1, 1}, {-1, 0}, {-1, -1}};
    static final int NORTH = 0, EAST = 2, SOUTH = 4, WEST = 6;

    /** Somewhere a newel stair can be left: a level and the side its door is on. */
    record Stop(int level, int side) {
    }

    /**
     * The stair's treads bottom to top as {place on the ring, level, which way it climbs into the step or 0 where it is level}.
     * Each flight can go either way round, with a turn to spare; the whole stair is chosen together, for headroom and then
     * for the fewest steps, since one flight's end stands over another's middle.
     */
    static List<int[]> treads(List<Stop> stops) {
        int[] last = new int[8];
        java.util.Arrays.fill(last, Integer.MIN_VALUE / 2);
        last[stops.get(0).side] = stops.get(0).level;
        int[] pick = new int[stops.size()], best = new int[stops.size()];
        flights(stops, 1, last, 9, 0, pick, best, new int[]{Integer.MIN_VALUE});
        List<int[]> out = new ArrayList<>();
        out.add(new int[]{stops.get(0).side, stops.get(0).level, 0});
        for (int i = 1; i < stops.size(); i++) {
            Stop at = stops.get(i - 1);
            int rise = stops.get(i).level - at.level, n = Math.abs(best[i]), dir = Integer.signum(best[i]);
            for (int k = 1; k <= n; k++) {
                int y = level(at.level, rise, n, k);
                out.add(new int[]{Math.floorMod(at.side + dir * k, 8), y, y > level(at.level, rise, n, k - 1) ? dir : 0});
            }
        }
        return out;
    }

    private static void flights(List<Stop> stops, int i, int[] last, int clear, int steps, int[] pick, int[] best, int[] score) {
        if (i == stops.size()) {
            int s = Math.min(clear, 4) * 10000 - steps;
            if (s > score[0]) {
                score[0] = s;
                System.arraycopy(pick, 0, best, 0, pick.length);
            }
            return;
        }
        Stop at = stops.get(i - 1), to = stops.get(i);
        int rise = to.level - at.level;
        for (int dir : new int[]{1, -1}) for (int extra = 0; extra <= 8; extra += 8) {
            int n = Math.floorMod((to.side - at.side) * dir, 8);
            while (n < rise) n += 8;
            n += extra;
            int[] seen = last.clone();
            int room = clear;
            for (int k = 1; k <= n; k++) {
                int c = Math.floorMod(at.side + dir * k, 8), y = level(at.level, rise, n, k);
                room = Math.min(room, y - seen[c]);
                seen[c] = y;
            }
            pick[i] = dir * n;
            flights(stops, i + 1, seen, room, steps + n, pick, best, score);
        }
    }

    private static int level(int from, int rise, int n, int k) {
        return n <= rise ? from + k : from + Math.min(rise, (int) Math.ceil(k * rise / (double) (n - 1) - 1e-9));
    }

    /**
     * A newel stair in a turret: walls a block thick on an eight-sided plan five across, from {@code y0} up to {@code top}
     * (its walls' height), stopping at each of {@code stops}. The turret's walls are only put up in the open; {@code keep} says
     * which of its wall blocks belong to something else.
     */
    void newel(int cx, int cz, int top, List<Stop> stops, java.util.function.BiPredicate<Integer, Integer> open) {
        int y0 = stops.get(0).level;
        for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) {
            if (Math.abs(dx) == 2 && Math.abs(dz) == 2) continue;
            int x = cx + dx, z = cz + dz;
            boolean shell = Math.abs(dx) == 2 || Math.abs(dz) == 2;
            base(x, y0 - 1, z);
            for (int y = y0; y < top; y++) {
                if (shell || dx == 0 && dz == 0) wall(x, y, z);
                else m.clear(x, y, z);
            }
        }
        int turn = 0;
        for (int[] t : treads(stops)) {
            int[] c = RING[t[0]];
            int x = cx + c[0], z = cz + c[1];
            if (t[2] == 0) m.set(x, t[1] - 1, z, masonry.block(seed, x, t[1] - 1, z, 0));
            else {
                int[] from = RING[Math.floorMod(t[0] - t[2], 8)];
                m.stairs(x, t[1] - 1, z, masonry.stairs(seed, x, t[1] - 1, z, 0), Mason.dir(c[0] - from[0], c[1] - from[1]), false);
            }
            // A loop to the open and a torch on the newel, about one of each a turn.
            if (t[0] % 2 == 0 && t[1] > y0) {
                int lx = cx + 2 * c[0], lz = cz + 2 * c[1];
                boolean stop = stops.stream().anyMatch(s -> s.side == t[0] && Math.abs(s.level - t[1]) < 3);
                if (!stop && turn % 3 == 0 && t[1] + 2 < top && open.test(cx + 3 * c[0], cz + 3 * c[1])) {
                    m.clear(lx, t[1] + 1, lz);
                    m.clear(lx, t[1] + 2, lz);
                    dressed(lx, t[1] + 3, lz);
                    dressed(lx, t[1], lz);
                } else if (turn % 3 == 1) {
                    m.set(x, t[1] + 1, z, "minecraft:wall_torch", "facing", Mason.dir(c[0], c[1]));
                }
                turn++;
            }
        }
    }

    // ---- lights and furniture -----------------------------------------------------------------

    /** A lantern on a chain, hung from the full block at {@code (x, from + 1, z)} down to {@code y}. */
    void lamp(int x, int from, int y, int z) {
        for (int c = from; c > y; c--) m.set(x, c, z, "minecraft:iron_chain", "axis", "y");
        m.set(x, y, z, "minecraft:lantern", "hanging", "true");
    }

    /** A lantern under the first full block found at or above {@code (x, y + 1, z)}, if there is one within reach and room below it. */
    void hang(int x, int y, int z) {
        for (int up = 0; up < 8; up++) {
            BlockState over = m.get(x, y + up + 1, z);
            if (over == null) continue;
            if (Blockstates.isFullCube(over) && m.air(x, y + up, z)) m.set(x, y + up, z, "minecraft:lantern", "hanging", "true");
            return;
        }
    }

    /** A hoop of timber on a chain with a lantern under each arm. */
    void corona(int x, int from, int y, int z) {
        for (int c = from; c > y; c--) m.set(x, c, z, "minecraft:iron_chain", "axis", "y");
        m.set(x, y, z, st.timberFence);
        for (int[] d : SIDES) {
            m.set(x + d[0], y, z + d[1], st.timberFence);
            m.set(x + d[0], y - 1, z + d[1], "minecraft:lantern", "hanging", "true");
        }
    }

    void candles(int x, int y, int z, int n) {
        m.set(x, y, z, "minecraft:candle", "candles", Integer.toString(n), "lit", "true");
    }

    /** A pew's seat and the panelled end that faces the passage at {@code end}. */
    void pew(int x, int y, int z0, int z1, String back, int end) {
        for (int z = Math.min(z0, z1); z <= Math.max(z0, z1); z++) timberStairs(x, y, z, back, false);
    }

    /** An altar {@code 2 half + 1} long, dressed, with candles at its ends and a cross between. */
    void altar(int x, int y, int half) {
        for (int z = -half; z <= half; z++) base(x, y, z);
        for (int z = -half; z <= half; z += Math.max(1, 2 * half)) candles(x, y + 1, z, 3);
        if (half > 0) m.set(x, y + 1, 0, st.trim.wall(seed, x, y + 1, 0, 0));
    }

    /** A figure lying on a tomb chest three long, its head to the west and its feet on a hound to the east. */
    void effigy(int x, int y, int z) {
        for (int i = -1; i <= 1; i++) base(x + i, y, z);
        trimStairs(x - 1, y + 1, z, "west", false);
        trimSlab(x, y + 1, z, false);
        trimStairs(x + 1, y + 1, z, "east", false);
    }

    /** A table tomb with an effigy lying low on it. */
    void ledger(int x, int y, int z) {
        for (int i = -1; i <= 1; i++) m.slab(x + i, y, z, st.trim.slab(seed, x + i, y, z, 0), false);
    }

    // ---- plinth -------------------------------------------------------------------------------

    /**
     * A weathered base course round everything that stands on the ground. The outside is found by flooding at floor level, so
     * closed courts and the inside are left; ground already paved is left too, so porches keep a clear step.
     */
    void plinth() {
        int[] b = m.bounds();
        int x0 = b[0] - 2, z0 = b[2] - 2, sx = b[3] - b[0] + 5, sz = b[5] - b[2] + 5;
        boolean[] out = new boolean[sx * sz];
        ArrayDeque<Integer> q = new ArrayDeque<>();
        q.add(0);
        out[0] = true;
        while (!q.isEmpty()) {
            int i = q.poll(), x = i / sz, z = i % sz;
            for (int[] d : SIDES) {
                int nx = x + d[0], nz = z + d[1], n = nx * sz + nz;
                if (nx < 0 || nz < 0 || nx >= sx || nz >= sz || out[n] || !m.air(x0 + nx, 0, z0 + nz)) continue;
                out[n] = true;
                q.add(n);
            }
        }
        List<int[]> stairs = new ArrayList<>(), flush = new ArrayList<>();
        for (int i = 1; i < sx - 1; i++) for (int j = 1; j < sz - 1; j++) {
            int x = x0 + i, z = z0 + j;
            if (!out[i * sz + j] || !m.air(x, -1, z)) continue;
            int[] to = null;
            boolean beside = false;
            for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}, {1, 1}, {1, -1}, {-1, 1}, {-1, -1}}) {
                BlockState s = m.get(x + d[0], 0, z + d[1]);
                if (s == null) continue;
                beside = true;
                if (to == null && Blockstates.isFullCube(s) && !feet.contains((long) (x + d[0]) << 32 ^ (z + d[1]) & 0xffffffffL)) to = d;
            }
            if (to != null) stairs.add(new int[]{x, z, to[0], to[1]});
            else if (beside) flush.add(new int[]{x, z});
        }
        for (int[] s : flush) base(s[0], -1, s[1]);
        for (int[] s : stairs) {
            base(s[0], -1, s[1]);
            baseStairs(s[0], 0, s[1], Mason.dir(s[2], s[2] != 0 ? 0 : s[3]), false);
        }
    }

    /** Paving outside a door, which the plinth leaves clear. */
    void doorstep(int x0, int z0, int x1, int z1) {
        for (int x = Math.min(x0, x1); x <= Math.max(x0, x1); x++) for (int z = Math.min(z0, z1); z <= Math.max(z0, z1); z++)
            if (m.air(x, -1, z)) base(x, -1, z);
    }
}
