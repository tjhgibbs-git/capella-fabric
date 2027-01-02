package io.github.tjhgibbs.capella.core.small;

import io.github.tjhgibbs.capella.core.hash.Hash;
import io.github.tjhgibbs.capella.core.params.BuildingParams;
import io.github.tjhgibbs.capella.core.params.Params;
import io.github.tjhgibbs.capella.core.small.TowerRoom.Use;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * The Gothic turret: stepped buttresses, lancets, a vaulted guardroom, and a newel stair in one corner that opens on
 * every chamber up to the bell loft under the roof.
 */
final class GothicTurret extends CastleTower {
    private final int wall;
    private final ViceStair vice;

    GothicTurret(BuildingParams source) {
        super(source);
        wall = w >= 17 ? 3 : 2;
        int half = w >= 17 ? 2 : 1, in = 2 + half, side = Hash.hash(p.seed(), "vice-side") < 0.5 ? 1 : -1;
        // In a corner away from the door, and two blocks in, so the outer wall goes on past it.
        vice = new ViceStair(w - 1 - in, side > 0 ? z1 - in : z0 + in, -1, -side, half, floors);
    }

    private boolean stairs() {
        return p.get(Params.ACCESS).stairs();
    }

    @Override
    boolean room(int x, int z) {
        return x >= wall && x < w - wall && z >= z0 + wall && z <= z1 - wall && !(stairs() && vice.covers(x, z));
    }

    @Override
    int[] ladder() {
        // The corner across from the stair: clear of the doorway and of the windows, which keep to the middles.
        return new int[]{wall, vice.cz > cz ? z0 + wall : z1 - wall, -1, 0};
    }

    @Override
    void raise() {
        for (int y = -1; y < h; y++) for (int x = 0; x < w; x++) for (int z = z0; z <= z1; z++) {
            boolean shell = x < wall || x >= w - wall || z < z0 + wall || z > z1 - wall;
            if (shell || y == -1) stone(x, y, z, false);
        }
        buttresses();
        plinth();
        cornice();
        gothicRoof();
        floors();
        for (int i = 0; i < floors.size() - 1; i++) if (vaulted(i)) vault(i);
        if (stairs()) vice();
        windows();
        portal(wall);
        if (p.get(Params.ACCESS).ladder()) climb();
        loft();
        if (p.bool(Params.FURNISHINGS)) for (int i = 0; i < floors.size(); i++) furnish(i);
    }

    /** The middle of each buttress's three cells, counted along a face. */
    private int[] buttressed() {
        return new int[]{-w / 2 + 2, w / 2 - (w % 2 == 0 ? 3 : 2)};
    }

    /** Pairs of buttresses clasping each corner, a block less deep with each stage and weathered where they step back. */
    private void buttresses() {
        for (int f = 0; f < 4; f++) {
            for (int y = 3; y < h - 3; y += 3) for (int u : new int[]{-w / 2, -w / 2 + 1, w - 1 - w / 2, w - 2 - w / 2}) faceStone(f, u, y, 0, true);
            for (int mid : buttressed()) for (int side = -1; side <= 1; side++) for (int d = 1; d <= 3; d++) {
                int end = d == 3 ? h / 3 : d == 2 ? 2 * h / 3 : h - 4;
                for (int y = -1; y < end; y++) faceStone(f, mid + side, y, -d, side != 0 && Math.floorMod(y, 4) < 2);
                faceStairs(f, mid + side, end, -d, inward(f), false);
            }
        }
    }

    /** A plinth a block out from everything that stands on the ground. */
    private void plinth() {
        Set<Long> solid = new HashSet<>();
        for (int x = -4; x < w + 4; x++) for (int z = z0 - 4; z <= z1 + 4; z++) if (!m.air(x, 1, z) || x >= 0 && x < w && z >= z0 && z <= z1) solid.add(TowerRoom.key(x, z));
        for (int x = -5; x < w + 5; x++) for (int z = z0 - 5; z <= z1 + 5; z++) {
            if (solid.contains(TowerRoom.key(x, z))) continue;
            String facing = null;
            boolean near = false;
            for (int a = -1; a <= 1; a++) for (int b = -1; b <= 1; b++) {
                if (!solid.contains(TowerRoom.key(x + a, z + b))) continue;
                if (a == 0 || b == 0) facing = Mason.dir(a, b);
                near = true;
            }
            if (!near) continue;
            for (int y = -1; y < 1; y++) m.set(x, y, z, style.plinth.block(p.seed(), x, y, z, 0.1));
            if (facing == null) m.slab(x, 1, z, style.plinth.slab(p.seed(), x, 1, z, 0.1), false);
            else m.stairs(x, 1, z, style.plinth.stairs(p.seed(), x, 1, z, 0.1), facing, false);
        }
    }

    /** The wall head stands a block out on a table of corbels; the eaves bear on it. */
    private void cornice() {
        for (int f = 0; f < 4; f++) for (int u = -w / 2 - 1; u <= w - w / 2; u++) {
            for (int y = h - 1; y < h + 3; y++) faceStone(f, u, y, -1, y != h + 1);
            int along = Math.min(u + w / 2, w - 1 - w / 2 - u);
            if (along >= 0 && along % 2 == 0) faceStairs(f, u, h - 2, -1, inward(f), true);
            // Strings under the second storey and the last.
            for (int i : new int[]{1, floors.size() - 2}) {
                int[] q = face(f, u, -1);
                if (i > 0 && i < floors.size() - 1 && floors.get(i) - 1 > 7 && along >= 0 && m.air(q[0], floors.get(i) - 1, q[1])) trimSlab(q[0], floors.get(i) - 1, q[1], true);
            }
        }
    }

    private Use use(int i) {
        if (i == floors.size() - 1) return Use.LOFT;
        return use(i, Use.CHAPEL, Use.ARMOURY, Use.GALLERY, Use.LODGING, Use.STORE, Use.MUNIMENT, Use.GAOL);
    }

    private boolean vaulted(int i) {
        return floors.get(i + 1) - floors.get(i) >= 7 && (i == 0 || use(i) == Use.CHAPEL);
    }

    private void floors() {
        for (int i = 0; i < floors.size(); i++) {
            int y = floors.get(i) - 1, far = Math.max(2, w / 5);
            boolean deck = i == floors.size() - 1, stone = i == 0 || deck || vaulted(i - 1);
            boolean well = i > 0 && !deck && w >= 19 && use(i) == Use.GALLERY && !vaulted(i - 1);
            int in = deck ? 0 : wall;
            for (int x = in; x < w - in; x++) for (int z = z0 + in; z <= z1 - in; z++) {
                double ax = Math.abs(x - cx), az = Math.abs(z - cz);
                if (well && ax <= far + 0.5 && az <= far + 0.5 && az > 1 && apart(x, z)) continue;
                int edge = Math.min(Math.min(x - wall, w - 1 - wall - x), Math.min(z - z0 - wall, z1 - wall - z));
                if (stone) m.set(x, y, z, (edge <= 0 || (x + z & 1) == 0 && edge > 1 && !deck ? style.floorAccent : style.floorField).block(p.seed(), x, y, z, 0));
                else m.set(x, y, z, edge == 0 ? style.floorBorder.block(p.seed(), x, y, z, 0) : style.timber);
                if (i > 0 && !vaulted(i - 1) && floors.get(i) - floors.get(i - 1) >= 6 && room(x, z) && Math.floorMod((int) Math.floor(ax), 3) == 0)
                    m.set(x, y - 1, z, style.timberLog, "axis", "z");
            }
            if (!well) continue;
            for (int[] c : roomCells()) if (!m.air(c[0], y, c[1])) for (int[] q : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}})
                if (room(c[0] + q[0], c[1] + q[1]) && m.air(c[0] + q[0], y, c[1] + q[1])) m.set(c[0], y + 1, c[1], style.trim.wall(p.seed(), c[0], y + 1, c[1], 0));
        }
    }

    /** Far enough from the stair's wall to walk past. */
    private boolean apart(int x, int z) {
        for (int a = -2; a <= 2; a++) for (int b = -2; b <= 2; b++) if (stairs() && vice.covers(x + a, z + b)) return false;
        return true;
    }

    /** A quadripartite vault: two pointed tunnels crossing, ribs where they meet and along the top of each. */
    private void vault(int i) {
        int feet = floors.get(i), crown = floors.get(i + 1) - 2;
        double half = w / 2.0 - wall, rise = Math.min(crown - feet - 2, half * 1.1);
        for (int[] c : roomCells()) {
            double a = Math.abs(c[0] - cx), b = Math.abs(c[1] - cz);
            int y = (int) Math.round(crown - rise * (1 - Math.max(pointed(a / half), pointed(b / half))));
            boolean rib = Math.abs(a - b) < 0.6 || Math.min(a, b) < 0.6;
            for (int k = crown; k >= y; k--) stone(c[0], k, c[1], rib && k == y);
        }
    }

    /** Height of a pointed arch across its span, 1 at the crown and 0 at the springing. */
    private static double pointed(double t) {
        double k = 1.5, d = Math.min(1, t) + k - 1;
        return Math.sqrt(Math.max(0, k * k - d * d)) / Math.sqrt(k * k - (k - 1) * (k - 1));
    }

    private void vice() {
        int half = vice.half;
        for (int a = -half; a <= half + 1; a++) for (int b = -half; b <= half + 1; b++) {
            int[] c = vice.world(a, b);
            boolean shaft = a <= half && b <= half, newel = a == 0 && b == 0;
            if (!shaft && a + b > 2 * half + 1) continue;
            for (int y = 0; y < h + 2; y++) {
                if (!shaft || newel && y <= h) stone(c[0], y, c[1], newel || y > h);
                else {
                    m.clear(c[0], y, c[1]);
                    kept.add(TowerRoom.voxel(c[0], y, c[1]));
                }
            }
            if (!shaft || newel) continue;
            boolean lowest = true;
            for (int t : vice.over(a, b)) {
                // Half treads lie in their own cell, whole ones are the top of the cell below: thin either way, for headroom.
                int y = t % 2 == 0 ? t / 2 - 1 : t / 2;
                trimSlab(c[0], y, c[1], t % 2 == 0);
                if (lowest) for (int k = 0; k < y; k++) stone(c[0], k, c[1], false);
                lowest = false;
            }
        }
        for (int i = 0; i < floors.size(); i++) {
            int[] d = vice.door(i), c = vice.world(d[0], d[1]);
            stone(c[0], floors.get(i) - 1, c[1], true);
            for (int y = floors.get(i); y < floors.get(i) + 2; y++) m.clear(c[0], y, c[1]);
            if (i < floors.size() - 1) stone(c[0], floors.get(i) + 2, c[1], true);
        }
        if (p.bool(Params.FURNISHINGS)) viceLamps();
        if (half == 2) viceSlits();
    }

    /** Lanterns set in openings through the stair's own wall, to light the steps and the room at once. */
    private void viceLamps() {
        int turn = 0;
        for (int t : vice.over(vice.half, 0)) {
            int y = (t + 1) / 2 + 1;
            int[] c = turn++ % 2 == 0 ? vice.world(vice.half + 1, 0) : vice.world(0, vice.half + 1);
            if (y < h - 1 && !m.air(c[0], y, c[1]) && !m.air(c[0], y - 1, c[1]) && !m.air(c[0], y + 1, c[1])) m.set(c[0], y, c[1], "minecraft:lantern", "hanging", "false");
        }
    }

    /** Slits from the stair to the open on both sides, and a blind one across the face from each to match. */
    private void viceSlits() {
        for (int f : new int[]{1, vice.cz > cz ? 3 : 2}) for (int t : f == 1 ? vice.over(-2, 0) : vice.over(0, -2)) {
            int y = (t + 1) / 2 + 1, u = f == 1 ? vice.cz : vice.cx - w / 2, other = (w % 2 == 0 ? -1 : 0) - u;
            if (y < 6 || y > h - 7) continue;
            for (int k = y; k < y + 2; k++) {
                for (int d = 0; d < 2; d++) faceClear(f, u, k, d);
                faceClear(f, other, k, 0);
            }
        }
    }

    /** Barred loops at the foot; above, a tall lancet of lights to each side of every chamber, as high as the storey lets it. */
    private void windows() {
        for (int i = 0; i < floors.size() - 1; i++) for (int f = 0; f < 4; f++) {
            int feet = floors.get(i), gap = floors.get(i + 1) - feet, half = i == 0 ? 0 : w >= 27 ? 2 : 1;
            // The doorway has the ground storey's west side.
            if (i == 0 && f == 0) continue;
            lancet(f, w % 2 == 0 ? -half - 1 : -half, half, feet, feet + 1, feet + Math.min(gap - 3, i == 0 ? 4 : 7), i == 0);
        }
    }

    private void lancet(int f, int lo, int hi, int feet, int sill, int top, boolean barred) {
        int most = (hi - lo) / 2, wide = hi - lo + 1;
        for (int u = lo - 1; u <= hi + 1; u++) {
            int in = Math.min(u - lo, hi - u), head = top - (most - Math.max(0, in));
            if (in < 0) {
                for (int y = sill - 1; y <= head; y++) faceStone(f, u, y, 0, true);
            } else {
                boolean mullion = !barred && (wide == 3 && u == lo + 1 || wide >= 5 && (u - lo) % 2 == 1);
                for (int y = sill; y <= head; y++) {
                    for (int d = -1; d < 2; d++) faceClear(f, u, y, d);
                    int[] q = face(f, u, 1);
                    if (barred) m.set(q[0], y, q[1], "minecraft:iron_bars");
                    else if (mullion && y < head - 1) m.set(q[0], y, q[1], style.trim.wall(p.seed(), q[0], y, q[1], 0));
                    else m.set(q[0], y, q[1], "minecraft:cyan_stained_glass_pane");
                }
                if (in < most && head > sill) faceStairs(f, u, head, 0, sideways(f, u - lo < hi - u ? -1 : 1), true);
                for (int d = 0; d < 2; d++) faceStone(f, u, sill - 1, d, true);
                for (int d = 0; d < 2; d++) faceStone(f, u, head + 1, d, true);
                int[] q = face(f, u, -1);
                trimSlab(q[0], sill - 1, q[1], true);
            }
            // The recess inside is a block wider, and floored, to stand in.
            for (int d = 2; d < wall; d++) {
                for (int y = feet; y <= head; y++) faceClear(f, u, y, d);
                faceStone(f, u, head + 1, d, true);
                faceStone(f, u, feet - 1, d, true);
                if (in < 0) faceStairs(f, u, head, d, sideways(f, u < lo ? -1 : 1), true);
            }
        }
    }

    /** Tie beams across the foot of the roof, with the bell under their crossing. */
    private void loft() {
        int y = h + 9, in = roofDepth(y) + 2, x = (int) Math.floor(cx), z = (int) Math.floor(cz);
        for (int k = in; k < w - in; k++) {
            m.set(k, y, z, style.timberLog, "axis", "x");
            m.set(x, y, z0 + k, style.timberLog, "axis", "z");
        }
        if (!p.bool(Params.FURNISHINGS)) return;
        m.set(x, y - 1, z, "minecraft:bell", "attachment", "ceiling", "facing", "north");
        for (int s : new int[]{-1, 1}) for (boolean along : new boolean[]{true, false}) {
            int out = Math.min(4, (w - 1) / 2 - in), a = along ? x + out * s : x, b = along ? z : z + out * s;
            if (m.air(a, y, b)) continue;
            for (int k = 1; k < 4; k++) m.set(a, y - k, b, "minecraft:iron_chain", "axis", "y");
            m.set(a, y - 4, b, "minecraft:lantern", "hanging", "true");
        }
    }

    private void furnish(int i) {
        int feet = floors.get(i);
        boolean loft = i == floors.size() - 1;
        List<int[]> cells = roomCells(), ways = new ArrayList<>();
        if (loft) {
            cells = new ArrayList<>();
            for (int x = 0; x < w; x++) for (int z = z0; z <= z1; z++) if (!(stairs() && vice.covers(x, z))) cells.add(new int[]{x, z});
        }
        if (i == 0) for (int x = wall; x <= (int) cx - 2; x++) for (int z = -1; z <= 1; z++) ways.add(new int[]{x, z});
        if (stairs()) {
            int[] d = vice.door(i);
            for (int k = 1; k <= 2; k++) ways.add(vice.world(d[0] + (d[0] > vice.half ? k : 0), d[1] + (d[1] > vice.half ? k : 0)));
        }
        ladderWays(ways);
        // The step up to a window.
        if (!loft) for (int[] c : cells) for (int[] q : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
            int x = c[0] + q[0], z = c[1] + q[1];
            if (!room(x, z) && !(stairs() && vice.covers(x, z)) && m.air(x, feet, z)) ways.add(c);
        }
        if (ways.isEmpty()) ways.add(new int[]{(int) cx, (int) cz});
        new TowerRoom(m, style, cx, cz, i, feet, kept, cells, ways).furnish(use(i));
    }

    private void gothicRoof() {
        // A tall concave pavilion: flared eaves, steep lower slopes and a needle finial.
        for (int y = h + 3; y <= h + 4 + w; y++) {
            int inset = (y - h - 4) / 2;
            int lo = y == h + 3 ? -2 : Math.max(0, inset), hi = w - 1 - lo;
            if (lo > hi) break;
            for (int x = lo; x <= hi; x++) for (int z = z0 + lo; z <= z1 - lo; z++) {
                String block = style.roof.block(p.seed(), x, y, z, 0);
                boolean edge = x <= lo + 1 || x >= hi - 1 || z <= z0 + lo + 1 || z >= z1 - lo - 1;
                if (!edge) continue;
                m.set(x, y, z, block);
                if (y > h + 3 && (y - h - 4) % 2 == 1 && (x == lo || x == hi || z == z0 + lo || z == z1 - lo)) {
                    String facing = x == lo ? "east" : x == hi ? "west" : z == z0 + lo ? "south" : "north";
                    m.stairs(x, y, z, style.roof.stairs(p.seed(), x, y, z, 0), facing, false);
                }
            }
        }
        int tip = h + w + 4;
        for (int y = tip; y < tip + 4; y++) m.set(w / 2, y, 0, style.trim.wall(p.seed(), w / 2, y, 0, 0));
        // Turret pinnacles continue the buttress axes beside the eaves.
        for (int cx : new int[]{0, w - 1}) for (int cz : new int[]{z0, z1}) {
            for (int y = h - 2; y < h + 6; y++) for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++)
                stone(cx + dx, y, cz + dz, y % 3 == 0);
            for (int y = h + 6; y <= h + 10; y++) {
                stone(cx, y, cz, true);
                if (y == h + 6) for (int d : new int[]{-1, 1}) { stone(cx + d, y, cz, true); stone(cx, y, cz + d, true); }
            }
            m.set(cx, h + 11, cz, style.trim.wall(p.seed(), cx, h, cz, 0));
        }
        gothicDormers();
    }

    /** Depth of the outer roof shell from the face plane at height {@code y} (see gothicRoof). */
    private int roofDepth(int y) {
        return Math.max(0, (y - h - 4) / 2);
    }

    private void faceStairs(int face, int u, int y, int depth, Style.Mix mix, int towardsU, boolean top) {
        int[] q = face(face, u, depth);
        m.stairs(q[0], y, q[1], mix.stairs(p.seed(), q[0], y, q[1], 0), sideways(face, towardsU), top);
    }

    /** Copper-clad dormers with a dressed stone front. The front carries a pointed two-light
     * window (haunch stairs, a slender wall-block mullion, panes recessed one block), a 1:1
     * coped gable and a finial. Behind it a small copper gable roof and cheeks run back into
     * the main roof, and the opening is cut through both roof shells into the hollow attic. */
    private void gothicDormers() {
        int mid = w % 2 == 0 ? -1 : 0;
        int sill = h + 4, head = h + 8, apex = h + 10;
        // Broad roofs take a pair per face so the dormers stay in scale with the slope.
        int[] centres = w >= 27 ? new int[]{mid - w / 4, mid + w / 4} : new int[]{mid};
        for (int c : centres) for (int face = 0; face < 4; face++) {
            for (int u = -2; u <= 2; u++) faceStone(face, c + u, sill, 0, true);
            // Opening, cheeks and the void behind it, cut through both roof shells.
            for (int y = sill + 1; y < apex; y++) {
                int span = y <= head ? 1 : 0;
                for (int u = -span; u <= span; u++)
                    for (int d = y <= head ? 0 : 1; d <= roofDepth(y) + 1; d++) {
                        faceClear(face, c + u, y, d);
                        int[] q = face(face, c + u, d);
                        kept.add(TowerRoom.voxel(q[0], y, q[1]));
                    }
                if (y > head) continue;
                for (int u = -1; u <= 1; u++) {
                    int[] q = face(face, c + u, 1);
                    m.set(q[0], y, q[1], "minecraft:cyan_stained_glass_pane");
                }
                if (y == head) continue;
                for (int side : new int[]{-2, 2}) {
                    faceStone(face, c + side, y, 0, true);
                    for (int d = 1; d < Math.max(2, roofDepth(y)); d++) {
                        int[] q = face(face, c + side, d);
                        m.set(q[0], y, q[1], style.roof.block(p.seed(), q[0], y, q[1], 0));
                    }
                }
                int[] q = face(face, c, 0);
                m.set(q[0], y, q[1], style.trim.wall(p.seed(), q[0], y, q[1], 0));
            }
            // Pointed head: haunches spring from the jambs, leaving a glazed point at the centre.
            faceStairs(face, c - 1, head, 0, style.trim, -1, true);
            faceStairs(face, c + 1, head, 0, style.trim, 1, true);
            faceStone(face, c, head + 1, 0, true);
            // Coped gable in front, copper gable roof behind, both at 1:1 to a slab ridge.
            for (int k = 0; k < 2; k++) for (int side : new int[]{-1, 1}) {
                int u = side * (2 - k), y = head + k;
                for (int d = 0; d < Math.max(2, roofDepth(y)); d++)
                    faceStairs(face, c + u, y, d, d == 0 ? style.trim : style.roof, -side, false);
            }
            faceStone(face, c, apex, 0, true);
            int[] fin = face(face, c, 0);
            m.set(fin[0], apex + 1, fin[1], style.trim.wall(p.seed(), fin[0], apex, fin[1], 0));
            for (int d = 1; d < Math.max(2, roofDepth(apex)); d++) {
                int[] q = face(face, c, d);
                m.slab(q[0], apex, q[1], style.roof.slab(p.seed(), q[0], apex, q[1], 0), false);
            }
        }
    }
}
