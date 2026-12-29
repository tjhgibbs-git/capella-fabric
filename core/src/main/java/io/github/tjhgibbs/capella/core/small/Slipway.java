package io.github.tjhgibbs.capella.core.small;

import io.github.tjhgibbs.capella.core.params.BuildingParams;
import io.github.tjhgibbs.capella.core.params.Params;
import io.github.tjhgibbs.capella.core.params.Params.HullStage;

import java.util.ArrayList;
import java.util.List;

/**
 * An open building slip: a stone slope from the working level into the water with a ship on it, level on blocks that get
 * taller towards the stern, so that one can walk in under her among the shores. Galleries of staging stand on both sides
 * and join round the bow; stairs at their ends and planks into the hull make a ring of every level. Where the yard is
 * wide enough, workshops line the walls ({@link Workshops}).
 */
final class Slipway extends Yard {
    final int hw;
    /** Half-widths of the hull and of the slip; width of the staging. */
    final int hb, c, sw;
    /** First x of the slope; x of the stern. */
    final int head, stern;
    final HullStage stage;
    final Stocks ship;
    /** Standing levels of the staging, lowest first. */
    final int[] level;
    /** How far off the centre the staging's outer posts stand. */
    final int post;
    /** Depth of the workshops, 0 where there is no room, and how far off the centre their fronts are. */
    final int shopDepth, shopFront;
    private final List<int[]> pits = new ArrayList<>();
    private final int stairFoot;

    Slipway(BuildingParams p) {
        super(p);
        hw = (w - 1) / 2;
        head = Math.max(6, l / 6);
        stern = l - 1 - Math.max(4, l / 8);
        int length = stern - head;
        int beam = Math.max(7, Math.min(Math.round(w * 0.36f) | 1, Math.round(length / 3.2f) | 1));
        hb = (beam - 1) / 2;
        c = hb + 1;
        sw = hw >= 22 ? 4 : hw >= 12 ? 3 : 2;
        post = sw >= 3 ? c + sw : c + sw + 1;
        stage = p.get(Params.HULL_STAGE);
        int depth = Math.max(5, Math.min(h - 3, Math.round(length / 6.5f) + 1)), draught = depth * 2 / 5;
        ship = new Stocks(this, new HullLines(length, beam, draught, depth - draught), stern, -1, 0, q + 2, false);
        List<Integer> levels = new ArrayList<>();
        for (int y = q + 2 + depth; y > q + 2; y -= 4) levels.add(0, y);
        // Staging goes up with the ship.
        int want = stage == HullStage.EMPTY ? 1 : stage == HullStage.KEEL ? Math.max(1, levels.size() - 1) : levels.size();
        level = levels.subList(0, want).stream().mapToInt(Integer::intValue).toArray();
        int free = hw - post, walk = free >= 13 ? 3 : free >= 9 ? 2 : 1;
        shopDepth = free - walk >= 4 ? free - walk : 0;
        shopFront = post + walk + 1;
        stairFoot = head + (stern - head) / 2;
    }

    /** Height of the slope in half blocks. */
    private int slope(int x) {
        return Math.max(-8, 2 * q - Math.round((x - head + 1) * 2f * (q + 4) / (l - 1 - head)));
    }

    /** Standing level of the ground: the slope, the steps down to it half way, and the sawpits. */
    int ground(int x, int z) {
        int o = Math.abs(z);
        if (x >= head && o <= c) return Math.floorDiv(slope(x), 2);
        if (o == c + 1 && x >= stairFoot && x < stairFoot + stepsDown() + 2) return Math.max(q - 1 - (x - stairFoot), Math.floorDiv(slope(x), 2));
        for (int[] r : pits) if (x >= r[0] && x <= r[1] && z >= r[2] && z <= r[3]) return Math.max(q - 3, q - 1 - (x - r[0]));
        return q;
    }

    /** Steps wanted from the quay to where the slope has come to meet them. */
    private int stepsDown() {
        int n = 0;
        while (q - 1 - n > Math.floorDiv(slope(stairFoot + n), 2)) n++;
        return n + 1;
    }

    @Override
    void build() {
        List<Runnable> shops = new ArrayList<>();
        if (shopDepth > 0) new Workshops.Plan(this, pits).lay(shops);
        quay(0, l - 1, -hw, hw, this::ground);
        quayFace(new Face(true, -hw, -1), 0, l - 1, 8);
        quayFace(new Face(true, hw, 1), 0, l - 1, 8);
        ways();
        landSteps(0, hw >= 12 ? 2 : 1);
        ship.build(stage);
        shores();
        staging();
        if (hw >= 12) yardWall();
        for (Runnable r : shops) r.run();
        brows();
        if (crane) crane();
        ends();
    }

    // ---- The slip -----------------------------------------------------------------------------

    /** Half steps, timber ways to slide on, and sleepers under them. */
    private void ways() {
        int way = Math.max(2, hb * 3 / 5);
        for (int x = head; x < l; x++) for (int z = -c; z <= c; z++) {
            int g = slope(x), y = Math.floorDiv(g, 2);
            boolean timber = Math.abs(z) == way || Math.abs(z) == way - 1 && hb >= 7, sleeper = (x - head) % 4 == 0 && Math.abs(z) < way;
            if (Math.floorMod(g, 2) == 1) {
                if (timber || sleeper) m.slab(x, y, z, s.timberSlab, false);
                else m.slab(x, y, z, s.plinth.slab(seed, x, y, z, 0), false);
            } else if (timber) log(x, y - 1, z, "x");
            else if (sleeper) log(x, y - 1, z, "z");
        }
        for (int side : new int[]{-1, 1}) for (int x = stairFoot; ground(x, side * (c + 1)) > Math.floorDiv(slope(x), 2); x++) {
            int y = q - 1 - (x - stairFoot);
            m.stairs(x, y, side * (c + 1), s.plinth.stairs(seed, x, y, side, 0), "west", false);
        }
        for (int[] r : pits) for (int i = 0; i < 3; i++) for (int z = r[2]; z <= r[3]; z++) {
            m.stairs(r[0] + i, q - 1 - i, z, s.plinth.stairs(seed, r[0] + i, q, z, 0), "west", false);
        }
    }

    /** Keel blocks down the middle, and shores under the turn of the bilge: a wood of posts to dodge through. */
    private void shores() {
        int n = ship.lines.length;
        if (stage == HullStage.EMPTY) {
            // Blocks laid ready for the next keel.
            for (int x = head + 3; x < stern - 2; x += 4) for (int z = -1; z <= 1; z++) {
                int y = Math.floorDiv(slope(x) + 1, 2);
                if (m.air(x, y, z)) log(x, y, z, "z");
            }
            return;
        }
        for (int st = 1; st < n - 1; st += 3) {
            int x = ship.x(st), low = ship.half(st, 1);
            prop(x, 0);
            if (stage == HullStage.KEEL) continue;
            for (int side : new int[]{-1, 1}) {
                if (low >= 2) prop(x, side * (low - 1));
                if (st % 2 == 1 && ship.half(st, 3) >= hb - 1 && hb >= 5) prop(x, side * (hb - 1));
            }
        }
    }

    private void prop(int x, int z) {
        int top = q;
        while (top < q + 7 && m.air(x, top + 1, z)) top++;
        if (m.air(x, top + 1, z)) return;
        for (int y = top; y > DEEP; y--) {
            if (!m.air(x, y, z)) {
                if (m.get(x, y, z).name.endsWith("_slab")) log(x, y, z, "y");
                else break;
            } else if (z == 0 && y > top - 2) log(x, y, z, "z");
            else log(x, y, z, "y");
        }
    }

    // ---- Staging ------------------------------------------------------------------------------

    private int stagingEnd() {
        return stern - 1;
    }

    /** The upper levels stop short of the ends of the ship, so that her stem and stern can be seen. */
    private int from(int j) {
        return j == 0 ? head - 2 : head + (stern - head) / 7;
    }

    private int to(int j) {
        return j == 0 ? stagingEnd() : stern - (stern - head) / 6;
    }

    private void staging() {
        int x0 = head - 2, x1 = stagingEnd();
        int bays = Math.max(2, Math.round((x1 - x0) / 6f));
        for (int k = 0; k <= bays; k++) {
            int x = x0 + Math.round(k * (x1 - x0) / (float) bays), high = 0;
            for (int j = 0; j < level.length; j++) if (x >= from(j) && x <= to(j)) high = j;
            for (int side : new int[]{-1, 1}) {
                pole(x, side * c, level[high] - 1);
                pole(x, side * post, level[high] + (sw >= 3 ? 2 : -1));
                for (int j = 0; j <= high; j++) {
                    int y = level[j];
                    // A putlog under the boards at every pair of poles, with a brace below it.
                    for (int o = c; o <= post; o++) if (m.air(x, y - 1, side * o)) log(x, y - 1, side * o, "z");
                    if (m.air(x, y - 2, side * (post - 1))) m.stairs(x, y - 2, side * (post - 1), s.timberStairs, side < 0 ? "north" : "south", true);
                }
            }
        }
        for (int j = 0; j < level.length; j++) {
            int y = level[j];
            for (int side : new int[]{-1, 1}) for (int x = from(j); x <= to(j); x++) for (int o = c + 1; o <= c + sw; o++) {
                int z = side * o;
                boolean rail = sw >= 3 && o == c + sw, end = x == from(j) || x == to(j) && !(j == 0 && sw >= 4);
                if (m.air(x, y - 1, z)) {
                    if (rail) log(x, y - 1, z, "x");
                    else plank(x, y - 1, z);
                }
                if ((rail || end && sw >= 3) && m.air(x, y, z)) fence(x, y, z);
            }
        }
        // The lowest gallery goes round the bow, which above it stands clear.
        for (int x = x0; x <= head; x++) for (int z = -c; z <= c; z++) {
            int y = level[0];
            if (m.air(x, y - 1, z)) {
                if (x == x0) log(x, y - 1, z, "z");
                else plank(x, y - 1, z);
            }
            if (x == x0 && m.air(x, y, z)) fence(x, y, z);
        }
        // Great ships get a way across behind the stern as well.
        if (sw >= 4) for (int x = stern + 1; x <= stern + 4; x++) for (int o = -c - sw; o <= c + sw; o++) {
            boolean rail = x == stern + 1 && Math.abs(o) <= c || x == stern + 4 || Math.abs(o) == c + sw;
            if (rail) log(x, level[0] - 1, o, Math.abs(o) == c + sw ? "x" : "z");
            else plank(x, level[0] - 1, o);
            if (rail) fence(x, level[0], o);
        }
        if (sw >= 4) for (int side : new int[]{-1, 1}) {
            for (int o = c + 1; o < c + sw; o++) plank(stern, level[0] - 1, side * o);
            log(stern, level[0] - 1, side * (c + sw), "x");
            fence(stern, level[0], side * (c + sw));
            for (int o : new int[]{c, c + sw}) pole(stern + 4, side * o, level[0] - 1);
        }
        flights();
        for (int j = 0; j < level.length; j++) for (int side : new int[]{-1, 1}) for (int x = from(j) + 4; x < to(j); x += 13) {
            int y = level[j];
            int z = side * (c + 1);
            if (m.air(x, y - 2, z) && !m.air(x, y - 1, z)) m.set(x, y - 2, z, "minecraft:lantern", "hanging", "true");
        }
    }

    private void pole(int x, int z, int top) {
        for (int y = top; y > DEEP; y--) {
            if (!m.air(x, y, z) && !m.get(x, y, z).name.endsWith("_slab")) {
                if (y < q) return;
                continue;
            }
            log(x, y, z, "y");
        }
    }

    /** One flight a side between each pair of levels, at opposite ends, so that going up always means going round. */
    private void flights() {
        int width = Math.max(1, sw - 2);
        for (int j = 0; j < level.length; j++) for (int side : new int[]{-1, 1}) {
            int from = j == 0 ? q : level[j - 1], rise = level[j] - from;
            boolean landward = (j % 2 == 0) == (side < 0);
            int o0 = sw >= 3 ? c + 2 : c + 2, z0 = side < 0 ? -(o0 + width - 1) : o0;
            int x = landward ? from(j) + 2 : to(j) - 2;
            flight(x, from, z0, landward ? "east" : "west", rise, width, s.timberStairs);
            // A guard on the lane beside the opening.
            for (int k = Math.max(0, rise - 3); k < rise - 1 && sw >= 4; k++) {
                m.set(x + (landward ? k : -k), level[j], side * (c + 1), s.timberTrapdoor, "facing", side < 0 ? "north" : "south", "open", "true", "half", "bottom");
            }
        }
    }

    /** Planks from the staging into the hull at each level that has a deck, or a hole in the side, to land on. */
    private void brows() {
        if (stage == HullStage.EMPTY || stage == HullStage.KEEL) return;
        int n = ship.lines.length;
        for (int j = 0; j < level.length; j++) {
            int k = level[j] - (q + 2);
            boolean deck = j == level.length - 1;
            for (int d : ship.lower()) deck |= d == k;
            if (!deck) continue;
            for (int side : new int[]{-1, 1}) for (double t : n >= 40 ? new double[]{0.3, 0.45, 0.62} : new double[]{0.45}) {
                // Port and starboard are not opposite each other.
                int st = (int) (n * (t + side * 0.03) + (j % 2) * 3);
                if (ship.lines.sheer(st) != 0 || ship.lines.sheer(st - 1) != 0) continue;
                int x = ship.x(st);
                ship.brow(x, 2, side, c + 1, level[j]);
            }
        }
    }

    // ---- The yard round it --------------------------------------------------------------------

    /** A wall round the landward half with an arched gate in it, stepping down towards the water. */
    private void yardWall() {
        int end = Math.min(l - 8, l * 3 / 4);
        Face front = new Face(false, 0, -1);
        for (int z = -hw; z <= hw; z++) {
            for (int y = q; y < q + 4; y++) {
                if (y == q) plinth(0, y, z);
                else stone(0, y, z);
            }
            trimSlab(0, q + 4, z, false);
        }
        for (int side : new int[]{-1, 1}) for (int x = 1; x <= end; x++) {
            int high = x > end - 5 ? 1 : 3;
            for (int y = q; y < q + high; y++) stone(x, y, side * hw);
            trimSlab(x, q + high, side * hw, false);
            if (x % 8 == 0 && high > 1) {
                trim(x, q + 3, side * hw);
                trimSlab(x, q + 4, side * hw, false);
            }
        }
        // The gate: a gabled arch with room for a cart.
        for (int z = -5; z <= 5; z++) for (int y = q; y <= q + 10 - Math.abs(z); y++) if (y < q + 6 || Math.abs(z) < 5) {
            if (Math.abs(z) >= 4 && y % 2 == 0) trim(0, y, z);
            else stone(0, y, z);
        }
        front.arch(0, 2, q, q + 3, 3, 0, 0);
        for (int z = -4; z <= 4; z++) {
            int y = q + 11 - Math.abs(z);
            if (z == 0) trim(0, y, 0);
            else trimStairs(0, y, z, z < 0 ? "south" : "north", false);
        }
        for (int side : new int[]{-1, 1}) {
            for (int x = -1; x <= 1; x += 2) {
                Face f = x < 0 ? front : new Face(false, 0, 1);
                f.buttress(side * 4, 0, q, q + 5, 1, 0);
            }
            trimWall(0, q + 6, side * 5);
            m.set(0, q + 7, side * 5, "minecraft:lantern", "hanging", "false");
        }
        trimWall(0, q + 12, 0);
    }

    private void crane() {
        int high = Math.max(6, h - 1);
        if (hw >= 12 && head >= 9) {
            HarbourKit.crane(m, s, head - 5, q, 0, "east", Math.max(high, level[level.length - 1] - q + 4), Math.min(12, head));
        } else HarbourKit.crane(m, s, 3, q, -(hw - 2), "south", high, hw - 2);
    }

    private void ends() {
        for (int side : new int[]{-1, 1}) {
            HarbourKit.bollard(m, s, l - 2, q, side * (c + 2));
            HarbourKit.bollard(m, s, l - 6, q, side * (c + 2));
            lamp(l - 2, q, side * (hw - 1));
        }
        if (!furnish) return;
        Goods g = new Goods(this);
        int free = hw - post;
        if (free < 2) return;
        int z = post + 1 + (free >= 5 ? 1 : 0), end = shopDepth > 0 ? l * 3 / 4 + 1 : head + 2;
        for (int side : new int[]{-1, 1}) for (int x = end; x + 6 < l - 3; x += 9) {
            double draw = chance("quay", x, 0, side);
            int o1 = Math.min(hw - 1, z + 2), a = Math.min(side * z, side * o1), b = Math.max(side * z, side * o1);
            if (free < 5) {
                a = side < 0 ? -hw : hw;
                b = a;
            }
            if (draw < 0.5) g.timber(x, x + 6, a, b, q, free >= 5 ? 3 : 1, hullLog, "x");
            else if (draw < 0.75) g.crate(x, x + 2, a, b, q, 1);
            else for (int i = 0; i < 4; i += 2) g.coil(x + i, a, q);
        }
    }
}
