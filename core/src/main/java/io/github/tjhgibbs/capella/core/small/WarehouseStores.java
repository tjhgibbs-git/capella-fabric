package io.github.tjhgibbs.capella.core.small;

/** What stands on the floors of a {@link Warehouse}: goods in aisles, the clerk's room, and what the clerk keeps under it. */
final class WarehouseStores {
    private final Warehouse b;
    private final Goods goods;
    private final Mason m;
    private final Style s;
    private final int in;

    WarehouseStores(Warehouse b) {
        this.b = b;
        goods = new Goods(b);
        m = b.m;
        s = b.s;
        in = b.hw - 1;
    }

    void fill() {
        if (b.office) office();
        for (int i = 0; i < b.n; i++) if (b.stock[i] == Warehouse.Stock.BINS) bins(b.level(i));
        if (!b.furnish) return;
        for (int i = 0; i < b.n; i++) {
            int y = b.level(i);
            switch (b.stock[i]) {
                case GROUND -> ground(y);
                case SACKS -> sacks(i, y);
                case CASKS -> casks(i, y);
                case RACKS -> racks(i, y);
                case WELL, GANGWAYS -> walls(i, y);
                default -> {
                }
            }
            if (b.stock[i] != Warehouse.Stock.BINS) islands(i, y, b.stock[i]);
        }
        loft();
        islands(b.n, b.loft, Warehouse.Stock.GANGWAYS);
        if (b.cockLoft()) islands(b.n, b.loft + 6, Warehouse.Stock.CASKS);
    }

    /** Whether goods may stand here: off the stairs and their landings, clear of the well, the doors and the middle aisle. */
    private boolean free(int i, int x, int z) {
        if (x <= b.a + 1 && Math.abs(z) <= 4 || x <= b.a || x >= b.b - 2 || Math.abs(z) > in || Math.abs(z) <= 1) return false;
        for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) if (b.stairwell(x + dx, z + dz)) return false;
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
            if (b.inWell(i, x + dx, z + dz) || i + 1 <= b.n && b.inWell(i + 1, x + dx, z + dz) && b.stock[Math.min(i + 1, b.n - 1)] != Warehouse.Stock.WELL) return false;
        }
        // In a narrow house the only way past the well runs along the wall behind its posts.
        // A single row against the wall itself leaves that way open, where the house is not too narrow for both.
        if (in < 10 && i > 0 && x >= b.well0 - 2 && x <= b.well1 + 2 && Math.abs(z) > b.wellHalf && !(in >= 7 && Math.abs(z) == in)) return false;
        if (m.air(x, b.level(i) - 1, z)) return false;
        if (i > 0) return !b.walls.landing(x, z);
        int door = b.sideDoorBay();
        // The way in from the side door, and a step to either hand of it.
        if (door >= 0 && Math.abs(x - (b.bays[door] + b.bays[door + 1]) / 2) <= 2) return false;
        if (b.loggia && x >= b.b - 6) return false;
        return !b.office || x > officeEnd() + 2 || z < officeWall() - 2;
    }

    private boolean free(int i, int x0, int x1, int z0, int z1) {
        for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) if (!free(i, x, z) || !m.air(x, b.level(i), z)) return false;
        return true;
    }

    /** Stacks against the walls and round the posts, a lane left between, no two bays alike. */
    private void ground(int y) {
        for (int k = 0; k + 1 < b.bays.length; k++) for (int side : new int[]{-1, 1}) {
            int x0 = b.bays[k] + 1, x1 = b.bays[k + 1] - 1;
            double draw = b.chance("ground", k, side, 0);
            int depth = in >= 8 ? 3 : 2;
            int high = 2 + (draw * 10 % 1 < 0.5 ? 1 : 0);
            // Where a stair or a door takes part of the bay, a shallower stack.
            for (int deep = depth; deep > 0 && !put(0, draw, x0, x1, side * (in - deep + 1), side * in, y, high); ) deep--;
            if (b.row >= 3 && in >= 7 && draw > 0.25) put(0, (draw * 7) % 1, x0 + 1, x1 - (draw > 0.6 ? 1 : 0), side * (b.row - (b.row >= 4 ? 1 : 0)), side * b.row, y, draw > 0.7 ? 2 : 1);
        }
        // What has just been landed waits in both corners of the loggia, out of the rain.
        if (b.loggia && in >= 5) for (int side : new int[]{-1, 1}) {
            int x = b.b - 4, z0 = Math.min(side * in, side * (in - 1));
            boolean room = true;
            for (int dx = 0; dx < 2; dx++) for (int z = z0; z <= z0 + 1; z++) room &= m.air(x + dx, y, z) && m.air(x + dx, y + 1, z) && !m.air(x + dx, y - 1, z) && !b.stairwell(x + dx - 2, z);
            if (room) goods.any(b.chance("landed", side, 0, 0), x, x + 1, z0, z0 + 1, y, 2);
        }
        // The balance stands where the carts come in, or as near to there as there is room.
        for (int x = b.a + 5; x < b.b - 7 && in >= 7; x++) for (int side : new int[]{1, -1}) {
            boolean room = true;
            for (int dx = -2; dx <= 2; dx++) for (int dz = -1; dz <= 1; dz++) room &= free(0, x + dx, x + dx, side * (b.row + 2) + dz, side * (b.row + 2) + dz);
            if (room && YardGear.balance(m, s, x, y, side * (b.row + 2))) return;
        }
    }

    private boolean put(int i, double draw, int x0, int x1, int za, int zb, int y, int high) {
        int z0 = Math.min(za, zb), z1 = Math.max(za, zb);
        while (x0 <= x1 && !free(i, x0, x0, z0, z1)) x0++;
        while (x1 >= x0 && !free(i, x1, x1, z0, z1)) x1--;
        if (x1 < x0 || !free(i, x0, x1, z0, z1)) return false;
        goods.any(draw, x0, x1, z0, z1, y, high);
        return true;
    }

    /** Heaps two blocks square, about half the places filled: cover at every height, never a straight run. */
    private void sacks(int i, int y) {
        for (int x = b.a + 2; x < b.b - 2; x += 2) for (int o = 2; o < in; o += 2) for (int side : new int[]{-1, 1}) {
            // A lane down each side as well as the middle one.
            if (in >= 8 && (o == 6 || o == 7)) continue;
            if (b.isBay(x) && o + 1 >= b.row && o <= b.row) continue;
            // Beyond that lane one across on every bay line, or heaps would shut in the floor between them.
            if (o >= 8 && (b.isBay(x) || b.isBay(x + 1))) continue;
            double draw = b.chance("heap", x, i, side * o);
            if (draw > 0.52) continue;
            int z0 = Math.min(side * o, side * (o + 1));
            if (free(i, x, x + 1, z0, z0 + 1)) goods.sacks(x, x + 1, z0, z0 + 1, y, 1 + (int) (draw / 0.52 * 3));
        }
    }

    /** Tiers of casks across the building, a lane on every bay line and gaps at the wall on alternate sides. */
    private void casks(int i, int y) {
        for (int k = 0; k + 1 < b.bays.length; k++) for (int side : new int[]{-1, 1}) {
            int x = (b.bays[k] + b.bays[k + 1]) / 2;
            boolean gap = (k + (side > 0 ? 1 : 0)) % 2 == 0;
            int o0 = 3, o1 = gap ? in - 2 : in;
            int z0 = Math.min(side * o0, side * o1), z1 = Math.max(side * o0, side * o1);
            while (z0 <= z1 && !free(i, x, x + 1, z0, z0)) z0++;
            while (z1 >= z0 && !free(i, x, x + 1, z1, z1)) z1--;
            if (z1 - z0 < 1 || !free(i, x, x + 1, z0, z1)) continue;
            goods.casks(x, x + 1, z0, z1, y, Math.min(3, 1 + (z1 - z0) / 2), true);
        }
    }

    /** Shelves the length of each bay along the post rows and the walls, stocked unevenly so that one can see through. */
    private void racks(int i, int y) {
        int[] rows = b.row >= 4 || b.row == 3 && in >= 7 ? new int[]{b.row, in} : new int[]{in};
        for (int o : rows) for (int side : new int[]{-1, 1}) for (int k = 0; k + 1 < b.bays.length; k++) {
            int z = side * o, x0 = b.bays[k] + (o == b.row ? 1 : 0), x1 = b.bays[k + 1] - 1;
            while (x0 <= x1 && !free(i, x0, z)) x0++;
            while (x1 >= x0 && !free(i, x1, z)) x1--;
            if (x1 - x0 < 2 || !free(i, x0, x1, z, z)) continue;
            // Now and then a bay stands empty: a way through.
            if (o == b.row && b.chance("rack", k, i, z) < 0.25) continue;
            for (int x = x0; x <= x1; x++) {
                boolean end = x == x0 || x == x1;
                double draw = b.chance("shelf", x, i, z);
                if (end) for (int v = 0; v < 3; v++) b.log(x, y + v, z, "y");
                else {
                    m.slab(x, y + 1, z, s.timberSlab, true);
                    m.slab(x, y + 2, z, s.timberSlab, true);
                    if (draw < 0.55) m.set(x, y, z, draw < 0.25 ? "minecraft:barrel" : draw < 0.4 ? "minecraft:packed_mud" : s.lining, draw < 0.25 ? new String[]{"facing", side > 0 ? "north" : "south"} : new String[0]);
                }
            }
        }
    }

    /** Bales and crates along the walls only. */
    private void walls(int i, int y) {
        for (int k = 0; k + 1 < b.bays.length; k++) for (int side : new int[]{-1, 1}) {
            double draw = b.chance("wall", k, i, side);
            if (draw < 0.15) continue;
            put(i, (draw * 9) % 1, b.bays[k] + 1, b.bays[k + 1] - 1, side * (in - (in >= 10 ? 1 : 0)), side * in, y, draw > 0.7 ? 2 : 1);
        }
    }

    /**
     * Boarded bins four high between the bay lines, open to the gangways of the floor above. Most are full to a jump
     * below the rim; an empty one is a drop with a hatch at the foot to walk out of.
     */
    private void bins(int y) {
        for (int k = 0; k + 1 < b.bays.length; k++) for (int side : new int[]{-1, 1}) {
            int x0 = b.bays[k] + 1, x1 = b.bays[k + 1] - 1, o0 = b.row - 1, o1 = b.hw - 3;
            int z0 = Math.min(side * o0, side * o1), z1 = Math.max(side * o0, side * o1);
            if (!b.binAt(k, side)) continue;
            boolean open = b.chance("bin", k, side, 1) < 0.4;
            for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) {
                boolean edge = x == x0 || x == x1 || z == z0 || z == z1, corner = (x == x0 || x == x1) && (z == z0 || z == z1);
                for (int v = 0; v < 4; v++) {
                    if (corner) b.log(x, y + v, z, "y");
                    else if (edge) m.set(x, y + v, z, s.lining);
                }
            }
            int mid = (x0 + x1) / 2, face = side > 0 ? z0 : z1;
            if (open) {
                m.clear(mid, y, face);
                m.clear(mid, y + 1, face);
                if (b.furnish) goods.grain(x0 + 1, x1 - 1, side > 0 ? z1 - 1 : z0 + 1, side > 0 ? z1 - 1 : z0 + 1, y, 1);
            } else if (b.furnish) goods.grain(x0 + 1, x1 - 1, z0 + 1, z1 - 1, y, 4);
        }
    }

    private int officeEnd() {
        return b.a + 7;
    }

    private int officeWall() {
        return b.hw - (b.hw >= 10 ? 7 : 5);
    }

    /**
     * The counting house by the landward door. Behind its book presses a passage goes down to a strongroom in the
     * body of the quay, which nothing outside gives away.
     */
    private void office() {
        int x0 = b.a + 1, x1 = officeEnd(), z0 = officeWall(), z1 = in, y = b.q;
        for (int x = x0; x <= x1; x++) for (int v = 0; v < 4; v++) wood(x, y + v, z0, x == x1 || (x - x0) % 3 == 0);
        for (int z = z0; z <= z1; z++) for (int v = 0; v < 4; v++) wood(x1, y + v, z, z == z0 || z == z1);
        // The clerk sees who comes in, and the door is round the corner from the cart way.
        for (int x : new int[]{x0 + 1, x0 + 2}) m.set(x, y + 1, z0, "minecraft:iron_bars");
        // Not where a post of the ground floor stands in the way.
        int door = b.row == z0 + 1 && (b.isBay(x1 - 1) || b.isBay(x1) || b.isBay(x1 + 1)) ? z0 + 2 : z0 + 1;
        m.set(x1, y, door, s.door, "facing", "west", "half", "lower", "hinge", "left", "open", "false");
        m.set(x1, y + 1, door, s.door, "facing", "west", "half", "upper", "hinge", "left", "open", "false");
        for (int x = x0 + 1; x < x1; x++) for (int v = 0; v < 4; v++) {
            if (b.furnish && v < 3) m.set(x, y + v, z1 - 1, "minecraft:bookshelf");
            else m.set(x, y + v, z1 - 1, s.lining);
        }
        strongroom(x0, z1);
        if (!b.furnish) return;
        m.set(x0 + 3, y, z0 + 1, s.timberStairs, "facing", "south", "half", "bottom");
        m.slab(x0 + 2, y, z0 + 1, s.timberSlab, true);
        m.set(x0 + 1, y, z0 + 1, "minecraft:lectern", "facing", "south");
        m.set(x0 + 2, y + 1, z0 + 1, "minecraft:candle", "candles", "2", "lit", "true");
        b.lantern(x0 + 3, y + 3, z0 + 1);
    }

    private void wood(int x, int y, int z, boolean post) {
        if (post) b.log(x, y, z, "y");
        else m.set(x, y, z, s.lining);
    }

    private void strongroom(int x0, int z) {
        int floor = b.q - 6, first = x0 + 1, xa = first + 7, xb = Math.min(xa + 7, b.b - 4);
        for (int i = 0; i < 6; i++) {
            for (int v = b.q - i; v <= b.q - i + 2; v++) m.clear(first + i, v, z);
            m.stairs(first + i, b.q - 1 - i, z, s.plinth.stairs(b.seed, first + i, 0, z, 0), "west", false);
        }
        for (int x = first + 6; x <= xb; x++) for (int o = x < xa ? z : z - 4; o <= z; o++) for (int v = floor; v < (x < xa ? floor + 3 : b.q - 1); v++) m.clear(x, v, o);
        for (int x = xa; x <= xb; x += 3) for (int o : new int[]{z - 4, z}) if (x > xa) {
            // Shallow piers and a rib carry the vault.
            b.trim(x, b.q - 2, o);
            if (x == xb) continue;
            b.trimStairs(x, b.q - 3, o, o == z ? "south" : "north", true);
        }
        b.lantern((xa + xb) / 2, b.q - 2, z - 2);
        if (!b.furnish) return;
        for (int o : new int[]{z - 4, z - 3, z - 1, z}) m.set(xb, floor, o, "minecraft:chest", "facing", "west");
        m.set(xb, floor, z - 2, "minecraft:gold_block");
        m.set(xa + 1, floor, z - 4, "minecraft:barrel", "facing", "up");
        m.set(xa + 2, floor, z - 4, "minecraft:barrel", "facing", "up");
    }

    /** The wheel that works the well's hoist, landward of it or else seaward. */
    private void machine() {
        if (!b.crane || b.hw < 7) return;
        int cx = (b.well0 + b.well1) / 2;
        for (int side : new int[]{-1, 1}) {
            int x = side < 0 ? b.well0 - 3 : b.well1 + 3, far = side < 0 ? b.well1 + 1 : b.well0 - 1;
            boolean way = true;
            for (int z = -3; z <= 3; z++) for (int dx = -1; dx <= 1; dx++) way &= m.air(x + dx, b.loft, z) && m.air(x + dx, b.loft + 1, z) && !m.air(x + dx, b.loft - 1, z);
            if (!way || !YardGear.treadwheel(m, s, x, b.loft, 0)) continue;
            // Its axle lies over the well as a drum, with the far end on a post.
            for (int at = x - side; at != far - side; at -= side) b.log(at, b.loft + 2, 0, "x");
            for (int v = 0; v < 2; v++) b.log(far, b.loft + v, 0, "y");
            wheel = x;
            return;
        }
    }

    /** Where the wheel stands, or far away. */
    private int wheel = -99;

    /** Sails laid out down the middle of the loft, where the floor is longest. */
    private void sails() {
        if (b.hw < 7) return;
        int w = b.hw >= 10 ? 2 : 1;
        for (int[] run : new int[][]{{b.a + 3, b.well0 - 4}, {b.well1 + 4, b.b - 4}}) {
            int x0 = run[0], x1 = run[1];
            if (wheel >= x0 - 2 && wheel <= x1 + 2) {
                if (wheel < b.well0) x1 = wheel - 3;
                else x0 = wheel + 3;
            }
            x1 = Math.min(x1, x0 + 9);
            if (x1 - x0 >= 4) YardGear.sail(m, x0, x1, b.loft, -w, w);
        }
    }

    // ---- The middle of the floors --------------------------------------------------------------

    /**
     * Whatever this floor keeps, stood out in the open where there is room for it with a lane all the way round: the floors would
     * else be wide empty halls with goods along the walls.
     */
    private void islands(int i, int y, Warehouse.Stock stock) {
        for (int x = b.a + 3; x < b.b - 3; x++) for (int z = -in + 1; z < in; z++) {
            double draw = b.chance("island", x, y, z);
            if (draw > 0.5) continue;
            boolean along = b.chance("island-turn", x, y, z) < 0.5;
            int long_ = stock == Warehouse.Stock.RACKS || stock == Warehouse.Stock.WELL ? 3 : 2, wide = long_ == 3 ? 1 : 2;
            int x1 = x + (along ? long_ : wide) - 1, z1 = z + (along ? wide : long_) - 1;
            // Racks stand as high as a wall, so they keep off the way down the middle from door to door.
            if (stock == Warehouse.Stock.RACKS && z <= 1 && z1 >= -1) continue;
            if (!clear(x, x1, z, z1, y)) continue;
            double kind = draw * 2;
            int high = kind < 0.4 ? 2 : 1;
            switch (stock) {
                case CASKS -> goods.casks(x, x1, z, z1, y, high, along);
                case SACKS -> goods.sacks(x, x1, z, z1, y, high);
                case RACKS -> rack(x, x1, z, z1, y);
                case WELL -> cutting(x, x1, z, z1, y, kind);
                case GROUND -> goods.any(b.chance("island-goods", x, y, z), x, x1, z, z1, y, high);
                default -> goods.bales(x, x1, z, z1, y, 1);
            }
        }
    }

    /** Open floor here and a step all round it, off the stairs, and out of the way of every door. */
    private boolean clear(int x0, int x1, int z0, int z1, int y) {
        // The cart way, and the way from the loading doors to the well.
        if (z0 <= 1 && z1 >= -1 && (y == b.q || x1 > b.b - 6)) return false;
        for (int x = x0 - 1; x <= x1 + 1; x++) for (int z = z0 - 1; z <= z1 + 1; z++) {
            if (x <= b.a || x >= b.b || Math.abs(z) > in || b.stairwell(x, z) || b.walls.landing(x, z) || m.air(x, y - 1, z)) return false;
            if (m.get(x, y - 1, z).name.endsWith("_stairs")) return false;
            boolean body = x >= x0 && x <= x1 && z >= z0 && z <= z1;
            for (int v = 0; v < (body ? 3 : 2); v++) if (!m.air(x, y + v, z)) return false;
        }
        for (int x = x0 - 2; x <= x1 + 2; x++) for (int z = z0 - 2; z <= z1 + 2; z++) if (b.stairwell(x, z)) return false;
        int door = b.sideDoorBay();
        int at = door < 0 ? 0 : (b.bays[door] + b.bays[door + 1]) / 2;
        return y > b.q || door < 0 || x1 < at - 1 || x0 > at + 1;
    }

    /** A rack that stands free, open from side to side. */
    private void rack(int x0, int x1, int z0, int z1, int y) {
        for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) {
            if (x == x0 && z == z0 || x == x1 && z == z1) for (int v = 0; v < 3; v++) b.log(x, y + v, z, "y");
            else {
                m.set(x, y, z, "minecraft:barrel", "facing", "up");
                m.slab(x, y + 1, z, s.timberSlab, true);
                m.slab(x, y + 2, z, s.timberSlab, true);
            }
        }
    }

    /** Where cloth is measured out: a long table with a bale on it, or a loom between bales. */
    private void cutting(int x0, int x1, int z0, int z1, int y, double kind) {
        for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) {
            boolean mid = x == (x0 + x1) / 2 && z == (z0 + z1) / 2;
            if (kind < 0.5) m.slab(x, y, z, s.timberSlab, true);
            else m.set(x, y, z, mid ? "minecraft:loom" : "minecraft:white_wool");
            if (kind < 0.5 && mid) m.set(x, y + 1, z, kind < 0.25 ? "minecraft:white_carpet" : "minecraft:white_wool");
        }
    }

    /** Odds and ends under the slope of the roof, sails and cordage more than cargo. */
    private void loft() {
        machine();
        sails();
        int y = b.loft, o = in - 2 + Math.min(2, b.eaves - b.loft);
        for (int k = 0; k + 1 < b.bays.length; k++) for (int side : new int[]{-1, 1}) {
            double draw = b.chance("loft", k, side, 0);
            if (draw < 0.35 || o < 3) continue;
            int x0 = b.bays[k] + 1, x1 = b.bays[k + 1] - 1, z0 = Math.min(side * (o - 1), side * o);
            for (int x = x0; x <= x1; x++) for (int z = z0; z <= z0 + 1; z++) {
                boolean near = false;
                for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) near |= b.stairwell(x + dx, z + dz) || b.inWell(b.n, x + dx, z + dz);
                if (in < 10 && x >= b.well0 - 2 && x <= b.well1 + 2) near = true;
                if (near || !m.air(x, y, z) || m.air(x, y - 1, z)) continue;
                if (draw < 0.6) goods.bales(x, x, z, z, y, 1);
                else if (draw < 0.8) goods.coil(x, z, y);
                else goods.sacks(x, x, z, z, y, 1);
            }
        }
    }
}
