package io.github.tjhgibbs.capella.core.small;

import io.github.tjhgibbs.capella.core.kit.TowerCap;
import io.github.tjhgibbs.capella.core.small.SmallChurch.Face;
import io.github.tjhgibbs.capella.core.small.SmallChurch.Hall;

/**
 * The rooms a {@link SmallChurch} has beside its nave and chancel: the floors of its west tower, the loft at the west end, the
 * vestry in the angle of the chancel, and the crypt under a chapel's altar. In the church's own frame; a level is where feet go.
 */
final class ChurchRooms {
    /** Standing level of the ringing chamber and, in a church with a tower, of the loft that leads to it. */
    static final int RINGING = 5;
    /** Standing level of a crypt. */
    static final int CRYPT = -5;
    /** How far a crypt and its stair run back from the east wall. */
    static final int CRYPT_LENGTH = 11;

    private final SmallChurch c;
    private final Mason m;
    private final Style st;
    private final double seed;

    ChurchRooms(SmallChurch c) {
        this.c = c;
        this.m = c.m;
        this.st = c.st;
        this.seed = c.seed;
    }

    private void lantern(int x, int y, int z) {
        if (m.air(x, y, z) && !m.air(x, y + 1, z)) m.set(x, y, z, "minecraft:lantern", "hanging", "true");
    }

    private void post(int x, int y0, int y1, int z) {
        for (int y = y0; y <= y1; y++) m.set(x, y, z, st.timberLog, "axis", "y");
    }

    private void candles(int x, int y, int z, int n) {
        m.set(x, y, z, "minecraft:candle", "candles", Integer.toString(n), "lit", "true");
    }

    private void chest(int x, int y, int z, String facing) {
        m.set(x, y, z, "minecraft:chest", "facing", facing, "type", "single");
    }

    // ---- west tower ---------------------------------------------------------------------------

    /**
     * The floors of a west tower: a lobby to the nave, the ringers' chamber over it, a clock chamber, the bells, and the leads or
     * the inside of the spire. A broad tower has a stair winding up its walls from the ringers' floor; a slender one has ladders.
     *
     * @param th    half the side
     * @param clock the floor blocks of the clock chamber, {@code bells} those of the belfry
     */
    void tower(int th, int ht, int clock, int bells, boolean gallery) {
        int in = th - 2, cx = th;
        for (int x = cx - in; x <= cx + in; x++) for (int z = -in; z <= in; z++) {
            boolean edge = Math.max(Math.abs(x - cx), Math.abs(z)) == in;
            m.set(x, -1, z, (edge ? st.floorBorder : st.floorField).block(seed, x, -1, z, 0));
            m.set(x, RINGING - 1, z, st.timber);
        }
        if (gallery) {
            // Through the east wall on to the loft in the nave.
            for (int x = 2 * th - 1; x <= 2 * th; x++) for (int y = RINGING; y <= RINGING + 1; y++) m.clear(x, y, 0);
            for (int x = 2 * th - 1; x <= 2 * th; x++) for (int z = -1; z <= 1; z++) c.trim(x, RINGING + 2, z);
            c.door(2 * th - 1, RINGING, 0, "west");
        }
        if (in < 2) {
            c.ladder(0, th, ht, bells);
            m.set(cx + 1, RINGING, 1, st.timberStairs, "facing", "east", "half", "bottom");
            m.set(cx + 1, clock + 1, 1, "minecraft:barrel", "facing", "up");
            rope(cx, 0, RINGING + 3, clock - 1);
            lantern(cx + 1, RINGING - 2, 1);
            lantern(cx + 1, clock - 1, -1);
            lantern(cx + 1, bells - 1, 0);
            lantern(cx + 1, ht - 2, 1);
            // Under a roof the top is a garret, and something is kept in it.
            if (!c.flatTop()) for (int z : new int[]{1, -1}) if (m.air(cx + 1, ht, z) && !m.air(cx + 1, ht - 1, z)) {
                chest(cx + 1, ht, z, "west");
                break;
            }
            return;
        }
        for (int y = 0; y < RINGING; y++) m.set(cx - in, y, -in, "minecraft:ladder", "facing", "south");
        int[] floors = {RINGING, clock + 1, bells + 1, ht};
        SquareStair stair = new SquareStair(m, st, cx, 0, in, floors);
        stair.climb((i, stand) -> {
            int over = floors[i + 1] - 2;
            switch (i) {
                case 0 -> {
                    for (int z = in > 2 ? -1 : 0; z <= (in > 2 ? 1 : 0); z++) rope(cx, z, stand + 2, over);
                    // A bench for whoever is not ringing, and the ringers' ale.
                    for (int z = 0; z <= in; z++) stand(stair, cx - in, stand, z, st.timberStairs, "facing", "west", "half", "bottom");
                    stand(stair, cx + in - 1, stand, in - 1, "minecraft:barrel", "facing", "up");
                    lantern(cx - 1, over, 1);
                }
                case 1 -> {
                    works(cx, stand, stair);
                    stand(stair, cx - in, stand, in, "minecraft:barrel", "facing", "up");
                    stand(stair, cx - in, stand, in - 1, "minecraft:barrel", "facing", "east");
                    for (int y = stand + 4; y <= over; y += 6) lantern(cx, over, 0);
                }
                default -> frame(cx, stand, in, ht);
            }
        });
        for (int y = 0; y < RINGING; y++) m.set(cx - in, y, -in, "minecraft:ladder", "facing", "south");
        lantern(cx, RINGING - 2, 0);
        // The lobby: a bench to wait on across from the ladder, and the dole cupboard with the loaves for the poor.
        for (int x = cx - 1; x <= cx + 1; x++) if (m.air(x, 0, in)) m.stairs(x, 0, in, st.timberStairs, "south", false);
        if (m.air(cx + in, 0, -in)) m.set(cx + in, 0, -in, "minecraft:barrel", "facing", "south");
        if (m.air(cx + in, 1, -in)) m.set(cx + in, 1, -in, "minecraft:barrel", "facing", "south");
        if (!c.flatTop() && in >= 2) {
            // Inside the spire: its mast on crossed sills, and whatever was carried up here to be out of the way.
            int top = ht;
            while (m.air(cx, top + 1, 0) && top < ht + 60) top++;
            post(cx, ht, top, 0);
            for (int s : new int[]{-1, 1}) {
                m.stairs(cx + s, ht, 0, st.timberStairs, s < 0 ? "east" : "west", false);
                m.stairs(cx, ht, s, st.timberStairs, s < 0 ? "south" : "north", false);
            }
            for (int s : new int[]{-1, 1}) m.setIfAir(cx + s, ht + 5, 0, st.timberLog, "axis", "x");
            lantern(cx + 1, ht + 4, 0);
            for (int[] d : new int[][]{{1, -1}, {1, 1}, {-1, 1}, {-1, -1}}) if (m.air(cx + d[0] * in, ht, d[1] * in) && !m.air(cx + d[0] * in, ht - 1, d[1] * in)) {
                chest(cx + d[0] * in, ht, d[1] * in, Mason.dir(-d[0], 0));
                break;
            }
        }
    }

    /** A bell tower too low for a ringing floor: a bench, a store and a lamp on each, round the ladder in the corner. */
    void lowTower(int th, int ht, int s1, int bells) {
        int in = th - 2, cx = th;
        for (int y : new int[]{0, s1 + 1, bells + 1, ht}) {
            if (y == ht && c.flatTop()) break;
            int over = y == 0 ? s1 - 1 : y == s1 + 1 ? bells - 1 : y == ht ? ht + 2 : ht - 2;
            if (over > y + 1 && m.air(cx + in, over, in) && !m.air(cx + in, over + 1, in)) lantern(cx + in, over, in);
            if (in < 1) continue;
            if (y == 0) {
                for (int x = cx; x <= cx + in; x++) m.stairs(x, 0, in, st.timberStairs, "south", false);
            } else if (m.air(cx + in, y, -in) && !m.air(cx + in, y - 1, -in)) {
                if (y == ht) {
                    chest(cx + in, y, -in, "south");
                    if (m.air(cx + in, y, 0) && m.air(cx + in, y + 1, 0)) m.set(cx + in, y, 0, "minecraft:lantern", "hanging", "false");
                }
                else m.set(cx + in, y, -in, "minecraft:barrel", "facing", "south");
            }
        }
    }

    /** Stands something on a floor, if there is floor there and it is clear of the stair. */
    private void stand(SquareStair stair, int x, int y, int z, String name, String... props) {
        if (!m.air(x, y - 1, z)) stair.put(x, y, z, name, props);
    }

    /** A bell rope, its end within reach. */
    private void rope(int x, int z, int y0, int y1) {
        for (int y = y0; y <= y1; y++) m.setIfAir(x, y, z, "minecraft:iron_chain", "axis", "y");
    }

    /** The clock: wheels between two timber cheeks on a bed, its weights hanging beside it. */
    private void works(int cx, int y, SquareStair stair) {
        for (int z = -1; z <= 1; z++) m.set(cx, y, z, st.timber);
        for (int z : new int[]{-1, 1}) m.set(cx, y + 1, z, st.timberLog, "axis", "y");
        m.set(cx, y + 1, 0, "minecraft:polished_deepslate_wall");
        m.set(cx, y + 2, 0, "minecraft:polished_deepslate_wall");
        for (int z : new int[]{-1, 1}) m.stairs(cx, y + 2, z, st.timberStairs, z < 0 ? "south" : "north", false);
        // The rod to the hands.
        stair.put(cx - 1, y + 2, 0, "minecraft:iron_chain", "axis", "x");
    }

    /** The bell frame: posts from the floor, a beam across, braced, clear of the stair round it. */
    private void frame(int cx, int y, int in, int ht) {
        int r = in - 1, by = Math.min(y + 4, ht - 2);
        for (int s : new int[]{-1, 1}) {
            post(cx + s * r, y, by - 1, 0);
            for (int z : new int[]{-1, 1}) m.stairs(cx + s * r, y, z, st.timberStairs, z < 0 ? "south" : "north", false);
        }
        for (int x = cx - r; x <= cx + r; x++) m.set(x, by, 0, st.timberLog, "axis", "x");
        for (int x = cx - r + 1; x < cx + r; x += 2) m.set(x, by - 1, 0, "minecraft:bell", "attachment", "ceiling", "facing", "north");
        for (int z : new int[]{-1, 1}) {
            m.set(cx, by, z, st.timberLog, "axis", "z");
            lantern(cx, by - 1, z);
        }
    }

    /** A clock on the face of the tower: a pale round in a dark ring, the hands at three. */
    void dial(Face f, int y) {
        for (int a = -3; a <= 3; a++) for (int b = -3; b <= 3; b++) {
            double r = Math.hypot(a, b);
            if (r > 3.4) continue;
            boolean hand = a == 0 && b >= 0 && b <= 2 || b == 0 && a == 1;
            m.set(f.ox(a), y + b, f.oz(a), r > 2.4 || hand ? "minecraft:polished_deepslate" : "minecraft:calcite");
        }
    }

    // ---- loft ---------------------------------------------------------------------------------

    /**
     * A loft at the west end with a broad stair beside the side walk, on posts, boarded in front. {@code level} is where one
     * stands on it; the stair keeps to {@code side}, so that a door in the other wall stays clear.
     */
    void loft(int x0, int iz, int level, int side, boolean organ) {
        int end = x0 + 4, lane = side * (iz - 1);
        for (int x = x0; x <= end; x++) for (int z = -iz; z <= iz; z++) m.set(x, level - 1, z, st.timber);
        for (int z : new int[]{-iz + 1, iz - 1}) {
            post(end, 0, level - 2, z);
            m.stairs(end, level - 2, z - Integer.signum(z), st.timberStairs, z < 0 ? "north" : "south", true);
        }
        for (int k = 0; k < level; k++) {
            int x = end + level - k;
            for (int z : new int[]{lane, side * iz}) {
                for (int y = 0; y < k; y++) m.set(x, y, z, st.timber);
                m.stairs(x, k, z, st.timberStairs, "west", false);
                for (int y = k + 1; y <= k + 3; y++) m.clear(x, y, z);
            }
        }
        for (int z = -iz; z <= iz; z++) {
            if (z == lane || z == side * iz) continue;
            m.set(end, level, z, st.timberFence);
        }
        // Benches either side of the middle, or a little organ with its pipes against the wall.
        for (int z = -iz + 1; z <= iz - 1; z++) if (Math.abs(z) > 1 && !(organ && z * side < 0)) m.stairs(x0 + 1, level, z, st.timberStairs, "west", false);
        if (organ) for (int a = 2; a <= Math.min(iz, 4); a++) {
            int z = -side * a;
            m.set(x0, level, z, st.timber);
            for (int y = level + 1; y <= level + (a == 3 ? 3 : 2); y++) if (m.air(x0, y, z)) m.set(x0, y, z, "minecraft:lightning_rod", "facing", "up");
            if (a == 3 || iz < 3) m.stairs(x0 + 1, level, z, st.timberStairs, "east", false);
        }
        for (int z = -iz + 2; z <= iz - 2; z += Math.max(2, 2 * iz - 4)) lantern(x0 + 2, level - 2, z);
    }

    // ---- vestry -------------------------------------------------------------------------------

    /** How long a vestry is along the chancel, outside. */
    static final int VESTRY = 6;

    /** The lowest course of a vestry's roof, or less than two where the chancel's eaves are too low for one. */
    static int vestryEaves(Hall ch) {
        return Math.min(3, ch.h - 6);
    }

    /**
     * A lean-to in the angle of nave and chancel on side {@code s}: one room with a door to the chancel and another out to the
     * churchyard, for the priest's robes and the parish chest. Its floor is level with the chancel's.
     *
     * @param v0 the first x past the nave's east wall
     */
    void vestry(Hall ch, int v0, int s) {
        int wall = ch.hv + 4, v1 = v0 + VESTRY - 1, low = vestryEaves(ch);
        // Whatever buttresses, windows and courses of nave and chancel stood here give way to it.
        for (int x = v0; x <= v1 + 1; x++) for (int a = ch.hv + 1; a <= wall + 1; a++) for (int y = 0; y < low + 6; y++)
            if (y < ch.h - 2 || a > ch.hv + 1) m.clear(x, y, s * a);
        for (int x = v0; x <= v0 + 1; x++) for (int y = 0; y < ch.h + 3; y++) m.clear(x, y, s * (ch.hv + 2));
        for (int x = v0; x <= v1 + 1; x++) for (int y = 0; y < ch.h - 2; y++) {
            c.wall(x, y, s * ch.hv);
            c.innerWall(x, y, s * (ch.hv - 1));
        }
        for (int x = v0; x <= v1; x++) for (int a = ch.hv + 1; a <= wall; a++) {
            int z = s * a, top = low + 5 - (a - ch.hv);
            boolean shell = x == v0 || x == v1 || a == wall;
            m.set(x, -1, z, st.plinth.block(seed, x, -1, z, 0));
            if (shell) for (int y = 0; y < top; y++) c.wall(x, y, z);
            else m.set(x, 0, z, st.floorField.block(seed, x, 0, z, 0));
            // The lead: a step up a block, boarded under.
            m.set(x, top - 1, z, shell ? c.outer.block(seed, x, top - 1, z, 0) : st.lining);
            m.stairs(x, top, z, st.roof.stairs(seed, x, top, z, 0), Mason.dir(0, -s), false);
        }
        for (int x = v0; x <= v1; x++) m.stairs(x, low, s * (wall + 1), st.roof.stairs(seed, x, low, s * (wall + 1), 0), Mason.dir(0, -s), false);
        // A light to the churchyard.
        int mid = v0 + 2;
        for (int x = mid; x <= mid + 1; x++) m.set(x, 2, s * wall, c.sideGlass);
        for (int x = mid; x <= mid + 1; x++) c.trim(x, 1, s * wall);
        for (int x : new int[]{mid - 1, mid + 2}) c.trim(x, 2, s * wall);
        // To the chancel.
        int dx = v0 + 1;
        for (int y = 1; y <= 2; y++) for (int a = ch.hv - 1; a <= ch.hv; a++) m.clear(dx, y, s * a);
        for (int a = ch.hv - 1; a <= ch.hv; a++) {
            c.trim(dx, 0, s * a);
            c.trim(dx, 3, s * a);
        }
        for (int x : new int[]{dx - 1, dx + 1}) for (int y = 1; y <= 2; y++) c.trim(x, y, s * (ch.hv - 1));
        c.door(dx, 1, s * (ch.hv - 1), Mason.dir(0, -s));
        // To the churchyard, down a step.
        int oz = s * (ch.hv + 2);
        for (int y = 1; y <= 2; y++) m.clear(v1, y, oz);
        c.door(v1, 1, oz, "west");
        c.trim(v1, 3, oz);
        for (int a = ch.hv + 1; a <= ch.hv + 3; a += 2) for (int y = 1; y <= 2; y++) c.trim(v1, y, s * a);
        m.set(v1 + 1, -1, oz, st.plinth.block(seed, v1 + 1, -1, oz, 0));
        c.trimStairs(v1 + 1, 0, oz, "west", false);
        // The parish chest, a press for the robes, and a table to write up the register at.
        chest(v0 + 1, 1, s * (wall - 1), "east");
        m.set(v0 + 2, 1, s * (wall - 1), "minecraft:cartography_table");
        candles(v0 + 2, 2, s * (wall - 1), 2);
        m.set(v0 + 4, 1, s * (wall - 1), "minecraft:barrel", "facing", "up");
        m.set(v0 + 3, 1, s * (ch.hv + 1), "minecraft:bookshelf");
        m.set(v0 + 3, 2, s * (ch.hv + 1), "minecraft:bookshelf");
        lantern(v0 + 2, low + 2, s * (ch.hv + 1));
        c.place("vestry", v0 + 2, 1, s * (ch.hv + 2));
        c.place("outside the vestry", v1 + 3, 0, oz);
    }

    // ---- screen -------------------------------------------------------------------------------

    /** An oak screen in the chancel arch, {@code half} to each side: open in the middle, panelled and traceried beside it, the rood on its beam. */
    void screen(int x, int half, int crown) {
        int beam = 4;
        if (half < 2 || crown < beam + 1) return;
        for (int z = -half; z <= half; z++) {
            m.set(x, beam, z, st.timberLog, "axis", "z");
            if (Math.abs(z) < 2) continue;
            if (Math.abs(z) % 2 == 0) post(x, 1, beam - 1, z);
            else {
                m.set(x, 1, z, st.timber);
                m.set(x, 2, z, st.timberFence);
                m.set(x, 3, z, st.timberFence);
            }
        }
        for (int s : new int[]{-1, 1}) m.stairs(x, beam - 1, s, st.timberStairs, s < 0 ? "north" : "south", true);
        if (crown < beam + 3) return;
        post(x, beam + 1, beam + 3, 0);
        for (int z : new int[]{-1, 1}) m.set(x, beam + 2, z, st.timberLog, "axis", "z");
        for (int z : new int[]{-2, 2}) if (m.air(x, beam + 1, z)) candles(x, beam + 1, z, 2);
    }

    // ---- crypt --------------------------------------------------------------------------------

    /**
     * A low vault under the east end, for a founder's tomb and the relics, with steps down beside the pews on {@code side}.
     *
     * @param x1 the last floor cell before the east wall
     */
    void crypt(int x1, int iz, int side) {
        int x0 = x1 - CRYPT_LENGTH + 1, foot = CRYPT - 1;
        for (int x = x0 - 1; x <= x1 + 1; x++) for (int z = -iz - 1; z <= iz + 1; z++) {
            boolean shell = x < x0 || x > x1 || Math.abs(z) > iz;
            m.set(x, foot, z, shell ? st.plinth.block(seed, x, foot, z, 0) : (Math.floorMod(x + z, 2) == 0 ? st.floorField : st.floorBorder).block(seed, x, foot, z, 0));
            for (int y = CRYPT; y < -1; y++) {
                if (shell) m.set(x, y, z, st.plinth.block(seed, x, y, z, 0));
                else c.dig(x, y, z);
            }
            if (!shell) m.set(x, -2, z, c.calm.block(seed, x, -2, z, 0));
        }
        // Round-headed bays on stubby columns.
        int q = iz >= 5 ? 2 : iz - 2;
        for (int x = x0 + 2; x < x1; x += 3) {
            for (int z = -iz; z <= iz; z++) m.set(x, -2, z, st.trim.block(seed, x, -2, z, 0));
            for (int s : new int[]{-1, 1}) {
                if (s != side) c.trimStairs(x, -3, s * iz, Mason.dir(0, s), true);
                if (q < 2) continue;
                m.set(x, CRYPT, s * q, st.plinth.block(seed, x, CRYPT, s * q, 0));
                c.trimWall(x, CRYPT + 1, s * q);
                c.trim(x, CRYPT + 2, s * q);
            }
        }
        // The steps, open to the church over the upper ones, with a low wall along the edge.
        int lane = side * iz;
        for (int k = 0; k < 5; k++) {
            int x = x0 + k;
            for (int y = CRYPT; y < -1 - k; y++) m.set(x, y, lane, st.plinth.block(seed, x, y, lane, 0));
            for (int y = -k; y <= (k < 4 ? 2 : -2); y++) if (y < 0) c.dig(x, y, lane); else m.clear(x, y, lane);
            c.trimStairs(x, -1 - k, lane, "west", false);
            m.set(x, 0, side * (iz - 1), st.trim.block(seed, x, 0, side * (iz - 1), 0));
            c.trim(x, -1, side * (iz - 1));
        }
        // The founder, an altar under the one above, and a reliquary in the corner across from the steps.
        for (int z = -1; z <= 1; z++) c.trim(x1, CRYPT, z);
        for (int z : new int[]{-1, 1}) candles(x1, CRYPT + 1, z, 3);
        int tx = x1 - 4;
        for (int i = -1; i <= 1; i++) m.set(tx + i, CRYPT, 0, st.plinth.block(seed, tx + i, CRYPT, 0, 0));
        c.trimStairs(tx - 1, CRYPT + 1, 0, "west", false);
        m.slab(tx, CRYPT + 1, 0, st.trim.slab(seed, tx, CRYPT + 1, 0, 0), false);
        c.trimStairs(tx + 1, CRYPT + 1, 0, "east", false);
        chest(x1, CRYPT, -side * iz, "west");
        m.set(x0, CRYPT, -side * iz, "minecraft:barrel", "facing", "up");
        lantern(x1 - 2, -3, 0);
        lantern(x0 + 1, -3, 0);
        c.place("crypt", x1 - 2, CRYPT, 0);
    }
}
