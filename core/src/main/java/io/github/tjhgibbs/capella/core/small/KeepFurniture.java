package io.github.tjhgibbs.capella.core.small;

import io.github.tjhgibbs.capella.core.hash.Hash;
import io.github.tjhgibbs.capella.core.params.Params;
import io.github.tjhgibbs.capella.core.small.KeepPlan.Bay;
import io.github.tjhgibbs.capella.core.small.KeepPlan.Flight;
import io.github.tjhgibbs.capella.core.small.KeepPlan.Room;
import io.github.tjhgibbs.capella.core.small.KeepPlan.Storey;

/**
 * What the rooms of a square keep are for. Each storey has a front room and a back one, either side of the cross wall or of the
 * middle of an undivided floor. The way down the middle, the turret doors and the stairs stay clear; the rest is cover.
 */
final class KeepFurniture {
    private final KeepKit b;
    private final KeepPlan k;
    private final Mason m;
    private final Style s;
    /** Last column of the front room, first of the back one. */
    private final int fx, bx;
    /** The floor being furnished. */
    private int y;
    private Storey q;

    KeepFurniture(KeepKit b) {
        this.b = b;
        k = b.k;
        m = b.m;
        s = b.s;
        fx = k.sa >= 0 ? k.sa - 1 : (k.x0 + k.x1) / 2;
        bx = k.sa >= 0 ? k.sb + 1 : fx + 1;
    }

    /** The great fireplace of a storey stands in the south wall, one above another: in the front room of a divided keep. */
    static boolean hearth(KeepPlan k, int face, Bay bay, Storey q) {
        if (face != 3 || q.floor() == 0 && k.storeys.size() > 1 || k.t < 3) return false;
        if (k.sa >= 0 ? bay.middle() || bay.a() > k.sa : !bay.middle()) return false;
        return switch (q.room()) {
            case HALL, SOLAR, KITCHEN, COUNCIL -> true;
            default -> false;
        };
    }

    void furnish() {
        for (Storey st : k.storeys) {
            q = st;
            y = st.floor();
            clearWays();
            for (Bay bay : k.bays) if (hearth(k, 3, bay, st)) fireplace(bay);
            b.indoors = true;
            if (b.p.bool(Params.FURNISHINGS)) switch (st.room()) {
                case UNDERCROFT -> undercroft();
                case HALL -> hall();
                case SOLAR -> solar();
                case ARMOURY -> armoury();
                case LIBRARY -> library();
                case CHAMBERS -> chambers();
                case KITCHEN -> kitchen();
                case COUNCIL -> council();
                case STORES -> stores();
                case GARRISON -> garrison();
            }
            b.indoors = false;
            lights();
        }
        chambersInTurrets();
    }

    /** The middle aisle, a pad before every turret door, and the foot and head of the stairs. */
    private void clearWays() {
        boolean dais = q.room() == Room.HALL || q.room() == Room.COUNCIL || q.room() == Room.SOLAR;
        for (int x = k.x0; x <= (dais ? k.x1 - 4 : k.x1); x++) for (int z = k.ma - 1; z <= k.mb + 1; z++) hold(x, z);
        for (int x : new int[]{k.x0, k.x0 + 1, k.x0 + 2, k.x1 - 2, k.x1 - 1, k.x1}) for (int d = 0; d < 3; d++) {
            hold(x, k.rz0 + d);
            hold(x, k.rz1 - d);
        }
        for (Flight f : k.flights) {
            if (f.floor() != y && f.top() != y) continue;
            for (KeepPlan.Step t : f.steps()) for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) hold(t.x() + dx, t.z() + dz);
        }
        // From the porch to the middle.
        if (b.p.bool(Params.FOREBUILDING) && q.room() == Room.HALL) {
            Bay d = k.bays.getLast();
            for (int x = d.a() - 1; x <= d.b() + 1; x++) for (int z = k.rz0; z <= k.ma; z++) hold(x, z);
        }
    }

    private void hold(int x, int z) {
        for (int dy = 0; dy < 3; dy++) b.keep(x, y + dy, z);
    }

    private double roll(String what, int a, int c) {
        return Hash.hash(b.seed, "keep-" + what, y, a, c);
    }

    // ---- Pieces --------------------------------------------------------------------------------

    private String cloth(String kind) {
        return s.carpet.replace("_carpet", kind);
    }

    private void barrel(int x, int z, int high) {
        for (int i = 0; i < high; i++) {
            String f = new String[]{"up", "north", "east", "up"}[(int) (roll("barrel", x * 31 + i, z) * 4)];
            if (!b.stand(x, y + i, z, "minecraft:barrel", "facing", f, "open", "false")) return;
        }
    }

    /** Stores heaped against a wall or a pier: barrels, chests and sacks, two high here and there. */
    private void stack(int x, int z) {
        double r = roll("stack", x, z);
        if (r < 0.55) barrel(x, z, r < 0.25 ? 2 : 1);
        else if (r < 0.75) b.stand(x, y, z, s.timber);
        else if (r < 0.9) b.stand(x, y, z, "minecraft:hay_block", "axis", r < 0.82 ? "x" : "y");
        else b.stand(x, y, z, "minecraft:chest", "facing", "west");
    }

    /** A board on trestles along z, with benches both sides; {@code seats} -1 for the west side only, 1 for the east, 0 both. */
    private void table(int x, int za, int zb, int seats, int level) {
        for (int z = za; z <= zb; z++) {
            boolean end = z == za || z == zb;
            boolean laid = end ? b.stand(x, level, z, s.timberStairs, "facing", z == za ? "north" : "south", "half", "top")
                    : b.stand(x, level, z, s.timberSlab, "type", "top");
            if (!laid) continue;
            if (seats <= 0) b.stand(x - 1, level, z, s.timberStairs, "facing", "west", "half", "bottom");
            if (seats >= 0) b.stand(x + 1, level, z, s.timberStairs, "facing", "east", "half", "bottom");
            if (Math.floorMod(z - za, 3) == 1) b.put(x, level + 1, z, "minecraft:candle", "candles", "3", "lit", "true");
        }
    }

    private void banner(int x, int level, int z, String facing) {
        int[] d = switch (facing) { case "east" -> new int[]{-1, 0}; case "west" -> new int[]{1, 0}; case "south" -> new int[]{0, -1}; default -> new int[]{0, 1}; };
        if (!m.air(x + d[0], level, z + d[1]) && m.air(x, level - 1, z)) b.put(x, level, z, cloth("_wall_banner"), "facing", facing);
    }

    /** Spears and poles stood against a wall. */
    private void rack(int x, int z, String wallward) {
        if (!b.stand(x, y, z, s.timberTrapdoor, "facing", Houses.opposite(wallward), "open", "true", "half", "bottom")) return;
        b.put(x, y + 1, z, s.timberTrapdoor, "facing", Houses.opposite(wallward), "open", "true", "half", "top");
    }

    private void bed(int x, int z, String facing) {
        int dx = facing.equals("east") ? 1 : facing.equals("west") ? -1 : 0, dz = facing.equals("south") ? 1 : facing.equals("north") ? -1 : 0;
        if (!b.free(x, y, z) || !b.free(x + dx, y, z + dz)) return;
        m.set(x, y, z, cloth("_bed"), "part", "foot", "facing", facing);
        m.set(x + dx, y, z + dz, cloth("_bed"), "part", "head", "facing", facing);
    }

    private void rug(int xa, int xb, int za, int zb) {
        for (int x = xa; x <= xb; x++) for (int z = za; z <= zb; z++)
            if (m.air(x, y, z) && !m.air(x, y - 1, z) && !m.get(x, y - 1, z).name.endsWith("stairs") && !m.get(x, y - 1, z).name.endsWith("trapdoor")) m.set(x, y, z, s.carpet);
    }

    /** A fire under a stone hood that narrows to the wall. */
    private void fireplace(Bay bay) {
        int z = k.rz1, lo = bay.a() - 1, hi = bay.b() + 1, head = Math.min(3, q.tall() - 3);
        for (int x = lo; x <= hi; x++) {
            for (int dy = 0; dy < head; dy++) for (int d = 1; d < k.t; d++) m.clear(x, y + dy, z + d);
            for (int dy = 0; dy < head; dy++) m.set(x, y + dy, z + k.t - 1, "minecraft:bricks");
            m.set(x, y - 1, z + 1, "minecraft:bricks");
            m.set(x, y, z + 1, x == lo || x == hi ? s.timberLog : "minecraft:campfire", x == lo || x == hi ? new String[]{"axis", "x"} : new String[]{"facing", "north", "lit", "true", "signal_fire", "false"});
            for (int d = 2; d < k.t - 1; d++) m.set(x, y, z + d, "minecraft:bricks");
            b.trim(x, y + head, z);
            b.trim(x, y + head, z + 1);
        }
        // Everything over the fire ends under the ledge of a gallery.
        int ceiling = q.gallery() >= 0 && !k.mural ? q.gallery() : q.top();
        for (int x : new int[]{lo - 1, hi + 1}) {
            for (int dy = 0; dy <= head; dy++) b.trim(x, y + dy, z);
            if (y + head + 1 < ceiling - 1) b.trimSlab(x, y + head + 1, z, false);
        }
        // The hood.
        for (int i = 1; y + head + i < ceiling - 1 && i <= hi - lo + 1 - (hi - lo) / 2 && i < 4; i++) for (int x = lo - 1 + i; x <= hi + 1 - i; x++)
            b.trimStair(x, y + head + i, z, x == lo - 1 + i && x < hi + 1 - i ? "east" : x == hi + 1 - i && x > lo - 1 + i ? "west" : "south", false);
        for (int x = lo; x <= hi; x++) for (int d = 0; d < 2; d++) for (int dy = 0; dy < 2; dy++) b.keep(x, y + dy, z - d);
    }

    // ---- Lamps ---------------------------------------------------------------------------------

    private void lights() {
        int drop = q.gallery() >= 0 ? Math.max(0, q.top() - 2 - (y + 6)) : q.tall() > 7 ? q.tall() - 7 : 0;
        int reach = k.rz1 - k.mb, each = Math.max(1, Math.round(reach / 5f));
        boolean attic = q.top() == k.h && k.pitched;
        for (int[] room : new int[][]{{k.x0, fx}, {bx, k.x1}}) for (int i = 0; i < each; i++) for (int side : new int[]{-1, 1}) {
            int off = (int) Math.round((i + 0.5) * reach / each), x = (room[0] + room[1]) / 2;
            int z = side > 0 ? k.mb + off : k.ma - off;
            b.lamp(x, y, z, q.top() + (attic ? 12 : 0), attic ? 1 : q.room() == Room.UNDERCROFT ? 0 : drop);
        }
        if (k.sa < 0) b.lamp(k.x0 + 1, y, k.ma, q.top() + (attic ? 4 : 0), 0);
        if (q.gallery() < 0) return;
        int g = q.gallery();
        for (int face = 0; face < 4; face++) for (Bay bay : k.bays) {
            int[] c = b.at(face, bay.b() + 1, k.mural ? 1 : k.t);
            b.lamp(c[0], g, c[1], q.top(), 0);
        }
    }

    // ---- Rooms ---------------------------------------------------------------------------------

    /** Stores and the well behind, a guard post before. */
    private void undercroft() {
        for (int z = k.rz0; z <= k.rz1; z++) {
            if (Math.abs(z - k.ma) < 4) continue;
            if (roll("row", 0, z) < 0.7) stack(k.x1, z);
            if (roll("row", 1, z) < 0.45) stack(fx, z);
            if (roll("row", 2, z) < 0.4) stack(k.x1 - 1, z);
        }
        for (int x = bx; x <= k.x1; x++) if (roll("row", 3, x) < 0.7) stack(x, k.rz0);
        // The well.
        int x = (bx + k.x1) / 2, z = (k.ma + k.rz0) / 2;
        if (k.w >= 19) for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
            m.clear(x + dx, y, z + dz);
            if (dx == 0 && dz == 0) {
                m.set(x, y - 1, z, "minecraft:water");
                for (int d = 2; d <= 3; d++) m.set(x, y - d, z, d == 2 ? "minecraft:water" : s.plinth.block(b.seed, x, y, z, 0));
                for (int[] o : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) m.set(x + o[0], y - 2, z + o[1], s.plinth.block(b.seed, x, y, z, 0));
            } else if (dx == 0 || dz == 0) m.stairs(x + dx, y, z + dz, s.plinth.stairs(b.seed, x + dx, y, z + dz, 0), Mason.dir(-dx, -dz), false);
            else b.trim(x + dx, y, z + dz);
        }
        // The guard by the door: a table, a bench and arms on the wall.
        table(k.x0 + 2, k.mb + 4, k.mb + 6, 0, y);
        for (int i = 3; i <= 6; i++) rack(k.x0, k.ma - i, "west");
        barrel(k.x0 + 2, k.ma - 4, 2);
        barrel(k.x0 + 3, k.ma - 4, 1);
        b.stand(k.x0 + 2, y, k.ma - 5, s.timber);
    }

    /** Long tables before, the high table on its dais behind. */
    private void hall() {
        for (int side : new int[]{-1, 1}) {
            int near = side > 0 ? k.mb + 3 : k.ma - 3, far = near + side * Math.max(1, Math.min(6, k.rz1 - k.mb - 6));
            table(k.x0 + (fx - k.x0) / 2, Math.min(near, far), Math.max(near, far), 0, y);
        }
        dais(true);
        // Hangings between the windows.
        for (int z : new int[]{k.ma - 4, k.mb + 4}) {
            banner(k.x0, y + 4, z, "east");
            banner(k.x1, y + 5, z, "west");
        }
    }

    /** A platform across the back, stepped up in front, as wide as the turret doors leave. */
    private void dais(boolean high) {
        int za = k.rz0 + 3, zb = k.rz1 - 3;
        for (int z = za; z <= zb; z++) {
            for (int x = k.x1 - 2; x <= k.x1 + (k.t - 2); x++) if (m.air(x, y, z) && !m.air(x, y - 1, z) || m.get(x, y, z) != null && m.get(x, y, z).name.endsWith("_stairs")) {
                if (x > k.x1 && (Math.abs(z - k.ma) > 30)) continue;
                m.set(x, y, z, x == k.x1 - 2 ? s.floorAccent.block(b.seed, x, y, z, 0) : s.floorField.block(b.seed, x, y, z, 0));
            }
            if (m.air(k.x1 - 3, y, z)) b.trimStair(k.x1 - 3, y, z, "east", false);
        }
        for (int z = za; z <= zb; z++) for (int x = k.x1 - 2; x <= k.x1; x++) if (z == za || z == zb) b.trimStair(x, y, z, z == za ? "south" : "north", false);
        if (!high) return;
        int reach = Math.min(4, (zb - za) / 2 - 2);
        table(k.x1 - 1, k.ma - reach, k.mb + reach, 1, y + 1);
        for (int z = k.ma; z <= k.mb; z++) {
            b.put(k.x1, y + 1, z, s.timberStairs, "facing", "east", "half", "bottom");
        }
    }

    /** The lord's chamber before, the chapel behind with its altar in the window. */
    private void solar() {
        int x = k.x0 + (fx - k.x0) / 2, zn = k.rz0 + 1;
        // The bed, its head to the north under a half tester.
        for (int i = 0; i < 2; i++) {
            bed(x + i, k.ma - 5, "north");
            b.put(x + i, y, k.ma - 7, s.timber);
            b.put(x + i, y + 1, k.ma - 7, s.timber);
            b.put(x + i, y + 2, k.ma - 7, s.timber);
            b.put(x + i, y + 3, k.ma - 7, s.timberSlab, "type", "bottom");
            b.put(x + i, y + 3, k.ma - 6, s.timberSlab, "type", "bottom");
        }
        b.stand(x - 1, y, k.ma - 6, "minecraft:chest", "facing", "south");
        b.stand(x + 2, y, k.ma - 6, s.timber);
        b.put(x + 2, y + 1, k.ma - 6, "minecraft:candle", "candles", "2", "lit", "true");
        table(x, k.mb + 4, k.mb + 5, 0, y);
        for (int z = k.mb + 3; z <= k.mb + 6; z++) if (b.stand(fx, y, z, "minecraft:bookshelf")) b.put(fx, y + 1, z, "minecraft:bookshelf");
        b.stand(k.x0, y, k.mb + 3, "minecraft:lectern", "facing", "east");
        rug(x - 2, x + 3, k.ma - 3, k.mb + 3);
        // Chapel: the altar stands in the recess of the east window.
        for (int z = k.ma - 1; z <= k.mb + 1; z++) {
            int ax = k.x1 + 1;
            if (!m.air(ax, y, z)) continue;
            m.set(ax, y, z, s.sanctuary.block(b.seed, ax, y, z, 0));
            if (z == k.ma - 1 || z == k.mb + 1) m.set(ax, y + 1, z, "minecraft:candle", "candles", "3", "lit", "true");
            m.set(k.x1, y - 1, z, s.sanctuary.block(b.seed, ax, y, z, 0));
            b.trimSlab(k.x1, y, z, false);
        }
        for (int row = k.x1 - 5; row <= k.x1 - 2; row += 2) if (row > bx) for (int off = 2; off <= 4; off++)
            for (int z : new int[]{k.ma - off, k.mb + off}) b.stand(row, y, z, s.timberStairs, "facing", "west", "half", "bottom");
        for (int z : new int[]{k.ma - 3, k.mb + 3}) banner(k.x1, y + 3, z, "west");
    }

    private void armoury() {
        for (int i = 2; i <= 8; i++) {
            rack(k.x0, k.ma - i, "west");
            rack(k.x0, k.mb + i, "west");
            rack(k.x1, k.ma - i, "east");
            rack(k.x1, k.mb + i, "east");
        }
        int x = k.x0 + (fx - k.x0) / 2;
        b.stand(x, y, k.ma - 4, "minecraft:anvil", "facing", "north");
        b.stand(x + 1, y, k.ma - 4, "minecraft:smithing_table");
        b.stand(x - 1, y, k.ma - 5, "minecraft:grindstone", "facing", "west", "face", "floor");
        b.stand(x + 1, y, k.ma - 6, "minecraft:cauldron");
        for (int i = 0; i < 3; i++) for (int j = 0; j < 2; j++) stack(x + j, k.mb + 4 + i);
        for (int i = 3; i <= 7; i++) for (int side : new int[]{-1, 1}) if (i != 5) stack((bx + k.x1) / 2, side > 0 ? k.mb + i : k.ma - i);
        for (int i : new int[]{3, 7}) for (int side : new int[]{-1, 1}) {
            banner(fx, y + 3, side > 0 ? k.mb + i : k.ma - i, "west");
            banner(bx, y + 3, side > 0 ? k.mb + i : k.ma - i, "east");
        }
    }

    /** Presses in rows that one can only see along. */
    private void library() {
        for (int[] room : new int[][]{{k.x0, fx}, {bx, k.x1}}) for (int x = room[0] + 2; x < room[1]; x += 3)
            for (int off = 3; off <= Math.min(7, k.rz1 - k.mb - 2); off++) for (int z : new int[]{k.ma - off, k.mb + off})
                for (int dy = 0; dy < Math.min(3, q.tall() - 3); dy++) if (!b.put(x, y + dy, z, "minecraft:bookshelf")) break;
        for (int z : new int[]{k.ma - 2, k.mb + 2}) for (int x : new int[]{k.x0 + 1, k.x1 - 1}) b.stand(x, y, z, "minecraft:lectern", "facing", z < k.ma ? "south" : "north");
        rug(k.x0, k.x1, k.ma, k.mb);
    }

    /** Small rooms off a middle passage, boarded apart. */
    private void chambers() {
        int high = Math.min(3, q.tall() - 2), line = 3, reach = k.rz1 - k.mb;
        for (int side : new int[]{-1, 1}) {
            int z = side > 0 ? k.mb + line : k.ma - line;
            for (int[] room : new int[][]{{k.x0, fx}, {bx, k.x1}}) {
                int mid = (room[0] + room[1]) / 2, wide = reach > 6 ? 2 : 1;
                // No boards where either post of the doorway would stand in a way.
                if (!b.free(mid - 1, y, z) || !b.free(mid + wide, y, z)) continue;
                for (int x = room[0]; x <= room[1]; x++) for (int dy = 0; dy < high; dy++)
                    if (x < mid || x >= mid + wide) b.put(x, y + dy, z, x == mid - 1 || x == mid + wide ? s.timberLog : s.timber);
                if (high > 2) for (int x = mid; x < mid + wide; x++) b.put(x, y + 2, z, s.timber);
            }
            for (int[] room : new int[][]{{k.x0, fx}, {bx, k.x1}}) {
                int c = room[0] == k.x0 ? fx : bx, z2 = z + side * 2;
                bed(c, z2, side > 0 ? "south" : "north");
                b.stand(c, y, z2 - side, "minecraft:chest", "facing", c == fx ? "west" : "east");
                int d = room[0] == k.x0 ? k.x0 : k.x1;
                b.stand(d, y, z2 - side, s.timberStairs, "facing", d == k.x0 ? "west" : "east", "half", "bottom");
                if (b.stand(d, y, z2, s.timber)) b.put(d, y + 1, z2, "minecraft:candle", "candles", "2", "lit", "true");
            }
        }
    }

    private void kitchen() {
        int x = k.x0 + (fx - k.x0) / 2;
        for (int i = 3; i <= 6; i++) {
            b.stand(x, y, k.ma - i, i % 2 == 0 ? "minecraft:smoker" : s.timber);
            b.stand(x + 1, y, k.ma - i, s.timberSlab, "type", "top");
        }
        table(x, k.mb + 3, k.mb + 5, 0, y);
        b.stand(k.x0, y, k.mb + 3, "minecraft:cauldron");
        b.stand(k.x0, y, k.mb + 4, "minecraft:cauldron");
        for (int z = k.rz0; z <= k.rz1; z++) {
            if (Math.abs(z - k.ma) < 3) continue;
            if (roll("larder", 0, z) < 0.8) stack(k.x1, z);
            if (roll("larder", 1, z) < 0.5) stack((bx + k.x1) / 2, z);
        }
    }

    /** The great chamber: benches round the walls and the lord's seat on a dais. */
    private void council() {
        dais(false);
        for (int z = k.ma; z <= k.mb; z++) {
            b.put(k.x1, y + 1, z, s.timberStairs, "facing", "east", "half", "bottom");
            banner(k.x1, y + 4, z, "west");
        }
        for (int side : new int[]{-1, 1}) {
            int near = side > 0 ? k.mb + 3 : k.ma - 3, far = near + side * Math.max(1, Math.min(4, k.rz1 - k.mb - 6));
            table(k.x0 + (fx - k.x0) / 2, Math.min(near, far), Math.max(near, far), side, y);
            for (int i = 3; i <= 6; i++) b.stand(bx, y, side > 0 ? k.mb + i : k.ma - i, s.timberStairs, "facing", "west", "half", "bottom");
        }
        rug(k.x0, k.x1 - 4, k.ma, k.mb);
    }

    private void stores() {
        for (int[] room : new int[][]{{k.x0, fx}, {bx, k.x1}}) for (int x = room[0]; x <= room[1]; x++) for (int off = 3; off <= k.rz1 - k.mb; off++) {
            if (Math.floorMod(off, 4) > 1 || Math.floorMod(x - room[0], 5) == 3) continue;
            for (int z : new int[]{k.ma - off, k.mb + off}) if (roll("heap", x, z) < 0.75) stack(x, z);
        }
    }

    /** Bunks along the walls, a long table, and barrels and arms to fall back behind. */
    private void garrison() {
        for (int off = 3; off <= k.rz1 - k.mb - 2; off += 2) for (int side : new int[]{-1, 1}) {
            int z = side > 0 ? k.mb + off : k.ma - off;
            bed(k.x0 + 1, z, "west");
            bed(k.x1 - 1, z, "east");
            b.stand(k.x0, y, z + side, "minecraft:chest", "facing", "east");
            rack(k.x1, z + side, "east");
        }
        for (int side : new int[]{-1, 1}) {
            int near = side > 0 ? k.mb + 3 : k.ma - 3, far = near + side * Math.max(1, Math.min(4, k.rz1 - k.mb - 6));
            if (k.sa >= 0 || k.w >= 19) table(fx - 1, Math.min(near, far), Math.max(near, far), 0, y);
            for (int i = 0; i < 3; i++) stack(bx + 2, near + side * i);
        }
    }

    /** A use for every turret chamber: a store, a seat at the loop, a garderobe, a shrine. */
    private void chambersInTurrets() {
        for (boolean east : new boolean[]{false, true}) for (boolean south : new boolean[]{false, true}) {
            if (b.p.get(Params.ACCESS).stairs() && east != south) continue;
            int[] c = k.corner(east, south);
            for (int i = 0; i + 1 < k.floors.size(); i++) {
                y = k.floors.get(i);
                int top = k.floors.get(i + 1);
                b.lamp(c[0], y, c[1], top, 0);
                if (!b.p.bool(Params.FURNISHINGS)) continue;
                int r = k.r - 1, x = c[0] - r * c[2], z = c[1] - r * c[3];
                switch ((int) (roll("turret", c[0], c[1]) * 4)) {
                    case 0 -> {
                        barrel(x, z, 2);
                        b.stand(x + c[2], y, z, "minecraft:chest", "facing", c[3] > 0 ? "south" : "north");
                        if (r > 1) barrel(x, z + c[3], 1);
                    }
                    case 1 -> {
                        b.stand(x, y, z, s.timberStairs, "facing", east ? "east" : "west", "half", "bottom");
                        if (b.stand(x, y, c[1] + c[3] * r, s.timber)) b.put(x, y + 1, c[1] + c[3] * r, "minecraft:candle", "candles", "2", "lit", "true");
                    }
                    case 2 -> {
                        for (int j = 0; j <= r - 1; j++) b.stand(x, y, z + j * c[3], s.timber);
                        b.stand(x, y + 1, z, s.timberTrapdoor, "facing", east ? "west" : "east", "open", "false", "half", "bottom");
                    }
                    default -> {
                        if (b.stand(x, y, z, s.trim.block(b.seed, x, y, z, 0))) b.put(x, y + 1, z, "minecraft:candle", "candles", "4", "lit", "true");
                        banner(x + c[2], y + 2, z, c[3] > 0 ? "south" : "north");
                    }
                }
            }
            y = k.h;
        }
    }
}
