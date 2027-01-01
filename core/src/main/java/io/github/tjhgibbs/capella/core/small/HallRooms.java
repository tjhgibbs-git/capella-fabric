package io.github.tjhgibbs.capella.core.small;

import io.github.tjhgibbs.capella.core.hash.Hash;
import io.github.tjhgibbs.capella.core.params.Params.PartRoof;
import io.github.tjhgibbs.capella.core.params.Params.Turrets;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * The inside of a hall. Open to the roof it is a great hall as at Penshurst: screens at the door with a gallery over them,
 * a hearth in the middle under a louvre, a high table on a dais. Floored, it is a palace range: the hall on the ground,
 * an enfilade of rooms over it and a long gallery under the roof, with fires one above another on the end wall.
 *
 * <p>Stairs wind up in the corners by the door, to every floor and on to a walk round the wall head, which the tie beams cross.
 */
final class HallRooms {
    private enum Room { GUARD, GREAT, BED, LIBRARY, ARMOURY, STORE }

    private final Masses b;
    private final Masses.Mass a;
    private final Mason m;
    private final Style s;
    /** The floor inside the walls: {@code ax} to {@code bx}, and {@code half} to each side of the middle. */
    private final int ax, bx, half, top;
    /** How wide the stairs' shafts are; their walls stand one further in. */
    private final int shaft;
    private final int[] lines;
    private final boolean floored, stairs, closets, attic;
    /** Level of the tie beams: under the deck of a flat roof, or at the wall head. */
    private final int tie;
    /** Level of the gallery over the screens, or 0. */
    private final int gallery;
    private final List<Integer> beams = new ArrayList<>();
    private final Set<Long> kept = new HashSet<>();

    HallRooms(Masses b, Masses.Mass a) {
        this.b = b;
        this.a = a;
        m = b.m;
        s = b.s;
        ax = a.x0 + a.thick;
        bx = a.x1 - a.thick;
        half = (a.z1 - a.z0) / 2 - a.thick;
        top = a.top;
        shaft = half >= 12 ? 6 : half >= 9 ? 5 : 4;
        lines = a.lines;
        floored = a.floors;
        stairs = corners(a);
        closets = stairs && floored && bx - ax >= 34;
        attic = stairs && room();
        tie = a.roof == PartRoof.FLAT ? top - 2 : top - 1;
        int over = Math.min(lines[1] - lines[0] - 3, 9) + 1;
        gallery = stairs && !floored && top - over >= 5 ? over : 0;
        // Where the stairs and closets stand, their walls and decks do the work of a beam and its piers.
        for (int u : a.posts(0)) if (a.x0 + u > (stairs ? ax + shaft + 2 : ax) && a.x0 + u < (closets ? bx - 4 : bx)) beams.add(a.x0 + u);
    }

    /** Whether there is room for stairs in the corners to either side of the door. */
    static boolean corners(Masses.Mass a) {
        return (a.z1 - a.z0) / 2 - a.thick >= 6 && a.x1 - a.x0 - 2 * a.thick >= 18;
    }

    /** Whether the roof leaves room to walk at the wall head. */
    private boolean room() {
        if (a.roof == PartRoof.FLAT) return true;
        for (int x = ax; x <= ax + shaft; x++) for (int z = half - shaft; z <= half; z++) for (int y = top; y < top + 3; y++) {
            // A broad turret comes in over the corner; the stair is cut through its shell.
            boolean turret = a.turrets != Turrets.NONE && Math.hypot(x - a.x0, z - a.z1) <= a.turret()[0] + 0.35;
            if (!m.air(x, y, z) && !turret || a.height(x, z) < top) return false;
        }
        return true;
    }

    void build(boolean furnish) {
        timbers();
        if (gallery > 0) deck(ax, ax + shaft + 2, gallery, 1);
        if (attic && a.roof != PartRoof.FLAT) wallWalk();
        walls();
        if (stairs) corners();
        if (floored && stairs) chimney();
        if (stairs) screens();
        if (attic && a.roof == PartRoof.FLAT) capHouses();
        if (a.roof != PartRoof.FLAT) eaves();
        lookouts();
        if (furnish) furnish();
        lamps();
    }

    /** The turrets at the corners: solid to the wall head, and from there a little round room under the cone. */
    private void lookouts() {
        int r = a.turret()[0];
        if (a.turrets == Turrets.NONE || r < 3) return;
        double inside = r + 0.35 - 1.3;
        for (int[] c : new int[][]{{a.x0, a.z0, 1, 1}, {a.x1, a.z0, -1, 1}, {a.x1, a.z1, -1, -1}, {a.x0, a.z1, 1, -1}}) {
            int head = top + 2 * r + 1, tip = head;
            while (m.air(c[0], tip, c[1])) tip++;
            for (int i = -r; i <= r; i++) for (int j = -r; j <= r; j++) {
                if (Math.hypot(i, j) > inside) continue;
                int x = c[0] + c[2] * i, z = c[1] + c[3] * j;
                for (int y = a.y0; y < top - 1; y++) m.setIfAir(x, y, z, s.wall.block(b.seed, x, y, z, 0.02));
                if (!attic) for (int y = top - 1; y < tip; y++) m.setIfAir(x, y, z, s.wall.block(b.seed, x, y, z, 0.02));
                else {
                    m.set(x, top - 1, z, s.timber);
                    m.clear(x, head - 1, z);
                }
            }
            if (!attic) continue;
            for (int i = 1; i <= r; i++) for (int j = Math.max(1, i - 1); j <= Math.min(r, i + 1); j++) {
                if (Math.hypot(i, j) <= inside || Math.hypot(i, j) > r + 0.35) continue;
                for (int y = top; y < top + 2; y++) m.clear(c[0] + c[2] * i, y, c[1] + c[3] * j);
            }
            for (int y = head; y < tip; y++) m.set(c[0], y, c[1], "minecraft:iron_chain", "axis", "y");
            m.set(c[0], head - 1, c[1], "minecraft:lantern", "hanging", "true");
            m.set(c[0] - c[2], top, c[1] - c[3], "minecraft:chest", "facing", Mason.dir(c[2], 0));
            m.set(c[0] - c[2] * 2, top, c[1], "minecraft:barrel", "facing", "up");
        }
    }

    // ---- Structure -------------------------------------------------------------------------------

    /** Ceiling beams under every floor, and trusses in the roof: tie beams to walk on, principals, a collar and a king post. */
    private void timbers() {
        for (int x : beams) {
            if (floored) for (int i = 1; i < lines.length - 1; i++) for (int z = -half; z <= half; z++) {
                if (!stairs && flight(x, lines[i] - 2, z)) continue;
                m.setIfAir(x, lines[i] - 2, z, s.timberLog, "axis", "z");
                if (half - Math.abs(z) == 0) m.setIfAir(x, lines[i] - 3, z, s.timberLog, "axis", "y");
                else if (half - Math.abs(z) == 1) m.stairs(x, lines[i] - 3, z, s.timberStairs, Mason.dir(0, Integer.signum(z)), true);
            }
            for (int z = -half; z <= half; z++) {
                int in = half - Math.abs(z);
                m.setIfAir(x, tie, z, s.timberLog, "axis", "z");
                if (in < 3) for (int k = 1; k <= 3 - in; k++) m.setIfAir(x, tie - k, z, s.timberLog, "axis", in == 0 ? "y" : "z");
                if (in == 3) m.stairs(x, tie - 1, z, s.timberStairs, Mason.dir(0, Integer.signum(z)), true);
            }
            if (a.roof == PartRoof.FLAT || half < 4) continue;
            int peak = a.height(x, 0), collar = top + Math.max(4, (peak - top) * 11 / 20);
            for (int z = -half; z <= half; z++) {
                int y = top;
                while (y <= peak && m.air(x, y, z)) y++;
                if (y > peak) continue;
                for (int k = 1; k <= 2; k++) if (y - k >= top + 1 + k) m.set(x, y - k, z, s.timberLog, "axis", z == 0 ? "y" : "z");
            }
            if (collar < peak - 2) {
                for (int z = -half; z <= half; z++) if (a.height(x, z) > collar) m.setIfAir(x, collar, z, s.timberLog, "axis", "z");
                for (int y = collar + 1; y < peak; y++) m.setIfAir(x, y, 0, s.timberLog, "axis", "y");
            }
        }
    }

    /** Whether a flight of the stair round the walls runs close under this place. */
    private boolean flight(int x, int y, int z) {
        for (int k = 1; k <= 4; k++) if (m.is(x, y - k, z, s.timberStairs)) return true;
        return m.is(x, y, z, s.timberStairs);
    }

    /** A timber deck right across the hall, railed on the side {@code way} faces (1 east, -1 west). */
    private void deck(int x0, int x1, int level, int way) {
        int edge = way > 0 ? x1 : x0;
        for (int x = x0; x <= x1; x++) for (int z = -half; z <= half; z++) {
            if (x == edge) m.set(x, level - 1, z, s.timberLog, "axis", "z");
            else m.set(x, level - 1, z, s.timber);
        }
        for (int z = -half; z <= half; z++) m.set(edge, level, z, s.timberFence);
        for (int side = -1; side <= 1; side += 2) m.stairs(edge, level - 2, side * half, s.timberStairs, Mason.dir(0, side), true);
    }

    /** A walk round the wall head, railed towards the hall but for a gap at each tie beam, which is a way over for the bold. */
    private void wallWalk() {
        int west = ax + shaft + 2;
        deck(ax, west, top, 1);
        deck(bx - 5, bx, top, -1);
        for (int side = -1; side <= 1; side += 2) {
            for (int x = ax; x <= bx; x++) {
                m.set(x, top - 1, side * half, s.timber);
                m.set(x, top - 1, side * (half - 1), s.timberLog, "axis", "x");
                boolean gap = beams.contains(x) && x > west && x < bx - 5;
                if (x < west || x > bx - 5 || gap) m.clear(x, top, side * (half - 1));
                else m.set(x, top, side * (half - 1), s.timberFence);
            }
            m.clear(west, top, side * half);
            m.clear(bx - 5, top, side * half);
        }
    }

    /** Piers under the beams, and boarding up to the sills. */
    private void walls() {
        List<String> stone = s.wall.blocks();
        for (int x = ax - 1; x <= bx + 1; x++) for (int z = -half - 1; z <= half + 1; z++) {
            if (x >= ax && x <= bx && Math.abs(z) <= half) continue;
            for (int y = 0; y < top; y++) if (!m.air(x, y, z) && stone.contains(m.get(x, y, z).name)) b.set(b.calm, x, y, z);
        }
        for (int i = 0; i < (floored ? lines.length - 1 : 1); i++) {
            int f = lines[i], sill = f + (i == 0 ? 3 : 2);
            for (int side = -1; side <= 1; side += 2) for (int x = ax; x <= bx; x++) board(x, f, sill, side * (half + 1));
            for (int z = -half; z <= half; z++) {
                board(ax - 1, f, sill, z);
                board(bx + 1, f, sill, z);
            }
            int ceil = floored && i < lines.length - 2 ? lines[i + 1] - 4 : top - 5;
            if (stairs || !floored && half >= 5) for (int x : beams) for (int side = -1; side <= 1; side += 2) {
                for (int y = f; y <= ceil; y++) {
                    if (y == f || y == ceil) b.trim(x, y, side * half);
                    else if (i == 0) b.set(b.calm, x, y, side * half);
                    else m.set(x, y, side * half, s.timberLog, "axis", "y");
                }
            }
        }
    }

    /** Broaches where a spire leaves the corners of its square open; and where nobody walks there, boards from the wall head to the rafters. */
    private void eaves() {
        for (int x = a.x0; x <= a.x1; x++) for (int z = a.z0; z <= a.z1; z++) {
            int edge = Math.min(Math.min(x - a.x0, a.x1 - x), Math.min(z - a.z0, a.z1 - z));
            if (a.height(x, z) < top) for (int y = top; y <= top + edge / 2; y++) {
                if (m.air(x, y, z)) m.set(x, y, z, s.roof.block(b.seed, x, y, z, 0));
            }
            else if (!attic && edge == a.thick - 1) for (int y = top; y < top + 12 && m.air(x, y, z); y++) m.set(x, y, z, s.lining);
        }
    }

    private void board(int x, int f, int sill, int z) {
        for (int y = f; y < sill; y++) {
            if (m.air(x, y, z)) continue;
            if (y == sill - 1) b.trim(x, y, z);
            else m.set(x, y, z, s.lining);
        }
    }

    /** Stairs in the corners by the door; in a long range, a closet on every floor in those at the far end. */
    private void corners() {
        List<Integer> levels = new ArrayList<>();
        if (floored) for (int i = 0; i < lines.length - 1; i++) levels.add(lines[i]);
        else {
            levels.add(0);
            if (gallery > 0) levels.add(gallery);
        }
        if (attic) levels.add(top);
        if (levels.size() < 2) return;
        int head = levels.get(levels.size() - 1);
        int[] floors = levels.stream().mapToInt(Integer::intValue).toArray();
        int[] fit = NewelStair.fit(shaft);
        for (int side = -1; side <= 1; side += 2) {
            int z0 = side > 0 ? half - shaft + 1 : -half;
            new NewelStair(b, ax, z0, fit[0], fit[1], 1, -side).build(floors, true, b.calm, kept);
            for (int x = ax; x < ax + shaft; x++) for (int z = z0; z < z0 + shaft; z++) foot(x, z);
            // The rail at the head stands on the shaft's own walls and not on the wall head behind them, where one walks.
            for (int k = -1; k <= shaft; k++) {
                if (m.air(ax - 1, head - 1, side * (half + 1 - Math.max(0, k))) || head != top) continue;
                m.clear(ax - 1, head, side * (half - k));
                if (k < shaft) m.clear(ax + k, head, side * (half + 1));
            }
            int cz = side * (half - 1);
            if (!closets) continue;
            shaft(bx - 1, cz, -1, -side, 0, top - 1);
            for (int i = 0; i < lines.length - 1; i++) closet(bx - 1, cz, lines[i], i, side);
            if (!attic) for (int x = bx - 3; x <= bx; x++) for (int k = half - 3; k <= half; k++) for (int y = top - 1; y < top + 24 && m.air(x, y, side * k); y++) b.wall(x, y, side * k);
        }
    }

    /** Fills in under the lowest steps, so there is no pocket there to cut a doorway into from outside. */
    private void foot(int x, int z) {
        int y = 0;
        while (y < 4 && m.air(x, y, z)) y++;
        if (y < 4) for (int k = 0; k < y; k++) b.set(b.calm, x, k, z);
    }

    /** The two walls of a shaft three across that stand clear of the corner. */
    private void shaft(int cx, int cz, int sx, int sz, int from, int to) {
        for (int y = from; y < to; y++) for (int k = -1; k <= 2; k++) {
            b.set(b.calm, cx + 2 * sx, y, cz + sz * k);
            b.set(b.calm, cx + sx * k, y, cz + 2 * sz);
            if (k == 2) b.trim(cx + 2 * sx, y, cz + 2 * sz);
        }
    }

    /** A strongroom three across, with a narrow door from the room beside it. */
    private void closet(int cx, int cz, int f, int storey, int side) {
        int z = cz - 2 * side;
        for (int y = f; y < f + 2; y++) m.clear(cx, y, z);
        b.stairs(s.trim, cx, f + 2, z, Mason.dir(0, side), true);
        for (int d = 0; d <= 2; d++) keep(cx, f, z - side * d);
        // Solid over its ceiling up to the next floor, or to the walk at the wall head.
        int lid = storey < lines.length - 2 ? lines[storey + 1] - 1 : top - 1;
        for (int x = cx - 1; x <= cx + 1; x++) for (int dz = -1; dz <= 1; dz++) for (int y = f + 4; y < lid; y++) {
            if (y == f + 4) m.set(x, y, cz + dz, s.timber);
            else b.wall(x, y, cz + dz);
        }
        m.set(cx, f + 3, cz, "minecraft:lantern", "hanging", "true");
        int far = cz + side;
        m.set(cx - 1, f, far, "minecraft:barrel", "facing", "up");
        m.set(cx, f, far, "minecraft:chest", "facing", Mason.dir(0, -side));
        m.set(cx + 1, f, far, "minecraft:barrel", "facing", "up");
        m.set(cx + 1, f + 1, far, storey % 2 == 0 ? "minecraft:barrel" : "minecraft:bookshelf");
        m.set(cx - 1, f + 2, far, s.timberSlab, "type", "top");
        m.set(cx, f + 2, far, s.timberSlab, "type", "top");
    }

    /** One breast up the end wall with a fire on every floor, and a stack clear of the ridge. */
    private void chimney() {
        for (int i = 0; i < lines.length - 1; i++) {
            int f = lines[i] + (i == 0 ? 1 : 0), ceil = i < lines.length - 2 ? lines[i + 1] - 1 : top;
            for (int y = lines[i]; y < ceil; y++) for (int z = -2; z <= 2; z++) for (int x = bx - 1; x <= bx + 1; x++) {
                if (x == bx + 1) {
                    if (m.air(x, y, z)) b.wall(x, y, z);
                } else if (y > f + 5 && Math.abs(z) == 2) m.clear(x, y, z);
                else if (Math.abs(z) == 2 || y == f + 4) b.trim(x, y, z);
                else b.wall(x, y, z);
            }
            for (int z = -1; z <= 1; z++) {
                for (int y = f; y < f + 3 - Math.abs(z); y++) m.clear(bx - 1, y, z);
                if (z != 0) b.stairs(s.trim, bx - 1, f + 2, z, Mason.dir(0, z), true);
                m.set(bx - 1, f, z, "minecraft:campfire", "facing", "west", "lit", "true", "signal_fire", "false");
            }
            for (int z = -2; z <= 2; z++) b.stairs(s.trim, bx - 2, f + 4, z, "east", true);
            for (int y = f + 5; y <= f + 6 && y < ceil; y++) for (int z = -2; z <= 2; z += 4) b.stairs(s.trim, bx, y, z, Mason.dir(0, -z), false);
            for (int z = -2; z <= 2; z += 4) m.set(bx - 2, f + 5, z, "minecraft:candle", "candles", "3", "lit", "true");
            for (int x = bx - 3; x <= bx - 2; x++) for (int z = -2; z <= 2; z++) keep(x, f, z);
        }
        int peak = top + 3;
        if (a.roof != PartRoof.FLAT) for (int x = ax; x <= bx; x++) peak = Math.max(peak, a.height(x, 0));
        for (int y = top; y <= peak + 3; y++) for (int z = -1; z <= 1; z++) for (int x = bx - 1; x <= bx; x++) {
            if (y == peak + 3 || y == top) b.trim(x, y, z);
            else b.wall(x, y, z);
        }
        for (int x = bx - 2; x <= bx + 1; x++) for (int z = -2; z <= 2; z++) {
            if (x > bx - 2 && x < bx + 1 && Math.abs(z) < 2) continue;
            m.setIfAir(x, peak + 3, z, s.trim.stairs(b.seed, x, peak + 3, z, 0), "facing", x == bx - 2 ? "east" : x == bx + 1 ? "west" : Mason.dir(0, -z), "half", "top");
        }
        for (int z = -1; z <= 1; z += 2) for (int x = bx - 1; x <= bx; x++) b.trimWall(x, peak + 4, z);
    }

    /** The screens: a timber front between the stairs, open in the middle and, in a broad hall, at the sides. */
    private void screens() {
        int wide = half - shaft - 1, high = floored ? Math.min(7, lines[1] - 2) : gallery > 0 ? gallery - 1 : 5, x = ax + shaft;
        for (int z = -wide; z <= wide; z++) for (int y = 0; y < high; y++) {
            int c = Math.abs(z);
            boolean way = c <= Math.min(2, wide) && y < 5 || wide >= 9 && c >= wide - 2 && c < wide && y < 4;
            if (way) {
                if (c == 2 && y == 4) m.stairs(x, y, z, s.timberStairs, Mason.dir(0, z), true);
                else m.clear(x, y, z);
                keep(x, 0, z);
                continue;
            }
            boolean post = c == 3 || wide >= 9 && (c == wide - 3 || c == wide) || c % 4 == 3;
            if (y == high - 1 || y == 5) m.set(x, y, z, s.timberLog, "axis", "z");
            else if (post) m.set(x, y, z, s.timberLog, "axis", "y");
            else if (y < 5) m.set(x, y, z, s.lining);
            else m.set(x, y, z, s.timberFence);
        }
        if (floored && high < lines[1] - 2) for (int z = -wide; z <= wide; z++) m.setIfAir(x, high, z, s.timberFence);
        if (gallery == 0) return;
        // The gallery stands out past the screens on brackets.
        for (int z = -half; z <= half; z++) if (!m.air(x, gallery - 2, z) && (Math.abs(z) % 4 == 3 || Math.abs(z) == half)) {
            m.stairs(x + 1, gallery - 2, z, s.timberStairs, "west", true);
            m.stairs(x + 1, gallery - 3, z, s.timberStairs, "west", true);
            m.stairs(x + 2, gallery - 2, z, s.timberStairs, "west", true);
        }
        for (int z = -half + 2; z <= half - 2; z += 2 * half - 4) m.set(ax + shaft + 2, gallery + 1, z, "minecraft:lantern", "hanging", "false");
    }

    /** On a flat roof each stair comes up inside a little house, with a door to either side of the landing. */
    private void capHouses() {
        int broad = NewelStair.fit(shaft)[0];
        for (int side = -1; side <= 1; side += 2) for (int i = -1; i <= shaft; i++) for (int k = -1; k <= shaft; k++) {
            int x = ax + i, z = side * (half - k), edge = Math.min(Math.min(i, shaft - 1 - i), Math.min(k, shaft - 1 - k));
            if (edge < 0) for (int y = top; y < top + 3; y++) {
                boolean door = i == shaft && k >= shaft - broad && k < shaft || k == shaft && i >= shaft - broad && i < shaft;
                if (!door || y == top + 2) b.wall(x, y, z);
                else m.clear(x, y, z);
            }
            int y = top + 4 + edge;
            m.set(x, y, z, s.roof.block(b.seed, x, y, z, 0));
            if (edge >= 0) m.set(x, y - 1, z, s.roof.block(b.seed, x, y - 1, z, 0));
            boolean alongX = Math.min(i, shaft - 1 - i) <= Math.min(k, shaft - 1 - k);
            if (edge < (shaft - 1) / 2) b.stairs(s.roof, x, y, z, alongX ? Mason.dir(i < shaft / 2 ? 1 : -1, 0) : Mason.dir(0, k < shaft / 2 ? -side : side), false);
        }
    }

    // ---- Lamps -----------------------------------------------------------------------------------

    private void lamps() {
        int rows = Math.max(1, Math.round((2 * half + 1) / 10f));
        for (int i = 0; i < (floored ? lines.length - 1 : 1); i++) {
            boolean last = !floored || i == lines.length - 2;
            int f = lines[i], beam = last ? tie : lines[i + 1] - 2, at = Math.min(beam - 1, f + (beam - f >= 12 ? 7 : 5));
            List<Integer> xs = new ArrayList<>(beams);
            if (xs.isEmpty()) continue;
            boolean great = beam - at >= 3 && half >= 5;
            for (int x : xs) for (int r = 0; r < rows; r++) {
                int c = 2 * r - rows + 1, z = Integer.signum(c) * (Math.abs(c) * (half + 1) / rows);
                if (!m.is(x, beam, z, s.timberLog) || !m.air(x, at, z) || x < ax + shaft + 4 && rows == 1 && gallery > 0) continue;
                for (int y = at + 1; y < beam; y++) m.setIfAir(x, y, z, "minecraft:iron_chain", "axis", "y");
                if (!great) {
                    m.set(x, at, z, "minecraft:lantern", "hanging", "true");
                    continue;
                }
                // A wooden cross with a lamp under each arm.
                m.set(x, at + 1, z, s.timberLog, "axis", "y");
                for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                    m.setIfAir(x + d[0], at + 1, z + d[1], s.timberFence);
                    if (!m.is(x + d[0], at + 1, z + d[1], s.timberFence)) continue;
                    m.setIfAir(x + d[0], at, z + d[1], "minecraft:lantern", "hanging", "true");
                    m.setIfAir(x + d[0], at + 2, z + d[1], "minecraft:candle", "candles", "2", "lit", "true");
                }
            }
            if (stairs && (floored || gallery > 0)) {
                // Under the gallery, or by the stairs.
                int y = floored ? beam : gallery - 1, x = ax + 1;
                if (floored && !last) {
                    for (int k = y; k > f + 5; k--) m.setIfAir(x, k, 0, "minecraft:iron_chain", "axis", "y");
                    m.setIfAir(x, Math.min(y, f + 5), 0, "minecraft:lantern", "hanging", "true");
                } else if (!floored) m.setIfAir(x, y - 1, 0, "minecraft:lantern", "hanging", "true");
            }
        }
        if (!attic || a.roof == PartRoof.FLAT) return;
        for (int k = 0; k < beams.size(); k += 2) for (int side = -1; side <= 1; side += 2) {
            int x = beams.get(k) + 1;
            if (m.is(x, top, side * (half - 1), s.timberFence)) m.setIfAir(x, top + 1, side * (half - 1), "minecraft:lantern", "hanging", "false");
        }
        for (int x : new int[]{ax + shaft + 2, bx - 5}) for (int z = -half + 2; z <= half - 2; z += 2 * half - 4) {
            if (m.is(x, top, z, s.timberFence)) m.setIfAir(x, top + 1, z, "minecraft:lantern", "hanging", "false");
        }
    }

    // ---- Furniture -------------------------------------------------------------------------------

    private void keep(int x, int y, int z) {
        kept.add(Masses.key(x, y, z));
    }

    /** Whether something can stand here: on a floor, out of everybody's way. */
    private boolean free(int x, int y, int z) {
        if (x < ax || x > bx || Math.abs(z) > half || !m.air(x, y, z) || kept.contains(Masses.key(x, y, z))) return false;
        var under = m.get(x, y - 1, z);
        if (under == null || under.name.endsWith("_stairs") || under.name.endsWith("_slab")) return false;
        for (int[] d : new int[][]{{0, 0}, {1, 0}, {-1, 0}, {0, 1}, {0, -1}}) for (int k = -1; k <= 2; k++) {
            var near = m.get(x + d[0], y + k, z + d[1]);
            if (!stairs && near != null && near.name.equals(s.timberStairs) && !kept.contains(Masses.key(x + d[0], -99, z + d[1]))) return false;
        }
        return true;
    }

    private boolean put(int x, int y, int z, String name, String... props) {
        if (!free(x, y, z)) return false;
        m.set(x, y, z, name, props);
        return true;
    }

    /** Puts something on top of what was put down. */
    private void on(int x, int y, int z, String name, String... props) {
        if (!m.air(x, y - 1, z)) m.setIfAir(x, y, z, name, props);
    }

    private void seat(int x, int y, int z, String facing) {
        if (!put(x, y, z, s.timberStairs, "facing", facing, "half", "bottom")) return;
        // Remembered, so that it is not taken for part of a flight.
        kept.add(Masses.key(x, -99, z));
    }

    private void table(int x, int y, int z) {
        if (!put(x, y, z, s.timberSlab, "type", "top")) return;
        // In a broad hall the lamps overhead leave the sides dark.
        if (half >= 8 && Math.floorMod(x, 8) == 4) on(x, y + 1, z, "minecraft:lantern", "hanging", "false");
        else if (Math.floorMod(x + Math.abs(z), 3) == 0) {
            on(x, y + 1, z, "minecraft:candle", "candles", Integer.toString(1 + (int) (pick("candle", x, y, Math.abs(z)) * 4)), "lit", "true");
        }
    }

    private double pick(String what, int x, int y, int z) {
        return Hash.hash(b.seed, what, x, y, z);
    }

    private void furnish() {
        if (bx - ax < 9) return;
        dining();
        if (gallery > 0) {
            for (int z = 1; z <= half - shaft - 2; z++) for (int side = -1; side <= 1; side += 2) seat(ax + 2, gallery, side * z, "west");
        }
        if (floored) for (int i = 1; i < lines.length - 1; i++) {
            if (i == lines.length - 2 && i >= 2 && half >= 5) longGallery(lines[i]);
            else suite(i);
        }
        for (int i = 0; i < (floored ? lines.length - 1 : 1); i++) for (int x : beams) for (int side = -1; side <= 1; side += 2) {
            // Colours hung on the piers.
            int y = lines[i] + 5;
            if (half >= 5 && y < (floored && i < lines.length - 2 ? lines[i + 1] - 4 : top - 5) && !m.air(x, y, side * half)) {
                m.setIfAir(x, y, side * (half - 1), "minecraft:red_wall_banner", "facing", Mason.dir(0, -side));
            }
        }
    }

    /** The great hall itself: dais, high table, long tables and, where no fire is on the wall, a hearth in the middle. */
    private void dining() {
        boolean fire = floored && stairs;
        int front = fire ? bx - 7 : bx - 4, across = closets ? half - 4 : half;
        for (int z = -across; z <= across; z++) for (int x = front; x <= bx; x++) {
            if (!m.air(x, 0, z)) continue;
            if (x == front) b.stairs(s.trim, x, 0, z, "east", false);
            else m.set(x, 0, z, s.timber);
        }
        if (closets) for (int side = -1; side <= 1; side += 2) for (int x = front + 1; x < bx - 3; x++) b.stairs(s.trim, x, 0, side * across, Mason.dir(0, -side), false);
        int table = fire ? bx - 5 : bx - 2, reach = Math.min(half - 2, fire ? across - 1 : 7);
        for (int z = -reach; z <= reach; z++) {
            m.setIfAir(table, 1, z, s.timberSlab, "type", "top");
            if (Math.abs(z) % 3 == 1) m.setIfAir(table, 2, z, "minecraft:candle", "candles", "3", "lit", "true");
            if (z % 2 == 0) m.setIfAir(table + (fire ? 1 : 2), 1, z, s.timberStairs, "facing", "east", "half", "bottom");
        }
        if (!fire && !m.air(bx + 1, 1, 0)) {
            // The lord's chair has a high back.
            for (int z = -1; z <= 1; z += 2) for (int y = 1; y <= 2; y++) m.set(bx, y, z, s.timberLog, "axis", "y");
        }
        int hearth = -1;
        if (!floored && half >= 4 && bx - ax >= 18) {
            int want = ax + (front - ax) * 11 / 20, best = want;
            for (int off = 0; off < 6; off++) for (int sgn = -1; sgn <= 1; sgn += 2) if (best == want && clearOfBeams(want + sgn * off)) best = want + sgn * off;
            hearth = best;
            hearth(hearth);
        }
        for (int x = ax; x < front; x++) if (hearth < 0 || Math.abs(x - hearth) > 4) m.setIfAir(x, 0, 0, s.carpet);
        int from = stairs ? ax + shaft + 4 : ax + 3, to = front - 3, mid = (from + to) / 2;
        if (half < 5) return;
        for (int side = -1; side <= 1; side += 2) for (int row = half - 2; row >= 4; row -= 5) for (int x = from; x <= to; x++) {
            // A gap half way, for serving and for side doors.
            if (Math.abs(x - mid) <= 1 || hearth >= 0 && row <= 5 && half >= 9 && Math.abs(x - hearth) <= 3) continue;
            table(x, 0, side * row);
            seat(x, 0, side * (row + 1), Mason.dir(0, side));
            if (half >= 7) seat(x, 0, side * (row - 1), Mason.dir(0, -side));
        }
    }

    private boolean clearOfBeams(int x) {
        for (int k = -1; k <= 1; k++) if (beams.contains(x + k)) return false;
        return true;
    }

    /** An open hearth in a stone kerb, and over it a louvre on the ridge to let out the smoke. */
    private void hearth(int x) {
        for (int dx = -3; dx <= 3; dx++) for (int z = -2; z <= 2; z++) {
            boolean kerb = Math.abs(dx) == 3 || Math.abs(z) == 2;
            if (Math.abs(dx) == 3 && Math.abs(z) == 2) b.trim(x + dx, 0, z);
            else if (kerb) b.stairs(s.trim, x + dx, 0, z, Math.abs(dx) == 3 ? Mason.dir(-dx, 0) : Mason.dir(0, -z), false);
            else {
                // Embers in the floor and the fire on them: nothing to stand on, so nobody takes it for a landing.
                m.set(x + dx, -1, z, Math.abs(dx) <= 1 ? "minecraft:coal_block" : s.plinth.block(b.seed, x + dx, -1, z, 0));
                if (Math.abs(dx) <= 1 && z == 0) m.set(x + dx, 0, z, "minecraft:campfire", "facing", "east", "lit", "true", "signal_fire", "false");
            }
        }
        for (int dx = -2; dx <= 2; dx += 4) {
            b.trimWall(x + dx, 0, 0);
            m.set(x + dx, 1, 0, "minecraft:iron_chain", "axis", "x");
        }
        if (a.roof != PartRoof.GABLE && a.roof != PartRoof.HIP) return;
        int peak = a.height(x, 0);
        for (int dx = -2; dx <= 2; dx++) if (a.height(x + dx, 0) != peak) return;
        for (int dx = -2; dx <= 2; dx++) for (int z = -1; z <= 1; z++) {
            for (int y = a.height(x + dx, z) + 1; y <= peak; y++) if (z != 0) m.set(x + dx, y, z, s.timber);
            m.clear(x + dx, peak + 1, z);
            boolean edge = Math.abs(dx) == 2 || z != 0;
            for (int y = peak + 1; y <= peak + 3 && edge; y++) {
                if (Math.abs(dx) == 2 && z != 0) m.set(x + dx, y, z, s.timberLog, "axis", "y");
                else m.set(x + dx, y, z, s.timberTrapdoor, "facing", Math.abs(dx) == 2 ? Mason.dir(dx, 0) : Mason.dir(0, z), "half", "bottom", "open", "true");
            }
            if (!edge) m.set(x + dx, peak + 1, z, s.timber);
        }
        for (int dx = -3; dx <= 3; dx++) for (int z = -2; z <= 2; z++) {
            int y = peak + 5 - Math.abs(z);
            if (z == 0) m.set(x + dx, y, z, s.ridge.block(b.seed, x + dx, y, z, 0));
            else b.stairs(s.roof, x + dx, y, z, Mason.dir(0, -z), false);
            if (Math.abs(z) == 1 && Math.abs(dx) <= 2) m.set(x + dx, y - 1, z, s.roof.block(b.seed, x + dx, y - 1, z, 0));
            if (z == 0 && Math.abs(dx) == 2) m.set(x + dx, y - 1, z, s.timber);
        }
        b.finial(x, peak + 6, 0);
    }

    /** A floor of rooms, one opening into the next: first through the middle, then through both sides, so there is always a way round. */
    private void suite(int storey) {
        int f = lines[storey], ceil = lines[storey + 1] - 2, n = Math.clamp(Math.round((bx - ax) / 16f), 1, 7);
        List<Integer> cuts = new ArrayList<>();
        if (stairs) for (int k = 1; k < n; k++) {
            int want = ax + (bx - ax) * k / n, best = -1;
            for (int x : beams) if (x > ax + shaft + 4 && x < bx - 7 && (best < 0 || Math.abs(x - want) < Math.abs(best - want))) best = x;
            if (best >= 0 && (cuts.isEmpty() || best - cuts.get(cuts.size() - 1) >= 7)) cuts.add(best);
        }
        for (int k = 0; k < cuts.size(); k++) partition(cuts.get(k), f, ceil, (k + storey) % 2 == 0);
        int from = stairs ? ax + shaft + 2 : ax + 1;
        for (int k = 0; k <= cuts.size(); k++) {
            int x0 = k == 0 ? from : cuts.get(k - 1) + 1, x1 = k == cuts.size() ? closets ? bx - 5 : bx - 3 : cuts.get(k) - 1;
            Room[] kinds = Room.values();
            room(kinds[((storey - 1) * 3 + (storey - 1) / 2 + k) % kinds.length], x0, x1, f);
        }
    }

    private void partition(int x, int f, int ceil, boolean sides) {
        int at = half - 3;
        for (int z = -half; z <= half; z++) for (int y = f; y <= ceil; y++) {
            int c = sides ? Math.abs(Math.abs(z) - at) : Math.abs(z);
            if (c <= 1 && y < f + 3) {
                m.clear(x, y, z);
                if (y == f) for (int d = -2; d <= 2; d++) keep(x + d, f, z);
                continue;
            }
            boolean post = c == 2 && y < f + 4 || Math.abs(z) == half || Math.abs(z) % 4 == 0 && y > f + 3;
            if (y == f + 3 || y == ceil) m.set(x, y, z, s.timberLog, "axis", "z");
            else if (post) m.set(x, y, z, s.timberLog, "axis", "y");
            else if (y < f + 3) m.set(x, y, z, s.lining);
            else m.set(x, y, z, s.timberFence);
        }
    }

    private void rug(int x0, int x1, int f, int reach) {
        for (int x = x0; x <= x1; x++) for (int z = -reach; z <= reach; z++) if (m.air(x, f, z) && !m.air(x, f - 1, z)) {
            boolean rim = x == x0 || x == x1 || Math.abs(z) == reach;
            m.set(x, f, z, rim ? s.carpet.equals("minecraft:red_carpet") ? "minecraft:brown_carpet" : "minecraft:gray_carpet" : s.carpet);
        }
    }

    private void room(Room kind, int x0, int x1, int f) {
        int mid = (x0 + x1) / 2, deep = half;
        if (x1 - x0 < 4) return;
        for (int side = -1; side <= 1; side += 2) {
            String wall = Mason.dir(0, side), room = Mason.dir(0, -side);
            switch (kind) {
                case GUARD -> {
                    // Benches along the walls, tables to overturn, arms at hand.
                    for (int x = x0 + 1; x < x1; x++) if (Math.abs(x - mid) > 1) seat(x, f, side * deep, wall);
                    for (int x = mid - 2; x <= mid + 2; x++) table(x, f, side * Math.max(3, deep - 4));
                    for (int x = mid - 1; x <= mid + 1; x += 2) {
                        seat(x, f, side * (Math.max(3, deep - 4) + 1), wall);
                        seat(x, f, side * (Math.max(3, deep - 4) - 1), room);
                    }
                    put(x1 - 1, f, side * (deep - 1), "minecraft:barrel", "facing", "up");
                    put(x0 + 1, f, side * (deep - 1), "minecraft:grindstone", "face", "floor", "facing", "west");
                }
                case GREAT -> {
                    int row = Math.max(3, deep / 2 + 1);
                    for (int x = x0 + 2; x <= x1 - 2; x++) {
                        table(x, f, side * row);
                        if (x % 2 == 0) seat(x, f, side * (row + 1), wall);
                        if (x % 2 == 0 && row > 3) seat(x, f, side * (row - 1), room);
                    }
                    for (int x = mid - 1; x <= mid + 1; x++) put(x, f, side * deep, "minecraft:chest", "facing", room);
                }
                case BED -> {
                    if (side < 0) bed(mid, f, -deep);
                    else {
                        for (int x = mid - 2; x <= mid + 2; x++) table(x, f, deep - 1);
                        seat(mid, f, deep - 2, room);
                        for (int x : new int[]{x0 + 1, x1 - 1}) for (int y = f; y < f + 3; y++) {
                            if (y == f) put(x, y, deep, "minecraft:bookshelf");
                            else on(x, y, deep, "minecraft:bookshelf");
                        }
                    }
                    put(x0 + 1, f, side * (deep - 1), "minecraft:chest", "facing", room);
                }
                case LIBRARY -> {
                    for (int x = x0 + 1; x <= x1 - 1; x += 4) for (int z = 2; z < deep; z++) {
                        if (!put(x, f, side * z, "minecraft:bookshelf")) continue;
                        on(x, f + 1, side * z, "minecraft:bookshelf");
                        on(x, f + 2, side * z, z == 2 || z == deep - 1 || pick("books", x, f, z) < 0.75 ? "minecraft:bookshelf" : s.timberSlab);
                    }
                    for (int x = x0 + 3; x <= x1 - 1; x += 4) {
                        table(x, f, side * (deep - 1));
                        seat(x, f, side * (deep - 2), room);
                    }
                }
                case ARMOURY -> {
                    for (int x = x0 + 1; x <= x1 - 1; x++) {
                        if (Math.abs(x - mid) <= 1) continue;
                        // Racks: shields over a rail.
                        if (put(x, f, side * deep, s.timberFence)) {
                            on(x, f + 1, side * deep, s.timberFence);
                            m.setIfAir(x, f + 2, side * deep, s.timberTrapdoor, "facing", room, "open", "true", "half", "bottom");
                        }
                    }
                    put(mid - 2, f, side * 3, "minecraft:anvil", "facing", "north");
                    put(mid, f, side * 3, "minecraft:smithing_table");
                    put(mid + 1, f, side * 3, "minecraft:barrel", "facing", "up");
                    put(mid + 3, f, side * 3, "minecraft:cauldron");
                }
                case STORE -> {
                    for (int x = x0 + 1; x <= x1 - 1; x++) for (int z = 3; z <= deep; z++) {
                        if (Math.floorMod(x - x0, 5) >= 3 || z == deep - 2) continue;
                        double n = pick("stack", Math.floorDiv(x - x0, 5) * 5 + x0, f, side * (z / 4));
                        int high = 1 + (int) (n * 3);
                        String what = n < 0.35 ? "minecraft:barrel" : n < 0.7 ? s.lining : "minecraft:hay_block";
                        for (int y = f; y < f + high; y++) {
                            if (y == f && !put(x, y, side * z, what)) break;
                            on(x, y, side * z, what);
                        }
                    }
                }
            }
        }
        if (kind == Room.BED || kind == Room.GREAT) rug(Math.max(x0 + 1, mid - 4), Math.min(x1 - 1, mid + 4), f, 1);
    }

    /** A bed two wide with its head to the wall, curtained and canopied. */
    private void bed(int x, int f, int z) {
        for (int dx = -1; dx <= 2; dx++) for (int dz = 0; dz <= 2; dz++) if (!free(x + dx, f, z + dz)) return;
        for (int dx = 0; dx <= 1; dx++) {
            m.set(x + dx, f, z, "minecraft:red_bed", "facing", "north", "part", "head", "occupied", "false");
            m.set(x + dx, f, z + 1, "minecraft:red_bed", "facing", "north", "part", "foot", "occupied", "false");
        }
        for (int dx = -1; dx <= 2; dx += 3) for (int dz = 0; dz <= 2; dz += 2) for (int y = f; y < f + 3; y++) m.set(x + dx, y, z + dz, s.timberFence);
        for (int dx = -1; dx <= 2; dx++) for (int dz = 0; dz <= 2; dz++) m.set(x + dx, f + 3, z + dz, dx == -1 || dx == 2 || dz == 2 ? s.timberSlab : "minecraft:red_wool", dx == -1 || dx == 2 || dz == 2 ? new String[]{"type", "bottom"} : new String[0]);
    }

    /** Under the roof, one long room to stroll in: two rows of posts to the tie beams, with seats and cases of books between. */
    private void longGallery(int f) {
        int row = Math.max(3, half / 2 + 1), k = 0;
        for (int x : beams) {
            if (x < ax + shaft + 3 || x > bx - 6) continue;
            for (int side = -1; side <= 1; side += 2) {
                for (int y = f; y < tie; y++) {
                    if (y == f) b.trim(x, y, side * row);
                    else m.setIfAir(x, y, side * row, s.timberLog, "axis", "y");
                }
                for (int d = -1; d <= 1; d += 2) m.setIfAir(x + d, tie - 1, side * row, s.timberStairs, "facing", Mason.dir(-d, 0), "half", "top");
                // Between one pair and the next: books, a bench, or a figure on a plinth.
                for (int dx = 2; dx <= 4; dx++) {
                    if (beams.contains(x + dx) || x + dx > bx - 6) break;
                    if (k % 3 == 0) {
                        if (put(x + dx, f, side * row, "minecraft:bookshelf")) on(x + dx, f + 1, side * row, "minecraft:bookshelf");
                        on(x + dx, f + 2, side * row, s.timberSlab, "type", "bottom");
                    } else if (k % 3 == 1) seat(x + dx, f, side * row, Mason.dir(0, side));
                    else if (dx == 3 && put(x + dx, f, side * row, s.trim.block(b.seed, x + dx, f, row, 0))) {
                        b.trimWall(x + dx, f + 1, side * row);
                        m.set(x + dx, f + 2, side * row, "minecraft:candle", "candles", "4", "lit", "true");
                    }
                }
            }
            k++;
        }
        for (int x = stairs ? ax + shaft + 3 : ax + 3; x <= bx - 5; x++) m.setIfAir(x, f, 0, s.carpet);
    }
}
