package io.github.tjhgibbs.capella.core.small;

import io.github.tjhgibbs.capella.core.params.BuildingParams;

import java.util.List;

/**
 * The working buildings along a slip. Each is drawn in its own frame, x along its front, the front at z = 0 facing south
 * and the back at z = 1 - depth, its floor at y = 0, and is then turned to face the ship from whichever side it stands on.
 */
final class Workshops extends Yard {
    /** Lowest eaves. */
    private static final int EAVES = 4;
    private final int len, dep;

    private Workshops(BuildingParams p, int len, int dep) {
        super(p, new Mason(p.seed() + len));
        this.len = len;
        this.dep = dep;
    }

    @Override
    void build() {
        throw new UnsupportedOperationException("Drawn one at a time");
    }

    /** Sets shops out along both walls. */
    record Plan(Slipway yard, List<int[]> pits) {
        void lay(List<Runnable> out) {
            int end = Math.min(yard.l - 9, yard.l * 3 / 4 - 1), d = yard.shopDepth;
            int x = 2;
            for (int i = 0; x + 8 <= end; i++) {
                int kind = i % 4, len = Math.min(end - x, kind == 0 ? 11 : kind == 1 ? 14 : kind == 2 ? 9 : 12);
                if (len < 8) break;
                place(out, kind, x, len, d, -1);
                x += len + 2;
            }
            x = 2;
            for (int i = 0; x + 8 <= end; i++) {
                int kind = i % 4 == 0 ? 4 : i % 4 == 1 ? 5 : i % 4 == 2 ? 6 : 2;
                int len = Math.min(end - x, kind == 4 ? (yard.l >= 90 ? 25 : 17) : kind == 5 ? 9 : 13);
                if (len < 8 || kind == 4 && len < 11) break;
                place(out, kind, x, len, d, 1);
                x += len + 2;
            }
        }

        private void place(List<Runnable> out, int kind, int x, int len, int d, int side) {
            if (kind == 1) {
                // The pit lies along the shed, its steps at the landward end on both sides once turned.
                int z0 = -yard.shopFront - d / 2, a = x + 3;
                pits.add(new int[]{a, x + len - 3, side < 0 ? z0 : -z0 - 1, side < 0 ? z0 + 1 : -z0});
            }
            out.add(() -> {
                Workshops s = new Workshops(yard.p, len, d);
                int gallery = 0;
                switch (kind) {
                    case 0 -> s.smithy();
                    case 1 -> s.sawpit();
                    case 2 -> s.timberShed();
                    case 3 -> s.ropeStore();
                    case 4 -> gallery = s.mouldLoft(yard);
                    case 5 -> s.foreman(yard.shopFront - yard.post > 2);
                    default -> s.plankShed();
                }
                int front = side * yard.shopFront;
                yard.stamp(s.m, side < 0 ? x : x + len - 1, yard.q, front, side < 0 ? 0 : 2);
                if (gallery > 0) bridges(x, len, side, yard.q + gallery);
            });
        }

        /** Gangways from the mould loft's doors to the staging. */
        private void bridges(int x, int len, int side, int y) {
            for (int bx : new int[]{x + 3, x + len - 5}) {
                if (bx <= yard.head || bx + 2 >= yard.stern - 2) continue;
                for (int o = yard.post; o < yard.shopFront; o++) for (int i = -1; i <= 2; i++) {
                    boolean rail = i < 0 || i > 1;
                    int z = side * o;
                    if (rail) {
                        yard.log(bx + i, y - 1, z, "z");
                        yard.fence(bx + i, y, z);
                    } else {
                        if (yard.m.air(bx + i, y - 1, z)) yard.plank(bx + i, y - 1, z);
                        for (int v = 0; v < 3; v++) if (o == yard.post) yard.m.clear(bx + i, y + v, z);
                    }
                }
            }
        }
    }

    // ---- Frames -------------------------------------------------------------------------------

    /** Floor, stone back and ends, and posts along an open front. {@code eaves} is the height of the front plate. */
    private void shed(int eaves, boolean endWalls) {
        for (int x = 0; x < len; x++) for (int z = 1 - dep; z <= 0; z++) {
            boolean back = z == 1 - dep, end = x == 0 || x == len - 1;
            if (!back && !(end && endWalls)) continue;
            for (int y = 0; y < eaves; y++) {
                if (y == 0) plinth(x, y, z);
                else if (back && end && y % 2 == 0) trim(x, y, z);
                else stone(x, y, z);
            }
        }
        for (int x = 0; x < len; x++) {
            boolean post = x % postStep() == 0 && x < len - 2 || x == len - 1;
            if (post) for (int y = 0; y < eaves - 1; y++) {
                if (y == 0) trim(x, y, 0);
                else log(x, y, 0, "y");
            }
            log(x, eaves - 1, 0, "x");
            if (post) for (int d : new int[]{-1, 1}) if (x + d >= 0 && x + d < len && m.air(x + d, eaves - 2, 0)) m.stairs(x + d, eaves - 2, 0, s.timberStairs, d < 0 ? "east" : "west", true);
        }
        if (!endWalls) for (int x : new int[]{0, len - 1}) for (int z = 2 - dep; z < 0; z++) log(x, eaves - 1, z, "z");
    }

    private int postStep() {
        return len % 5 == 1 ? 5 : 4;
    }

    /** Deep shops get a ridge along the yard, shallow ones lean on the wall behind them. Returns the highest course. */
    private int cover(int eaves) {
        if (dep >= 7) {
            for (int x : new int[]{0, len - 1}) for (int z = 1 - dep; z <= 0; z++) for (int y = eaves; y < roofTop(z, 1 - dep, 0, eaves); y++) m.set(x, y, z, s.lining);
            int top = roof(-1, len, 1 - dep, 0, eaves);
            for (int x = 4; x < len - 2; x += 4) for (int z = 2 - dep; z < 0; z++) log(x, eaves - 1, z, "z");
            return top;
        }
        for (int x = -1; x <= len; x++) for (int z = 1; z >= 1 - dep; z--) {
            int y = eaves + (1 - z) / 2;
            boolean half = (1 - z) % 2 == 0;
            // Laid in half steps: a low shed under the staging must not climb into it.
            m.slab(x, y, z, s.roof.slab(seed, x, y, z, 0), !half);
            if (z < 1 && (x == 0 || x == len - 1 || z == 1 - dep)) for (int v = eaves; v < y; v++) m.set(x, v, z, s.lining);
        }
        return eaves + dep / 2;
    }

    private void lampUnder(int x, int eaves, int z) {
        lantern(x, eaves - 2, z);
    }

    // ---- Shops --------------------------------------------------------------------------------

    /** The forge: a hooded hearth on the back wall under a stone stack, an anvil on its block, water and tools by it. */
    void smithy() {
        shed(EAVES, true);
        int top = cover(EAVES), c = len / 2, b = 1 - dep, stack = top + 4;
        for (int x = c - 1; x <= c + 1; x++) for (int y = 0; y <= stack; y++) {
            boolean shaft = x == c;
            if (y > EAVES + 1 && !shaft) continue;
            if (y == EAVES + 1 && !shaft) trimStairs(x, y, b, x < c ? "east" : "west", false);
            else stone(x, y, b);
            // The breast stands a block into the room; its hearth is raised to working height.
            if (y > EAVES + 1) continue;
            if (y == 0) stone(x, y, b + 1);
            else if (y == 1) {
                if (shaft) m.set(x, y, b + 1, "minecraft:campfire", "lit", "true", "signal_fire", "false", "facing", "south");
                else trim(x, y, b + 1);
            } else if (y == 2) {
                if (!shaft) trimStairs(x, y, b + 1, x < c ? "west" : "east", true);
            } else stone(x, y, b + 1);
        }
        for (int d : new int[]{-1, 1}) trimWall(c, stack + 1, b);
        if (!furnish) return;
        m.set(c, 0, b + 3, "minecraft:anvil", "facing", "north");
        m.set(c - 3, 0, b + 1, "minecraft:cauldron");
        m.set(c + 3, 0, b + 1, "minecraft:grindstone", "face", "floor", "facing", "south");
        m.set(1, 0, b + 1, "minecraft:barrel", "facing", "up");
        m.set(1, 0, b + 2, "minecraft:barrel", "facing", "up");
        m.set(len - 2, 0, b + 1, "minecraft:smithing_table");
        if (dep >= 7) for (int x : new int[]{2, 3}) m.slab(x, 0, -2, s.timberSlab, true);
        if (dep >= 7) lampUnder(4, EAVES, b + 3);
    }

    /** A roof on posts over the pit, with a baulk across it ready for the saw. */
    void sawpit() {
        shed(EAVES, false);
        cover(EAVES);
        int z = -dep / 2;
        if (!furnish) return;
        for (int x : new int[]{6, len - 5}) for (int dz = -1; dz <= 2; dz++) if (x < len - 3) log(x, 0, z + dz, "z");
        for (int x = 5; x <= len - 4; x++) m.set(x, 1, z, hullLog, "axis", "x");
        Goods g = new Goods(this);
        for (int x = 1; x < len - 1; x++) if (x % 5 != 0) for (int y = 0; y < 2; y++) m.set(x, y, 2 - dep, hullLog, "axis", "x");
    }

    /** Baulks seasoning in the open, chocked between uprights. */
    void timberShed() {
        if (!furnish) return;
        Goods g = new Goods(this);
        int split = Math.min(-1, -dep / 2);
        for (int x = 0; x < len; x++) for (int z = 1 - dep; z <= 0; z++) m.set(x, -1, z, "minecraft:packed_mud");
        g.timber(1, len - 2, split + 1, -1, 0, 2, hullLog, "x");
        g.timber(1, len - 2, 2 - dep, split - 1, 0, 3, hullLog, "x");
        for (int x : new int[]{0, len - 1}) for (int y = 0; y < 3; y++) {
            log(x, y, 1 - dep, "y");
            log(x, y, 0, "y");
        }
    }

    /** Cordage and pitch: a closed store with a cart door. */
    void ropeStore() {
        shed(EAVES, true);
        cover(EAVES);
        for (int x = 1; x < len - 1; x++) for (int y = 0; y < EAVES - 1; y++) {
            if (Math.abs(x - len / 2) <= 1 || !m.air(x, y, 0) && !m.get(x, y, 0).name.endsWith("_stairs")) continue;
            if (y == 1 && (x == 2 || x == len - 3)) m.set(x, y, 0, "minecraft:glass_pane");
            else m.set(x, y, 0, s.lining);
        }
        for (int x = len / 2 - 1; x <= len / 2 + 1; x++) for (int y = 0; y < 3; y++) m.clear(x, y, 0);
        if (!furnish) return;
        Goods g = new Goods(this);
        for (int x = 1; x < len - 1; x++) {
            if (x % 3 != 0) m.set(x, 0, 2 - dep, "minecraft:barrel", "facing", "up");
            if (x % 3 == 1) m.set(x, 1, 2 - dep, "minecraft:barrel", "facing", "up");
        }
        for (int x = 1; x < len - 1; x += 2) if (Math.abs(x - len / 2) > 1) g.coil(x, -1, 0);
        for (int x : new int[]{1, len - 2}) for (int x2 = 0; x2 < 1; x2++) m.set(x, 0, 3 - dep, "minecraft:packed_mud");
    }

    /** Planks stood in racks and laid in piles to season under a long open roof. */
    void plankShed() {
        shed(EAVES, false);
        cover(EAVES);
        if (!furnish) return;
        for (int x = 1; x < len - 1; x++) {
            boolean upright = x % 4 == 0;
            for (int z = 2 - dep; z <= Math.min(-3, 3 - dep); z++) for (int y = 0; y < 3; y++) {
                if (upright) log(x, y, z, "y");
                else if (y < 2 || x % 4 == 2) m.set(x, y, z, y == 1 ? s.lining : hull);
            }
        }
    }

    /** The master's office: a snug boarded house with a desk in the window and a bed behind. */
    void foreman(boolean shutters) {
        shed(EAVES, true);
        int door = len - 3;
        cover(EAVES);
        for (int x = 1; x < len - 1; x++) for (int y = 0; y < EAVES - 1; y++) {
            boolean post = x == 1 || x == door - 1 || x == door + 1;
            if (post) log(x, y, 0, "y");
            else if (x != door) m.set(x, y, 0, y > 0 && x >= 2 && x <= 4 ? "minecraft:glass_pane" : s.lining);
            else if (y == 2) m.set(x, y, 0, s.lining);
        }
        m.set(door, 0, 0, s.door, "facing", "north", "half", "lower", "hinge", "left", "open", "false");
        m.set(door, 1, 0, s.door, "facing", "north", "half", "upper", "hinge", "left", "open", "false");
        // On a walk one step wide they would shut the way in under the staging.
        if (shutters) for (int x = 1; x <= 5 && x < door; x++) m.set(x, 0, 1, s.timberTrapdoor, "facing", "south", "open", "true", "half", "bottom");
        if (!furnish) return;
        int b = 2 - dep;
        for (int x = 2; x <= 4; x++) m.slab(x, 0, -1, s.timberSlab, true);
        m.set(3, 1, -1, "minecraft:candle", "candles", "3", "lit", "true");
        m.set(1, 0, b, "minecraft:cartography_table");
        for (int x = 2; x <= 3; x++) for (int y = 0; y < 2; y++) m.set(x, y, b, "minecraft:bookshelf");
        m.set(len - 2, 0, b, bed(), "part", "head", "facing", "east");
        m.set(len - 3, 0, b, bed(), "part", "foot", "facing", "east");
        m.set(len - 2, 0, b + 1, "minecraft:chest", "facing", "west");
        if (dep >= 7) lampUnder(4, EAVES, -dep / 2);
    }

    private String bed() {
        return s.carpet.replace("_carpet", "_bed");
    }

    /**
     * The mould loft: a long clear floor where the ship's lines are drawn full size, over an arcade open to the yard. Its
     * floor is at a level of the staging, and doors open on to gangways. Returns that level.
     */
    int mouldLoft(Slipway yard) {
        int f = 0;
        for (int y : yard.level) if (f == 0 && y - q >= 4) f = y - q;
        boolean joined = f > 0;
        if (!joined) f = 5;
        int eaves = f + 4, step = 4;
        for (int x = 0; x < len; x++) for (int z = 1 - dep; z <= 0; z++) {
            boolean back = z == 1 - dep, end = x == 0 || x == len - 1, front = z == 0;
            if (back || end || front) for (int y = 0; y < eaves; y++) {
                boolean post = (front || back) && (x % step == 0 || end) || end && (front || back || z == -dep / 2);
                if (y < f - 1) {
                    if (y == 0) plinth(x, y, z);
                    else stone(x, y, z);
                } else if (y == f - 1) trim(x, y, z);
                else if (post) log(x, y, z, "y");
                else if (y == eaves - 1) log(x, y, z, end ? "z" : "x");
                else m.set(x, y, z, s.lining);
            }
            else {
                // Curves struck across the boards: the ship's own lines.
                double t = x / (len - 1.0), w = (dep - 3) * (1 - Math.pow(2 * t - 1, 2));
                boolean line = Math.abs(z + 1 + w) < 0.6 || Math.abs(z + 1 + w * 0.5) < 0.6;
                if (x % step == 0) log(x, f - 1, z, "z");
                else m.set(x, f - 1, z, line ? "minecraft:" + (s.timber.contains("birch") ? "oak" : "birch") + "_planks" : s.timber);
            }
        }
        Face front = new Face(true, 0, 1), back = new Face(true, 1 - dep, -1);
        for (int x = 0; x + step < len; x += step) {
            int mid = x + step / 2;
            front.arch(mid, 1, 0, Math.max(2, f - 4), 1, 0, 0);
            for (int y = f + 1; y <= f + 2; y++) {
                back.set(mid, y, 0, "minecraft:glass_pane");
                for (int d = -1; d <= 1; d++) front.set(mid + d, y, 0, "minecraft:glass_pane");
            }
        }
        cover(eaves);
        // Up from the arcade at one end, against the back wall.
        int room = Math.min(2, dep - 4);
        flight(2, 0, 2 - dep, "east", f, room, s.timberStairs);
        for (int k = Math.max(0, f - 3); k < f; k++) if (m.air(2 + k, f, 2 - dep + room) && !m.air(2 + k, f - 1, 2 - dep + room)) fence(2 + k, f, 2 - dep + room);
        // Doors, as seen from the yard on the far side of the turn.
        if (joined) for (int bx : new int[]{len - 1 - 3 - 1, 4}) for (int i = 0; i < 2; i++) {
            for (int y = f; y < f + 3; y++) m.clear(bx + i - (bx == 4 ? 1 : 0), y, 0);
        }
        if (furnish) {
            Goods g = new Goods(this);
            for (int x = len - 6; x < len - 2; x++) m.slab(x, f, 2 - dep, s.timberSlab, true);
            m.set(len - 2, f, 2 - dep, "minecraft:cartography_table");
            m.set(len - 5, f + 1, 2 - dep, "minecraft:candle", "candles", "3", "lit", "true");
            g.casks(len - 5, len - 3, 2 - dep, 3 - dep, 0, 2, false);
            // Under the arches: spars out of the rain along the back wall, a mast half shaped on trestles before them.
            int x0 = f + 4, x1 = len - 8;
            if (x1 - x0 >= 3) {
                g.timber(x0, x1, 2 - dep, 2 - dep, 0, 2, hullLog, "x");
                if (dep >= 7) {
                    for (int x : new int[]{x0 + 1, x1 - 1}) log(x, 0, -3, "z");
                    for (int x = x0; x <= x1; x++) m.set(x, 1, -3, s.timberLog, "axis", "x");
                }
            }
            for (int x = 4; x < len - 2; x += 8) lampUnder(x, eaves, -dep / 2);
            for (int x = 6; x < len - 2; x += 8) lantern(x, f - 2, -2);
        }
        return joined ? f : 0;
    }
}
