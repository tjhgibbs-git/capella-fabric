package io.github.tjhgibbs.capella.core.small;

import io.github.tjhgibbs.capella.core.params.Params;
import io.github.tjhgibbs.capella.core.small.KeepPlan.Bay;
import io.github.tjhgibbs.capella.core.small.KeepPlan.Flight;
import io.github.tjhgibbs.capella.core.small.KeepPlan.Newel;
import io.github.tjhgibbs.capella.core.small.KeepPlan.Room;
import io.github.tjhgibbs.capella.core.small.KeepPlan.Step;
import io.github.tjhgibbs.capella.core.small.KeepPlan.Storey;

/** The inside of a square keep: floors and vault, the cross wall and its arches, galleries, turret chambers and stairs. */
final class KeepRooms {
    private final KeepKit b;
    private final KeepPlan k;
    private final Mason m;
    private final Style s;
    private final boolean ladders, stairs;

    KeepRooms(KeepKit b) {
        this.b = b;
        k = b.k;
        m = b.m;
        s = b.s;
        Params.Access access = b.p.get(Params.ACCESS);
        ladders = access.ladder();
        stairs = access.stairs();
    }

    /** Everything but the stairs and what stands on the floors. */
    void shell() {
        for (Storey q : k.storeys) {
            floor(q);
            if (k.sa >= 0) crossWall(q);
            if (q.room() == Room.UNDERCROFT) vault(q); else if (q.top() < k.h || !k.pitched) beams(q);
        }
        walk();
        for (Storey q : k.storeys) if (q.gallery() >= 0) if (k.mural) mural(q); else ledge(q);
        for (boolean east : new boolean[]{false, true}) for (boolean south : new boolean[]{false, true}) turret(east, south);
    }

    // ---- Floors --------------------------------------------------------------------------------

    /** The main floor of a storey: paved over the vault and in chapels and kitchens, boarded elsewhere. */
    private void floor(Storey q) {
        int y = q.floor() - 1;
        boolean paved = q.floor() == 0 || switch (q.room()) {
            case UNDERCROFT, HALL, KITCHEN -> true;
            default -> false;
        };
        for (int x = k.x0; x <= k.x1; x++) for (int z = k.rz0; z <= k.rz1; z++) {
            boolean edge = x == k.x0 || x == k.x1 || z == k.rz0 || z == k.rz1 || k.sa >= 0 && (x == k.sa - 1 || x == k.sb + 1);
            String block = q.room() == Room.UNDERCROFT ? s.plinth.block(b.seed, x, y, z, 0)
                    : edge ? s.floorBorder.block(b.seed, x, y, z, 0)
                    : !paved ? s.timber
                    : Math.floorMod(x - k.x0, 4) == 1 && Math.floorMod(Math.abs(2 * (z - k.z0) - (k.w - 1)) / 2, 4) == 0 ? s.floorAccent.block(b.seed, x, y, z, 0)
                    : s.floorField.block(b.seed, x, y, z, 0);
            m.set(x, y, z, block);
        }
    }

    /** The wall walk: paved across the walls and the gutter inside them, or over the whole keep where the roof is flat. */
    private void walk() {
        int y = k.h - 1, in = k.pitched ? k.t : k.w;
        for (int x = 0; x < k.w; x++) for (int z = k.z0; z <= k.z1; z++) {
            int d = Math.min(Math.min(x, k.w - 1 - x), Math.min(z - k.z0, k.z1 - z));
            if (d <= in) m.set(x, y, z, s.floorBorder.block(b.seed, x, y, z, 0));
        }
    }

    /** Cross beams under a boarded ceiling, on stone corbels; tie beams over a room that is open to the roof. */
    private void beams(Storey q) {
        int y = q.top() - 2, span = k.rz1 - k.rz0 + 1;
        int n = Math.max(1, Math.round(span / 5f));
        for (int i = 0; i < (n + 1) / 2; i++) {
            int off = (int) Math.round((i + 0.5) * span / n - 0.5);
            for (int z : new int[]{k.rz0 + off, k.rz1 - off}) {
                for (int x = k.x0; x <= k.x1; x++) if (m.air(x, y, z)) b.log(x, y, z, "x");
                if (q.tall() > 5) {
                    for (int x : k.sa < 0 ? new int[]{k.x0, k.x1} : new int[]{k.x0, k.x1, k.sa - 1, k.sb + 1}) {
                        boolean west = x == k.x0 || x == k.sb + 1;
                        b.trimStair(x, y - 1, z, west ? "west" : "east", true);
                    }
                }
            }
        }
    }

    /**
     * Groined bays on stout piers, the way through the middle the widest. A cell is as high as the higher of the two barrels
     * that cross over it, so the vault comes down to the walls and piers and nowhere else.
     */
    private void vault(Storey q) {
        int most = Math.min(3, q.tall() - 4), crown = q.top() - 2;
        if (most < 1) return;
        int[] zs = lines(k.rz0, k.rz1, true);
        int[][] xs = k.sa < 0 ? new int[][]{lines(k.x0, k.x1, false)} : new int[][]{lines(k.x0, k.sa - 1, false), lines(k.sb + 1, k.x1, false)};
        for (int[] row : xs) for (int i = 0; i + 1 < row.length; i++) for (int j = 0; j + 1 < zs.length; j++) {
            int xa = row[i] + 1, xb = row[i + 1] - 1, za = zs[j] + 1, zb = zs[j + 1] - 1;
            for (int x = xa - 1; x <= xb + 1; x++) for (int z = za - 1; z <= zb + 1; z++) {
                if (x < k.x0 || x > k.x1 || z < k.rz0 || z > k.rz1 || k.sa >= 0 && x >= k.sa && x <= k.sb) continue;
                boolean lineX = x < xa || x > xb, lineZ = z < za || z > zb;
                int dx = drop(x, xa, xb, most), dz = drop(z, za, zb, most);
                int d = lineX && lineZ ? most : lineX ? dz : lineZ ? dx : Math.min(dx, dz);
                for (int y = crown - d + 1; y <= crown; y++) if (lineX || lineZ) b.trim(x, y, z); else b.stone(x, y, z);
                if (lineX && lineZ) {
                    for (int y = 0; y <= crown; y++) b.trim(x, y, z);
                    for (int[] o : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                        if (m.air(x + o[0], 0, z + o[1])) m.stairs(x + o[0], 0, z + o[1], s.plinth.stairs(b.seed, x + o[0], 0, z + o[1], 0), Mason.dir(-o[0], -o[1]), false);
                        int cap = crown - most;
                        if (m.air(x + o[0], cap, z + o[1]) && cap > 2) b.trimStair(x + o[0], cap, z + o[1], Mason.dir(-o[0], -o[1]), true);
                    }
                }
            }
        }
    }

    private static int drop(int at, int a, int c, int most) {
        double half = (c - a + 1) / 2.0, off = Math.abs(at - (a + c) / 2.0) / half;
        return off >= 1 ? most : (int) Math.round(most * (1 - Math.sqrt(1 - off * off)));
    }

    /** Pier lines between two walls, walls included: an odd number of bays where the door's way runs down the middle one. */
    private static int[] lines(int from, int to, boolean odd) {
        int n = to - from + 1, bays = Math.max(1, Math.round((n + 1) / (odd ? 6.5f : 5.5f)));
        if (odd && bays % 2 == 0) bays += n / (bays + 1) >= 4 ? 1 : -1;
        int side = (n - bays + 1) / bays;
        java.util.List<Integer> out = new java.util.ArrayList<>(java.util.List.of(from - 1));
        if (odd) {
            for (int i = 1; i <= bays / 2; i++) out.add(from - 1 + i * (side + 1));
            for (int i = bays / 2; i >= 1; i--) out.add(to + 1 - i * (side + 1));
        } else for (int i = 1; i < bays; i++) out.add(from - 1 + (int) Math.round(i * (n + 1) / (double) bays));
        out.add(to + 1);
        return out.stream().mapToInt(Integer::intValue).toArray();
    }

    // ---- The cross wall ------------------------------------------------------------------------

    /** Half widths and centres of the arches through the cross wall on a storey, offsets from the middle; a stair against it closes one side. */
    private boolean openSide(Storey q, int side) {
        for (Flight f : k.flights) if (f.side() == side && (f.floor() == q.floor() || f.top() == q.floor())) return false;
        return true;
    }

    /**
     * The wall that halves a broad keep and carries its floors: three arches through it on every storey, tall ones on columns in the
     * hall. Under the roof it is a row of posts.
     */
    private void crossWall(Storey q) {
        boolean hall = q.room() == Room.HALL && q.floor() > 0, loft = q.top() == k.h && k.pitched;
        int roof = q.gallery() >= 0 ? q.gallery() - 1 : q.top() - 1;
        int reach = k.rz1 - k.mb;
        for (int x = k.sa; x <= k.sb; x++) for (int z = k.rz0; z <= k.rz1; z++) {
            int y1 = loft && q.gallery() < 0 ? q.floor() : roof;
            for (int y = q.floor() - 1; y < y1; y++) b.stone(x, y, z);
        }
        if (loft && q.gallery() < 0) {
            loft(q, reach);
            return;
        }
        int clear = roof - q.floor() - 1;
        // The middle arch on the keep's own axis, the others half way to the walls.
        arch(q.floor(), k.ma - (hall ? 2 : 1), k.mb + (hall ? 2 : 1), Math.min(clear, hall ? 6 : 4), hall);
        int mid = (3 + reach) / 2 + (hall ? 1 : 0), half = hall ? Math.min(2, reach - mid - 1) : 1;
        if (hall) mid = (reach + 4) / 2;
        if (hall) half = Math.max(1, (reach - 4) / 2 - 0);
        for (int side : new int[]{-1, 1}) {
            if (!openSide(q, side)) continue;
            int c = side > 0 ? k.mb + mid : k.ma - mid;
            arch(q.floor(), c - half, c + half, Math.min(clear, hall ? 5 : 3), hall);
        }
        if (q.gallery() >= 0) bridge(q);
    }

    /** A round arch through the cross wall, its edge dressed on both faces. */
    private void arch(int floor, int za, int zb, int tall, boolean grand) {
        int n = zb - za + 1;
        for (int x = k.sa; x <= k.sb; x++) for (int z = za - 1; z <= zb + 1; z++) {
            boolean out = z < za || z > zb;
            int in = Math.min(z - za, zb - z), up = out ? -1 : tall - (n >= 4 && in == 0 ? 1 : 0);
            if (out) {
                for (int y = 0; y < tall; y++) b.trim(x, floor + y, z);
                continue;
            }
            for (int y = 0; y < tall; y++) {
                if (y < up) b.way(x, floor + y, z);
                else b.trimStair(x, floor + y, z, z == za ? "north" : "south", true);
            }
            if (n < 4 && in == 0 && n > 1 && tall > 3) b.trimStair(x, floor + tall - 1, z, z == za ? "north" : "south", true);
            b.trim(x, floor + tall, z);
        }
    }

    /** Posts and braces under the tie of the roof instead of a wall, over a low sill that gives cover. */
    private void loft(Storey q, int reach) {
        int xm = (k.sa + k.sb) / 2, top = k.h - 1;
        for (int x = k.sa; x <= k.sb; x++) for (int z = k.rz0; z <= k.rz1; z++) m.set(x, q.floor() - 1, z, s.timber);
        int mid = (3 + reach) / 2;
        for (int z : new int[]{k.ma - 3, k.mb + 3, k.ma - mid - 2, k.mb + mid + 2}) {
            if (z < k.rz0 || z > k.rz1) continue;
            for (int y = q.floor(); y < top; y++) b.log(xm, y, z, "y");
            for (int side : new int[]{-1, 1}) m.stairs(xm, top - 1, z + side, s.timberStairs, Mason.dir(0, -side), true);
        }
        for (int z = k.rz0; z <= k.rz1; z++) b.log(xm, top, z, "z");
        int n = Math.max(1, Math.round((k.rz1 - k.rz0 + 1) / 5f));
        for (int i = 0; i < (n + 1) / 2; i++) {
            int off = (int) Math.round((i + 0.5) * (k.rz1 - k.rz0 + 1) / n - 0.5);
            for (int z : new int[]{k.rz0 + off, k.rz1 - off}) for (int x = k.x0; x <= k.x1; x++) if (m.air(x, top, z)) b.log(x, top, z, "x");
        }
    }

    /** The walk along the top of the hall's arcade, from gallery to gallery. */
    private void bridge(Storey q) {
        int g = q.gallery();
        for (int z = k.rz0; z <= k.rz1; z++) for (int x = k.sa; x <= k.sb; x++) {
            b.trim(x, g - 1, z);
            for (int y = g; y < q.top() - 1; y++) m.clear(x, y, z);
            if (x == k.sa) m.set(x, g, z, s.timberTrapdoor, "facing", "east", "open", "true", "half", "bottom");
            else if (x == k.sb) m.set(x, g, z, s.timberTrapdoor, "facing", "west", "open", "true", "half", "bottom");
            for (int y = g + 1; y < g + 3; y++) b.keep(x, y, z);
        }
    }

    // ---- Galleries -----------------------------------------------------------------------------

    /** A passage in the thickness of all four walls, open to the hall through an arch to each bay, as at Hedingham. */
    private void mural(Storey q) {
        int g = q.gallery(), tall = Math.min(3, q.top() - g - 2), first = 5;
        for (int face = 0; face < 4; face++) {
            for (int u = first; u < k.w - first; u++) for (int d = 1; d <= 2; d++) {
                int[] c = b.at(face, u, d);
                m.set(c[0], g - 1, c[1], s.floorField.block(b.seed, c[0], g, c[1], 0));
                for (int y = g; y < g + tall; y++) if (y < g + 2) b.way(c[0], y, c[1]); else m.clear(c[0], y, c[1]);
            }
            for (Bay bay : k.bays) {
                if (face >= 2 && bay.middle() && k.sa >= 0) {
                    // Onto the walk over the arcade.
                    for (int u = k.sa; u <= k.sb; u++) for (int y = g; y < g + Math.min(3, tall); y++) {
                        int[] c = b.at(face, u, 3);
                        b.way(c[0], y, c[1]);
                    }
                    continue;
                }
                int half = Math.min(2, bay.half()), lo = bay.a() - half + 1, hi = bay.b() + half - 1;
                if (half < 2) { lo = bay.a() - 1; hi = bay.b() + 1; }
                for (int u = lo - 1; u <= hi + 1; u++) for (int y = g; y <= g + tall; y++) {
                    int[] c = b.at(face, u, 3);
                    if (u < lo || u > hi || y == g + tall) b.trim(c[0], y, c[1]);
                    else if (y == g) b.shaft(c[0], y, c[1]);
                    else if (y == g + tall - 1 && (u == lo || u == hi)) b.trimStair(c[0], y, c[1], KeepKit.along(face, u == lo ? -1 : 1), true);
                    else m.clear(c[0], y, c[1]);
                }
                if (lo + 2 == hi) {
                    int[] c = b.at(face, lo + 1, 3);
                    for (int y = g + 1; y < g + tall; y++) m.clear(c[0], y, c[1]);
                }
            }
        }
        // Round the corners, behind a shaft that closes the angle of the hall.
        for (boolean east : new boolean[]{false, true}) for (boolean south : new boolean[]{false, true}) {
            int[] c = k.corner(east, south);
            int cx = c[0], cz = c[1], ix = c[2], iz = c[3];
            for (int[] o : new int[][]{{1, 3}, {2, 3}, {2, 2}, {3, 2}, {3, 1}, {3, 0}, {2, 0}}) {
                b.trim(cx + o[0] * ix, g - 1, cz + o[1] * iz);
                for (int y = g; y < g + tall; y++) b.way(cx + o[0] * ix, y, cz + o[1] * iz);
            }
            for (int y = g - 1; y < q.top() - 1; y++) b.trim(cx + 3 * ix, y, cz + 3 * iz);
            b.trimStair(cx + 3 * ix, g - 2, cz + 3 * iz, Mason.dir(-ix, 0), true);
        }
    }

    /** In a smaller keep, a timber gallery round the inside of the hall on brackets. */
    private void ledge(Storey q) {
        int g = q.gallery();
        for (int x = k.x0; x <= k.x1; x++) for (int z = k.rz0; z <= k.rz1; z++) {
            int d = Math.min(Math.min(x - k.x0, k.x1 - x), Math.min(z - k.rz0, k.rz1 - z));
            if (d > 1) continue;
            m.set(x, g - 1, z, s.timber);
            int dx = x - k.x0 == d ? 1 : k.x1 - x == d ? -1 : 0, dz = z - k.rz0 == d ? 1 : k.rz1 - z == d ? -1 : 0;
            if (d == 1) {
                String rail = dx != 0 && dz != 0 ? null : dx != 0 ? Mason.dir(-dx, 0) : Mason.dir(0, -dz);
                if (rail != null) m.set(x, g, z, s.timberTrapdoor, "facing", rail, "open", "true", "half", "bottom");
                else m.set(x, g, z, s.timberLog, "axis", "y");
            } else if (q.gallery() - q.floor() > 5 && dx * dz == 0 && Math.floorMod(x + z, 4) == 0)
                m.stairs(x, g - 2, z, s.timberStairs, dx != 0 ? Mason.dir(-dx, 0) : Mason.dir(0, -dz), true);
            if (d == 0) for (int y = g; y < g + 3; y++) b.keep(x, y, z);
        }
    }

    // ---- Turrets -------------------------------------------------------------------------------

    private boolean isNewel(boolean east, boolean south) {
        return stairs && east != south;
    }

    /** Hollows a turret: a stair shaft or a chamber to every floor, and the way from it into the keep. */
    private void turret(boolean east, boolean south) {
        int[] c = k.corner(east, south);
        int cx = c[0], cz = c[1], ix = c[2], iz = c[3], in = isNewel(east, south) ? 1 : k.r - 1;
        for (int y = 0; y < k.turretTop - 1; y++) for (int dx = -in; dx <= in; dx++) for (int dz = -in; dz <= in; dz++) m.clear(cx + dx, y, cz + dz);
        for (int f : k.floors) {
            if (in > 1 || !isNewel(east, south)) for (int dx = -in; dx <= in; dx++) for (int dz = -in; dz <= in; dz++)
                m.set(cx + dx, f - 1, cz + dz, f == 0 || f == k.h ? s.floorBorder.block(b.seed, cx + dx, f, cz + dz, 0) : s.timber);
            // A gallery in the wall makes its own way round the corners.
            if (!k.mural || k.storeys.stream().noneMatch(q -> q.gallery() == f)) passage(cx, cz, ix, iz, f);
        }
        slits(east, south, in);
    }

    /** From the turret's inner side along the wall, and round into the corner of the room: never in line with the stair. */
    private void passage(int cx, int cz, int ix, int iz, int f) {
        int out = 3, high = 3;
        for (int i = 2; i <= out; i++) for (int y = f; y < f + high; y++) b.way(cx + i * ix, y, cz);
        for (int j = 0; j <= k.t; j++) for (int y = f; y < f + high; y++) b.way(cx + out * ix, y, cz + j * iz);
        for (int i = 2; i <= out; i++) b.trim(cx + i * ix, f - 1, cz);
        for (int j = 0; j < k.t - 1; j++) b.trim(cx + out * ix, f - 1, cz + j * iz);
        if (f != k.h) return;
        // On the wall walk, round the back of the turret as well.
        for (int y = f; y < f + high; y++) {
            b.way(cx + 3 * ix, y, cz + 3 * iz);
            if (k.t == 4) for (int[] o : new int[][]{{2, 4}, {3, 4}, {4, 3}, {4, 2}}) b.way(cx + o[0] * ix, y, cz + o[1] * iz);
        }
    }

    /** Loops in the two outward sides, one to a storey in a chamber, one to a turn or so beside a stair. */
    private void slits(boolean east, boolean south, int in) {
        int[] c = k.corner(east, south);
        int cx = c[0], cz = c[1], ox = -c[2], oz = -c[3];
        java.util.List<Integer> at = new java.util.ArrayList<>();
        for (int i = 0; i + 1 < k.floors.size(); i++) at.add(Math.max(4, k.floors.get(i) + 1));
        for (int y : at) for (int dy = 0; dy < 2; dy++) for (int d = in + 1; d <= k.r + 1; d++) {
            if (d > k.r && (y + dy > 3)) continue;
            m.clear(cx + ox * d, y + dy, cz);
            m.clear(cx, y + dy, cz + oz * d);
        }
        // Each has a dressed frame, as the windows have.
        for (int y : at) for (int dy = -1; dy <= 2; dy++) for (int e = -1; e <= 1; e++) {
            if (e == 0 && dy >= 0 && dy < 2 || y + dy < 3) continue;
            b.trim(cx + ox * k.r, y + dy, cz + e);
            b.trim(cx + e, y + dy, cz + oz * k.r);
        }
    }

    // ---- Stairs --------------------------------------------------------------------------------

    void stairs() {
        for (Newel n : k.newels) newel(n);
        for (Flight f : k.flights) flight(f);
        if (b.p.get(Params.ACCESS) == Params.Access.NONE) return;
        for (boolean east : new boolean[]{false, true}) for (boolean south : new boolean[]{false, true}) {
            if (isNewel(east, south)) continue;
            // Ladders on the keep's side of the chambers: all the way where they are asked for, else from the walk to the turret's top.
            int[] c = k.corner(east, south);
            boolean whole = ladders && east == south;
            int z = c[1] + (k.r - 1) * c[3];
            for (int y = whole ? 0 : k.h; y < k.turretTop; y++) {
                if (m.air(c[0], y, z + c[3])) b.stone(c[0], y, z + c[3]);
                b.way(c[0], y, z);
                m.set(c[0], y, z, "minecraft:ladder", "facing", c[3] > 0 ? "north" : "south");
            }
            b.way(c[0], k.turretTop, z);
            b.way(c[0], k.turretTop + 1, z);
        }
    }

    /** Stone treads round a post, with lamps let into the post. */
    private void newel(Newel n) {
        for (Step q : n.steps()) for (int y = q.y() + 3; y > q.y(); y--) b.way(q.x(), y, q.z());
        for (Step q : n.steps()) b.keep(q.x(), q.y(), q.z());
        for (Step q : n.steps()) {
            if (q.stair()) b.trimStair(q.x(), q.y(), q.z(), q.facing(), false);
            else if (q.y() < 0) b.trim(q.x(), q.y(), q.z());
            else b.trimSlab(q.x(), q.y(), q.z(), true);
        }
        for (int y = 0; y < k.turretTop; y++) if (Math.floorMod(y, 7) == 2 && y < k.turretTop - 2) m.set(n.cx(), y, n.cz(), "minecraft:lantern", "hanging", "false");
        else b.trim(n.cx(), y, n.cz());
    }

    /** A flight against the cross wall: masonry to the hall, timber above; the well in the floor over it is railed. */
    private void flight(Flight f) {
        boolean stone = f.floor() == 0;
        for (Step q : f.steps()) for (int y = q.y() + 1; y <= q.y() + 3; y++) b.way(q.x(), y, q.z());
        for (Step q : f.steps()) {
            if (stone) {
                for (int y = f.floor(); y < q.y(); y++) b.stone(q.x(), y, q.z());
                if (q.stair()) b.trimStair(q.x(), q.y(), q.z(), q.facing(), false); else b.trim(q.x(), q.y(), q.z());
                continue;
            }
            if (q.stair()) {
                m.stairs(q.x(), q.y(), q.z(), s.timberStairs, q.facing(), false);
                if (q.y() > f.floor()) m.stairs(q.x(), q.y() - 1, q.z(), s.timberStairs, Houses.opposite(q.facing()), true);
            } else {
                m.set(q.x(), q.y(), q.z(), s.timber);
                for (int y = f.floor(); y < q.y(); y++) b.log(q.x(), y, q.z(), "y");
            }
        }
        rails(f);
        if (b.p.bool(Params.HANDRAILS)) for (Step q : f.steps()) {
            // A boarded balustrade on the open side.
            boolean along = q.x() <= k.sb + 2;
            if (!q.stair()) continue;
            int x = along ? k.sb + 3 : q.x(), z = along ? q.z() : (f.side() > 0 ? k.rz1 - 2 : k.rz0 + 2);
            if (b.kept(x, q.y(), z) || q.y() + 2 >= f.top()) continue;
            m.setIfAir(x, q.y(), z, s.timber);
            if (m.air(x, q.y() + 1, z)) m.slab(x, q.y() + 1, z, s.timberSlab, false);
        }
    }

    /** Upright boards round the well in the upper floor, but for the side the stair arrives at. */
    private void rails(Flight f) {
        int y = f.top();
        Step last = f.steps().getLast();
        java.util.Set<Long> well = new java.util.HashSet<>();
        for (Step q : f.steps()) if (m.air(q.x(), y - 1, q.z())) well.add(Houses.key(q.x(), 0, q.z()));
        for (Step q : f.steps()) {
            if (!well.contains(Houses.key(q.x(), 0, q.z()))) continue;
            for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                int x = q.x() + d[0], z = q.z() + d[1];
                boolean step = f.steps().stream().anyMatch(o -> o.x() == x && o.z() == z);
                if (step || well.contains(Houses.key(x, 0, z)) || !m.air(x, y, z) || m.air(x, y - 1, z)) continue;
                m.set(x, y, z, s.timberTrapdoor, "facing", Mason.dir(d[0], d[1]), "open", "true", "half", "bottom");
            }
        }
        // A step off the last tread, both ways it can be left.
        b.keep(last.x(), y, last.z());
    }

    // ---- What stands where ---------------------------------------------------------------------

    /** Whether something else has a window's place: a hearth, the apse, the forebuilding or a stair against that wall. */
    boolean taken(int face, Bay bay, Storey q) {
        if (KeepFurniture.hearth(k, face, bay, q)) return true;
        if (b.p.bool(Params.FOREBUILDING) && KeepForebuilding.covers(k, face, bay, q)) return true;
        for (Flight f : k.flights) if (f.floor() == q.floor() && (face == 3) == f.side() > 0 && face >= 2 && !bay.middle() && bay.a() > k.sb) return true;
        return false;
    }

    void furnish() {
        new KeepFurniture(b).furnish();
    }
}
