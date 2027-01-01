package io.github.tjhgibbs.capella.core.small;

import io.github.tjhgibbs.capella.core.params.Params;

import java.util.ArrayList;
import java.util.List;

/**
 * A gate tower astride a bridge, after the Pont Valentré at Cahors: the road runs through it under a guarded arch, rooms
 * are stacked over the arch and, in a tall enough pier, one lies under the road. {@link GothicBridge} winds a stair turret
 * up either flank, so every floor has two ways in. Built level, in the bridge's frame, before the bridge is turned.
 */
final class BridgeTower {
    private final GothicBridge b;
    private final Mason m;
    private final Style s;
    private final boolean square, furnished;
    /** Along the road a..c, across it za..zb: one block of wall outside each parapet line. */
    private final int a, c, za, zb, n, road;
    /** Walking levels over the road, lowest first; the last is the fighting top. */
    private final int[] floors;
    /** The room in the pier, or the road where there is none. */
    private final int cellar;

    BridgeTower(GothicBridge b, Mason level, int from, int to, int n, boolean square) {
        this.b = b;
        m = level;
        s = b.s;
        a = from;
        c = to;
        za = b.z0 - 1;
        zb = b.z1 + 1;
        this.n = n;
        this.square = square;
        furnished = b.p.bool(Params.FURNISHINGS);
        road = b.deckBase(middle());
        floors = b.h >= 10 && b.w >= 7 ? new int[]{road + 7, road + 13, road + 19} : new int[]{road + 7, road + 13};
        boolean galleries = b.tiers.stream().anyMatch(t -> t.gallery);
        cellar = b.h >= 11 && c - a >= 8 && !galleries ? road - 7 : road;
    }

    int middle() { return (a + c) / 2; }

    /** Where the stairs open, lowest first; {@code walks} are the bridge's own. */
    List<GothicBridge.Landing> landings(List<GothicBridge.Landing> walks) {
        List<GothicBridge.Landing> out = new ArrayList<>();
        if (cellar < road) out.add(new GothicBridge.Landing(cellar, false));
        out.addAll(walks);
        for (int f : floors) out.add(new GothicBridge.Landing(f, false));
        return out;
    }

    private void stone(int x, int y, int z, boolean trim) {
        m.set(x, y, z, (trim ? s.trim : b.wall).block(b.seed, x, y, z, 0));
    }

    /** Twice the distance from the middle of the road. */
    private int off(int z) { return Math.abs(2 * z - b.z0 - b.z1); }

    private int top() { return floors[floors.length - 1]; }

    void raise() {
        walls();
        gate();
        for (int i = 0; i < floors.length - 1; i++) floor(floors[i]);
        loops();
        head();
        if (cellar < road) cellar();
        lamps();
        if (furnished) for (int i = 0; i < floors.length - 1; i++) furnish(i);
    }

    private void walls() {
        for (int x = a; x <= c; x++) for (int z = za; z <= zb; z++) {
            boolean edge = x == a || x == c || z == za || z == zb, corner = (x == a || x == c) && (z == za || z == zb);
            int foot = b.deckBase(x);
            for (int y = foot; y < top(); y++) {
                // Two thick beside and across the road, one above.
                boolean thick = y < floors[0] - 1 && (z <= b.z0 || z >= b.z1 || x == a + 1 || x == c - 1);
                if (edge || thick) stone(x, y, z, corner);
                else if (y > foot || z <= b.z0 || z >= b.z1) m.clear(x, y, z);
            }
            if (z == za || z == zb) stone(x, foot - 1, z, true);
        }
        // Each floor shows outside as a dressed string.
        for (int f : floors) for (int x = a; x <= c; x++) for (int z = za; z <= zb; z++) {
            if (x == a || x == c || z == za || z == zb) stone(x, f - 1, z, true);
        }
        for (int z = za; z <= zb; z++) for (int end : new int[]{-1, 1}) {
            int x = end < 0 ? a - 1 : c + 1, y = floors[0] - 1;
            m.stairs(x, y, z, s.trim.stairs(b.seed, x, y, z, 0), end < 0 ? "east" : "west", true);
        }
    }

    /** Height of the gate's opening over the road at a place across it, 0 where it is wall. */
    private int opening(int z) {
        int half = Math.min(b.w - 2, b.w % 2 == 0 ? 6 : 5), d = half - 1 - off(z);
        return d < 0 ? 0 : Math.min(6, 4 + d / 2);
    }

    private void gate() {
        for (int x : new int[]{a, a + 1, c - 1, c}) for (int z = za; z <= zb; z++) {
            int open = opening(z), foot = b.deckBase(x);
            boolean odd = Math.floorMod(b.halfRise(x), 2) == 1;
            for (int y = foot; y < road + open; y++) {
                if (odd && y == foot) m.slab(x, y, z, s.plinth.slab(b.seed, x, y, z, 0), false);
                else m.clear(x, y, z);
            }
            // Dressed jambs and a pointed head.
            for (int y = foot; y < floors[0] - 1; y++) {
                boolean by = opening(z - 1) > 0 && y <= road + opening(z - 1) || opening(z + 1) > 0 && y <= road + opening(z + 1) || open > 0;
                if (by && y >= road + open && (x == a || x == c)) stone(x, y, z, true);
            }
            // The portcullis, drawn up into the head of the arch.
            if ((x == a + 1 || x == c - 1) && open > 4) for (int y = road + 4; y < road + open; y++) m.set(x, y, z, "minecraft:iron_bars");
        }
    }

    private void floor(int f) {
        for (int x = a + 1; x < c; x++) for (int z = b.z0; z <= b.z1; z++) m.set(x, f - 1, z, s.timber);
        if (f != floors[0]) {
            for (int x = a + 2; x < c - 1; x += 2) for (int z = b.z0; z <= b.z1; z++) m.set(x, f - 2, z, s.timberLog, "axis", "z");
            return;
        }
        for (int x = a + 2; x < c - 1; x += 2) for (int z = b.z0 + 1; z < b.z1; z++) m.set(x, f - 2, z, s.timberLog, "axis", "z");
        // Grates over the road, for what the room above has to give.
        if (c - a >= 6) for (int x : new int[]{middle() - 1, middle() + 1}) for (int z = b.z0; z <= b.z1; z++) {
            if (off(z) <= 1) m.set(x, f - 1, z, "minecraft:iron_trapdoor", "facing", "north", "half", "top", "open", "false");
        }
    }

    private void loops() {
        int at = Math.min(b.w - 3, 5);
        for (int i = 0; i < floors.length - 1; i++) for (int x : new int[]{a, c}) for (int z = b.z0; z <= b.z1; z++) {
            int f = floors[i];
            boolean loop = Math.abs(off(z) - at) <= (b.w % 2 == at % 2 ? 1 : 0) && off(z) % 2 == (b.w + 1) % 2 && Math.abs(off(z) - at) == (b.w % 2 == at % 2 ? 1 : 0) && off(z) >= at;
            // The upper room looks out over the road through a pair of lights under one head.
            boolean light = i == floors.length - 2 && off(z) <= (b.w % 2 == 0 ? 1 : 2) && off(z) > 0;
            if (!loop && !light) {
                boolean frame = i == floors.length - 2 && off(z) <= 4;
                if (frame) for (int y = f; y <= f + 3; y++) stone(x, y, z, true);
                continue;
            }
            stone(x, f, z, true);
            for (int y = f + 1; y <= f + 2; y++) m.clear(x, y, z);
            stone(x, f + 3, z, true);
        }
    }

    /** The fighting top: stone floor, battlements, and over each gate a gallery carried out on corbels with drops between them. */
    private void head() {
        int f = top();
        for (int x = a + 1; x < c; x++) for (int z = b.z0; z <= b.z1; z++) {
            m.set(x, f - 1, z, s.plinth.block(b.seed, x, f - 1, z, 0));
            if (x % 2 == 0 && x < c - 1 && x > a + 1) m.set(x, f - 2, z, s.timberLog, "axis", "z");
        }
        for (int end : new int[]{-1, 1}) {
            int face = end < 0 ? a : c, x1 = face + end, x2 = face + 2 * end;
            String in = end < 0 ? "east" : "west";
            for (int z = za; z <= zb; z++) {
                boolean drop = square && off(z) % 4 == (b.w % 2 == 0 ? 1 : 2) && z > za && z < zb;
                stone(x2, f - 1, z, true);
                if (drop) {
                    m.set(x1, f - 1, z, s.timberTrapdoor, "facing", in, "half", "top", "open", "false");
                } else {
                    stone(x1, f - 1, z, true);
                    stone(x1, f - 2, z, true);
                    m.stairs(x1, f - 3, z, s.trim.stairs(b.seed, x1, f - 3, z, 0), in, true);
                    m.stairs(x2, f - 2, z, s.trim.stairs(b.seed, x2, f - 2, z, 0), in, true);
                }
                merlon(x2, f, z, Math.min(z - za, zb - z));
            }
            for (int z : new int[]{za, zb}) merlon(x1, f, z, 0);
        }
        for (int x = a; x <= c; x++) for (int z : new int[]{za, zb}) merlon(x, f, z, 2 + Math.min(x - a, c - x));
    }

    /** Two up, one down, counted in from the corner. */
    private void merlon(int x, int y, int z, int from) {
        stone(x, y, z, false);
        if (from % 3 == 2) return;
        stone(x, y + 1, z, false);
        m.slab(x, y + 2, z, s.trim.slab(b.seed, x, y + 2, z, 0), false);
    }

    /** The room in the pier, under the road: cells in one tower and stores in the next. */
    private void cellar() {
        int f = cellar, x0 = a + 2, x1 = c - 2;
        for (int x = x0; x <= x1; x++) for (int z = b.z0 + 1; z < b.z1; z++) {
            m.set(x, f - 1, z, s.plinth.block(b.seed, x, f - 1, z, 0));
            for (int y = f; y <= f + 4; y++) m.clear(x, y, z);
            if (b.w >= 7 && (z == b.z0 + 1 || z == b.z1 - 1)) m.stairs(x, f + 4, z, s.trim.stairs(b.seed, x, f + 4, z, 0), z == b.z0 + 1 ? "north" : "south", true);
        }
        int mid = middle(), zc = b.z0 + b.w / 2;
        m.set(mid, f + 4, zc, "minecraft:lantern", "hanging", "true");
        if (!furnished || b.w < 7) return;
        if (n % 2 == 0) {
            // A barred cell across the far end, its gate left open.
            for (int z = b.z0 + 1; z < b.z1; z++) for (int y = f; y <= f + 4; y++) {
                if (off(z) <= 2 && y <= f + 2) continue;
                if (m.air(x1 - 1, y, z)) m.set(x1 - 1, y, z, "minecraft:iron_bars");
            }
            m.slab(x1, f, b.z0 + 1, s.timberSlab, false);
            m.slab(x1, f, b.z0 + 2, s.timberSlab, false);
            m.set(x1, f, b.z1 - 1, "minecraft:cauldron");
            m.set(x0, f, b.z0 + 1, "minecraft:barrel", "facing", "up");
            m.set(x0, f, b.z1 - 1, "minecraft:crafting_table");
            m.set(x0, f + 1, b.z1 - 1, "minecraft:candle", "candles", "2", "lit", "true");
        } else {
            for (int z = b.z0 + 1; z < b.z1; z++) {
                if (off(z) <= 2) continue;
                m.set(x0, f, z, "minecraft:barrel", "facing", "east");
                m.set(x1, f, z, "minecraft:barrel", "facing", "west");
                if (off(z) > 4) for (int x : new int[]{x0, x1}) m.set(x, f + 1, z, "minecraft:barrel", "facing", x == x0 ? "east" : "west");
            }
            for (int x : new int[]{x0, x1}) m.set(x, f, zc, s.lining);
        }
    }

    private void lamps() {
        int zc = b.z0 + b.w / 2;
        // Under a beam, clear of the grates and of the road's middle.
        for (int i = 0; i < floors.length - 1; i++) {
            int y = floors[i + 1] - 2, x = (a + 2) + 2 * ((middle() - a - 2) / 2);
            if (i + 1 == floors.length - 1) { while (x % 2 != 0 || x <= a + 1) x++; }
            m.set(x, y - 1, zc, "minecraft:iron_chain", "axis", "y");
            m.set(x, y - 2, zc, "minecraft:lantern", "hanging", "true");
        }
        m.set(a + 2 + 2 * ((middle() - a - 2) / 2), floors[0] - 3, zc, "minecraft:lantern", "hanging", "true");
        for (int x : new int[]{a - 2, c + 2}) for (int z : new int[]{za, zb}) {
            m.set(x, top() + 2, z, "minecraft:lantern", "hanging", "false");
            stone(x, top() + 1, z, false);
        }
    }

    // ---- Rooms ---------------------------------------------------------------------------------

    private void furnish(int i) {
        int f = floors[i], x0 = a + 1, x1 = c - 1, z0 = b.z0, z1 = b.z1, mid = middle();
        boolean roomy = b.w >= 7 && c - a >= 8;
        if (!roomy) {
            m.set(x0, f, z0, "minecraft:barrel", "facing", "up");
            m.set(x1, f, z1, "minecraft:barrel", "facing", "up");
            return;
        }
        switch (i + 2 * (n % 2)) {
            case 0 -> {
                // The winding room: a drum between two posts for each portcullis.
                for (int x : new int[]{x0 + 1, x1 - 1}) for (int z = z0; z <= z1; z++) {
                    if (off(z) > 4) continue;
                    if (off(z) > 2) for (int y = f; y <= f + 1; y++) m.set(x, y, z, s.timberLog, "axis", "y");
                    else {
                        m.set(x, f + 1, z, s.timberLog, "axis", "z");
                        m.set(x, f, z, "minecraft:iron_chain", "axis", "y");
                    }
                }
                corner(x0, f, z0, "minecraft:barrel", 2);
                corner(x1, f, z1, "minecraft:barrel", 1);
                // Stones to drop, heaped within reach of the grates.
                for (int z : new int[]{z0, z1}) m.set(mid, f, z, "minecraft:cobblestone");
            }
            case 1 -> {
                // The armoury.
                m.set(x0, f, z0, "minecraft:smithing_table");
                m.set(x0 + 1, f, z0, "minecraft:grindstone", "face", "floor", "facing", "south");
                m.set(x1, f, z0, "minecraft:fletching_table");
                m.set(x1 - 1, f, z0, "minecraft:barrel", "facing", "up");
                corner(x0, f, z1, "minecraft:chest", 1);
                corner(x1, f, z1, "minecraft:barrel", 2);
                table(mid, f);
            }
            case 2 -> {
                // Where the watch eats.
                table(mid, f);
                for (int z = z0; z <= z1; z++) if (off(z) == (b.w % 2 == 0 ? 3 : 4)) {
                    m.stairs(mid - 1, f, z, s.timberStairs, "west", false);
                    m.stairs(mid + 1, f, z, s.timberStairs, "east", false);
                }
                corner(x0, f, z0, "minecraft:smoker", 1);
                m.set(x0 + 1, f, z0, "minecraft:cauldron");
                corner(x1, f, z0, "minecraft:barrel", 2);
                corner(x0, f, z1, "minecraft:barrel", 1);
                m.set(x1, f, z1, "minecraft:bookshelf");
            }
            default -> {
                // Where it sleeps: beds heads to the wall, clear of the lights and the stair doors.
                for (int x : new int[]{x0, x1}) for (int z : new int[]{z0, z1}) {
                    boolean north = z == z0;
                    if (square) {
                        m.set(x, f, z, "minecraft:red_bed", "part", "head", "facing", north ? "north" : "south");
                        m.set(x, f, north ? z + 1 : z - 1, "minecraft:red_bed", "part", "foot", "facing", north ? "north" : "south");
                    } else {
                        m.slab(x, f, z, s.timberSlab, false);
                        m.slab(x, f, north ? z + 1 : z - 1, s.timberSlab, false);
                    }
                }
                for (int z : new int[]{z0, z1}) m.set(x1 - 1, f, z, "minecraft:chest", "facing", z == z0 ? "south" : "north");
                table(mid, f);
            }
        }
    }

    private void corner(int x, int y, int z, String block, int high) {
        for (int i = 0; i < high; i++) {
            if (block.endsWith("barrel")) m.set(x, y + i, z, block, "facing", "up");
            else m.set(x, y + i, z, block, "facing", z == b.z0 ? "south" : "north");
        }
    }

    private void table(int x, int y) {
        for (int z = b.z0; z <= b.z1; z++) if (off(z) <= 2) m.slab(x, y, z, s.timberSlab, true);
        m.set(x, y + 1, b.z0 + b.w / 2, "minecraft:candle", "candles", "3", "lit", "true");
    }
}
