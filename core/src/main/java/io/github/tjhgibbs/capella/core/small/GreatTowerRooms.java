package io.github.tjhgibbs.capella.core.small;

import io.github.tjhgibbs.capella.core.hash.Hash;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * What the storeys of a {@link GreatTower} are for. Real towers were put to every use a strong dry room could have: the parish
 * chest and the muniments, a chapel of St Michael high up, a watchman's lodging, a gaol, the masons' tracing floor, and the
 * windlass that lifted everything else. Each room has an island in the middle to fight round and goods along the walls, never
 * in the way of the stair; a gallery over it belongs to the same room.
 */
final class GreatTowerRooms {
    enum Room {
        HALL(false, null), RINGING(true, null), CLOCK(true, null), TREASURY(false, null), WATCH(true, TowerRoom.Use.LODGING),
        LIBRARY(true, TowerRoom.Use.MUNIMENT), CHAPEL(false, TowerRoom.Use.CHAPEL), STORE(true, TowerRoom.Use.STORE), WORKSHOP(true, null),
        GAOL(false, TowerRoom.Use.GAOL), ARMOURY(false, TowerRoom.Use.ARMOURY), KITCHEN(false, null), WINDLASS(true, null), OBSERVATORY(false, null);

        /** Floored in boards rather than stone. */
        final boolean boards;
        /** Fitted out like the same room in a watchtower, or null for what only a great tower has. */
        final TowerRoom.Use use;

        Room(boolean boards, TowerRoom.Use use) {
            this.boards = boards;
            this.use = use;
        }
    }

    /** A place against a wall, {@code (dx, dz)} into the room; {@code tall} when there is wall behind it three high. */
    private record Spot(int x, int z, int dx, int dz, boolean tall) {
        String in() {
            return Mason.dir(dx, dz);
        }

        String out() {
            return Mason.dir(-dx, -dz);
        }
    }

    private final GreatTower g;
    private final Mason m;
    private final Style st;
    private final int cx, a, q;

    GreatTowerRooms(GreatTower g) {
        this.g = g;
        m = g.m;
        st = g.st;
        cx = g.cx;
        a = g.a;
        q = g.q;
    }

    /**
     * The uses from the door up: the hall, the clock behind its faces, the ringers next to it, and for the rest first a treasury
     * and a watch room, then whatever the seed draws, each once before any comes again.
     */
    List<Room> choose(int n, int clock) {
        List<Room> out = new ArrayList<>();
        for (int i = 0; i < n; i++) out.add(null);
        out.set(0, Room.HALL);
        if (clock > 0) out.set(clock, Room.CLOCK);
        int ring = clock == n - 1 ? n - 2 : n - 1;
        if (ring > 0) out.set(ring, Room.RINGING);
        List<Room> pool = new ArrayList<>(List.of(Room.values()).subList(Room.LIBRARY.ordinal(), Room.values().length));
        pool.sort(Comparator.comparingDouble(r -> Hash.hash(g.seed, "tower-use", r.ordinal())));
        pool.addAll(0, List.of(Room.TREASURY, Room.WATCH));
        int free = (int) out.stream().filter(r -> r == null).count();
        List<Room> use = new ArrayList<>();
        for (int i = 0; i < free; i++) use.add(pool.get(i % pool.size()));
        if (free <= pool.size()) use.sort(Comparator.comparingDouble(r -> Hash.hash(g.seed, "tower-order", r.ordinal())));
        for (int i = 0, k = 0; i < n; i++) if (out.get(i) == null) out.set(i, use.get(k++));
        return out;
    }

    // ---- setting things down ------------------------------------------------------------------

    private boolean free(int x, int y, int z) {
        return m.air(x, y, z) && !g.way.contains(TowerRoom.voxel(x, y, z));
    }

    boolean put(int x, int y, int z, String name, String... props) {
        if (!free(x, y, z)) return false;
        m.set(x, y, z, name, props);
        return true;
    }

    /** Only on top of something. */
    private boolean set(int x, int y, int z, String name, String... props) {
        return !m.air(x, y - 1, z) && put(x, y, z, name, props);
    }

    private void log(int x, int y, int z, String axis) {
        put(x, y, z, st.timberLog, "axis", axis);
    }

    private void step(int x, int y, int z, String facing) {
        set(x, y, z, st.timberStairs, "facing", facing, "half", "bottom");
    }

    private void table(int x, int y, int z) {
        set(x, y, z, st.timberSlab, "type", "top");
    }

    private void candles(int x, int y, int z, int n) {
        set(x, y, z, "minecraft:candle", "candles", String.valueOf(n), "lit", "true");
    }

    private String stone(int x, int y, int z) {
        return st.trim.block(g.seed, x, y, z, 0);
    }

    /** Hangs a lantern four blocks over the floor, on a chain from whatever is above. */
    void lamp(int x, int y, int z, int top) {
        int at = y + 4;
        while (at > y + 2 && !m.air(x, at, z)) at--;
        int roof = at + 1;
        while (roof < top && m.air(x, roof, z)) roof++;
        if (m.air(x, roof, z) || m.get(x, roof, z).name.endsWith("_wall")) return;
        for (int k = at; k < roof; k++) if (!free(x, k, z)) return;
        m.set(x, at, z, "minecraft:lantern", "hanging", "true");
        for (int k = at + 1; k < roof; k++) m.set(x, k, z, "minecraft:iron_chain", "axis", "y");
    }

    /** Lamps over the corners of the square inside the stair, and between them in a broad tower. */
    void lamps(int y, int top) {
        for (int sx : new int[]{-1, 0, 1}) for (int sz : new int[]{-1, 0, 1}) {
            if (sx == 0 && sz == 0 || q < 7 && (sx == 0 || sz == 0)) continue;
            lamp(cx + sx * q, y, sz * q, top);
        }
    }

    /** The free stretches of wall at a level, each in order along its wall. */
    private List<List<Spot>> walls(int y) {
        List<List<Spot>> out = new ArrayList<>();
        for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
            List<Spot> run = new ArrayList<>();
            for (int k = -a + 1; k <= a; k++) {
                int x = cx - d[0] * a + (d[0] == 0 ? k : 0), z = -d[1] * a + (d[1] == 0 ? k : 0);
                if (k < a && clearOfStair(x, y, z) && !(y == 0 && d[0] == 1 && Math.abs(z) <= 3)) {
                    boolean tall = free(x, y + 2, z);
                    for (int n = 0; n < 3; n++) tall &= solid(x - d[0], y + n, z - d[1]);
                    run.add(new Spot(x, z, d[0], d[1], tall));
                } else if (!run.isEmpty()) {
                    out.add(run);
                    run = new ArrayList<>();
                }
            }
        }
        return out;
    }

    private boolean solid(int x, int y, int z) {
        var s = m.get(x, y, z);
        return s != null && !s.name.contains("glass") && !s.name.endsWith("_wall") && !s.name.contains("trapdoor");
    }

    /** Level floor with nobody going up or down within two blocks. */
    private boolean clearOfStair(int x, int y, int z) {
        if (!free(x, y, z) || m.air(x, y - 1, z)) return false;
        for (int i = -2; i <= 2; i++) for (int k = -2; k <= 2; k++) for (int n = 0; n < 2; n++) {
            if (g.way.contains(TowerRoom.voxel(x + i, y + n, z + k))) return false;
        }
        return true;
    }

    // ---- rooms --------------------------------------------------------------------------------

    /** A room from its floor {@code y} to the floor {@code top} above, with a gallery at {@code up} ({@code y} when it has none). */
    void furnish(Room room, int y, int up, int top, int face) {
        boolean gallery = up > y;
        if (gallery) for (int sx : new int[]{-1, 1}) for (int sz : new int[]{-1, 1}) {
            // Posts under the corners of the gallery.
            for (int k = y; k < up - 1; k++) log(cx + sx * (q - 1), k, sz * (q - 1), "y");
        }
        if (room.use == null || !g.spec.furnished()) lamps(y, gallery ? up : top);
        if (gallery) lamps(up, top);
        if (room == Room.CLOCK) motion(face, y, up, top);
        if (room == Room.RINGING) ropes(y, top);
        if (!g.spec.furnished()) return;
        if (room.use != null) {
            fit(room.use, y);
            if (gallery) along(room, up, true);
            return;
        }
        int c = Math.max(1, Math.min(3, q - (gallery ? 2 : 1)));
        island(room, y, c);
        // A broad floor has more to hide behind than what is in the middle.
        if (q >= 8) for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) for (int k = -1; k <= 1; k++) {
            int x = cx + d[0] * (q - 3) + d[1] * k, z = d[1] * (q - 3) + d[0] * k;
            stack(room, x, y, z, k == 0 ? 2 : 1);
        }
        along(room, y, false);
        if (gallery) along(room, up, true);
    }

    /** As a storey of a watchtower; {@code ways} are kept clear besides the stair. */
    void fit(TowerRoom.Use use, int y, int[]... keep) {
        List<int[]> floor = new ArrayList<>(), ways = new ArrayList<>(List.of(keep));
        for (int x = cx - a; x <= cx + a; x++) for (int z = -a; z <= a; z++) {
            floor.add(new int[]{x, z});
            if (!m.air(x, y - 1, z) && free(x, y, z) && !clearOfStair(x, y, z)) ways.add(new int[]{x, z});
        }
        new TowerRoom(m, st, cx, 0, y, y, g.way, floor, ways).furnish(use);
    }

    private void stack(Room room, int x, int y, int z, int high) {
        for (int n = 0; n < high; n++) switch (room) {
            case HALL, CLOCK -> {
                if (n == 0) set(x, y, z, stone(x, y, z));
                else candles(x, y + n, z, 4);
            }
            case KITCHEN -> set(x, y + n, z, "minecraft:barrel", "facing", "up");
            case OBSERVATORY -> set(x, y + n, z, "minecraft:bookshelf");
            default -> set(x, y + n, z, st.timber);
        }
    }

    private void island(Room room, int y, int c) {
        switch (room) {
            case HALL -> {
                // The old bell, cracked and taken down, on a stepped base.
                for (int u = -c; u <= c; u++) for (int z = -c; z <= c; z++) {
                    int edge = Math.max(Math.abs(u), Math.abs(z));
                    if (edge < c || c == 1) set(cx + u, y, z, stone(cx + u, y, z));
                    else if (Math.abs(u) != Math.abs(z)) set(cx + u, y, z, st.trim.stairs(g.seed, cx + u, y, z, 0), "facing", Math.abs(u) == c ? Mason.dir(-u, 0) : Mason.dir(0, -z), "half", "bottom");
                    else set(cx + u, y, z, st.trim.slab(g.seed, cx + u, y, z, 0), "type", "bottom");
                }
                GreatTowerBells.bell(m, cx, y + GreatTowerBells.height(Math.max(1, c - 1)), 0, Math.max(1, c - 1));
            }
            case RINGING -> {
                // Boxes for the ringers to stand on, each by its own rope.
                for (int[] r : ring(c)) {
                    int ux = Integer.signum(r[0]), uz = Integer.signum(r[1]);
                    if (c > 1) set(cx + r[0] - ux, y, r[1] - uz, st.timberSlab, "type", "bottom");
                }
                if (c > 2) table(cx, y, 0);
            }
            case CLOCK -> {
                // The movement: an iron bedstead with the going train in it, a great wheel and a small one.
                int half = Math.max(1, c - 1);
                for (int u : new int[]{-half, half}) for (int z : new int[]{-1, 1}) {
                    for (int k = 0; k < 3; k++) set(cx + u, y + k, z, "minecraft:iron_bars");
                    set(cx + u, y + 3, z, "minecraft:polished_blackstone_slab", "type", "bottom");
                }
                for (int u = -half + 1; u < half; u++) for (int z : new int[]{-1, 1}) set(cx + u, y, z, "minecraft:polished_blackstone_slab", "type", "bottom");
                for (int u = -half; u <= half; u++) {
                    set(cx + u, y, 0, "minecraft:polished_blackstone");
                    boolean wheel = u == -half || u == half || u == 0;
                    set(cx + u, y + 1, 0, wheel ? "minecraft:waxed_exposed_cut_copper" : "minecraft:iron_bars");
                    if (wheel && half > 1 || u == 0) set(cx + u, y + 2, 0, "minecraft:waxed_exposed_cut_copper");
                }
            }
            case TREASURY -> {
                // A strongroom of iron, its gate on the side away from the door.
                for (int u = -c; u <= c; u++) for (int z = -c; z <= c; z++) {
                    boolean edge = Math.max(Math.abs(u), Math.abs(z)) == c, corner = Math.abs(u) == c && Math.abs(z) == c;
                    if (corner) for (int k = 0; k < 3; k++) set(cx + u, y + k, z, k == 2 ? st.trim.slab(g.seed, cx + u, y + k, z, 0) : stone(cx + u, y + k, z));
                    else if (edge && !(u == c && z == 0)) for (int k = 0; k < 2; k++) set(cx + u, y + k, z, "minecraft:iron_bars");
                    else if (!edge && c > 1 && (u < c - 1 || Math.abs(z) == c - 1)) {
                        if (u == -c + 1 || Math.abs(z) == c - 1 && c > 2) {
                            set(cx + u, y, z, (u + z) % 2 == 0 ? "minecraft:chest" : "minecraft:decorated_pot", "facing", "east");
                        } else set(cx + u, y, z, st.carpet);
                    }
                }
                if (c == 1) set(cx, y, 0, "minecraft:chest", "facing", "east");
            }
            case WORKSHOP -> {
                // A bench either side of a beam on trestles, half squared.
                for (int u = -c; u <= c; u++) {
                    if (Math.abs(u) == c || u == 0) step(cx + u, y, 0, Mason.dir(u <= 0 ? 1 : -1, 0));
                    log(cx + u, y + 1, 0, "x");
                }
                if (c > 1) for (int s : new int[]{-1, 1}) {
                    set(cx - s, y, s * 2, "minecraft:crafting_table");
                    table(cx, y, s * 2);
                    set(cx + s, y, s * 2, s < 0 ? "minecraft:stonecutter" : "minecraft:smithing_table");
                }
            }
            case KITCHEN -> {
                // An open hearth on a raised curb.
                for (int u = -c; u <= c; u++) for (int z = -c; z <= c; z++) {
                    int edge = Math.max(Math.abs(u), Math.abs(z));
                    if (edge == 0) set(cx, y, 0, "minecraft:campfire", "lit", "true");
                    else if (edge == 1) set(cx + u, y, z, "minecraft:bricks");
                    else if (edge == c && z == c && Math.abs(u) < c) table(cx + u, y, z);
                    else if (edge == c && z == -c && Math.abs(u) < c) set(cx + u, y, z, u % 2 == 0 ? "minecraft:cauldron" : "minecraft:barrel");
                }
            }
            case WINDLASS -> {
                // A treadwheel, such as still hangs over the vaults at Beauvais, big enough to walk in.
                int r = c > 1 ? 2 : 1, hub = y + r;
                for (int u = -r; u <= r; u++) for (int k = -r; k <= r; k++) {
                    double d = Math.hypot(u, k);
                    if (d > r + 0.5 || u == 0 && k == 0) continue;
                    put(cx + u, hub + k, 0, d > r - 0.5 ? st.timber : st.timberFence);
                }
                for (int z = -c; z <= c; z++) log(cx, hub, z, "z");
                for (int s : new int[]{-1, 1}) if (c > 1) {
                    for (int k = 0; k < r; k++) log(cx, y + k, s * c, "y");
                    step(cx - 1, y, s * c, "east");
                    step(cx + 1, y, s * c, "west");
                }
                for (int k = 1; c > 1 && k < 24 && m.air(cx, hub + k, 1); k++) m.set(cx, hub + k, 1, "minecraft:iron_chain", "axis", "y");
            }
            case OBSERVATORY -> {
                // A brass armillary on a round stone table.
                for (int u = -c; u <= c; u++) for (int z = -c; z <= c; z++) {
                    double d = Math.hypot(u, z);
                    if (d < 1.5 && c > 1) set(cx + u, y, z, stone(cx + u, y, z));
                    else if (c > 1 && d <= c + 0.3 && d > c - 0.7 && (u == 0 || z == 0)) step(cx + u, y, z, Mason.dir(u, z));
                }
                int top = c > 1 ? y + 1 : y;
                set(cx, top, 0, st.trim.wall(g.seed, cx, top, 0, 0));
                for (int u = -1; u <= 1; u++) for (int k = 1; k <= 3; k++) {
                    if (u != 0 || k != 2) put(cx + u, top + k, 0, "minecraft:waxed_exposed_copper_grate");
                }
                put(cx, top + 2, 0, "minecraft:sea_lantern");
            }
            default -> throw new IllegalArgumentException(room.name());
        }
    }

    /** Where the bell ropes come down: eight in a broad tower, four in a narrow one. */
    private int[][] ring(int c) {
        return c < 3 ? new int[][]{{-c, -c}, {c, -c}, {c, c}, {-c, c}} : new int[][]{{-3, -1}, {-1, -3}, {1, -3}, {3, -1}, {3, 1}, {1, 3}, {-1, 3}, {-3, 1}};
    }

    /** The ropes, each with its woollen grip at head height. */
    private void ropes(int y, int top) {
        for (int[] r : ring(Math.max(1, Math.min(3, q - 2)))) {
            int x = cx + r[0], z = r[1], roof = y + 3;
            while (roof < top && m.air(x, roof, z)) roof++;
            if (m.air(x, roof, z)) continue;
            put(x, y + 2, z, "minecraft:red_nether_brick_wall");
            for (int k = y + 3; k < roof; k++) put(x, k, z, "minecraft:iron_chain", "axis", "y");
        }
    }

    /** The rods from the movement to the hands on each side, where no one climbing would meet them. */
    private void motion(int face, int y, int up, int top) {
        int floor = up > y && face >= up ? up : y;
        if (face < floor + 3 || face >= top - 1) return;
        for (int k = y + 2; k < face; k++) put(cx, k, 0, "minecraft:iron_bars");
        put(cx, face, 0, "minecraft:waxed_exposed_cut_copper");
        for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
            boolean clear = true;
            for (int k = 1; k <= a; k++) clear &= free(cx + d[0] * k, face, d[1] * k);
            if (clear) for (int k = 1; k <= a + g.t - 2; k++) put(cx + d[0] * k, face, d[1] * k, "minecraft:iron_chain", "axis", d[0] != 0 ? "x" : "z");
        }
    }

    /** Goods along the walls. */
    private void along(Room room, int y, boolean gallery) {
        for (List<Spot> run : walls(y)) {
            int n = run.size();
            for (int i = 0; i < n; i++) {
                Spot s = run.get(i);
                // From the ends of the run inwards, so that what stands along a wall is the same both ways.
                int k = Math.min(i, n - 1 - i);
                int x = s.x, z = s.z;
                switch (room) {
                    case HALL -> {
                        if (gallery && k % 4 == 1) set(x, y, z, "minecraft:barrel", "facing", s.in());
                        else step(x, y, z, s.out());
                    }
                    case RINGING -> {
                        step(x, y, z, s.out());
                        // Boards with the great peals painted on them.
                        if (s.tall && k % 3 != 2) put(x, y + 2, z, "minecraft:dark_oak_trapdoor", "facing", s.in(), "half", "bottom", "open", "true");
                    }
                    case CLOCK -> {
                        if (k % 4 == 0) {
                            set(x, y, z, "minecraft:smithing_table");
                            candles(x, y + 1, z, 2);
                        } else if (k % 4 == 1) set(x, y, z, "minecraft:polished_blackstone_wall");
                        else if (k % 4 == 2 && s.tall) for (int h = 0; h < 2; h++) set(x, y + h, z, "minecraft:barrel", "facing", s.in());
                    }
                    case TREASURY -> {
                        if (k % 3 == 1 && s.tall) for (int h = 0; h < 3; h++) set(x, y + h, z, h == 2 ? st.trim.slab(g.seed, x, y + h, z, 0) : "minecraft:iron_bars", h == 2 ? new String[]{"type", "bottom"} : new String[0]);
                        else if (k % 3 == 0) set(x, y, z, "minecraft:chest", "facing", s.in());
                        else set(x, y, z, "minecraft:decorated_pot", "facing", s.in());
                    }
                    case WATCH -> {
                        // Beds along the walls, a chest between each two.
                        if (i % 3 == 0 && i + 1 < n) {
                            Spot t = run.get(i + 1);
                            String bed = st.carpet.replace("_carpet", "_bed"), way = Mason.dir(x - t.x, z - t.z);
                            if (free(t.x, y, t.z) && set(x, y, z, bed, "part", "head", "facing", way)) set(t.x, y, t.z, bed, "part", "foot", "facing", way);
                        } else if (i % 3 == 2) {
                            set(x, y, z, "minecraft:chest", "facing", s.in());
                        }
                    }
                    case LIBRARY -> {
                        if (k % 5 == 3) set(x, y, z, "minecraft:lectern", "facing", s.in());
                        else for (int h = 0; h < (s.tall ? 3 : 1); h++) set(x, y + h, z, "minecraft:bookshelf");
                    }
                    case CHAPEL -> {
                        if (k % 4 == 2) {
                            set(x, y, z, stone(x, y, z));
                            candles(x, y + 1, z, 4);
                        } else step(x, y, z, s.out());
                    }
                    case STORE -> {
                        int high = s.tall ? 1 + (int) (Hash.hash(g.seed, "stack", x, y, z) * 2.99) : 1;
                        String what = i / 3 % 2 == 0 ? "minecraft:barrel" : "minecraft:packed_mud";
                        for (int h = 0; h < high; h++) {
                            if (what.endsWith("barrel")) set(x, y + h, z, what, "facing", s.in());
                            else set(x, y + h, z, what);
                        }
                    }
                    case WORKSHOP -> {
                        // Plank ends and squared stone, stacked; a tool bench at the ends.
                        if (k == 0) set(x, y, z, i == 0 ? "minecraft:grindstone" : "minecraft:anvil", "facing", s.in());
                        else if (k % 4 != 3) for (int h = 0; h < (s.tall ? 2 : 1); h++) {
                            if (i < n / 2) set(x, y + h, z, st.timberLog, "axis", s.dx != 0 ? "z" : "x");
                            else set(x, y + h, z, stone(x, y + h, z));
                        }
                    }
                    case GAOL -> {
                        if (s.tall && k % 3 == 1) {
                            put(x, y + 2, z, "minecraft:iron_chain", "axis", s.dx != 0 ? "x" : "z");
                            set(x, y, z, "minecraft:hay_block", "axis", "y");
                        } else if (k % 3 == 0) set(x, y, z, st.trim.slab(g.seed, x, y, z, 0), "type", "bottom");
                    }
                    case ARMOURY -> {
                        if (k % 4 == 3) set(x, y, z, "minecraft:barrel", "facing", "up");
                        else {
                            set(x, y, z, st.timberSlab, "type", "bottom");
                            if (s.tall) put(x, y + 1, z, st.timberTrapdoor, "facing", s.in(), "half", "bottom", "open", "true");
                            if (s.tall && k % 2 == 0) put(x, y + 2, z, "minecraft:dark_oak_trapdoor", "facing", s.in(), "half", "bottom", "open", "true");
                        }
                    }
                    case KITCHEN -> {
                        switch (k % 4) {
                            case 0 -> set(x, y, z, "minecraft:smoker", "facing", s.in());
                            case 1 -> table(x, y, z);
                            case 2 -> {
                                for (int h = 0; h < (s.tall ? 2 : 1); h++) set(x, y + h, z, "minecraft:barrel", "facing", s.in());
                            }
                            default -> set(x, y, z, "minecraft:decorated_pot", "facing", s.in());
                        }
                        if (s.tall) put(x, y + 2, z, st.timberSlab, "type", "top");
                    }
                    case WINDLASS -> {
                        // Dressed stone waiting to go up, and coils of rope.
                        if (k % 3 == 2) set(x, y, z, "minecraft:bamboo_mosaic_slab", "type", "bottom");
                        else {
                            set(x, y, z, stone(x, y, z));
                            if (k % 3 == 1) set(x, y + 1, z, st.trim.slab(g.seed, x, y + 1, z, 0), "type", "bottom");
                        }
                    }
                    case OBSERVATORY -> {
                        if (k % 4 == 1) set(x, y, z, "minecraft:cartography_table");
                        else if (k % 4 == 2) {
                            table(x, y, z);
                            candles(x, y + 1, z, 2);
                        } else for (int h = 0; h < (s.tall ? 2 : 1); h++) set(x, y + h, z, "minecraft:bookshelf");
                    }
                }
            }
        }
    }
}
