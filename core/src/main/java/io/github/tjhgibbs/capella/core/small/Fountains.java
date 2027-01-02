package io.github.tjhgibbs.capella.core.small;

import io.github.tjhgibbs.capella.core.blockstate.BlockState;
import io.github.tjhgibbs.capella.core.params.BuildingParams;
import io.github.tjhgibbs.capella.core.params.Params;
import io.github.tjhgibbs.capella.core.raster.Volume;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Fountains for a square, and wells. The market fountain is an eight-sided basin round a column, with a spout on each face of its
 * head and a lamp on top; the tiered one is a lobed basin on steps, with bowls one above another that brim over into the
 * next. Only the springs and the standing water are laid: {@link #flow} then runs the water as the game would, so that
 * what is placed is already at rest. In ruins the springs are dry and rain stands in the sump below the ground.
 * A well is a shaft of still water under a curb, with a ladder out of it for whoever falls in.
 * The west edge is at x = 0 on the middle line, on the ground at y = 0.
 */
public final class Fountains {
    private static final String WATER = "minecraft:water";
    /** The floor of every basin, under two blocks of water or more. */
    static final int FLOOR = -2;

    final BuildingParams p;
    final Mason m;
    final Style s;
    final double seed;
    final boolean running, lit;
    /** Half the width, the middle along x, and the height of the topmost block over the ground. */
    final int half, cx, height;

    private Fountains(BuildingParams source) {
        p = source.copy();
        Params.clampSizes(p);
        seed = p.seed();
        m = new Mason(seed);
        s = Style.of(p.get(Params.STONE));
        running = p.get(Params.RUINATION) == Params.Ruination.INTACT;
        lit = p.get(Params.LIGHTING) != Params.Lighting.NONE;
        half = p.integer(Params.WIDTH) / 2;
        cx = half;
        height = p.integer(Params.HEIGHT);
    }

    public static Volume build(BuildingParams params, int turns) {
        Fountains f = new Fountains(params);
        switch (f.p.get(Params.FOUNTAIN)) {
            case MARKET -> f.market();
            case TIERED -> f.tiered();
            case WELL -> f.well();
            case WELL_HOUSE -> f.wellHouse();
            case WALL -> new WallFountain(f).build();
            case WASH_HOUSE -> new WashHouse(f).build();
            case PALACE -> new PalaceFountain(f).build();
        }
        f.flow();
        return f.m.toVolume(turns);
    }

    // ---- shapes ---------------------------------------------------------------------------------

    interface Plan {
        /** In the figure, drawn in by {@code k} all round (or out, when negative). */
        boolean has(int dx, int dz, int k);
    }

    static boolean disc(int dx, int dz, double r) {
        return r >= 0 && dx * dx + dz * dz <= (r + 0.4) * (r + 0.4);
    }

    static boolean octagon(int dx, int dz, int r) {
        int a = Math.abs(dx), b = Math.abs(dz);
        return Math.max(a, b) <= r && a + b <= Math.round(r * 1.45);
    }

    /** A round with a lobe on each axis, cusped where they meet; a plain round where there is no room for them. */
    private static Plan quatrefoil(int r) {
        if (r < 9) return (x, z, k) -> disc(x, z, r - k);
        int lobe = (r + 1) / 2, d = r - lobe, middle = r - r / 4;
        return (x, z, k) -> disc(x, z, middle - k) || disc(Math.abs(x) - d, z, lobe - k) || disc(x, Math.abs(z) - d, lobe - k);
    }

    static String inward(int dx, int dz) {
        return Math.abs(dx) >= Math.abs(dz) ? Mason.dir(-dx, 0) : Mason.dir(0, -dz);
    }

    void stone(Style.Mix mix, int dx, int y, int dz) {
        m.set(cx + dx, y, dz, mix.block(seed, cx + dx, y, dz, 0));
    }

    void stairs(Style.Mix mix, int dx, int y, int dz, boolean top) {
        stairs(mix, dx, y, dz, top, inward(dx, dz));
    }

    void stairs(Style.Mix mix, int dx, int y, int dz, boolean top, String facing) {
        m.stairs(cx + dx, y, dz, mix.stairs(seed, cx + dx, y, dz, 0), facing, top);
    }

    /** Which way a moulding just outside {@code plan} drawn in by {@code k} backs on to it. */
    static String against(Plan plan, int dx, int dz, int k) {
        int sx = -Integer.signum(dx), sz = -Integer.signum(dz);
        boolean alongX = plan.has(dx + sx, dz, k), alongZ = plan.has(dx, dz + sz, k);
        return alongX == alongZ ? inward(dx, dz) : alongX ? Mason.dir(sx, 0) : Mason.dir(0, sz);
    }

    void post(int dx, int y, int dz) {
        m.set(cx + dx, y, dz, s.trim.wall(seed, cx + dx, y, dz, 0));
    }

    void lamp(int dx, int y, int dz) {
        m.set(cx + dx, y, dz, "lantern", "hanging", "false");
    }

    void spring(int dx, int y, int dz) {
        if (running || y < 0) m.set(cx + dx, y, dz, WATER, "level", "0");
        else m.clear(cx + dx, y, dz);
    }

    /**
     * A basin standing full to {@code brim}: paved floor, and a wall round it drawn in by {@code k} from the plan. Lights lie
     * in the floor where {@code glow} says.
     */
    void basin(Plan plan, int k, int brim, Plan glow) {
        for (int dx = -half; dx <= half; dx++) for (int dz = -half; dz <= half; dz++) {
            if (!plan.has(dx, dz, k)) continue;
            boolean wet = plan.has(dx, dz, k + 1);
            if (wet && lit && glow.has(dx, dz, 0)) m.set(cx + dx, FLOOR, dz, "sea_lantern");
            else m.set(cx + dx, FLOOR, dz, (dx + dz & 1) == 0 ? "prismarine_bricks" : "dark_prismarine");
            for (int y = FLOOR + 1; y <= brim; y++) {
                if (wet) spring(dx, y, dz);
                else stone(y == brim ? s.trim : s.plinth, dx, y, dz);
            }
        }
    }

    // ---- market fountain ------------------------------------------------------------------------

    /**
     * After the town fountains of Nuremberg and Bern: the water leaves a head half way up, and over it stands an open tabernacle
     * with a lamp in it, under a pointed roof with pinnacles. A broad basin has a second one round the column, filled first.
     */
    private void market() {
        Plan plan = (x, z, k) -> octagon(x, z, half - k);
        int c = half < 7 || height < 11 ? 1 : half < 12 || height < 20 ? 2 : 3, steep = height < 17 ? 1 : 2, room = height - c * steep - 4;
        // The level of the spouts, and the height of the tabernacle over them.
        int head = Math.max(3, (int) Math.round(room * 0.55)), stage = room - head;
        for (int dx = -half; dx <= half; dx++) for (int dz = -half; dz <= half; dz++) {
            if (!plan.has(dx, dz, 0)) continue;
            stone(plan.has(dx, dz, 1) ? s.floorField : s.floorBorder, dx, -1, dz);
        }
        int wall = half < 6 ? 1 : 2, pier = corner(plan, wall), lamps = c + 2;
        basin(plan, wall, 0, (x, z, k) -> Math.abs(x) == lamps && Math.abs(z) == lamps && plan.has(x, z, wall + 1) || Math.abs(x) + Math.abs(z) == lamps && x * z == 0);
        // A step to sit on all round.
        for (int dx = -half; dx <= half; dx++) for (int dz = -half; dz <= half; dz++) {
            if (plan.has(dx, dz, wall - 1) && !plan.has(dx, dz, wall)) stairs(s.plinth, dx, 0, dz, false, against(plan, dx, dz, wall));
        }
        for (int sx : new int[]{-1, 1}) for (int sz : new int[]{-1, 1}) {
            post(sx * pier, 1, sz * pier);
            lamp(sx * pier, 2, sz * pier);
        }
        if (half >= 11 && head > 4) upperBasin(Math.max(5, (int) Math.round(half * 0.45)));

        // The column: a moulded foot in the water, a shaft, and a head one wider that the spouts run out through.
        int top = head + 1 + stage;
        for (int dx = -c; dx <= c; dx++) for (int dz = -c; dz <= c; dz++) {
            int a = Math.max(Math.abs(dx), Math.abs(dz));
            boolean corner = Math.abs(dx) == c && Math.abs(dz) == c;
            for (int y = FLOOR; y <= 0; y++) stone(s.plinth, dx, y, dz);
            for (int y = 1; y < head; y++) if (a < c) stone(a == 0 && c == 1 ? s.trim : s.wall, dx, y, dz);
            if (a == c) {
                stairs(s.trim, dx, half >= 11 && head > 4 ? 3 : 1, dz, false);
                stairs(s.trim, dx, head - 1, dz, true);
            }
            if (dx == 0 && dz == 0) spring(0, head, 0);
            else if (dx != 0 && dz != 0 || !running) stone(s.trim, dx, head, dz);
            // The tabernacle: a floor over the spouts, posts at the corners, and arches between them.
            stone(s.trim, dx, head + 1, dz);
            for (int y = head + 2; y < top; y++) if (corner) {
                if (c < 3) post(dx, y, dz);
                else stone(s.wall, dx, y, dz);
            }
            if (a == c && !corner && dx * dz != 0 && Math.abs(dx) + Math.abs(dz) == 2 * c - 1) stairs(s.trim, dx, top - 1, dz, true, Math.abs(dz) == c ? Mason.dir(dx, 0) : Mason.dir(0, dz));
            for (int i = 0; i < c; i++) {
                // A steep roof has an upright course over every sloping one.
                for (int y = top + i * steep; y < top + (i + 1) * steep; y++) {
                    if (a == c - i && y == top + i * steep) stairs(s.roof, dx, y, dz, false);
                    else if (a < c - i) stone(s.ridge, dx, y, dz);
                }
            }
            if (corner) {
                stone(s.trim, dx, top, dz);
                post(dx, top + 1, dz);
            }
        }
        if (stage > 2) {
            post(0, head + 2, 0);
            lamp(0, head + 3, 0);
        } else for (int y = head + 2; y < top; y++) stone(s.trim, 0, y, 0);
        int tip = top + c * steep;
        stone(s.trim, 0, tip, 0);
        post(0, tip + 1, 0);
        lamp(0, tip + 2, 0);
    }

    /** A basin two higher round the column, that brims over at its four corners into the lower one. */
    private void upperBasin(int r) {
        Plan plan = (x, z, k) -> octagon(x, z, r - k);
        for (int dx = -r; dx <= r; dx++) for (int dz = -r; dz <= r; dz++) {
            if (!plan.has(dx, dz, 0)) continue;
            boolean wet = plan.has(dx, dz, 1), lip = !wet && Math.abs(Math.abs(dx) - Math.abs(dz)) < 2;
            for (int y = FLOOR; y < 2; y++) stone(y < 1 ? s.plinth : s.trim, dx, y, dz);
            if (wet) spring(dx, 2, dz);
            else if (!lip || !running) stone(s.trim, dx, 2, dz);
            if (!wet) stairs(s.trim, dx, 1, dz, true, against(plan, dx, dz, 1));
        }
    }

    /** Where the wall of a basin crosses the diagonal. */
    private int corner(Plan plan, int k) {
        int c = 0;
        while (plan.has(c + 1, c + 1, k)) c++;
        return c;
    }

    // ---- tiered fountain ------------------------------------------------------------------------

    private void tiered() {
        // A flight of one step, a walk, and the basin's wall: counted in from the edge.
        int walk = half >= 9 ? 2 : 1, wall = walk + 1, b = half - wall;
        Plan plan = quatrefoil(half);
        for (int dx = -half; dx <= half; dx++) for (int dz = -half; dz <= half; dz++) {
            if (!plan.has(dx, dz, 0)) continue;
            stone(s.plinth, dx, -1, dz);
            if (!plan.has(dx, dz, 1)) stairs(s.plinth, dx, 0, dz, false, against(plan, dx, dz, 1));
            else stone(plan.has(dx, dz, wall - 1) ? s.floorBorder : s.floorField, dx, 0, dz);
        }
        // A bench round the wall, where there is room to walk past it.
        if (walk > 1) for (int dx = -half; dx <= half; dx++) for (int dz = -half; dz <= half; dz++) {
            if (plan.has(dx, dz, walk) && !plan.has(dx, dz, wall)) m.slab(cx + dx, 1, dz, s.trim.slab(seed, cx + dx, 1, dz, 0), false);
        }
        int pier = corner(plan, wall);
        basin(plan, wall, 1, (x, z, k) -> Math.abs(x) == Math.abs(z) && Math.abs(x) == pier - 2 || x * z == 0 && Math.abs(x + z) == b - 2);
        for (int sx : new int[]{-1, 1}) for (int sz : new int[]{-1, 1}) {
            stone(s.trim, sx * pier, 2, sz * pier);
            post(sx * pier, 3, sz * pier);
            lamp(sx * pier, 4, sz * pier);
        }

        // Bowls, the lowest first; the jet stands two over the top one. Each brims over clear of the one above.
        int last = height - 3, n = Math.max(1, Math.min((b - 2) / 2, (last - 1) / 5));
        int widest = Math.max(2 * n, Math.min(b - 2, (int) Math.round(b * (b < 6 ? 0.4 : 0.5)))), least = n == 1 ? widest : 2, above = 1;
        for (int y = FLOOR; y <= last + 1; y++) for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++)
            if (y < last - 1 || dx == 0 && dz == 0) if (disc(dx, dz, 1) || y <= 1) stone(y <= 1 ? s.plinth : s.wall, dx, y, dz);
        for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) {
            if (!disc(dx, dz, 2)) continue;
            for (int y = FLOOR; y <= 1; y++) stone(s.plinth, dx, y, dz);
            if (!disc(dx, dz, 1)) stairs(s.trim, dx, 2, dz, false);
        }
        // A vase in each lobe, clear of what the lowest bowl lets fall.
        if (half >= 11 && widest < b - 3) for (int side : new int[]{-1, 1}) {
            vase(side * (b - 2), 0);
            vase(0, side * (b - 2));
        }
        int[] levels = new int[n], radii = new int[n];
        for (int i = 0; i < n; i++) {
            levels[i] = 1 + (int) Math.ceil((last - 1) * (i + 1) / (double) n);
            radii[i] = n == 1 ? widest : (int) Math.round(widest + (least - widest) * i / (double) (n - 1));
        }
        for (int i = 0; i < n; i++) {
            int below = i == 0 ? 0 : radii[i - 1];
            bowl(radii[i], levels[i], i == n - 1, i == 0 ? (x, z, k) -> plan.has(x, z, wall + 1) : (x, z, k) -> disc(x, z, below - 1));
        }
        spring(0, last + 2, 0);
    }

    /** A stone vase with a lid, on a pedestal that stands in the water. */
    private void vase(int dx, int dz) {
        for (int y = FLOOR + 1; y <= 2; y++) stone(y < 2 ? s.plinth : s.trim, dx, y, dz);
        post(dx, 3, dz);
        stone(s.trim, dx, 4, dz);
        m.slab(cx + dx, 5, dz, s.trim.slab(seed, cx + dx, 5, dz, 0), false);
    }

    /** A round bowl with its water at {@code y}, on a moulded underside, that brims over on the diagonals if it is broad, not the top one, and {@code pool} below is there to catch it, and otherwise on the axes. */
    private void bowl(int r, int y, boolean top, Plan pool) {
        Plan round = (x, z, k) -> disc(x, z, r - k);
        // A broad bowl with another above it pours from its four corners, which leaves its sides to be seen.
        boolean corners = !top && r > 2 && pool.has(corner(round, 0) + 1, corner(round, 0), 0);
        for (int dx = -r; dx <= r; dx++) for (int dz = -r; dz <= r; dz++) {
            if (!disc(dx, dz, r)) continue;
            boolean rim = !disc(dx, dz, r - 1), stem = top ? dx == 0 && dz == 0 : disc(dx, dz, 1);
            if (rim) {
                int a = Math.abs(dx), b = Math.abs(dz);
                boolean lip = corners ? Math.abs(a - b) < 2 && pool.has(a + 1, b, 0) && pool.has(a, b + 1, 0) : a * b == 0;
                if (!lip || !running) stone(s.trim, dx, y, dz);
                stairs(s.trim, dx, y - 1, dz, true, against(round, dx, dz, 1));
            } else {
                stone(s.trim, dx, y - 1, dz);
                if (!stem) spring(dx, y, dz);
                // A second moulding under a broad bowl, drawn in by half.
                int in = r / 2;
                if (r > 2 && !stem && disc(dx, dz, in)) {
                    if (disc(dx, dz, in - 1)) stone(s.wall, dx, y - 2, dz);
                    else stairs(s.wall, dx, y - 2, dz, true, against(round, dx, dz, r - in + 1));
                }
            }
        }
    }

    // ---- wells ----------------------------------------------------------------------------------

    /** Under a well: the vault its shaft comes down through, the paving round the pool, and the bottom of that. */
    private static final int VAULT = -4, WALK = -8, BOTTOM = -10;

    /**
     * The paving, the shaft and the curb, of {@code r} blocks from the middle to the outside. There is a step up in front, to the west.
     * The shaft opens into a cistern as broad as the paving above it, closed all round, with a walk about the pool.
     */
    private void shaft(int r) {
        Plan curb = (x, z, k) -> Math.abs(x) <= r - k && Math.abs(z) <= r - k && (r < 3 || Math.abs(x) + Math.abs(z) < 2 * (r - k));
        Plan room = (x, z, k) -> Math.max(Math.abs(x), Math.abs(z)) <= half - k && Math.abs(x) + Math.abs(z) < 2 * (half - k);
        for (int dx = -half; dx <= half; dx++) for (int dz = -half; dz <= half; dz++) {
            if (!room.has(dx, dz, 0)) continue;
            // Solid from the paving down to the vault.
            for (int y = VAULT + 1; y < -1; y++) stone(s.plinth, dx, y, dz);
            stone(room.has(dx, dz, 1) ? s.floorField : s.floorBorder, dx, -1, dz);
            boolean open = room.has(dx, dz, 1), pool = curb.has(dx, dz, 1);
            for (int y = BOTTOM; y <= VAULT; y++) {
                if (!open || y == VAULT || y == BOTTOM) stone(y == VAULT ? s.trim : s.plinth, dx, y, dz);
                else if (y > WALK) m.set(cx + dx, y, dz, "cave_air");
                else if (pool) spring(dx, y, dz);
                else stone(y < WALK ? s.plinth : curb.has(dx, dz, 0) ? s.floorBorder : s.floorField, dx, y, dz);
            }
            // The springing of the vault.
            if (open && !room.has(dx, dz, 2)) stairs(s.trim, dx, VAULT - 1, dz, true, inward(-dx, -dz));
        }
        for (int dx = -r; dx <= r; dx++) for (int dz = -r; dz <= r; dz++) {
            if (!curb.has(dx, dz, 0)) continue;
            boolean open = curb.has(dx, dz, 1);
            for (int y = VAULT; y <= 0; y++) {
                if (open) m.set(cx + dx, y, dz, "cave_air");
                else stone(s.plinth, dx, y, dz);
            }
            if (!open && !(dx == -r && Math.abs(dz) < r - 1)) m.slab(cx + dx, 1, dz, s.trim.slab(seed, cx + dx, 1, dz, 0), false);
        }
        // Piers under the corners of the shaft where one can still pass them, and one behind the ladder.
        for (int y = WALK + 1; y < VAULT; y++) {
            stone(s.wall, -r, y, 0);
            if (half - 1 > r + 1) for (int sx : new int[]{-1, 1}) for (int sz : new int[]{-1, 1}) stone(s.wall, sx * r, y, sz * r);
        }
        for (int y = WALK + 1; y <= 0; y++) m.set(cx - r + 1, y, 0, "ladder", "facing", Mason.dir(1, 0));
        for (int dz = 2 - r; dz <= r - 2; dz++) stairs(s.trim, -r - 1, 0, dz, false, Mason.dir(1, 0));
        if (lit) {
            m.set(cx, BOTTOM, 0, "sea_lantern");
            for (int sx : new int[]{-1, 1}) for (int sz : new int[]{-1, 1}) hang(sx * (half - 2), VAULT - 1, sz * (half - 2));
        }
    }

    /** Milk, butter and cider keep cool down a well: casks to the north, jars to the south, and a chest across the water from the ladder. */
    private void coolStore() {
        int w = half - 1, n = w - 2, y = WALK + 1;
        for (int i = -n; i <= n; i++) {
            m.set(cx + i, y, -w, "barrel", "facing", i % 2 == 0 ? "south" : "up");
            if (i % 2 == 0) m.set(cx + i, y + 1, -w, "barrel", "facing", "south");
            if (i % 2 != 0) m.set(cx + i, y, w, "decorated_pot", "cracked", "false", "facing", "north");
            else m.slab(cx + i, y, w, "spruce_slab", false);
        }
        m.set(cx + w, y, 0, "chest", "facing", "west", "type", "single");
        for (int side : new int[]{-1, 1}) m.stairs(cx + w, y, side, "spruce_stairs", Mason.dir(1, 0), false);
    }

    /** A holy well: an altar with candles across the water from the ladder, offerings in front of it, and benches down both sides. */
    private void shrine() {
        int w = half - 1, n = w - 2, y = WALK + 1;
        for (int i = -n; i <= n; i++) for (int side : new int[]{-1, 1}) {
            if (Math.abs(i) < n) m.stairs(cx + i, y, side * w, s.trim.stairs(seed, cx + i, y, side * w, 0), Mason.dir(0, side), false);
            else {
                post(i, y, side * w);
                m.set(cx + i, y + 1, side * w, "candle", "candles", "3", "lit", String.valueOf(lit));
            }
        }
        for (int dz = -1; dz <= 1; dz++) stone(s.trim, w, y, dz);
        m.set(cx + w, y + 1, 0, "chest", "facing", "west", "type", "single");
        for (int side : new int[]{-1, 1}) m.set(cx + w, y + 1, side, "candle", "candles", "4", "lit", String.valueOf(lit));
        for (int side : new int[]{-1, 1}) m.set(cx + w, y, side * 2, "decorated_pot", "cracked", "false", "facing", "west");
    }

    /** A jar on a chain over the middle, from a beam at {@code y}. */
    private void jar(int y) {
        if (!running) return;
        for (int at = y - 1; at > 2; at--) m.set(cx, at, 0, "iron_chain", "axis", "y");
        m.set(cx, 2, 0, "decorated_pot", "cracked", "false", "facing", Mason.dir(1, 0));
    }

    private void log(String wood, int dx, int y, int dz, String axis) {
        m.set(cx + dx, y, dz, wood, "axis", axis);
    }

    private void hang(int dx, int y, int dz) {
        m.set(cx + dx, y, dz, "lantern", "hanging", "true");
    }

    private void well() {
        // The curb, the eaves one further out, and the level they spring from: the ridge is the top.
        int r = half < 6 ? 2 : 3, e = r + 1, eave = height - 1 - e;
        shaft(r);
        coolStore();
        // A broad well has four posts, and a rail from one to the next that carries the drum.
        int posts = r - 2, drum = Math.max(3, eave - 2);
        for (int side : new int[]{-1, 1}) {
            m.set(cx - r - 1, 0, side * r, "decorated_pot", "cracked", "false", "facing", Mason.dir(-1, 0));
            for (int dx = -2 * posts; dx <= 2 * posts; dx += 4) for (int y = 1; y < eave; y++) log("dark_oak_log", dx, y, side * r, "y");
            if (posts > 0) for (int dx = -1; dx <= 1; dx++) log("dark_oak_log", dx, drum, side * r, "x");
            for (int dx = -r; dx <= r; dx++) log("dark_oak_log", dx, eave, side * r, "x");
            // Boarded gables, and a brace from the post to each end of the tie.
            for (int i = 1; i < e; i++) for (int dx = i - e + 1; dx < e - i; dx++) m.set(cx + dx, eave + i, side * r, "spruce_planks");
            for (int dx : new int[]{-1, 1}) m.stairs(cx + dx, eave - 1, side * r, "dark_oak_stairs", Mason.dir(posts > 0 ? dx : -dx, 0), true);
            for (int dz = 1 - r; dz < r; dz++) log("dark_oak_log", side * r, eave, dz, "z");
            hang(side * r, eave - 1, 0);
        }
        for (int dz = -e; dz <= e; dz++) for (int i = 0; i <= e; i++) {
            if (i == e) m.slab(cx, eave + e, dz, "dark_oak_slab", false);
            else for (int side : new int[]{-1, 1}) m.stairs(cx + side * (e - i), eave + i, dz, "spruce_stairs", Mason.dir(-side, 0), false);
        }
        // The windlass, with its crank on the south post.
        for (int dz = 1 - r; dz < r; dz++) log("stripped_spruce_log", 0, drum, dz, "z");
        m.set(cx, drum, r + 1, "lever", "face", "wall", "facing", Mason.dir(0, 1), "powered", "false");
        jar(drum);
    }

    private void wellHouse() {
        // Piers at the corners of a square, a ring of wall over them at the level of the beam, and the roof on that.
        int a = half - 2, e = a + 1, eave = height - 2 - e, beam = eave - 1;
        shaft(2);
        shrine();
        for (int sx : new int[]{-1, 1}) for (int sz : new int[]{-1, 1}) {
            for (int y = 0; y < beam; y++) {
                Style.Mix mix = y == 0 ? s.plinth : y == beam - 1 ? s.trim : s.wall;
                stone(mix, sx * a, y, sz * a);
                if (a > 3) {
                    stone(mix, sx * (a - 1), y, sz * a);
                    stone(mix, sx * a, y, sz * (a - 1));
                }
            }
            int k = a > 3 ? a - 2 : a - 1;
            stairs(s.trim, sx * k, beam - 1, sz * a, true, Mason.dir(sx, 0));
            stairs(s.trim, sx * a, beam - 1, sz * k, true, Mason.dir(0, sz));
        }
        // The piers stand on a spreading foot.
        for (int sx : new int[]{-1, 1}) for (int sz : new int[]{-1, 1}) for (int i = a > 3 ? a - 1 : a; i <= a; i++) {
            stairs(s.plinth, sx * e, 0, sz * i, false, Mason.dir(-sx, 0));
            stairs(s.plinth, sx * i, 0, sz * e, false, Mason.dir(0, -sz));
        }
        for (int dx = -a; dx <= a; dx++) for (int dz = -a; dz <= a; dz++) {
            if (Math.max(Math.abs(dx), Math.abs(dz)) == a) stone(dx == 0 || dz == 0 ? s.trim : s.wall, dx, beam, dz);
        }
        for (int dz = 1 - a; dz < a; dz++) log("dark_oak_log", 0, beam, dz, "z");
        for (int i = 0; i <= e; i++) for (int dx = i - e; dx <= e - i; dx++) for (int dz = i - e; dz <= e - i; dz++) {
            int d = Math.max(Math.abs(dx), Math.abs(dz));
            if (i == e) stone(s.ridge, dx, eave + i, dz);
            else if (d == e - i) stairs(s.roof, dx, eave + i, dz, false);
            // The wall goes up behind the first course, for the roof to bear on.
            else if (i == 0 && d == a) stone(s.wall, dx, eave, dz);
        }
        for (int side = 0; side < 4; side++) gablet(side, a, eave);
        post(0, height - 1, 0);
        for (int side : new int[]{-1, 1}) hang(0, beam - 1, side * 2);
        jar(beam);
    }

    /** A small gable over each arch, its roof running back into the big one. */
    private void gablet(int side, int a, int eave) {
        int g = a > 3 ? 2 : 1, e = a + 1;
        boolean alongX = side < 2;
        int out = side % 2 == 0 ? 1 : -1;
        for (int i = 0; i <= g + 1; i++) for (int v = i - g - 1; v <= g + 1 - i; v++) for (int u = e - i - 1; u <= e; u++) {
            int dx = alongX ? out * u : v, dz = alongX ? v : out * u, y = eave + i;
            if (i == g + 1) stone(s.ridge, dx, y, dz);
            else if (Math.abs(v) == g + 1 - i) stairs(s.roof, dx, y, dz, false, alongX ? Mason.dir(0, -v) : Mason.dir(-v, 0));
            else if (u < a) stone(s.ridge, dx, y, dz);
            else if (u == a) stone(v == 0 && i == g - 1 ? s.trim : s.wall, dx, y, dz);
            else m.clear(cx + dx, y, dz);
        }
    }

    // ---- water ----------------------------------------------------------------------------------

    /**
     * Lets the springs run till nothing moves, by the game's rules for water: it falls where it can; where it cannot, or from
     * a spring, it spreads and loses a level a block; and between two springs over a floor a third one rises.
     */
    private void flow() {
        int[] b = m.bounds();
        Comparator<int[]> upwards = Comparator.<int[]>comparingInt(c -> c[1]).thenComparingInt(c -> c[0]).thenComparingInt(c -> c[2]);
        List<int[]> moving = new ArrayList<>();
        for (int y = b[1]; y <= b[4]; y++) for (int x = b[0]; x <= b[3]; x++) for (int z = b[2]; z <= b[5]; z++) if (level(x, y, z) >= 0) moving.add(new int[]{x, y, z});
        Map<Long, Integer> next = new HashMap<>();
        do {
            next.clear();
            // Water that has nowhere to go never will have: only what moved, and what it reached, is looked at again.
            List<int[]> still = new ArrayList<>();
            for (int[] c : moving) if (run(c[0], c[1], c[2], b[1], next)) still.add(c);
            next.forEach((k, l) -> {
                int[] c = {(int) (k >> 32), (int) (k >> 16 & 0xFFFF) - 64, (int) (k & 0xFFFF) - 512};
                m.set(c[0], c[1], c[2], WATER, "level", String.valueOf(l));
                still.add(c);
            });
            // At the end what came early is brought up to what came after it, which may set more of it going.
            if (next.isEmpty()) still.addAll(settle(b));
            still.sort(upwards);
            moving = still;
        } while (!next.isEmpty() || !moving.isEmpty());
    }

    /** Gives all running water the level it has from what now stands over and beside it; the cells that changed. */
    private List<int[]> settle(int[] b) {
        List<int[]> changed = new ArrayList<>();
        for (int y = b[1]; y <= b[4]; y++) for (int x = b[0]; x <= b[3]; x++) for (int z = b[2]; z <= b[5]; z++) {
            int is = level(x, y, z), springs = 0, least = 8;
            if (is <= 0) continue;
            for (int i = 0; i < 4; i++) {
                int beside = level(x + (i == 0 ? 1 : i == 1 ? -1 : 0), y, z + (i == 2 ? 1 : i == 3 ? -1 : 0));
                if (beside < 0) continue;
                if (beside == 0) springs++;
                least = Math.min(least, beside % 8 + 1);
            }
            int under = level(x, y - 1, z), to = springs > 1 && (under == 0 || under < 0 && !m.air(x, y - 1, z)) ? 0 : level(x, y + 1, z) >= 0 ? 8 : least;
            if (to == is) continue;
            m.set(x, y, z, WATER, "level", String.valueOf(to));
            changed.add(new int[]{x, y, z});
        }
        return changed;
    }

    /** Where the water in this cell goes next, into {@code next}; whether it goes anywhere. */
    private boolean run(int x, int y, int z, int bottom, Map<Long, Integer> next) {
        int is = level(x, y, z);
        boolean moves = false;
        // Falls until it meets water or a floor.
        if (m.air(x, y - 1, z) && y > bottom) {
            next.put(key(x, y - 1, z), 8);
            if (is > 0) return true;
            moves = true;
        } else if (is > 0 && level(x, y - 1, z) >= 0) return false;
        for (int i = 0; i < 4; i++) {
            int nx = x + (i == 0 ? 1 : i == 1 ? -1 : 0), nz = z + (i == 2 ? 1 : i == 3 ? -1 : 0), to = is == 8 ? 1 : is + 1;
            if (to > 7 || !m.air(nx, y, nz)) continue;
            int springs = 0;
            for (int j = 0; j < 4; j++) if (level(nx + (j == 0 ? 1 : j == 1 ? -1 : 0), y, nz + (j == 2 ? 1 : j == 3 ? -1 : 0)) == 0) springs++;
            int under = level(nx, y - 1, nz);
            if (springs > 1 && (under == 0 || under < 0 && !m.air(nx, y - 1, nz))) to = 0;
            next.merge(key(nx, y, nz), to, Math::min);
            moves = true;
        }
        return moves;
    }

    private static long key(int x, int y, int z) {
        return (long) x << 32 | (long) (y + 64) << 16 | z + 512;
    }

    /** The water's level here: 0 a spring, 1 to 7 thinner and thinner, 8 falling; or -1 where there is none. */
    private int level(int x, int y, int z) {
        BlockState at = m.get(x, y, z);
        return at == null || !at.name.equals(WATER) ? -1 : Integer.parseInt(at.prop("level"));
    }
}
