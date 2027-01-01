package io.github.tjhgibbs.capella.core.small;

import java.util.Set;

/**
 * What stands in the rooms of a keep. Small things are written out as pieces: columns side by side, each from the floor up, and
 * after a slash the row in front of them. Everything keeps off the ways through, and is placed in mirrored pairs.
 */
final class GabledKeepFittings {
    static final String CRATES = "BB B .", BENCH = "h h h", SHELVES = "LLL SSS SSS SSS LLL", DESK = "S T T T S / . . j . .";
    private static final String CASE = "LLL SSS SSS SSS SSS LLL", RACK = "Fl w G w Fl", ARMS = "LL Ki Xi Ki LL", BARRELS = "B BB BB B", HAY = "H HH H", CHESTS = "B x x B", BUNK = "D L D / d . d", FORGE = "U f A . U",
            READING = "LLL SSS TC SSS LLL / . . j . .", SIDEBOARD = "P TC P TC P", ALTAR = "wl PC wl", COOK = "B k f k B", WARDROBE = "LLL PPP PPP LLL", WASH = "P U P", MAPS = "SS c SS / . j .", POTS = "p . p . p";

    private final Masses b;
    private final Mason m;
    private final Style s;
    private final Set<Long> keep;

    GabledKeepFittings(Masses b, Set<Long> keep) {
        this.b = b;
        m = b.m;
        s = b.s;
        this.keep = keep;
    }

    private boolean free(int x, int y, int z) {
        return m.air(x, y, z) && !keep.contains(Masses.key(x, y, z));
    }

    private void put(int x, int y, int z, String name, String... props) {
        if (free(x, y, z)) m.set(x, y, z, name, props);
    }

    // ---- Lamps -----------------------------------------------------------------------------------

    /** A lantern on a stone bracket; {@code dx, dz} is the way to what it is fixed to. */
    void bracket(int x, int y, int z, int dx, int dz) {
        if (!free(x, y, z) || !free(x, y + 1, z) || m.air(x + dx, y, z + dz)) return;
        b.stairs(s.trim, x, y, z, Mason.dir(dx, dz), true);
        m.set(x, y + 1, z, "minecraft:lantern", "hanging", "false");
    }

    /** A banner hung from a wall or a pier behind it; {@code dx, dz} is the way it faces. */
    void banner(int x, int y, int z, int dx, int dz) {
        if (free(x, y, z) && m.air(x, y - 1, z) && !m.air(x - dx, y, z - dz)) m.set(x, y, z, "minecraft:red_wall_banner", "facing", Mason.dir(dx, dz));
    }

    /** On the inside of a wall, {@code depth} in from its face; outside it where there is no more to be said. */
    void sconce(Masses.Mass a, int side, int u, int depth, int floor) {
        bracket(a.x(side, u, depth), floor + 3, a.z(side, u, depth), a.x(side, u, depth - 1) - a.x(side, u, depth), a.z(side, u, depth - 1) - a.z(side, u, depth));
    }

    /** On the outside of a wall. */
    void sconce(Masses.Mass a, int side, int u, int floor) {
        int d = -1;
        while (d > -4 && !m.air(a.x(side, u, d), floor + 3, a.z(side, u, d))) d--;
        bracket(a.x(side, u, d), floor + 3, a.z(side, u, d), a.x(side, u, d + 1) - a.x(side, u, d), a.z(side, u, d + 1) - a.z(side, u, d));
    }

    /** Four arms and a boss, with a lantern under each, on a chain from whatever is overhead up to {@code most}. */
    void chandelier(int x, int y, int z, int most) {
        int top = y + 1;
        while (top < most && m.air(x, top, z)) top++;
        if (m.air(x, top, z) || !m.air(x, y, z)) return;
        for (int k = y + 1; k < top; k++) m.set(x, k, z, "minecraft:iron_chain", "axis", "y");
        m.set(x, y, z, s.timberLog, "axis", "y");
        m.setIfAir(x, y - 1, z, "minecraft:lantern", "hanging", "true");
        for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) for (int r = 1; r <= 2; r++) {
            if (!m.air(x + r * d[0], y, z + r * d[1])) break;
            m.set(x + r * d[0], y, z + r * d[1], s.timberFence);
            if (r == 2) m.setIfAir(x + r * d[0], y - 1, z + r * d[1], "minecraft:lantern", "hanging", "true");
        }
    }

    // ---- Pieces ----------------------------------------------------------------------------------

    /** Against the inside of a wall, its middle at {@code u}. */
    boolean piece(Masses.Mass a, int side, int u, int y, String piece) {
        int x = a.x(side, u, a.thick), z = a.z(side, u, a.thick);
        return piece(x, y, z, a.x(side, u, a.thick + 1) - x, a.z(side, u, a.thick + 1) - z, true, piece);
    }

    /**
     * @param dx   the way out into the room, with {@code dz}
     * @param wall whether it leans on a wall, and stops short of any window in that
     */
    boolean piece(int x, int y, int z, int dx, int dz, boolean wall, String piece) {
        int ax = dx == 0 ? 1 : 0, az = 1 - ax;
        String[] rows = piece.split(" / ");
        for (int r = 0; r < rows.length; r++) {
            String[] cols = rows[r].split(" ");
            for (int c = 0; c < cols.length; c++) {
                if (cols[c].equals(".")) continue;
                int px = x + r * dx + (c - cols.length / 2) * ax, pz = z + r * dz + (c - cols.length / 2) * az;
                if (!free(px, y, pz) || m.air(px, y - 1, pz) || m.is(px, y - 1, pz, "minecraft:lantern")) return false;
            }
        }
        for (int r = 0; r < rows.length; r++) {
            String[] cols = rows[r].split(" ");
            for (int c = 0; c < cols.length; c++) for (int h = 0; h < cols[c].length(); h++) {
                int px = x + r * dx + (c - cols.length / 2) * ax, pz = z + r * dz + (c - cols.length / 2) * az;
                if (wall && r == 0 && h > 0 && open(px - dx, y + h, pz - dz)) break;
                if (!free(px, y + h, pz)) break;
                block(cols[c].charAt(h), px, y + h, pz, dx, dz);
            }
        }
        return true;
    }

    /** Whether there is a window or nothing in a wall. */
    private boolean open(int x, int y, int z) {
        return m.air(x, y, z) || m.get(x, y, z).name.contains("pane") || m.get(x, y, z).name.contains("froglight");
    }

    private void block(char c, int x, int y, int z, int dx, int dz) {
        String out = Mason.dir(dx, dz), in = Mason.dir(-dx, -dz);
        switch (c) {
            case 'B' -> m.set(x, y, z, "minecraft:barrel", "facing", "up");
            case 'S' -> m.set(x, y, z, "minecraft:bookshelf");
            case 'L' -> m.set(x, y, z, s.timberLog, "axis", "y");
            case 'P' -> m.set(x, y, z, s.lining);
            case 'F' -> m.set(x, y, z, s.timberFence);
            case 'T' -> m.slab(x, y, z, s.timberSlab, true);
            case 'C' -> m.set(x, y, z, "minecraft:candle", "candles", "3", "lit", "true");
            case 'l' -> m.set(x, y, z, "minecraft:lantern", "hanging", "false");
            case 'H' -> m.set(x, y, z, "minecraft:hay_block", "axis", "y");
            case 'x' -> m.set(x, y, z, "minecraft:chest", "facing", out);
            case 'K' -> m.set(x, y, z, "minecraft:smithing_table");
            case 'A' -> m.set(x, y, z, "minecraft:anvil", "facing", Mason.dir(dz, dx));
            case 'G' -> m.set(x, y, z, "minecraft:grindstone", "face", "floor", "facing", out);
            case 'f' -> m.set(x, y, z, "minecraft:smoker", "facing", out, "lit", "false");
            case 'k' -> m.set(x, y, z, "minecraft:crafting_table");
            case 'U' -> m.set(x, y, z, "minecraft:water_cauldron", "level", "3");
            case 'c' -> m.set(x, y, z, "minecraft:cartography_table");
            case 'E' -> m.set(x, y, z, "minecraft:lectern", "facing", out);
            case 'h' -> m.stairs(x, y, z, s.timberStairs, in, false);
            case 'j' -> m.stairs(x, y, z, s.timberStairs, out, false);
            case 'p' -> m.set(x, y, z, "minecraft:decorated_pot", "facing", out);
            case 'X' -> m.set(x, y, z, "minecraft:target");
            case 'w' -> b.trimWall(x, y, z);
            case 't' -> b.trim(x, y, z);
            case 'i' -> m.set(x, y, z, "minecraft:iron_bars");
            case 'D', 'd' -> m.set(x, y, z, "minecraft:red_bed", "facing", in, "part", c == 'D' ? "head" : "foot");
            case '.' -> { }
            default -> throw new IllegalArgumentException("no piece " + c);
        }
    }

    /** A chimney breast with a fire in it against the middle of a wall, drawing in as it goes up. */
    void hearth(Masses.Mass a, int side, int u, int y, int high) {
        for (int c = -2; c <= 2; c++) for (int d = 0; d < 2; d++) for (int h = 0; h < 4; h++) {
            if (!free(a.x(side, u + c, a.thick + d), y + h, a.z(side, u + c, a.thick + d))) return;
        }
        String wall = Mason.dir(a.x(side, u, 0) - a.x(side, u, 1), a.z(side, u, 0) - a.z(side, u, 1));
        for (int h = 0; h < high; h++) for (int c = -2; c <= 2; c++) for (int d = 0; d < 2; d++) {
            int x = a.x(side, u + c, a.thick + d), z = a.z(side, u + c, a.thick + d);
            boolean mouth = Math.abs(c) < 2 && h < 3, hood = h == 3 || h == 4;
            if (mouth) {
                if (h == 0 && d == 0) m.set(x, y, z, "minecraft:campfire", "facing", wall, "lit", c == 0 ? "true" : "false");
                else if (h == 2 && c != 0) b.stairs(s.trim, x, y + h, z, Mason.dir(Integer.signum(a.x(side, u + c, 0) - a.x(side, u, 0)), Integer.signum(a.z(side, u + c, 0) - a.z(side, u, 0))), true);
                keep.add(Masses.key(x, y + h, z));
            } else if (h < 5) {
                if (hood) b.trim(x, y + h, z);
                else b.set(s.plinth, x, y + h, z);
            } else if (d == 0 && Math.abs(c) < 2) b.set(b.calm, x, y + h, z);
            else if (d == 0 && h == 5) b.stairs(s.trim, x, y + h, z, Mason.dir(-Integer.signum(a.x(side, u + c, 0) - a.x(side, u, 0)), -Integer.signum(a.z(side, u + c, 0) - a.z(side, u, 0))), false);
            else if (d == 1 && h == 5) b.stairs(s.trim, x, y + h, z, wall, false);
        }
        for (int c = -2; c <= 2; c++) for (int k = 0; k < 2; k++) keep.add(Masses.key(a.x(side, u + c, a.thick + 2), y + k, a.z(side, u + c, a.thick + 2)));
    }

    // ---- Rooms -----------------------------------------------------------------------------------

    private record Look(String near, String far, String small) {
    }

    /** What goes along the walls: beside the middle, further off, and where neither fits. */
    private static Look look(GabledKeepRooms.Role r) {
        return switch (r) {
            case ENTRANCE -> new Look(RACK, BARRELS, BENCH);
            case GREAT_HALL -> new Look(SIDEBOARD, BARRELS, BENCH);
            case LIBRARY -> new Look(CASE, READING, SHELVES);
            case CHAPEL -> new Look(ALTAR, BENCH, POTS);
            case ARMOURY -> new Look(ARMS, FORGE, RACK);
            case COUNCIL -> new Look(MAPS, SHELVES, BENCH);
            case GARRISON -> new Look(BUNK, CHESTS, BENCH);
            case STORES -> new Look(BARRELS, HAY, CRATES);
            case SOLAR -> new Look(DESK, SHELVES, BENCH);
            case BEDCHAMBER -> new Look(WARDROBE, WASH, BENCH);
            case STUDY -> new Look(READING, SHELVES, MAPS);
            case TREASURY -> new Look(CHESTS, BARRELS, POTS);
            case LOOKOUT -> new Look(MAPS, BENCH, BENCH);
        };
    }

    private Masses.Mass of;

    void in(Masses.Mass a) {
        of = a;
    }

    /**
     * @param room the whole floor, and {@code mid} the clear middle of it
     * @param px   piers along x where the floor has aisles, or null
     */
    void furnish(GabledKeepRooms.Role role, GabledKeepRooms.Rect room, GabledKeepRooms.Rect mid, int y, int high, int[] px) {
        // Between walls there has to be a way past a dais; in an aisled hall it is behind the arcade.
        boolean dais = px == null && mid.l() > 9 && (role == GabledKeepRooms.Role.GREAT_HALL || role == GabledKeepRooms.Role.CHAPEL);
        middle(role, dais ? new GabledKeepRooms.Rect(mid.x0(), mid.z0() + 2, mid.x1(), mid.z1() - 2) : mid, y, high);
        if (of == null) return;
        boolean fire = role == GabledKeepRooms.Role.GREAT_HALL || role == GabledKeepRooms.Role.SOLAR || role == GabledKeepRooms.Role.BEDCHAMBER || role == GabledKeepRooms.Role.COUNCIL || role == GabledKeepRooms.Role.GARRISON;
        if (fire) for (int side = 0; side < 4; side += 2) hearth(of, side, of.length(side) / 2, y, Math.min(high, 11));
        walls(role, y);
    }

    private void walls(GabledKeepRooms.Role role, int y) {
        // The very smallest have only room to turn round in.
        if (Math.min(of.length(0), of.length(1)) - 2 * of.thick < 7) return;
        Look l = look(role);
        for (int side = 0; side < 4; side++) {
            int n = of.length(side), mid = n / 2, reach = mid - of.thick - 1;
            // One thing in the middle, where there is neither door nor fire; then outwards from it with a gap between one and the next.
            int first = 3;
            for (String t : new String[]{l.near, l.far, l.small}) if (width(t) / 2 <= reach && width(t) <= 5 && piece(of, side, mid, y, t)) {
                first = width(t) / 2 + 2;
                break;
            }
            for (int u = first, k = 0; u + 1 <= reach; k++) {
                String[] tries = {k % 2 == 0 ? l.near : l.far, k % 2 == 0 ? l.far : l.near, l.small};
                int used = 0;
                for (String t : tries) {
                    int wide = width(t);
                    int at = u + wide / 2;
                    if (at + wide / 2 > reach) continue;
                    boolean one = piece(of, side, mid + at, y, t), two = piece(of, side, mid - at, y, t);
                    if (one || two) {
                        used = wide;
                        break;
                    }
                }
                u += used == 0 ? 1 : used + 1;
            }
        }
    }

    private static int width(String piece) {
        int w = piece.split(" / ")[0].split(" ").length;
        return w % 2 == 0 ? w + 1 : w;
    }

    private void middle(GabledKeepRooms.Role role, GabledKeepRooms.Rect r, int y, int high) {
        if (r.w() < 3 || r.l() < 3) return;
        int cx = r.cx(), cz = r.cz();
        switch (role) {
            case ENTRANCE -> {
                for (int c = -1; c <= 1; c += 2) for (int x = r.x0() + 2; x <= r.x1() - 2; x += 5) piece(x, y, cz + c * (r.l() / 2 - 1), 0, -c, false, "L F L");
                // A fire to come in to, where there is no stair in the middle.
                if (free(cx, y, cz) && free(cx, y + 1, cz)) {
                    for (int i = -1; i <= 1; i++) for (int k = -1; k <= 1; k++) if (i != 0 || k != 0) put(cx + i, y, cz + k, s.trim.slab(b.seed, cx + i, y, cz + k, 0), "type", "bottom");
                    b.trim(cx, y, cz);
                    put(cx, y + 1, cz, "minecraft:campfire", "facing", "west", "lit", "true");
                }
            }
            case GREAT_HALL -> hall(r, y);
            case LIBRARY -> {
                for (int x = r.x0() + 1; x <= r.x1() - 1; x += 4) for (int c = -1; c <= 1; c += 2) for (int z = 3; z <= r.l() / 2; z++) for (int h = 0; h < Math.min(3, high - 1); h++) {
                    put(x, y + h, cz + c * z, z == 3 || z == r.l() / 2 ? s.timberLog : "minecraft:bookshelf");
                    if (h == 2 && z == 3) put(x, y + 3, cz + c * z, "minecraft:lantern", "hanging", "false");
                }
                for (int x = r.x0() + 3; x <= r.x1() - 3; x += 4) {
                    put(x, y, cz, s.timberSlab, "type", "top");
                    put(x, y + 1, cz, "minecraft:candle", "candles", "3", "lit", "true");
                }
            }
            case CHAPEL -> chapel(r, y);
            case ARMOURY -> {
                for (int x = r.x0() + 2; x <= r.x1() - 2; x += 6) for (int c = -1; c <= 1; c += 2) for (int z = 4; z <= r.l() / 2 - 1; z += 5) piece(x, y, cz + c * z, 0, -c, false, "LL Ki G Ki LL");
                put(r.x1(), y, cz, "minecraft:hay_block", "axis", "y");
                put(r.x1(), y + 1, cz, "minecraft:target");
                rug(new GabledKeepRooms.Rect(r.x0(), cz - 1, r.x1() - 1, cz + 1), y);
            }
            case COUNCIL -> table(r, y);
            case GARRISON -> {
                for (int x = r.x0() + 1; x <= r.x1() - 1; x += 4) for (int c = -1; c <= 1; c += 2) if (r.l() >= 9) piece(x, y, cz + c * (r.l() / 2 - 1), 0, -c, false, "D L D / d . d");
                for (int x = r.x0() + 1; x <= r.x1() - 1; x++) {
                    put(x, y, cz, s.timberSlab, "type", "top");
                    if (x % 4 == 0) put(x, y + 1, cz, "minecraft:candle", "candles", "3", "lit", "true");
                    for (int c = -1; c <= 1; c += 2) if (x % 2 == 0) put(x, y, cz + c, s.timberStairs, "facing", Mason.dir(0, c), "half", "bottom");
                }
            }
            case STORES, TREASURY -> {
                String t = role == GabledKeepRooms.Role.STORES ? "BB BB B" : "x B x";
                for (int x = r.x0() + 1; x <= r.x1() - 1; x += 5) for (int c = -1; c <= 1; c += 2) for (int z = 3; z <= r.l() / 2; z += 4) {
                    piece(x, y, cz + c * z, 0, -c, false, t);
                    if (role == GabledKeepRooms.Role.STORES) piece(x, y, cz + c * (z + 1), 0, -c, false, "B BB B");
                }
                if (role == GabledKeepRooms.Role.TREASURY && r.w() >= 7 && r.l() >= 7) cage(cx, y, cz);
            }
            case SOLAR, STUDY -> {
                rug(new GabledKeepRooms.Rect(cx - Math.min(4, r.w() / 2), cz - Math.min(3, r.l() / 2), cx + Math.min(4, r.w() / 2), cz + Math.min(3, r.l() / 2)), y);
                clearRug(cx - 1, y, cz - 2, cx + 1, cz + 2);
                for (int x = -1; x <= 1; x++) put(cx + x, y, cz, s.timberSlab, "type", "top");
                put(cx, y + 1, cz, "minecraft:candle", "candles", "4", "lit", "true");
                for (int c = -1; c <= 1; c += 2) for (int x = -1; x <= 1; x++) put(cx + x, y, cz + c * 2, s.timberStairs, "facing", Mason.dir(0, c), "half", "bottom");
            }
            case BEDCHAMBER -> bed(r, y, high);
            case LOOKOUT -> {
                put(cx, y, cz, s.timberLog, "axis", "y");
                put(cx, y + 1, cz, "minecraft:cartography_table");
            }
        }
    }

    private void rug(GabledKeepRooms.Rect r, int y) {
        for (int x = r.x0(); x <= r.x1(); x++) for (int z = r.z0(); z <= r.z1(); z++) {
            if (m.air(x, y, z) && !m.air(x, y - 1, z)) m.set(x, y, z, s.carpet);
        }
    }

    private void clearRug(int x0, int y, int z0, int x1, int z1) {
        for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) if (m.is(x, y, z, s.carpet)) m.clear(x, y, z);
    }

    /** A dais with the high table and a canopied chair, long tables below it, and a runner up the middle. */
    private void hall(GabledKeepRooms.Rect r, int y) {
        int cz = r.cz(), dais = r.w() >= 13 ? 5 : 3, x0 = r.x1() - dais + 1;
        for (int x = x0; x <= r.x1(); x++) for (int z = r.z0(); z <= r.z1(); z++) {
            if (!free(x, y, z)) continue;
            if (x == x0) b.stairs(s.trim, x, y, z, "east", false);
            else m.set(x, y, z, x == r.x1() || z == r.z0() || z == r.z1() ? s.floorBorder.block(b.seed, x, y, z, 0) : s.floorField.block(b.seed, x, y, z, 0));
        }
        if (dais == 5) {
            int reach = Math.min(5, r.l() / 2 - 2);
            for (int c = -reach; c <= reach; c++) {
                put(x0 + 2, y + 1, cz + c, s.timberSlab, "type", "top");
                if (c % 3 == 0) put(x0 + 2, y + 2, cz + c, "minecraft:candle", "candles", "3", "lit", "true");
                if (c != 0 && c % 2 == 0) put(x0 + 3, y + 1, cz + c, s.timberStairs, "facing", "east", "half", "bottom");
            }
        }
        // The chair of state, on the axis against the arcade.
        m.stairs(r.x1(), y + 1, cz, s.timberStairs, "east", false);
        for (int c = -1; c <= 1; c += 2) for (int h = 1; h <= 4; h++) m.set(r.x1(), y + h, cz + c, h == 4 ? s.timberStairs : s.timberLog, h == 4 ? new String[]{"facing", Mason.dir(0, -c), "half", "bottom"} : new String[]{"axis", "y"});
        m.set(r.x1(), y + 4, cz, s.timber);
        for (int x = r.x0(); x < x0; x++) put(x, y, cz, s.carpet);
        for (int c = -1; c <= 1; c += 2) for (int row = 4; row + 1 <= r.l() / 2; row += 5) for (int x = r.x0() + 1; x <= x0 - 3; x++) {
            if ((x - r.x0()) % 7 == 0) continue;
            put(x, y, cz + c * row, s.timberSlab, "type", "top");
            if (x % 3 == 0) put(x, y + 1, cz + c * row, "minecraft:candle", "candles", "3", "lit", "true");
            put(x, y, cz + c * (row + 1), s.timberStairs, "facing", Mason.dir(0, c), "half", "bottom");
            put(x, y, cz + c * (row - 1), s.timberStairs, "facing", Mason.dir(0, -c), "half", "bottom");
        }
    }

    private void chapel(GabledKeepRooms.Rect r, int y) {
        int cz = r.cz(), x0 = r.x1() - 3;
        for (int x = x0; x <= r.x1(); x++) for (int z = r.z0(); z <= r.z1(); z++) {
            if (!free(x, y, z)) continue;
            if (x == x0) b.stairs(s.trim, x, y, z, "east", false);
            else m.set(x, y, z, s.sanctuary.block(b.seed, x, y, z, 0));
        }
        for (int c = -1; c <= 1; c++) {
            b.trim(r.x1() - 1, y + 1, cz + c);
            if (c != 0) m.set(r.x1() - 1, y + 2, cz + c, "minecraft:candle", "candles", "4", "lit", "true");
        }
        m.set(r.x1() - 1, y + 2, cz, "minecraft:lantern", "hanging", "false");
        // A screen behind the altar.
        for (int c = -2; c <= 2; c++) for (int h = 1; h <= 5 - Math.abs(c); h++) {
            if (Math.abs(c) == 2 || h == 5 - Math.abs(c)) b.trim(r.x1(), y + h, cz + c);
            else m.set(r.x1(), y + h, cz + c, s.glassRich.block(b.seed, r.x1(), y + h, cz + c, 0));
        }
        for (int x = r.x0(); x < x0; x++) put(x, y, cz, s.carpet);
        for (int x = r.x0() + 2; x <= x0 - 2; x += 2) for (int c = -1; c <= 1; c += 2) for (int z = 2; z <= r.l() / 2 - 1; z++) put(x, y, cz + c * z, s.timberStairs, "facing", "west", "half", "bottom");
    }

    /** A round table with chairs all round it. */
    private void table(GabledKeepRooms.Rect r, int y) {
        int big = Math.min(4, Math.min(r.w(), r.l()) / 2 - 1), cx = r.cx(), cz = r.cz();
        for (int i = -big - 2; i <= big + 2; i++) for (int k = -big - 2; k <= big + 2; k++) {
            double d = Math.hypot(i, k);
            if (d <= big + 0.4) {
                put(cx + i, y, cz + k, s.timberSlab, "type", "top");
                if (i % 2 == 0 && k % 2 == 0 && Math.abs(i) + Math.abs(k) == 2) put(cx + i, y + 1, cz + k, "minecraft:candle", "candles", "3", "lit", "true");
            } else if (d <= big + 1.5 && d > big + 0.8 && Math.floorMod(i + k, 2) == 0) {
                put(cx + i, y, cz + k, s.timberStairs, "facing", Math.abs(i) >= Math.abs(k) ? Mason.dir(i, 0) : Mason.dir(0, k), "half", "bottom");
            }
        }
    }

    /** A bed with a canopy on four posts, its head to the far wall, on a rug. */
    private void bed(GabledKeepRooms.Rect r, int y, int high) {
        int cz = r.cz(), x1 = r.x1();
        if (r.w() < 6 || r.l() < 5) return;
        for (int c = -2; c <= 2; c += 4) for (int x = x1 - 4; x <= x1; x += 4) for (int h = 0; h < 4; h++) put(x, y + h, cz + c, h == 0 ? s.timberLog : s.timberFence);
        for (int x = x1 - 4; x <= x1; x++) for (int c = -2; c <= 2; c++) {
            put(x, y + 4, cz + c, s.timberSlab, "type", "bottom");
            if (x == x1 && Math.abs(c) < 2) for (int h = 0; h < 4; h++) m.set(x, y + h, cz + c, h < 2 ? s.lining : "minecraft:red_wool");
        }
        for (int c = -1; c <= 1; c++) {
            m.set(x1 - 1, y, cz + c, "minecraft:red_bed", "facing", "east", "part", "head");
            m.set(x1 - 2, y, cz + c, "minecraft:red_bed", "facing", "east", "part", "foot");
        }
        rug(new GabledKeepRooms.Rect(Math.max(r.x0(), x1 - 8), cz - 3, x1, cz + 3), y);
        for (int c = -1; c <= 1; c += 2) piece(r.x0() + 1, y, cz + c * 2, 1, 0, false, "h");
    }

    /** A strong room of iron bars with the chests in it, its gate standing open. */
    private void cage(int cx, int y, int cz) {
        for (int i = -2; i <= 2; i++) for (int k = -2; k <= 2; k++) for (int h = 0; h < 4; h++) {
            boolean edge = Math.abs(i) == 2 || Math.abs(k) == 2, post = Math.abs(i) == 2 && Math.abs(k) == 2;
            if (i == -2 && k == 0 && h < 3) continue;
            if (h == 3) put(cx + i, y + h, cz + k, edge ? s.timberLog : "minecraft:iron_bars");
            else if (edge) put(cx + i, y + h, cz + k, post ? s.timberLog : "minecraft:iron_bars");
            else if (h == 0 && i == 1) put(cx + i, y, cz + k, "minecraft:chest", "facing", "west");
        }
        put(cx + 1, y + 1, cz, "minecraft:lantern", "hanging", "false");
    }

    /** Along the walls of a gallery: lighter things, and room to pass. */
    void gallery(GabledKeepRooms.Role role, Masses.Mass a, int y, int[] px, int[] pz) {
        of = a;
        walls(switch (role) {
            case ENTRANCE -> GabledKeepRooms.Role.ARMOURY;
            case GREAT_HALL -> GabledKeepRooms.Role.COUNCIL;
            default -> role;
        }, y);
    }
}
