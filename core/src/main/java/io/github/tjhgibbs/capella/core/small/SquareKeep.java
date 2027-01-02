package io.github.tjhgibbs.capella.core.small;

import io.github.tjhgibbs.capella.core.params.BuildingParams;
import io.github.tjhgibbs.capella.core.params.Params;
import io.github.tjhgibbs.capella.core.raster.Volume;

/**
 * A great tower after Rochester, Hedingham and the White Tower: thick walls on a battered foot, octagonal corner turrets
 * standing clear of the parapet, pilasters between the bays, loops low down, two-light windows at the hall, and a slated
 * roof inside the wall walk. This builds the shell; {@link KeepRooms} makes the inside.
 * West doorway at the origin; the height is that of the wall walk.
 */
public final class SquareKeep {
    private final KeepKit b;
    private final KeepPlan k;
    private final Mason m;
    private final Style s;
    private final int w, h;
    private final boolean hoarding, pointed;

    private SquareKeep(BuildingParams source) {
        BuildingParams p = source.copy();
        Params.clampSizes(p);
        b = new KeepKit(p);
        k = b.k;
        m = b.m;
        s = b.s;
        w = k.w;
        h = k.h;
        hoarding = p.bool(Params.HOARDING);
        pointed = p.get(Params.TURRET_TOPS) == Params.TurretTops.POINTED;
    }

    public static Volume build(BuildingParams p, int turns) {
        SquareKeep keep = new SquareKeep(p);
        keep.raise();
        return keep.m.toVolume(turns);
    }

    private void raise() {
        for (int y = -1; y < h; y++) for (int x = 0; x < w; x++) for (int z = k.z0; z <= k.z1; z++)
            if (y < 0 || x < k.t || x >= w - k.t || z < k.z0 + k.t || z > k.z1 - k.t) b.stone(x, y, z);
        drums();
        faces();
        parapet();
        batter();
        KeepRooms rooms = new KeepRooms(b);
        rooms.shell();
        windows(rooms);
        portal();
        if (b.p.bool(Params.FOREBUILDING)) new KeepForebuilding(b).build();
        rooms.stairs();
        crowns();
        if (k.pitched) roof();
        if (hoarding) hoarding();
        rooms.furnish();
    }

    // ---- Walls ---------------------------------------------------------------------------------

    private void drums() {
        for (int cx : new int[]{1, w - 2}) for (int cz : new int[]{k.z0 + 1, k.z1 - 1})
            for (int y = -1; y < k.turretTop; y++) for (int dx = -k.r; dx <= k.r; dx++) for (int dz = -k.r; dz <= k.r; dz++) {
                if (!KeepKit.inOctagon(dx, dz, k.r)) continue;
                if (string(y) && KeepKit.octagonEdge(dx, dz, k.r)) b.trim(cx + dx, y, cz + dz);
                else b.stone(cx + dx, y, cz + dz);
            }
    }

    /** String courses: under the hall, and over it. */
    private boolean string(int y) {
        for (KeepPlan.Storey q : k.storeys) if (q.room() == KeepPlan.Room.HALL) return q.floor() > 0 && y == q.floor() - 1 || y == q.top() - 1 && q.top() < h;
        return false;
    }

    /** Pilaster strips between the bays, from the batter to the corbels, and the string courses between them. */
    private void faces() {
        KeepPlan.Bay mid = k.bays.getFirst();
        int pw = k.pilaster(), first = 2 + k.r;
        for (int face = 0; face < 4; face++) {
            for (int y = 0; y < h - 3; y++) if (string(y)) for (int u = first; u < w - first; u++) b.slab(face, u, y, -1, true);
            if (w - 2 * first < 9) continue;
            for (int i = 0; i < pw; i++) for (int u : new int[]{mid.b() + mid.half() + 1 + i, mid.a() - mid.half() - 1 - i})
                for (int y = 0; y <= h - 3; y++) {
                    if (y == h - 3 || string(y) || y % 6 == 2) b.trim(face, u, y, -1);
                    else b.stone(face, u, y, -1);
                }
        }
    }

    /** Merlons count out from the middle of each face, so that every face mirrors. */
    private boolean merlon(int along) {
        return Math.floorMod(Math.abs(2 * along - (w - 1)) / 2, 4) < 2;
    }

    /** An overhanging parapet on two-course corbels; gaps between them to drop things through. */
    private void parapet() {
        for (int face = 0; face < 4; face++) for (int u = -1; u <= w; u++) {
            b.trim(face, u, h - 1, -1);
            if (Math.floorMod(Math.abs(2 * u - (w - 1)) / 2, 3) == 1) {
                b.trim(face, u, h - 2, -1);
                b.stair(face, u, h - 3, -1, KeepKit.inward(face), true);
            }
            if (hoarding) continue;
            b.stone(face, u, h, -1);
            if (!merlon(u)) {
                b.slab(face, u, h + 1, -1, false);
                continue;
            }
            b.stone(face, u, h + 1, -1);
            b.slab(face, u, h + 2, -1, false);
        }
    }

    /** The foot of everything that stands on the ground spreads in two set-offs, weathered with stairs, in the darker stone. */
    private void batter() {
        int pad = 9, x0 = -pad, zl = k.z0 - pad, n = w + 2 * pad + 1;
        int[][] far = new int[n][n];
        for (int i = 0; i < n; i++) for (int j = 0; j < n; j++) {
            boolean within = i >= pad && i < pad + w && j >= pad && j < pad + w;
            far[i][j] = within || !m.air(x0 + i, 3, zl + j) ? 0 : 9;
        }
        // How many blocks out each cell is, corners counted whole.
        int[][] out = new int[n][n];
        for (int i = 0; i < n; i++) for (int j = 0; j < n; j++) {
            int best = 9;
            for (int a = -2; a <= 2; a++) for (int c = -2; c <= 2; c++)
                if (i + a >= 0 && j + c >= 0 && i + a < n && j + c < n && far[i + a][j + c] == 0) best = Math.min(best, Math.max(Math.abs(a), Math.abs(c)));
            out[i][j] = best;
        }
        int[][] dirs = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        for (int i = 1; i < n - 1; i++) for (int j = 1; j < n - 1; j++) {
            int d = out[i][j];
            if (d != 1 && d != 2) continue;
            int x = x0 + i, z = zl + j, top = d == 1 ? 3 : 1;
            String facing = null;
            for (int[] q : dirs) if (facing == null && out[i + q[0]][j + q[1]] < d) facing = Mason.dir(q[0], q[1]);
            for (int y = -1; y < top; y++) m.set(x, y, z, s.plinth.block(b.seed, x, y, z, 0.1));
            if (facing == null) m.slab(x, top, z, s.plinth.slab(b.seed, x, top, z, 0.1), false);
            else m.stairs(x, top, z, s.plinth.stairs(b.seed, x, top, z, 0.1), facing, false);
        }
    }

    // ---- Openings ------------------------------------------------------------------------------

    private void windows(KeepRooms rooms) {
        for (KeepPlan.Storey q : k.storeys) for (int face = 0; face < 4; face++) for (KeepPlan.Bay bay : k.bays) {
            boolean spine = k.sa >= 0 && face >= 2 && bay.middle();
            if (spine || rooms.taken(face, bay, q)) {
                if (spine) blind(face, bay, q);
                continue;
            }
            switch (q.room()) {
                case UNDERCROFT, STORES -> loop(face, bay, q.floor(), q.tall());
                case HALL -> {
                    if (q.floor() == 0) loop(face, bay, 0, q.tall()); else lights(face, bay, q.floor(), q.gallery() < 0 ? q.tall() : q.gallery() - q.floor(), true);
                }
                case ARMOURY, KITCHEN -> lights(face, bay, q.floor(), q.tall(), false);
                default -> lights(face, bay, q.floor(), q.gallery() < 0 ? q.tall() : q.gallery() - q.floor(), true);
            }
            if (q.gallery() >= 0) galleryLight(face, bay, q.gallery(), q.top() - q.gallery());
        }
    }

    /** A tall slit with a splay behind it deep enough to stand in. */
    private void loop(int face, KeepPlan.Bay bay, int floor, int tall) {
        if (face == 0 && bay.middle() && floor == 0) return;
        int y = floor + (floor == 0 ? 2 : 1), rise = Math.max(1, Math.min(3, floor + tall - 2 - y));
        for (int u = bay.a(); u <= bay.b(); u++) {
            for (int dy = 0; dy < rise; dy++) for (int d = -1; d < k.t; d++) b.clear(face, u, y + dy, d);
            for (int dy = 0; dy < rise; dy++) if (floor == 0) {
                int[] q = b.at(face, u, 1);
                m.set(q[0], y + dy, q[1], "minecraft:iron_bars");
            }
            b.trim(face, u, y + rise, 0);
            b.trim(face, u, y - 1, 0);
        }
        for (int dy = 0; dy < rise; dy++) for (int u : new int[]{bay.a() - 1, bay.b() + 1}) {
            b.trim(face, u, y + dy, 0);
            for (int d = 2; d < k.t; d++) b.clear(face, u, y + dy, d);
        }
    }

    /**
     * A window with a recess behind it down to the floor: two round-headed lights under one arch in a full bay, one in a
     * narrow one. Jamb shafts stand in front of the wall's own stone, the glass a block in, and seats face each other inside.
     */
    private void lights(int face, KeepPlan.Bay bay, int floor, int tall, boolean broad) {
        int y = floor + 2, rise = Math.min(broad ? 4 : 3, tall - 4);
        if (rise < 2) {
            rise = Math.max(1, tall - 3);
            y = floor + 1;
        }
        boolean two = broad && bay.half() >= 2;
        int lo = bay.a() - (two && bay.a() == bay.b() ? 1 : 0), hi = bay.b() + (two && bay.a() == bay.b() ? 1 : 0);
        for (int u = lo - 1; u <= hi + 1; u++) for (int dy = -1; dy <= rise; dy++) for (int d = -1; d < k.t; d++) {
            boolean in = u >= lo && u <= hi && dy >= 0 && dy < rise;
            if (d < 0) {
                if (in) b.clear(face, u, y + dy, d);
            } else if (in && d < 2) b.clear(face, u, y + dy, d);
            else if (d == 0) b.trim(face, u, y + dy, 0);
        }
        for (int u = lo; u <= hi; u++) for (int dy = 0; dy < rise; dy++) {
            int[] g = b.at(face, u, 1);
            m.set(g[0], y + dy, g[1], "minecraft:glass_pane");
        }
        if (hi > lo) {
            // The arch: haunches in the top course, and stone behind them.
            for (int side : new int[]{lo, hi}) {
                b.stair(face, side, y + rise - 1, 0, KeepKit.along(face, side == lo ? -1 : 1), true);
                if (rise > 2) b.trim(face, side, y + rise - 1, 1);
            }
            if (hi - lo == 2) {
                int[] q = b.at(face, lo + 1, 0);
                for (int dy = 0; dy < rise - 1; dy++) b.shaft(q[0], y + dy, q[1]);
                b.trim(face, lo + 1, y + rise - 1, 0);
            }
        }
        if (broad && bay.half() >= 2) for (int u : new int[]{lo - 1, hi + 1}) for (int dy = 0; dy < rise - 1; dy++) {
            // Where the way out of a turret runs just behind, the jamb stays plain.
            int[] q = b.at(face, u, 0), behind = b.at(face, u, 1);
            if (b.kept(behind[0], y + dy, behind[1])) continue;
            b.stone(face, u, y + dy, 1);
            b.shaft(q[0], y + dy, q[1]);
        }
        // The recess: as wide as the jambs, floor to head, the floor level with the room's.
        // Beside a turret's door there is only room for the window itself.
        int wide = k.t > 2 && lo - 1 > 5 && hi + 1 < w - 6 ? 1 : 0;
        for (int d = 2; d < k.t; d++) for (int u = lo - wide; u <= hi + wide; u++) {
            for (int f = floor; f < y + rise; f++) {
                if (wide == 1 && (u < lo || u > hi) && f == y + rise - 1) {
                    b.stair(face, u, f, d, KeepKit.along(face, u < lo ? -1 : 1), true);
                    continue;
                }
                b.clear(face, u, f, d);
            }
            if (wide == 1 && (u < lo || u > hi) && hi > lo && k.t > 3) b.stair(face, u, floor, d, KeepKit.along(face, u < lo ? -1 : 1), false);
        }
    }

    /** What the gallery looks out of: a small arched light to each bay, open. */
    private void galleryLight(int face, KeepPlan.Bay bay, int floor, int tall) {
        int y = floor + 1, rise = Math.min(2, tall - 3);
        for (int u = bay.a(); u <= bay.b(); u++) {
            for (int dy = 0; dy < rise; dy++) for (int d = -1; d < (k.mural ? 1 : k.t); d++) b.clear(face, u, y + dy, d);
            b.trim(face, u, y - 1, 0);
            b.trim(face, u, y + rise, 0);
        }
        for (int u : new int[]{bay.a() - 1, bay.b() + 1}) for (int dy = 0; dy < rise; dy++) b.trim(face, u, y + dy, 0);
    }

    /** Where the cross wall meets a face: a recessed arch without a window. */
    private void blind(int face, KeepPlan.Bay bay, KeepPlan.Storey q) {
        if (q.floor() == 0) return;
        int y = q.floor() + 2, rise = Math.min(4, (q.gallery() < 0 ? q.tall() : q.gallery() - q.floor()) - 4);
        if (rise < 2) return;
        int lo = bay.a() - (bay.a() == bay.b() ? 1 : 0), hi = bay.b() + (bay.a() == bay.b() ? 1 : 0);
        for (int u = lo - 1; u <= hi + 1; u++) for (int dy = -1; dy <= rise; dy++) b.trim(face, u, y + dy, 0);
        for (int u = lo; u <= hi; u++) for (int dy = 0; dy < rise; dy++) {
            b.stone(face, u, y + dy, 1);
            b.clear(face, u, y + dy, 0);
        }
        b.stair(face, lo, y + rise - 1, 0, KeepKit.along(face, -1), true);
        b.stair(face, hi, y + rise - 1, 0, KeepKit.along(face, 1), true);
    }

    /** The ground door: two orders of a round arch on shafts, under a weathered gable, a raised portcullis in the passage. */
    private void portal() {
        int a = k.ma - 1, c = k.mb + 1, tall = Math.min(4, Math.max(3, k.floors.get(1) - 2)), head = tall - 1;
        int top = tall + 2;
        for (int z = a - 3; z <= c + 3; z++) {
            int in = Math.min(z - (a - 3), c + 3 - z);
            // The frontispiece, stepped up to a level crown.
            int up = Math.min(top, tall - 1 + in);
            for (int y = -1; y < up; y++) for (int x = -2; x <= -1; x++) if (in > 0 || x == -1) b.trim(x, y, z);
            if (in > 0) for (int x = -2; x <= -1; x++) {
                if (up == top && in >= 4) b.trimSlab(x, up, z, false);
                else b.trimStair(x, up, z, z < k.ma ? "south" : "north", false);
            }
        }
        for (int z = a; z <= c; z++) for (int y = 0; y < tall; y++) for (int x = -9; x < k.t; x++) {
            boolean haunch = y == head && (z == a || z == c);
            if (haunch && x >= -2 && x < k.t) b.trimStair(x, y, z, z == a ? "north" : "south", true);
            else b.way(x, y, z);
        }
        for (int z = a; z <= c; z++) for (int x = -2; x < k.t; x++) b.trim(x, -1, z);
        for (int z : new int[]{a - 1, c + 1}) {
            // The outer order stands on shafts, set back from the face of the frontispiece.
            for (int y = 0; y < head; y++) b.shaft(-2, y, z);
            for (int y = 0; y <= tall; y++) b.trim(-1, y, z);
        }
        for (int z = a; z <= c; z++) if (tall > 3) {
            if (z > a && z < c) m.set(1, head, z, "minecraft:iron_bars");
        }
    }

    // ---- Above the walk ------------------------------------------------------------------------

    /** Every turret carries its own fighting top, corbelled out a block; or a lookout under a pointed roof. */
    private void crowns() {
        int r = k.r, crown = r + 1, deck = k.turretTop;
        for (boolean east : new boolean[]{false, true}) for (boolean south : new boolean[]{false, true}) {
            int[] c = k.corner(east, south);
            int cx = c[0], cz = c[1];
            for (int dx = -crown; dx <= crown; dx++) for (int dz = -crown; dz <= crown; dz++) {
                if (!KeepKit.inOctagon(dx, dz, crown)) continue;
                int x = cx + dx, z = cz + dz;
                boolean edge = KeepKit.octagonEdge(dx, dz, crown);
                if (!KeepKit.inOctagon(dx, dz, r)) b.trimStair(x, deck - 2, z, KeepKit.towardCentre(dx, dz), true);
                if (!b.kept(x, deck - 1, z)) b.trim(x, deck - 1, z);
                if (!edge) continue;
                int along = Math.abs(dx) == crown ? Math.abs(dz) : Math.abs(dx);
                boolean merlon = Math.floorMod(crown - 1 - along, 2) == 0;
                b.stone(x, deck, z);
                if (pointed) {
                    if (merlon) b.stone(x, deck + 1, z);
                    b.trim(x, deck + 2, z);
                } else if (merlon) {
                    b.stone(x, deck + 1, z);
                    b.trimSlab(x, deck + 2, z, false);
                }
            }
            if (pointed) spirelet(cx, cz, crown, deck + 3);
        }
    }

    /** An octagonal roof at two to one over a turret's lookout, with a finial. */
    private void spirelet(int cx, int cz, int crown, int base) {
        int y = base;
        for (int q = crown + 1; q > 0; q--) for (int course = 0; course < (q > crown ? 1 : 2); course++, y++)
            for (int dx = -q; dx <= q; dx++) for (int dz = -q; dz <= q; dz++) {
                if (!(q == 1 ? Math.abs(dx) + Math.abs(dz) <= 1 : KeepKit.octagonEdge(dx, dz, q))) continue;
                int x = cx + dx, z = cz + dz;
                if (course == 1 || q > crown) m.stairs(x, y, z, s.roof.stairs(b.seed, x, y, z, 0), KeepKit.towardCentre(dx, dz), false);
                else m.set(x, y, z, s.roof.block(b.seed, x, y, z, 0));
            }
        m.set(cx, y, cz, s.ridge.block(b.seed, cx, y, cz, 0));
        b.shaft(cx, y + 1, cz);
        m.set(cx, y + 2, cz, "minecraft:lightning_rod");
    }

    /** A hipped slate roof inside the wall walk, boarded beneath, over the topmost room; on a broad keep it ends in a leaded flat. */
    private void roof() {
        int lx = k.t + 1, hx = w - 2 - k.t, lz = k.z0 + k.t + 1, hz = k.z1 - k.t - 1;
        int most = 9;
        for (int i = 0; ; i++) {
            int ax = lx + i, bx = hx - i, az = lz + i, bz = hz - i, y = h + i;
            if (ax > bx || az > bz) break;
            boolean flat = i == most || bx - ax <= 1;
            for (int x = ax; x <= bx; x++) for (int z = az; z <= bz; z++) {
                boolean ring = x == ax || x == bx || z == az || z == bz;
                if (flat) {
                    m.slab(x, y, z, s.ridge.slab(b.seed, x, y, z, 0), false);
                    m.set(x, y - 1, z, s.timber);
                    continue;
                }
                if (!ring) continue;
                String facing = x == ax ? "east" : x == bx ? "west" : z == az ? "south" : "north";
                m.stairs(x, y, z, s.roof.stairs(b.seed, x, y, z, 0), facing, false);
                if (i > 0) m.stairs(x, y - 1, z, s.timberStairs, Houses.opposite(facing), true);
            }
            if (!flat) continue;
            if (ax == bx) {
                m.set(ax, y, az, s.ridge.block(b.seed, ax, y, az, 0));
                b.shaft(ax, y + 1, az);
                m.set(ax, y + 2, az, "minecraft:lightning_rod");
            }
            break;
        }
    }

    /** Timber fighting galleries hung outside the parapet on beams, roofed, with slots to shoot through. */
    private void hoarding() {
        int first = k.r + 3, last = w - 1 - first;
        for (int face = 0; face < 4; face++) {
            for (int u = -1; u <= w; u++) {
                // The parapet behind it is a plain wall with a way through every fourth block.
                if (u < first || u > last) {
                    b.stone(face, u, h, -1);
                    b.stone(face, u, h + 1, -1);
                    b.slab(face, u, h + 2, -1, false);
                    continue;
                }
                boolean door = Math.floorMod(Math.abs(2 * u - (w - 1)) / 2, 5) == 2;
                for (int y = h; y <= h + 2; y++) if (door && y < h + 2) b.clear(face, u, y, -1); else b.stone(face, u, y, -1);
                for (int d = -3; d <= -2; d++) {
                    int[] q = b.at(face, u, d);
                    m.set(q[0], h - 1, q[1], s.timber);
                }
                int[] o = b.at(face, u, -4), deck = b.at(face, u, -3), under = b.at(face, u, -2);
                boolean post = u == first || u == last || Math.floorMod(Math.abs(2 * u - (w - 1)) / 2, 5) == 0;
                if (post) {
                    for (int y = h - 1; y <= h + 2; y++) m.set(o[0], y, o[1], s.timberLog, "axis", "y");
                    m.stairs(deck[0], h - 2, deck[1], s.timberStairs, KeepKit.inward(face), true);
                    m.stairs(under[0], h - 3, under[1], s.timberStairs, KeepKit.inward(face), true);
                    m.set(under[0], h - 2, under[1], s.timberLog, "axis", face < 2 ? "x" : "z");
                } else {
                    m.set(o[0], h, o[1], s.timber);
                    boolean slot = Math.floorMod(Math.abs(2 * u - (w - 1)) / 2, 5) == 2 || Math.floorMod(Math.abs(2 * u - (w - 1)) / 2, 5) == 3;
                    if (!slot) m.set(o[0], h + 1, o[1], s.timber);
                    m.set(o[0], h + 2, o[1], s.timber);
                    m.stairs(o[0], h - 1, o[1], s.timberStairs, KeepKit.inward(face), true);
                }
                if (u == first || u == last) for (int d = -3; d <= -2; d++) for (int y = h; y <= h + 2; y++) {
                    int[] q = b.at(face, u, d);
                    m.set(q[0], y, q[1], s.timber);
                }
                for (int i = 0; i < 4; i++) {
                    int[] q = b.at(face, u, -5 + i);
                    m.stairs(q[0], h + 2 + i, q[1], s.roof.stairs(b.seed, q[0], h, q[1], 0), KeepKit.inward(face), false);
                    if (i > 0) m.setIfAir(q[0], h + 1 + i, q[1], s.timber);
                }
                int[] q = b.at(face, u, -1);
                m.set(q[0], h + 3, q[1], s.timber);
                m.set(q[0], h + 4, q[1], s.timber);
                m.slab(q[0], h + 6, q[1], s.ridge.slab(b.seed, q[0], h, q[1], 0), false);
                m.set(q[0], h + 5, q[1], s.roof.block(b.seed, q[0], h, q[1], 0));
            }
        }
    }
}
