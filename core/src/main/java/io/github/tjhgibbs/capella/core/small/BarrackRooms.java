package io.github.tjhgibbs.capella.core.small;

import io.github.tjhgibbs.capella.core.hash.Hash;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * What the rooms of a {@link Barracks} are for. Going up: guard, mess, armoury and kitchen; bunks; drill floor, stores and
 * chapel; lodgings and lock-up; and at the top of any block of three storeys or more the officers. Goods lie in the roof.
 */
final class BarrackRooms {
    private final Barracks b;
    private final Mason m;
    private final Style s;
    private final int z0, z1, l;
    /** First and last column of each room, front to back. */
    private final List<int[]> rooms = new ArrayList<>();

    BarrackRooms(Barracks barracks) {
        b = barracks;
        m = b.m;
        s = b.s;
        z0 = b.z0;
        z1 = b.z1;
        l = b.l;
        int from = 1;
        for (int c : b.cuts) {
            rooms.add(new int[]{from, c - 1});
            from = c + 1;
        }
        rooms.add(new int[]{from, l - 2});
    }

    void build() {
        for (int i = 0; i < b.n; i++) for (int r = 0; r < rooms.size(); r++) {
            if (!b.furnish) lamps(i, rooms.get(r));
            else if (rooms.size() == 1) only(i, rooms.get(r));
            else if (r == 0) front(i, rooms.get(r));
            else if (r == rooms.size() - 1) back(i, rooms.get(r));
            else if (rooms.size() != 3 && r == 2 || b.posts.length == 6) passage(i, rooms.get(r));
            else middle(i, r, rooms.get(r));
        }
        if (b.attic) for (int r = 0; r < rooms.size(); r++) {
            if (b.furnish) goods(r, rooms.get(r));
            else lamps(b.n, rooms.get(r));
        }
    }

    private boolean officers(int i) {
        return b.n >= 3 && i == b.n - 1;
    }

    /** A building too short for cross walls: everything on a floor in one room. */
    private void only(int i, int[] r) {
        if (b.n == 1) {
            arms();
            for (int side : new int[]{-1, 1}) b.beds(0, side, 7, l - 2, b.h >= 6);
            lamps(i, r);
        } else if (i == 0) {
            arms();
            mess(9, l - 4);
            lamps(i, r);
        } else if (officers(i)) fit(i, r, TowerRoom.Use.WATCH);
        else if (i == 1) {
            b.beds(b.level(i), 1, 1, l - 2, true);
            b.beds(b.level(i), -1, 9, l - 2, true);
            lamps(i, r);
        } else fit(i, r, i == 2 ? TowerRoom.Use.ARMOURY : TowerRoom.Use.LODGING);
    }

    private void front(int i, int[] r) {
        if (i == 0) {
            arms();
            fit(i, r, TowerRoom.Use.GUARD);
        } else if (officers(i)) fit(i, r, TowerRoom.Use.MUNIMENT);
        else if (i == 1) {
            b.beds(b.level(i), 1, r[0], r[1], true);
            lamps(i, r);
        } else fit(i, r, i == 2 ? TowerRoom.Use.STORE : TowerRoom.Use.GAOL);
    }

    private void back(int i, int[] r) {
        if (i == 0) {
            kitchen(r);
            if (b.posts.length == 6 && b.n > 1) tables(0, r[0] + 1, r[1] - 3, -1);
            fit(i, r, b.n > 1 ? TowerRoom.Use.GALLERY : TowerRoom.Use.LODGING);
        } else if (officers(i)) fit(i, r, TowerRoom.Use.WATCH);
        else if (i == 1) {
            b.beds(b.level(i), -1, r[0], r[1], true);
            lamps(i, r);
        } else fit(i, r, i == 2 ? TowerRoom.Use.CHAPEL : TowerRoom.Use.STORE);
    }

    private void middle(int i, int which, int[] r) {
        boolean second = which > 1;
        if (i == 0 && b.n > 1 && !second) {
            mess(r[0] + 1, r[1] - 1);
            lamps(i, r);
        } else if (i == 0 && second) fit(i, r, TowerRoom.Use.ARMOURY);
        else if (officers(i)) {
            if (second) fit(i, r, TowerRoom.Use.LODGING);
            else officers(b.level(i), r);
        } else if (i <= 1) {
            b.beds(b.level(i), 1, r[0], r[1], b.h >= 6);
            b.beds(b.level(i), -1, r[0], r[1], b.h >= 6);
            lockers(b.level(i), r);
            lamps(i, r);
        } else if (i == 2) fit(i, r, second ? TowerRoom.Use.LOFT : TowerRoom.Use.ARMOURY);
        else fit(i, r, second ? TowerRoom.Use.STORE : TowerRoom.Use.LODGING);
    }

    /** The cross passage between the yard doors, and over it the landings between two dormitories: kept open. */
    private void passage(int i, int[] r) {
        fit(i, r, i == 0 ? TowerRoom.Use.GALLERY : officers(i) ? TowerRoom.Use.GALLERY : i == 1 ? TowerRoom.Use.LOFT : TowerRoom.Use.STORE);
    }

    // ---- Fitting out a room round its ways -------------------------------------------------------

    /** Furnishes what floor is left for a use, off every door, stair, ladder and hearth. */
    private void fit(int i, int[] r, TowerRoom.Use use) {
        int y = b.level(i);
        List<int[]> floor = new ArrayList<>(), ways = new ArrayList<>();
        Set<Long> air = new HashSet<>();
        for (int x = r[0]; x <= r[1]; x++) for (int z = z0 + 1; z < z1; z++) {
            if (stair(x, z) && i < b.n) {
                for (int k = 0; k < Range.STOREY; k++) air.add(TowerRoom.voxel(x, y + k, z));
                continue;
            }
            floor.add(new int[]{x, z});
            if (way(i, r, x, z)) ways.add(new int[]{x, z});
        }
        new TowerRoom(m, s, (r[0] + r[1]) / 2.0, (z0 + z1) / 2.0, 8 * i + r[0], y, air, floor, ways).heated().furnish(use);
    }

    private boolean stair(int x, int z) {
        return b.n > 1 && (b.inStair(false, x, z) || b.cuts.length > 0 && b.inStair(true, x, z));
    }

    private boolean way(int i, int[] r, int x, int z) {
        // Beside the stairs, and their landings.
        if (i < b.n && (stair(x, z - 1) || stair(x, z + 1) || stair(x - 1, z) || stair(x + 1, z))) return true;
        // Both ends of the room, across the breadth of the openings, and a front door.
        boolean end = x == r[0] || x == r[1];
        if (end && Math.abs(z) <= 3) return true;
        if (i == 0 && x <= 2 && Math.abs(z) <= 1) return true;
        if (i == b.n && z == 0) return true;
        for (int[] q : b.attic ? b.loftLadderFeet() : new int[0][])
            if (i >= b.n - 1 && Math.abs(x - q[0]) <= 1 && Math.abs(z - q[1]) <= 1) return true;
        if (i == 0 && b.cuts.length > 0 && (z <= z0 + 2 || z >= z1 - 2)) for (int d : b.yardDoorX()) if (Math.abs(x - d) <= 1) return true;
        return false;
    }

    /** Lanterns down the middle of a room, hung from the joists. */
    private void lamps(int i, int[] r) {
        int y = b.level(i);
        for (int c = 0; c + 1 < b.posts.length; c++) {
            int x = b.mid(c);
            if (x < r[0] || x > r[1]) continue;
            int top = y + 3;
            if (!m.air(x, top, 0) || m.is(x, top, 0, "minecraft:ladder")) continue;
            while (top < y + 9 && m.air(x, top + 1, 0)) top++;
            if (m.air(x, top + 1, 0)) continue;
            for (int k = top; k > y + 3; k--) m.set(x, k, 0, "minecraft:iron_chain", "axis", "y");
            b.lantern(x, y + 3, 0, true);
        }
    }

    // ---- Rooms that are the garrison's own -------------------------------------------------------

    /** Arms by the door, along the south wall: bench, grindstone and anvil, with pikes stood between two banners. */
    private void arms() {
        int zw = z1 - 1;
        m.set(1, 0, zw, "minecraft:barrel", "facing", "up");
        m.set(2, 0, zw, "minecraft:smithing_table");
        m.set(3, 0, zw, "minecraft:grindstone", "face", "floor", "facing", "east");
        m.set(4, 0, zw, "minecraft:anvil", "facing", "east");
        m.set(5, 0, zw, "minecraft:chest", "facing", "north");
        m.set(6, 0, zw, "minecraft:fletching_table");
        int b1 = b.posts[1];
        if (b1 < 7) m.set(b1, 2, zw, "minecraft:red_wall_banner", "facing", "north");
        if (b.n == 1 && b.cuts.length == 0) for (int x = 1; x <= 6; x++)
            m.set(x, 0, z0 + 1, x % 3 == 0 ? "minecraft:chest" : "minecraft:barrel", "facing", x % 3 == 0 ? "south" : "up");
    }

    /** Trestle tables with a bench down each side, in runs of five with gaps to pass through, and the company's colours. */
    private void mess(int xa, int xb) {
        for (int side : new int[]{-1, 1}) tables(0, xa, xb, side);
        for (int x : b.posts) if (x > xa && x < xb) {
            m.set(x, 2, z0 + 1, "minecraft:red_wall_banner", "facing", "south");
            m.set(x, 2, z1 - 1, "minecraft:red_wall_banner", "facing", "north");
        }
    }

    private void tables(int y, int xa, int xb, int side) {
        int wall = side > 0 ? z1 - 1 : z0 + 1, span = xb - xa + 1;
        for (int start = 2; ; start += 4) {
            int near = side * start, table = side * (start + 1), far = side * (start + 2);
            if (Math.abs(table) > Math.abs(wall)) return;
            boolean second = Math.abs(far) < Math.abs(wall);
            for (int k = 0; k < span; k++) {
                int x = xa + k;
                // Gaps the same from both ends: in the middle of a short run, every sixth place of a long one.
                int e = Math.min(k, span - 1 - k);
                if (span > 6 && (span < 14 ? e == (span - 1) / 2 : e % 6 == 5)) continue;
                if (doorway(x, table) || !m.air(x, y, table) || !m.air(x, y, near)) continue;
                m.slab(x, y, table, s.timberSlab, true);
                m.stairs(x, y, near, s.timberStairs, side > 0 ? "north" : "south", false);
                if (second && m.air(x, y, far)) m.stairs(x, y, far, s.timberStairs, side > 0 ? "south" : "north", false);
                if (e % 6 == 2) m.set(x, y + 1, table, "minecraft:candle", "candles", "3", "lit", "true");
            }
        }
    }

    private boolean doorway(int x, int z) {
        if (b.cuts.length == 0) return false;
        for (int d : b.yardDoorX()) if (x == d) return true;
        return false;
    }

    /** Round the great hearth at the far gable: range, water butt and block on one side, stores on the other. */
    private void kitchen(int[] r) {
        int north = z0 + 1, south = z1 - 1;
        for (int z : new int[]{north, south}) {
            if (stair(l - 2, z)) continue;
            m.set(l - 2, 0, z, "minecraft:barrel", "facing", "up");
            m.set(l - 3, 0, z, z == north ? "minecraft:smoker" : "minecraft:crafting_table", z == north ? new String[]{"facing", "south"} : new String[0]);
            m.set(l - 4, 0, z, "minecraft:water_cauldron", "level", "3");
        }
    }

    /** Chests back to back down the middle of a broad dormitory: cover, and a way down either side. */
    private void lockers(int y, int[] r) {
        if (b.w < 15) {
            for (int x = r[0] + 2; x <= r[1] - 2; x++) if (m.air(x, y, 0)) m.set(x, y, 0, s.carpet);
            return;
        }
        for (int c = 0; c + 1 < b.posts.length; c++) {
            int x = b.mid(c);
            if (x - 1 <= r[0] || x + 1 >= r[1] || y == 0 && doorway(x, 0)) continue;
            m.set(x - 1, y, 0, "minecraft:barrel", "facing", "west");
            m.slab(x, y, 0, s.timberSlab, true);
            m.set(x, y + 1, 0, "minecraft:candle", "candles", "3", "lit", "true");
            m.set(x + 1, y, 0, "minecraft:barrel", "facing", "east");
        }
    }

    /** Single beds on the south side and, across the carpet, a desk, a map table, presses and a strongbox. */
    private void officers(int y, int[] r) {
        b.beds(y, 1, r[0], r[1], false);
        int zw = z0 + 1;
        for (int x = r[0] + 1; x < r[1]; x++) {
            switch ((x - r[0] - 1) % 6) {
                case 0, 5 -> {
                    m.set(x, y, zw, "minecraft:bookshelf");
                    m.set(x, y + 1, zw, "minecraft:bookshelf");
                }
                case 1 -> m.set(x, y, zw, "minecraft:lectern", "facing", "south");
                case 2 -> {
                    m.set(x, y, zw, "minecraft:cartography_table");
                    m.stairs(x, y, zw + 1, s.timberStairs, "south", false);
                }
                case 3 -> m.set(x, y, zw, "minecraft:barrel", "facing", "up");
                default -> m.set(x, y, zw, "minecraft:chest", "facing", "south");
            }
        }
        // Boarded screens between the bays, so that the room is a row of cabins open to the carpet.
        for (int x : b.posts) if (x > r[0] + 1 && x < r[1] - 1) for (int z = z1 - 1; z >= z1 - 3 && z > 1; z--) {
            for (int k = 0; k < 3; k++) {
                if (z == Math.max(2, z1 - 3)) b.log(x, y + k, z, "y");
                else m.set(x, y + k, z, s.timber);
            }
        }
        if (b.w >= 17) lockers(y, r);
        for (int x = r[0]; x <= r[1]; x++) if (m.air(x, y, 0)) m.set(x, y, 0, s.carpet);
        lamps(y / Range.STOREY, r);
    }

    /** The roof floor: goods stacked in the middle where one can stand, and the low places under the eaves crammed full. */
    private void goods(int r, int[] room) {
        int y = b.loft;
        for (int x = room[0]; x <= room[1]; x++) for (int z = z0 + 1; z < z1; z++) {
            int clear = 0;
            while (clear < 3 && m.air(x, y + clear, z)) clear++;
            if (clear != 1 || m.air(x, y - 1, z)) continue;
            double pick = Hash.hash(m.seed, "roof-goods", Math.floorDiv(x, 2), r, z < 0 ? 0 : 1);
            if (pick < 0.3) continue;
            if (pick < 0.6) m.set(x, y, z, "minecraft:barrel", "facing", z < 0 ? "south" : "north");
            else if (pick < 0.8) m.set(x, y, z, s.lining);
            else m.set(x, y, z, "minecraft:packed_mud");
        }
        fit(b.n, room, TowerRoom.Use.STORE);
    }
}
