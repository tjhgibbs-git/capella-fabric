package io.github.tjhgibbs.capella.core.small;

import io.github.tjhgibbs.capella.core.hash.Hash;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * One storey of a watchtower, fitted out for a use. It knows the cells there are to stand on and which of them are
 * ways (landings, doors, the foot of a ladder, the step up to a loop) and puts nothing down that would close one or cut
 * the floor in two: whatever the plan, every cell left can be walked to.
 */
final class TowerRoom {
    enum Use { GUARD, STORE, ARMOURY, LODGING, MUNIMENT, GAOL, CHAPEL, GALLERY, WATCH, LOFT, DECK, OIL, KITCHEN, WORKSHOP, SIGNALS, LAMP, BUNKS }

    private static final int[][] SIDES = {{1, 0}, {0, 1}, {-1, 0}, {0, -1}};

    /** A free cell with wall at its back; (ox, oz) points at the wall. */
    private record Slot(int x, int z, int ox, int oz) {
    }

    private final Mason m;
    private final Style s;
    private final double cx, cz;
    private final int storey, feet;
    private final Set<Long> air;
    private final List<int[]> order = new ArrayList<>();
    private final Set<Long> cells = new HashSet<>(), ways = new HashSet<>(), taken = new HashSet<>();
    private final double radius;

    /**
     * @param air   voxels to be left clear whatever happens: the headroom of the stairs
     * @param floor cells that are part of the storey, in a fixed order
     */
    TowerRoom(Mason m, Style s, double cx, double cz, int storey, int feet, Set<Long> air, List<int[]> floor, List<int[]> ways) {
        this.m = m;
        this.s = s;
        this.cx = cx;
        this.cz = cz;
        this.storey = storey;
        this.feet = feet;
        this.air = air;
        Set<Long> open = new HashSet<>();
        for (int[] c : floor) if (m.air(c[0], feet, c[1]) && m.air(c[0], feet + 1, c[1]) && !m.air(c[0], feet - 1, c[1])) open.add(key(c[0], c[1]));
        // What the ways lead to is the room; a corner shut off by the stair is not.
        ArrayDeque<int[]> q = new ArrayDeque<>();
        for (int[] c : ways) if (open.contains(key(c[0], c[1]))) {
            this.ways.add(key(c[0], c[1]));
            if (cells.isEmpty()) {
                q.add(c);
                cells.add(key(c[0], c[1]));
            }
        }
        spread(q, open, cells);
        double far = 0;
        for (int[] c : floor) if (cells.contains(key(c[0], c[1]))) {
            order.add(c);
            far = Math.max(far, Math.max(Math.abs(c[0] - cx), Math.abs(c[1] - cz)));
        }
        radius = far;
    }

    private boolean heated, framed;

    /** For a room that has a fire already. */
    TowerRoom heated() {
        heated = true;
        return this;
    }

    /** For a room of a timber building: posts in place of stone piers. */
    TowerRoom framed() {
        framed = true;
        return this;
    }

    static long key(int x, int z) {
        return (long) (x + 4096) << 20 | z + 4096;
    }

    static long voxel(int x, int y, int z) {
        return (long) (x + 4096) << 40 | (long) (y + 4096) << 20 | z + 4096;
    }

    private static void spread(ArrayDeque<int[]> q, Set<Long> open, Set<Long> seen) {
        while (!q.isEmpty()) {
            int[] c = q.poll();
            for (int[] d : SIDES) {
                int[] n = {c[0] + d[0], c[1] + d[1]};
                if (open.contains(key(n[0], n[1])) && seen.add(key(n[0], n[1]))) q.add(n);
            }
        }
    }

    private double chance(String what, int a, int b) {
        return Hash.hash(m.seed, "tower-room", what, storey, a, b);
    }

    private boolean free(int x, int z) {
        long k = key(x, z);
        return cells.contains(k) && !ways.contains(k) && !taken.contains(k);
    }

    /** Takes the cells if all are free and the rest of the floor stays in one piece. */
    private boolean take(int[]... at) {
        for (int[] c : at) if (!free(c[0], c[1])) return false;
        for (int[] c : at) taken.add(key(c[0], c[1]));
        Set<Long> open = new HashSet<>(cells), seen = new HashSet<>();
        open.removeAll(taken);
        ArrayDeque<int[]> q = new ArrayDeque<>();
        for (int[] c : order) if (open.contains(key(c[0], c[1]))) {
            q.add(c);
            seen.add(key(c[0], c[1]));
            break;
        }
        spread(q, open, seen);
        if (seen.size() == open.size()) return true;
        for (int[] c : at) taken.remove(key(c[0], c[1]));
        return false;
    }

    private boolean put(int x, int up, int z, String name, String... props) {
        int y = feet + up;
        if (!m.air(x, y, z) || air.contains(voxel(x, y, z))) return false;
        m.set(x, y, z, name, props);
        return true;
    }

    private void trim(int x, int up, int z) {
        put(x, up, z, s.trim.block(m.seed, x, feet + up, z, 0));
    }

    private void step(int x, int up, int z, Style.Mix mix, String facing, boolean top) {
        put(x, up, z, mix.stairs(m.seed, x, feet + up, z, 0), "facing", facing, "half", top ? "top" : "bottom");
    }

    /** Clear blocks over a cell of this floor. */
    private int height(int x, int z) {
        int n = 0;
        while (n < 24 && m.air(x, feet + n, z) && !air.contains(voxel(x, feet + n, z))) n++;
        return n;
    }

    /** Free cells with two blocks of wall behind, round the room by angle. */
    private List<Slot> slots() {
        List<Slot> out = new ArrayList<>();
        for (int[] c : order) {
            if (!free(c[0], c[1])) continue;
            Slot best = null;
            double most = -99;
            for (int[] d : SIDES) {
                int x = c[0] + d[0], z = c[1] + d[1];
                if (cells.contains(key(x, z)) || m.air(x, feet, z) || m.air(x, feet + 1, z)) continue;
                double away = d[0] * (c[0] - cx) + d[1] * (c[1] - cz);
                if (away > most) {
                    most = away;
                    best = new Slot(c[0], c[1], d[0], d[1]);
                }
            }
            if (best != null) out.add(best);
        }
        out.sort(Comparator.comparingDouble(a -> Math.atan2(a.z - cz, a.x - cx)));
        return out;
    }

    void furnish(Use use) {
        switch (use) {
            case GUARD -> {
                hearth();
                piers();
                table(radius >= 6 ? 3 : 2);
                barricades();
                wall("rack", "", "bench", "", "rack", "cask", "", "");
            }
            case STORE -> {
                piers();
                stacks();
                wall("sacks", "cask", "", "bale", "crate", "");
            }
            case ARMOURY -> {
                piers();
                smithy();
                butts();
                wall("rack", "banner", "rack", "", "shelf", "");
            }
            case LODGING -> {
                hearth();
                bays(false);
                table(2);
                wall("bed", "", "chest", "");
            }
            case MUNIMENT -> {
                shelves();
                desk();
                wall("books", "books", "", "banner", "");
            }
            case GAOL -> {
                bays(true);
                table(1);
                wall("chains", "", "cask", "", "");
            }
            case CHAPEL -> chapel();
            case GALLERY -> wall("rack", "", "bench", "", "banner", "", "cask", "");
            case DECK -> {
                // The open fighting deck: shot and something to sit on, and the sky for a light.
                wall("cask", "", "", "bench", "", "crate", "", "");
                return;
            }
            case LOFT -> {
                barricades();
                wall("crate", "", "", "bench", "", "sacks", "", "");
            }
            case OIL -> {
                // The lamp's oil in copper cisterns along the wall, and what it is carried up in.
                piers();
                wall("tank", "tank", "", "cask", "tank", "tank", "", "coil");
            }
            case KITCHEN -> {
                hearth();
                piers();
                table(2);
                wall("sink", "cask", "", "sacks", "dresser", "");
            }
            case WORKSHOP -> {
                piers();
                smithy();
                wall("dresser", "lens", "", "coil", "cask", "", "crate");
            }
            case SIGNALS -> {
                piers();
                desk();
                wall("flag", "coil", "flag", "chest", "flag", "bench", "flag", "");
            }
            case BUNKS -> {
                hearth();
                bays(false);
                wall("bunk", "", "chest", "bunk", "", "cask");
                table(1);
            }
            case LAMP -> wall("bench", "", "dresser", "lens", "", "bench", "books", "");
            case WATCH -> {
                hearth();
                chart();
                barricades();
                wall("bench", "", "banner", "", "rack", "", "chest", "");
            }
        }
        lamps();
    }

    /** Things along the wall, one to a cell, in the order given; an empty name leaves a gap. */
    private void wall(String... what) {
        int i = (int) (chance("wall", 0, 0) * what.length);
        for (Slot a : slots()) {
            String w = what[i++ % what.length];
            if (w.isEmpty()) continue;
            int x = a.x, z = a.z, hi = height(x, z);
            String in = Mason.dir(-a.ox, -a.oz), out = Mason.dir(a.ox, a.oz);
            if (w.equals("banner")) {
                // Hangs on the wall and takes no floor.
                if (hi >= 4 && !m.air(x + a.ox, feet + 2, z + a.oz)) put(x, 2, z, "minecraft:red_wall_banner", "facing", in);
                continue;
            }
            if (w.equals("flag")) {
                String[] dye = {"yellow", "blue", "white", "red", "black"};
                if (hi >= 4 && !m.air(x + a.ox, feet + 2, z + a.oz)) put(x, 2, z, "minecraft:" + dye[i % dye.length] + "_wall_banner", "facing", in);
                continue;
            }
            if (w.equals("bed")) {
                int fx = x - a.ox, fz = z - a.oz;
                if (!take(new int[]{x, z}, new int[]{fx, fz})) continue;
                bed(x, z, fx, fz, out);
                continue;
            }
            if (w.equals("bunk")) {
                // Along the wall, where the room is too small for a bed to stand out into it.
                for (int k : new int[]{-1, 1}) {
                    int fx = x - a.oz * k, fz = z + a.ox * k;
                    if (m.air(fx + a.ox, feet, fz + a.oz) || !take(new int[]{x, z}, new int[]{fx, fz})) continue;
                    bed(x, z, fx, fz, Mason.dir(x - fx, z - fz));
                    break;
                }
                continue;
            }
            if (!take(new int[]{x, z})) continue;
            switch (w) {
                case "rack" -> {
                    // Pole arms stood in a rail, points up.
                    put(x, 0, z, s.timberStairs, "facing", out, "half", "bottom");
                    if (hi >= 3) put(x, 1, z, "minecraft:iron_bars");
                    if (hi >= 4) put(x, 2, z, s.timberTrapdoor, "facing", in, "half", "top", "open", "false");
                }
                case "bench" -> put(x, 0, z, s.timberStairs, "facing", out, "half", "bottom");
                case "cask" -> {
                    put(x, 0, z, "minecraft:barrel", "facing", "up", "open", "false");
                    if (hi >= 3 && chance("cask", x, z) < 0.5) candle(x, 1, z, 2);
                }
                case "sacks" -> {
                    put(x, 0, z, "minecraft:packed_mud");
                    if (chance("sack", x, z) < 0.6) put(x, 1, z, "minecraft:mud_brick_slab", "type", "bottom");
                }
                case "bale" -> {
                    put(x, 0, z, "minecraft:white_wool");
                    if (hi >= 3) put(x, 1, z, "minecraft:brown_wool");
                }
                case "crate" -> {
                    put(x, 0, z, s.lining);
                    if (hi >= 3) put(x, 1, z, s.timberSlab, "type", "bottom");
                }
                case "chest" -> put(x, 0, z, "minecraft:chest", "facing", in);
                case "shelf" -> {
                    put(x, 0, z, "minecraft:barrel", "facing", in, "open", "false");
                    if (hi >= 3) put(x, 1, z, "minecraft:iron_trapdoor", "facing", in, "half", "bottom", "open", "false");
                }
                case "books" -> {
                    for (int k = 0; k < Math.min(3, hi - 1); k++) put(x, k, z, "minecraft:bookshelf");
                }
                case "tank" -> {
                    put(x, 0, z, "minecraft:waxed_copper_block");
                    if (hi >= 3) put(x, 1, z, "minecraft:waxed_cut_copper_slab", "type", "bottom");
                }
                case "coil" -> {
                    put(x, 0, z, "minecraft:bamboo_mosaic");
                    if (hi >= 3) put(x, 1, z, "minecraft:bamboo_mosaic_slab", "type", "bottom");
                }
                case "lens" -> {
                    // A spare glass for the lamp, in its crate.
                    put(x, 0, z, s.lining);
                    if (hi >= 3) put(x, 1, z, "minecraft:glass");
                }
                case "sink" -> put(x, 0, z, "minecraft:cauldron");
                case "dresser" -> {
                    put(x, 0, z, "minecraft:barrel", "facing", in, "open", "false");
                    if (hi >= 3) candle(x, 1, z, 2);
                    if (hi >= 4) put(x, 2, z, s.timberTrapdoor, "facing", in, "half", "top", "open", "false");
                }
                case "chains" -> {
                    for (int k = hi - 1; k >= 1 && hi < 12; k--) put(x, k, z, "minecraft:iron_chain", "axis", "y");
                    put(x, 0, z, s.trim.slab(m.seed, x, feet, z, 0), "type", "bottom");
                }
                default -> throw new IllegalArgumentException(w);
            }
        }
    }

    private void candle(int x, int up, int z, int n) {
        put(x, up, z, "minecraft:candle", "candles", Integer.toString(n), "lit", "true");
    }

    private void bed(int x, int z, int fx, int fz, String facing) {
        put(x, 0, z, "minecraft:red_bed", "facing", facing, "part", "head", "occupied", "false");
        put(fx, 0, fz, "minecraft:red_bed", "facing", facing, "part", "foot", "occupied", "false");
    }

    /** A hooded fireplace standing out from the wall: three blocks of flat wall, off the ways. */
    private void hearth() {
        if (heated) return;
        Slot best = null;
        double least = 1e9;
        for (Slot a : slots()) {
            int tx = -a.oz, tz = a.ox;
            boolean ok = height(a.x, a.z) >= 4;
            for (int k : new int[]{-1, 1}) {
                int x = a.x + tx * k, z = a.z + tz * k;
                ok &= free(x, z) && !cells.contains(key(x + a.ox, z + a.oz)) && !m.air(x + a.ox, feet, z + a.oz) && !m.air(x + a.ox, feet + 1, z + a.oz);
            }
            if (!ok) continue;
            // As near the middle of a side as there is.
            double off = Math.abs((a.x - cx) * tx + (a.z - cz) * tz) + chance("hearth", a.ox, a.oz);
            if (off < least) {
                least = off;
                best = a;
            }
        }
        if (best == null) return;
        int tx = -best.oz, tz = best.ox, x = best.x, z = best.z;
        int hi = height(x, z);
        if (!take(new int[]{x, z}, new int[]{x + tx, z + tz}, new int[]{x - tx, z - tz})) return;
        String out = Mason.dir(best.ox, best.oz);
        m.set(x, feet - 1, z, "minecraft:bricks");
        put(x, 0, z, "minecraft:campfire", "lit", "true", "signal_fire", "false", "facing", Mason.dir(-best.ox, -best.oz));
        for (int k : new int[]{-1, 1}) {
            trim(x + tx * k, 0, z + tz * k);
            trim(x + tx * k, 1, z + tz * k);
            step(x + tx * k, 2, z + tz * k, s.trim, out, false);
        }
        trim(x, 2, z);
        // The breast goes up into the ceiling, where its flue does.
        for (int y = 3; y < hi; y++) put(x, y, z, s.wall.blocks().get(1));
    }

    /** Stone posts with spread heads under the floor above, where the span is more than a joist. */
    private void piers() {
        if (radius < 7) return;
        int r = (int) Math.round(radius * 0.48);
        for (int a : new int[]{-1, 1}) for (int b : new int[]{-1, 1}) {
            int x = mid(cx, a, r), z = mid(cz, b, r), hi = height(x, z);
            if (hi < 4 || hi > 14 || !take(new int[]{x, z})) continue;
            if (framed) {
                for (int y = 0; y < hi; y++) put(x, y, z, s.timberLog, "axis", "y");
                for (int[] d : SIDES) put(x + d[0], hi - 1, z + d[1], s.timberStairs, "facing", Mason.dir(-d[0], -d[1]), "half", "top");
                continue;
            }
            for (int y = 0; y < hi; y++) {
                if (y == 0 || y >= hi - 2) trim(x, y, z);
                else put(x, y, z, s.wall.blocks().get(1));
            }
            for (int[] d : SIDES) {
                step(x + d[0], hi - 1, z + d[1], s.trim, Mason.dir(-d[0], -d[1]), true);
                if (take(new int[]{x + d[0], z + d[1]})) step(x + d[0], 0, z + d[1], s.trim, Mason.dir(-d[0], -d[1]), false);
            }
        }
    }

    /** The cell {@code r} out from a centre line that may run between two cells. */
    private static int mid(double c, int side, int r) {
        return (int) Math.round(side > 0 ? Math.floor(c) + r : Math.ceil(c) - r);
    }

    /** A board on trestles with a bench down each side and a light on it; the free place nearest the middle. */
    private void table(int length) {
        boolean along = chance("table", 0, 0) < 0.5;
        int count = radius >= 11 ? 3 : 1;
        List<int[]> near = new ArrayList<>(order);
        near.sort(Comparator.comparingDouble(c -> Math.hypot(c[0] - cx, c[1] - cz)));
        for (int[] c : near) {
            if (count == 0) return;
            int from = -(length / 2);
            List<int[]> all = new ArrayList<>();
            for (int i = 0; i < length; i++) for (int k = length == 1 ? 0 : -1; k <= 1; k++)
                all.add(along ? new int[]{c[0] + from + i, c[1] + k, i, k} : new int[]{c[0] + k, c[1] + from + i, i, k});
            if (!take(all.toArray(new int[0][]))) continue;
            count--;
            for (int[] q : all) {
                if (q[3] != 0) {
                    put(q[0], 0, q[1], s.timberStairs, "facing", along ? Mason.dir(0, q[3]) : Mason.dir(q[3], 0), "half", "bottom");
                    continue;
                }
                put(q[0], 0, q[1], s.timberSlab, "type", "top");
                if (q[2] == length / 2) candle(q[0], 1, q[1], 3);
            }
        }
    }

    /** Breast-high stone screens, one each side of the middle, to fight round. */
    private void barricades() {
        // In the smallest rooms they would be all there is.
        if (radius < 3.5) return;
        int r = Math.max(2, (int) Math.round(radius * 0.55));
        boolean along = chance("barricade", 0, 0) < 0.5;
        for (int a : new int[]{-1, 1}) for (int k = -1; k <= 1; k++) {
            int x = along ? mid(cx, a, r) : (int) Math.round(cx) + k, z = along ? (int) Math.round(cz) + k : mid(cz, a, r);
            if (height(x, z) < 3 || !take(new int[]{x, z})) continue;
            trim(x, 0, z);
            if (k == a) trim(x, 1, z);
            else put(x, 1, z, s.trim.slab(m.seed, x, feet + 1, z, 0), "type", "bottom");
        }
    }

    /** Goods in rows across the floor, one or two high, with an aisle between rows and a gap through the middle. */
    private void stacks() {
        boolean along = chance("stacks", 0, 0) < 0.5;
        int reach = (int) radius;
        for (int row = -reach; row <= reach; row++) {
            if (radius < 4 ? Math.abs(row) != 2 : Math.abs(row) % 3 != 2) continue;
            int kind = (int) (chance("row", row, 0) * 4);
            for (int i = -reach; i <= reach; i++) {
                if (i == 0 || Math.floorMod(i, 7) == 5) continue;
                int x = (int) Math.round(cx) + (along ? i : row), z = (int) Math.round(cz) + (along ? row : i), hi = height(x, z);
                if (hi < 3 || !take(new int[]{x, z})) continue;
                boolean tall = hi >= 4 && chance("tall", Math.floorDiv(i, 2), row) < 0.45;
                switch (kind) {
                    case 0 -> {
                        for (int y = 0; y < (tall ? 2 : 1); y++) put(x, y, z, "minecraft:barrel", "facing", along ? "south" : "east", "open", "false");
                        put(x, tall ? 2 : 1, z, s.timberSlab, "type", "bottom");
                    }
                    case 1 -> {
                        put(x, 0, z, "minecraft:packed_mud");
                        if (tall) put(x, 1, z, "minecraft:packed_mud");
                        else put(x, 1, z, "minecraft:mud_brick_slab", "type", "bottom");
                    }
                    case 2 -> {
                        String wool = chance("bale", Math.floorDiv(i, 2), row) < 0.5 ? "minecraft:white_wool" : "minecraft:brown_wool";
                        put(x, 0, z, wool);
                        if (tall) put(x, 1, z, wool);
                        put(x, tall ? 2 : 1, z, s.timberSlab, "type", "bottom");
                    }
                    default -> {
                        put(x, 0, z, s.lining);
                        if (tall) put(x, 1, z, s.lining);
                        else put(x, 1, z, s.timberTrapdoor, "facing", "north", "half", "bottom", "open", "false");
                    }
                }
            }
        }
    }

    /** Anvil, bench and grindstone in a row in the middle of the floor. */
    private void smithy() {
        int x = (int) Math.round(cx), z = (int) Math.round(cz);
        if (take(new int[]{x - 1, z})) put(x - 1, 0, z, "minecraft:anvil", "facing", "north");
        if (take(new int[]{x, z})) {
            put(x, 0, z, "minecraft:smithing_table");
            candle(x, 1, z, 4);
        }
        if (take(new int[]{x + 1, z})) put(x + 1, 0, z, "minecraft:grindstone", "face", "floor", "facing", "east");
    }

    /** Archery butts: straw targets against the wall. */
    private void butts() {
        int left = radius >= 8 ? 3 : 1;
        for (Slot a : slots()) {
            if (left == 0 || height(a.x, a.z) < 3 || chance("butt", a.x, a.z) > 0.3 || !take(new int[]{a.x, a.z})) continue;
            put(a.x, 0, a.z, "minecraft:hay_block", "axis", "y");
            put(a.x, 1, a.z, "minecraft:target");
            left--;
        }
    }

    /**
     * A row of bays against one side: boarded bed places, or cells behind bars. A front runs across the room some way
     * out from the wall, and divisions run back from it until they meet the wall, whatever its curve.
     */
    private void bays(boolean barred) {
        if (radius < 4) return;
        int depth = radius >= 9 ? 4 : 3, most = -1, side = 0;
        // The side with the most free floor behind the front.
        for (int d = 0; d < 4; d++) {
            int n = 0;
            for (int[] c : order) if (free(c[0], c[1]) && out(c, SIDES[d]) > radius - depth) n++;
            if (n > most) {
                most = n;
                side = d;
            }
        }
        int[] o = SIDES[side], t = {-o[1], o[0]};
        int front = (int) Math.ceil(radius - depth - 0.01), reach = (int) radius;
        for (int u = -reach; u <= reach; u++) {
            boolean division = Math.floorMod(u, 4) == 2, door = Math.floorMod(u, 4) == 0;
            for (int d = front; d <= reach; d++) {
                if (!division && (d != front || door)) continue;
                int[] c = at(o, t, d, u);
                int x = c[0], z = c[1], hi = height(x, z);
                if (hi < 3 || !take(c)) continue;
                int top = barred ? hi : Math.max(3, hi - 1);
                for (int y = 0; y < top; y++) {
                    if (division && d == front) put(x, y, z, s.timberLog, "axis", "y");
                    else if (barred) put(x, y, z, division ? s.wall.blocks().get(1) : "minecraft:iron_bars");
                    else if (y < top - 1) put(x, y, z, s.timber);
                    else put(x, y, z, s.timberSlab, "type", "bottom");
                }
            }
        }
        // What is in each: a bed along the back, or straw and what was left of somebody.
        for (int u = -reach; u <= reach; u++) {
            if (Math.floorMod(u, 4) != 1) continue;
            for (int d = reach; d > front; d--) {
                int[] c = at(o, t, d, u), b = at(o, t, d - 1, u);
                if (!free(c[0], c[1])) continue;
                if (barred && take(c)) {
                    put(c[0], 0, c[1], "minecraft:hay_block", "axis", "y");
                    if (chance("bones", c[0], c[1]) < 0.6) put(c[0], 1, c[1], "minecraft:skeleton_skull", "rotation", "3");
                } else if (!barred && d - 1 > front && take(c, b)) bed(c[0], c[1], b[0], b[1], Mason.dir(o[0], o[1]));
                break;
            }
        }
    }

    private int[] at(int[] o, int[] t, int d, int u) {
        return new int[]{(int) Math.round(cx + o[0] * d + t[0] * u), (int) Math.round(cz + o[1] * d + t[1] * u)};
    }

    private double out(int[] c, int[] d) {
        return (c[0] - cx) * d[0] + (c[1] - cz) * d[1];
    }

    /** Presses of rolls and books standing out in rows: a small maze of blind corners. */
    private void shelves() {
        if (radius < 4) return;
        boolean along = chance("shelves", 0, 0) < 0.5;
        int reach = (int) radius;
        for (int row = -reach; row <= reach; row++) for (int i = -reach; i <= reach; i++) {
            if (Math.abs(row) % 4 != 2 || Math.abs(i) < 2 || Math.floorMod(i + Math.floorDiv(row, 4) * 3, 8) == 6) continue;
            int x = (int) Math.round(cx) + (along ? i : row), z = (int) Math.round(cz) + (along ? row : i), hi = height(x, z);
            if (hi < 4 || !take(new int[]{x, z})) continue;
            boolean post = Math.floorMod(i, 4) == 2;
            for (int y = 0; y < 3; y++) {
                if (post) put(x, y, z, s.timberLog, "axis", "y");
                else put(x, y, z, y == 1 && chance("gap", x, z) < 0.3 ? "minecraft:chiseled_bookshelf" : "minecraft:bookshelf");
            }
            if (hi >= 5) put(x, 3, z, s.timberSlab, "type", "bottom");
        }
    }

    /** A desk in the clear, with a light to read by. */
    private void desk() {
        int x = (int) Math.round(cx), z = (int) Math.round(cz);
        if (take(new int[]{x, z})) put(x, 0, z, "minecraft:lectern", "facing", "north", "has_book", "false");
        if (take(new int[]{x + 1, z})) {
            put(x + 1, 0, z, s.timberSlab, "type", "top");
            candle(x + 1, 1, z, 4);
        }
    }

    /** The watch's chart table in the middle, two blocks square when there is room. */
    private void chart() {
        int x = (int) Math.round(cx), z = (int) Math.round(cz), n = radius >= 6 ? 2 : 1;
        for (int i = 0; i < n; i++) for (int k = 0; k < n; k++) {
            if (!take(new int[]{x + i, z + k})) continue;
            put(x + i, 0, z + k, i == k ? "minecraft:cartography_table" : s.lining);
            if (i == k) candle(x + i, 1, z + k, i == 0 ? 4 : 2);
            else put(x + i, 1, z + k, s.carpet);
        }
    }

    /** An altar against the east wall (the far side from the door), a runner up to it and benches facing. */
    private void chapel() {
        int x = (int) Math.floor(cx + radius), z = (int) Math.round(cz);
        // Back from the wall, past the step up to the window, to the first clear place.
        while (x > cx && !free(x, z)) x--;
        for (int k = -1; k <= 1; k++) if (take(new int[]{x, z + k})) {
            if (k == 0) trim(x, 0, z);
            else put(x, 0, z + k, s.trim.slab(m.seed, x, feet, z + k, 0), "type", "top");
            candle(x, 1, z + k, k == 0 ? 2 : 4);
        }
        for (int i = x - 1; i > cx - radius; i--) {
            if (cells.contains(key(i, z)) && !taken.contains(key(i, z))) put(i, 0, z, s.carpet);
            if (i >= x - 2 || Math.floorMod(x - i, 2) == 0) continue;
            for (int side : new int[]{-1, 1}) for (int k = 2; k < radius - 1; k++)
                if (take(new int[]{i, z + side * k})) put(i, 0, z + side * k, s.timberStairs, "facing", "west", "half", "bottom");
        }
        wall("", "", "banner", "", "", "");
    }

    /** Lanterns on chains, set out from the middle; then one wherever the floor is still far from any. */
    void lamps() {
        List<int[]> lit = new ArrayList<>();
        int reach = (int) (radius / 5.5);
        for (int i = -reach; i <= reach; i++) for (int k = -reach; k <= reach; k++) {
            double x = cx + i * 5.5, z = cz + k * 5.5;
            order.stream().filter(c -> Math.hypot(c[0] - x, c[1] - z) < 2.9).sorted(Comparator.comparingDouble(c -> Math.hypot(c[0] - x, c[1] - z)))
                    .filter(this::lamp).findFirst().ifPresent(lit::add);
        }
        for (int[] c : order) {
            if (lit.stream().anyMatch(l -> Math.abs(c[0] - l[0]) + Math.abs(c[1] - l[1]) <= 6)) continue;
            order.stream().filter(o -> Math.abs(c[0] - o[0]) + Math.abs(c[1] - o[1]) <= 3).filter(this::lamp).findFirst().ifPresent(lit::add);
        }
    }

    private boolean lamp(int[] c) {
        int low = 0;
        while (low < 4 && !m.air(c[0], feet + low, c[1])) low++;
        int top = low;
        while (top < 26 && m.air(c[0], feet + top, c[1]) && !air.contains(voxel(c[0], feet + top, c[1]))) top++;
        if (top < 4 || top >= 26 || top - low < 2 || air.contains(voxel(c[0], feet + top, c[1]))) return false;
        String above = m.get(c[0], feet + top, c[1]).name;
        if (above.endsWith("trapdoor") || above.endsWith("lantern") || above.endsWith("ladder") || above.endsWith("_bars") || above.endsWith("chain")) return false;
        int at = Math.min(top - 1, Math.max(low + 1, Math.max(3, top - 4)));
        for (int y = top - 1; y > at; y--) put(c[0], y, c[1], "minecraft:iron_chain", "axis", "y");
        return put(c[0], at, c[1], "minecraft:lantern", "hanging", "true");
    }
}
