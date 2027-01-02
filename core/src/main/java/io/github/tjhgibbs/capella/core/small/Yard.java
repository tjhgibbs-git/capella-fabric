package io.github.tjhgibbs.capella.core.small;

import io.github.tjhgibbs.capella.core.blockstate.BlockState;
import io.github.tjhgibbs.capella.core.blockstate.Blockstates;
import io.github.tjhgibbs.capella.core.hash.Hash;
import io.github.tjhgibbs.capella.core.params.BuildingParams;
import io.github.tjhgibbs.capella.core.params.Params;

import java.util.ArrayList;
import java.util.List;

/**
 * What the buildings of a dockyard have in common: the quay they stand on, flights of steps, pointed openings,
 * buttresses, roofs. Frame as in {@link Harbour}: x runs out to sea from the landward entrance, z = 0 is the centreline,
 * and heights are standing levels, the block a player's feet are in.
 */
abstract class Yard {
    /** Lowest course of the quay: the sea bed is not known, so the walls go well down. */
    static final int DEEP = -6;
    final BuildingParams p;
    final Mason m;
    final Style s;
    /** The wall stone without its odd blocks, which read as patches on fronts and gables as broad as these. */
    final Style.Mix wall;
    /** The same for the roof covering. */
    final Style.Mix roofing;
    final double seed;
    final int q, l, w, h;
    final boolean furnish, crane;
    /** Blocks of the ship on the stocks. */
    final String hull, hullLog, hullStairs, hullSlab;
    final String liningStairs, liningSlab;

    Yard(BuildingParams p) {
        this(p, new Mason(p.seed()));
    }

    Yard(BuildingParams p, Mason m) {
        this.p = p;
        this.m = m;
        s = Style.of(p.get(Params.STONE));
        wall = s.wall.without("stone", "mossy_stone_bricks", "mud_bricks", "chiseled_sandstone", "diorite", "packed_ice_bricks", "cobbled_deepslate", "andesite");
        roofing = s.roof.without("cobbled_deepslate", "granite", "deepslate_bricks");
        seed = p.seed();
        q = p.integer(Params.QUAY_HEIGHT);
        l = p.integer(Params.LENGTH);
        // A centreline needs an odd width.
        w = (p.integer(Params.WIDTH) - 1) | 1;
        h = p.integer(Params.HEIGHT);
        furnish = p.bool(Params.FURNISHINGS);
        crane = p.bool(Params.CRANE);
        String wood = HarbourKit.wood(p.get(Params.SHIP_TIMBER));
        hull = "minecraft:" + wood + "_planks";
        hullLog = "minecraft:stripped_" + wood + "_log";
        hullStairs = "minecraft:" + wood + "_stairs";
        hullSlab = "minecraft:" + wood + "_slab";
        liningStairs = s.lining.replace("_planks", "_stairs");
        liningSlab = s.lining.replace("_planks", "_slab");
    }

    abstract void build();

    // ---- Materials ----------------------------------------------------------------------------

    void stone(int x, int y, int z) {
        m.set(x, y, z, wall.block(seed, x, y, z, 0));
    }

    void trim(int x, int y, int z) {
        m.set(x, y, z, s.trim.block(seed, x, y, z, 0));
    }

    void plinth(int x, int y, int z) {
        m.set(x, y, z, s.plinth.block(seed, x, y, z, 0));
    }

    void trimStairs(int x, int y, int z, String facing, boolean top) {
        m.stairs(x, y, z, s.trim.stairs(seed, x, y, z, 0), facing, top);
    }

    void trimSlab(int x, int y, int z, boolean top) {
        m.slab(x, y, z, s.trim.slab(seed, x, y, z, 0), top);
    }

    void trimWall(int x, int y, int z) {
        m.set(x, y, z, s.trim.wall(seed, x, y, z, 0));
    }

    void log(int x, int y, int z, String axis) {
        m.set(x, y, z, s.timberLog, "axis", axis);
    }

    void plank(int x, int y, int z) {
        m.set(x, y, z, s.timber);
    }

    void fence(int x, int y, int z) {
        m.set(x, y, z, s.timberFence);
    }

    void chain(int x, int y, int z) {
        m.set(x, y, z, "minecraft:iron_chain", "axis", "y");
    }

    /** A lantern under the block above, on as much chain as {@code drop} asks for. */
    void hang(int x, int ceiling, int z, int drop) {
        for (int i = 1; i <= drop; i++) chain(x, ceiling - i, z);
        m.set(x, ceiling - drop - 1, z, "minecraft:lantern", "hanging", "true");
    }

    /** Whether a lantern can hang from this block: it needs a whole underside, or a post or chain at the middle of it. */
    static boolean carries(Mason m, int x, int y, int z) {
        BlockState b = m.get(x, y, z);
        if (b == null || "top".equals(b.prop("type")) || b.name.endsWith("_stairs") && "top".equals(b.prop("half"))) return false;
        return !b.name.matches(".*(_trapdoor|_door|_pane|_bars|_carpet|_button|lantern|ladder|_bed|water)");
    }

    /** Hangs a lantern here if the place is free and something holds it. */
    void lantern(int x, int y, int z) {
        if (m.air(x, y, z) && carries(m, x, y + 1, z)) m.set(x, y, z, "minecraft:lantern", "hanging", "true");
    }

    /** A lamp on a timber post. */
    void lamp(int x, int y, int z) {
        fence(x, y, z);
        fence(x, y + 1, z);
        m.set(x, y + 2, z, "minecraft:lantern", "hanging", "false");
    }

    double chance(String key, int x, int y, int z) {
        return Hash.hash(seed, key, x, y, z);
    }

    static String back(String dir) {
        return switch (dir) {
            case "east" -> "west";
            case "west" -> "east";
            case "north" -> "south";
            default -> "north";
        };
    }

    static int dx(String dir) {
        return dir.equals("east") ? 1 : dir.equals("west") ? -1 : 0;
    }

    static int dz(String dir) {
        return dir.equals("south") ? 1 : dir.equals("north") ? -1 : 0;
    }

    // ---- The quay -----------------------------------------------------------------------------

    /** The ground plan of a quay: the standing level of the ground at each place. */
    interface Ground {
        int at(int x, int z);
    }

    /**
     * Solid ground from the sea bed up, faced in dressed stone wherever a side shows: dark courses to the high-water
     * line, the yard's own stone over them and a coping round every edge.
     */
    void quay(int x0, int x1, int z0, int z1, Ground ground) {
        String core = s.plinth.blocks().get(0);
        for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) {
            int top = ground.at(x, z), low = top;
            for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                int nx = x + d[0], nz = z + d[1];
                low = Math.min(low, nx < x0 || nx > x1 || nz < z0 || nz > z1 ? DEEP : ground.at(nx, nz));
            }
            for (int y = Math.min(DEEP, top - 1); y < top; y++) {
                if (y == top - 1) {
                    if (low < top && top > 0) trim(x, y, z);
                    else plinth(x, y, z);
                } else if (y < low) m.set(x, y, z, core);
                else if (y < 1) plinth(x, y, z);
                else stone(x, y, z);
            }
        }
    }

    /** A moulded lip and timber fenders on an outer quay wall that runs along {@code f} from u0 to u1. */
    void quayFace(Face f, int u0, int u1, int spacing) {
        for (int u = u0; u <= u1; u++) f.ledge(u, q - 1, 1, true);
        int n = Math.max(1, Math.round((u1 - u0 - 2) / (float) spacing));
        for (int i = 0; i <= n; i++) {
            int u = u0 + 1 + Math.round(i * (u1 - u0 - 2) / (float) n);
            for (int y = -4; y < q; y++) f.set(u, y, 1, s.timberLog, "axis", "y");
            f.set(u, q, 1, s.timberSlab, "type", "bottom");
        }
    }

    /** Steps up from the land at x &lt; 0 to the quay, between cheek walls. */
    void landSteps(int zc, int half) {
        for (int i = 0; i < q; i++) {
            int x = i - q;
            for (int z = zc - half - 1; z <= zc + half + 1; z++) {
                boolean cheek = Math.abs(z - zc) > half;
                for (int y = -3; y < i; y++) plinth(x, y, z);
                if (cheek) {
                    trim(x, i, z);
                    trimSlab(x, i + 1, z, false);
                } else m.stairs(x, i, z, s.plinth.stairs(seed, x, i, z, 0), "east", false);
            }
        }
        for (int z = zc - half - 1; z <= zc + half + 1; z++) {
            plinth(-q - 1, -1, z);
            plinth(-q - 1, -2, z);
        }
        for (int side : new int[]{-1, 1}) {
            int z = zc + side * (half + 1);
            trim(-q - 1, 0, z);
            trimWall(-q - 1, 1, z);
            m.set(-q - 1, 2, z, "minecraft:lantern", "hanging", "false");
        }
    }

    // ---- Stairs -------------------------------------------------------------------------------

    /** The places over the treads and feet of all flights. */
    private final List<int[]> overStairs = new ArrayList<>();

    /** Clears them. Call it again after anything that lays boards or beams once the stairs are in. */
    void headroom() {
        for (int[] f : overStairs) {
            BlockState b = m.get(f[0], f[1], f[2]);
            if (b == null || b.name.matches(".*(lantern|chain|_door)") || b.name.endsWith("_stairs") && "bottom".equals(b.prop("half"))) continue;
            m.clear(f[0], f[1], f[2]);
        }
    }

    /**
     * A straight flight that climbs {@code rise} from standing level y, its first step at (x, z), over {@code width}
     * cells towards +x or +z. Clears its own headroom through whatever floor is over it.
     */
    void flight(int x, int y, int z, String dir, int rise, int width, String stairs) {
        int dx = dx(dir), dz = dz(dir);
        for (int i = 0; i < rise; i++) for (int k = 0; k < width; k++) {
            int cx = x + dx * i + (dz != 0 ? k : 0), cz = z + dz * i + (dx != 0 ? k : 0);
            for (int c = 1; c <= 3; c++) {
                m.clear(cx, y + i + c, cz);
                overStairs.add(new int[]{cx, y + i + c, cz});
            }
            m.stairs(cx, y + i, cz, stairs, dir, false);
            if (i > 0) m.stairs(cx, y + i - 1, cz, stairs, back(dir), true);
        }
        // The head of whoever takes the first step needs room too: a low floor above, or a brace, would be in its way.
        for (int k = 0; k < width; k++) {
            overStairs.add(new int[]{x - dx + (dz != 0 ? k : 0), y + 2, z - dz + (dx != 0 ? k : 0)});
        }
        headroom();
    }

    /**
     * A dog-leg stair five blocks long that climbs {@code STOREY} blocks and ends over where it began, so that storeys of
     * it stack. The foot is at x0, the half landing at x0 + 4 dir; the flights are {@code width} wide either side of a
     * spine, the first from z0 and the second further to the side {@code turn}. Expects the space clear.
     */
    void dogleg(int x0, int dir, int y, int z0, int turn, int width, String stairs, String block) {
        String up = dir > 0 ? "east" : "west";
        for (int k = 0; k < width; k++) {
            for (int i = 0; i < 3; i++) {
                int x = x0 + dir * (1 + i);
                m.stairs(x, y + i, z0 + turn * k, stairs, up, false);
                if (i > 0) m.stairs(x, y + i - 1, z0 + turn * k, stairs, back(up), true);
            }
            int zb = z0 + turn * (width + 1 + k);
            for (int i = 0; i < 2; i++) {
                int x = x0 + dir * (3 - i);
                m.stairs(x, y + 3 + i, zb, stairs, back(up), false);
                m.stairs(x, y + 2 + i, zb, stairs, up, true);
            }
        }
        for (int k = 0; k <= 2 * width; k++) m.set(x0 + dir * 4, y + 2, z0 + turn * k, block);
        for (int i = 1; i <= 3; i++) for (int c = 0; c < 5; c++) m.set(x0 + dir * i, y + c, z0 + turn * width, block);
    }

    // ---- Openings -----------------------------------------------------------------------------

    /**
     * An upright plane to draw on, along x at a fixed z or along z at a fixed x. {@code u} is the place along it, and
     * depth counts outwards from the plane: 0 is the wall itself, 1 stands proud of it, -1 is behind it.
     */
    final class Face {
        final boolean alongX;
        final int at, out;
        final String plus, minus, outward, inward;

        Face(boolean alongX, int at, int out) {
            this.alongX = alongX;
            this.at = at;
            this.out = out;
            plus = alongX ? "east" : "south";
            minus = alongX ? "west" : "north";
            outward = alongX ? Mason.dir(0, out) : Mason.dir(out, 0);
            inward = back(outward);
        }

        int x(int u, int d) {
            return alongX ? u : at + out * d;
        }

        int z(int u, int d) {
            return alongX ? at + out * d : u;
        }

        void set(int u, int y, int d, String name, String... props) {
            m.set(x(u, d), y, z(u, d), name, props);
        }

        void stone(int u, int y, int d) {
            Yard.this.stone(x(u, d), y, z(u, d));
        }

        void trim(int u, int y, int d) {
            Yard.this.trim(x(u, d), y, z(u, d));
        }

        void clear(int u, int y, int d) {
            m.clear(x(u, d), y, z(u, d));
        }

        boolean air(int u, int y, int d) {
            return m.air(x(u, d), y, z(u, d));
        }

        /** A moulding with its back to the wall. */
        void ledge(int u, int y, int d, boolean top) {
            trimStairs(x(u, d), y, z(u, d), inward, top);
        }

        /** How many courses a pointed arch of half width a has risen {@code t} from its middle. */
        int rise(int t, int a, int rise) {
            double half = a + 0.5, r = (rise * rise + half * half) / (2 * half), c = Math.abs(t) + r - half;
            return (int) Math.round(Math.sqrt(Math.max(0, r * r - c * c)));
        }

        /**
         * Cuts a pointed opening through depths d0..d1: 2a + 1 wide from y0, its sides upright to {@code spring}. The
         * soffit is eased with stairs and the voussoirs dressed.
         */
        void arch(int uc, int a, int y0, int spring, int rise, int d0, int d1) {
            for (int d = d0; d <= d1; d++) {
                for (int t = -a - 1; t <= a + 1; t++) {
                    int top = Math.abs(t) > a ? y0 - 1 : spring + rise(t, a, rise) - 1;
                    int from = Math.abs(t) > a ? spring - 1 : top + 1, to = spring + rise(Math.abs(t) > 0 ? Math.abs(t) - 1 : 0, a, rise);
                    for (int y = from; y <= Math.max(from, to); y++) if (!air(uc + t, y, d)) trim(uc + t, y, d);
                    for (int y = y0; y <= top; y++) clear(uc + t, y, d);
                    if (Math.abs(t) > a) for (int y = y0; y < spring; y++) if ((y - y0) % 2 == 0 && !air(uc + t, y, d)) trim(uc + t, y, d);
                    if (t != 0 && Math.abs(t) <= a && a > 0) {
                        int outer = Math.abs(t) == a ? y0 : spring + rise(Math.abs(t) + 1, a, rise);
                        if (top >= outer && top > y0 + 1) trimStairs(x(uc + t, d), top, z(uc + t, d), t < 0 ? minus : plus, true);
                    }
                }
            }
        }

        /** A pointed window glazed at depth {@code pane}, with mullions between lights where it is wide enough. */
        void window(int uc, int a, int y0, int spring, int rise, int d0, int d1, int pane, String glass) {
            arch(uc, a, y0, spring, rise, d0, d1);
            for (int t = -a; t <= a; t++) {
                int top = spring + rise(t, a, rise) - 1;
                boolean mullion = a >= 2 && Math.abs(t) % 2 == a % 2 - 1 || a >= 2 && a % 2 == 0 && t == 0;
                for (int y = y0; y <= top; y++) {
                    if (!air(uc + t, y, pane)) continue;
                    if (mullion && y < spring) trimWall(x(uc + t, pane), y, z(uc + t, pane));
                    else set(uc + t, y, pane, glass);
                }
            }
            for (int t = -a - 1; t <= a + 1; t++) if (air(uc + t, y0 - 1, d1 + 1)) ledge(uc + t, y0 - 1, d1 + 1, true);
            for (int t = -a; t <= a; t++) trim(uc + t, y0 - 1, d1);
        }

        /** A wheel window: a glazed eye with a hub and spokes, moulded round. */
        void rose(int uc, int yc, int r, int d0, int d1, int pane) {
            for (int t = -r - 1; t <= r + 1; t++) for (int v = -r - 1; v <= r + 1; v++) {
                double e = Math.hypot(t, v);
                if (e > r + 1.2) continue;
                if (e > r + 0.3) {
                    for (int d = d0; d <= d1; d++) trim(uc + t, yc + v, d);
                    continue;
                }
                for (int d = d0; d <= d1; d++) clear(uc + t, yc + v, d);
                boolean spoke = r >= 3 && (t == 0 || v == 0 || r >= 4 && Math.abs(t) == Math.abs(v)) && e > 1 && e < r - 0.8 || e == 0;
                if (spoke) trim(uc + t, yc + v, pane);
                else set(uc + t, yc + v, pane, "minecraft:glass_pane");
            }
        }

        /**
         * A buttress 2 half + 1 wide standing {@code depth} proud, set back a block at each stage and weathered under y1;
         * with {@code spire} it goes on as a pinnacle.
         */
        void buttress(int uc, int half, int y0, int y1, int depth, int spire) {
            for (int d = 1; d <= depth; d++) {
                int top = d == 1 ? y1 : y0 + (y1 - y0) * (depth - d + 1) / (depth + 1) + 1;
                for (int u = uc - half; u <= uc + half; u++) {
                    for (int y = y0; y <= top; y++) {
                        if (y == y0 || y == top || (y - y0) % 4 == 3 && Math.abs(u - uc) == half && half > 0) trim(u, y, d);
                        else stone(u, y, d);
                    }
                    if (d > 1 || spire == 0) ledge(u, top + 1, d, false);
                }
            }
            if (spire <= 0) return;
            for (int y = y1 + 1; y < y1 + spire; y++) trim(uc, y, 1);
            trimWall(x(uc, 1), y1 + spire, z(uc, 1));
            trimWall(x(uc, 1), y1 + spire + 1, z(uc, 1));
            if (half > 0) for (int t : new int[]{-1, 1}) trimStairs(x(uc + t, 1), y1 + 1, z(uc + t, 1), t < 0 ? plus : minus, false);
        }
    }

    // ---- Roofs --------------------------------------------------------------------------------

    /** The roof's surface over z, for walls at z0 and z1 whose top course is at base - 1. */
    static int roofTop(int z, int z0, int z1, int base) {
        return base + Math.min(z - z0 + 1, z1 + 1 - z);
    }

    /** One-in-one roof with its ridge along x, overhanging the walls by a course and lined underneath. Returns the ridge. */
    int roof(int x0, int x1, int z0, int z1, int base) {
        int top = base;
        for (int z = z0 - 1; z <= z1 + 1; z++) {
            int dn = z - z0 + 1, ds = z1 + 1 - z, y = roofTop(z, z0, z1, base);
            String facing = dn < ds ? "south" : "north";
            for (int x = x0; x <= x1; x++) {
                if (dn == ds) {
                    m.set(x, y, z, roofing.block(seed, x, y, z, 0));
                    m.slab(x, y + 1, z, s.ridge.slab(seed, x, y + 1, z, 0), false);
                    if (dn > 1) m.set(x, y - 1, z, s.lining);
                } else {
                    m.stairs(x, y, z, roofing.stairs(seed, x, y, z, 0), facing, false);
                    if (Math.min(dn, ds) > 1) m.stairs(x, y - 1, z, liningStairs, back(facing), true);
                }
            }
            top = Math.max(top, y + 1);
        }
        return top;
    }

    /** A pyramid roof over the square x0..x1, z0..z1 with a course of eaves, ending in a finial. Returns its tip. */
    int spire(int x0, int x1, int z0, int z1, int base, boolean steep) {
        int n = (Math.min(x1 - x0, z1 - z0) + 2) / 2, y = base;
        for (int d = -1; d < n; d++) {
            int a = x0 + d, b = x1 - d, c = z0 + d, e = z1 - d;
            for (int x = a; x <= b; x++) for (int z = c; z <= e; z++) {
                boolean edge = x == a || x == b || z == c || z == e;
                if (!edge) continue;
                if (a == b) {
                    m.set(x, y, z, roofing.block(seed, x, y, z, 0));
                    continue;
                }
                String f = z == c && x > a && x < b ? "south" : z == e && x > a && x < b ? "north" : x == a ? "east" : "west";
                if (steep && d >= 0) m.set(x, y, z, roofing.block(seed, x, y, z, 0));
                m.stairs(x, y + (steep && d >= 0 ? 1 : 0), z, roofing.stairs(seed, x, y, z, 0), f, false);
            }
            y += steep && d >= 0 ? 2 : 1;
        }
        int cx = (x0 + x1) / 2, cz = Math.floorDiv(z0 + z1, 2);
        m.set(cx, y - 1, cz, s.ridge.block(seed, cx, y - 1, cz, 0));
        trimWall(cx, y, cz);
        m.set(cx, y + 1, cz, "minecraft:lightning_rod", "facing", "up");
        return y + 1;
    }

    /**
     * A gabled stone dormer over a long wall: a glazed front in the plane of the wall, five high, with its ridge running
     * back into the main roof. {@code side} is -1 for the roof over z0.
     */
    void dormer(int x, int side, int z0, int z1, int base) {
        int wall = side < 0 ? z0 : z1;
        for (int k = 0; k <= 5; k++) {
            int z = wall + side * (1 - k);
            for (int dx = -2; dx <= 2; dx++) {
                int cap = base + 5 - Math.abs(dx);
                if (Math.abs(dx) == 2 && k > 3) continue;
                if (dx == 0) {
                    m.set(x, cap, z, roofing.block(seed, x, cap, z, 0));
                    if (k < 5) m.slab(x, cap + 1, z, s.ridge.slab(seed, x, cap + 1, z, 0), false);
                } else m.stairs(x + dx, cap, z, roofing.stairs(seed, x + dx, cap, z, 0), dx < 0 ? "east" : "west", false);
                if (k == 0 || Math.abs(dx) == 2) continue;
                for (int y = base; y < cap; y++) {
                    if (k == 1 && dx == 0 && (y == base + 1 || y == base + 2)) m.set(x, y, z, "minecraft:glass_pane");
                    else if (k == 1 && dx == 0) trim(x, y, z);
                    else if (dx == 0) m.clear(x, y, z);
                    else stone(x + dx, y, z);
                }
            }
        }
    }

    /** Copies a piece built in its own frame into this yard, turned {@code turns} quarters clockwise about its origin. */
    void stamp(Mason piece, int x, int y, int z, int turns) {
        int[] b = piece.bounds();
        if (b == null) return;
        for (int px = b[0]; px <= b[3]; px++) for (int pz = b[2]; pz <= b[5]; pz++) for (int py = b[1]; py <= b[4]; py++) {
            BlockState st = piece.get(px, py, pz);
            if (st == null) continue;
            int rx = px, rz = pz;
            for (int i = 0; i < turns; i++) {
                int t = -rz;
                rz = rx;
                rx = t;
            }
            m.put(x + rx, y + py, z + rz, Blockstates.rotateState(st, turns, false));
        }
    }
}
