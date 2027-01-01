package io.github.tjhgibbs.capella.core.small;

import io.github.tjhgibbs.capella.core.blockstate.Blockstates;
import io.github.tjhgibbs.capella.core.params.BuildingParams;
import io.github.tjhgibbs.capella.core.params.Params;
import io.github.tjhgibbs.capella.core.params.Params.Cap;
import io.github.tjhgibbs.capella.core.params.Params.Tracery;
import io.github.tjhgibbs.capella.core.small.SmallChurch.Face;

import java.util.ArrayList;
import java.util.List;

/**
 * The church of a town grown rich on wool: a tall west tower, a nave with arcades and lower aisles under a row of clerestory
 * windows, a chancel between a side chapel and a vestry, and a two-storeyed porch. Low lead roofs lie behind battlements, and
 * all of them can be walked: a stair turret on the tower and another on the porch come out on them, and steps by the chancel
 * join the two sides.
 *
 * <p>Set out in bays of six: a pier one long, an arch five wide. Across, from the axis: nave to {@code ni}, arcade two thick,
 * aisle, outer wall two thick at {@code hv}.
 */
final class TownChurch extends ChurchKit {
    static final int BAY = 6;

    private final int hv, ni, arc, th, tx, bays, xe, east, ci;
    /** Levels: aisle eaves, nave eaves, chancel eaves, tower top; the tower's floors. */
    private final int ah, h, ch, ht, ringing, clock, belfry;
    /** The side the porch is on; the stair turret and the vestry are across from it. */
    private final int side;
    private final int porchBay;
    private final boolean porch, tracery;
    private final Cap cap;

    TownChurch(BuildingParams p) {
        super(p);
        int w = odd(size(Params.WIDTH)), length = size(Params.LENGTH);
        h = size(Params.HEIGHT);
        hv = (w - 1) / 2;
        ni = clamp((int) Math.round(hv * 0.44), 4, 8);
        arc = ni + 1;
        th = ni;
        tx = 2 * th;
        bays = Math.max(3, (int) Math.round((length * 0.74 - tx) / BAY));
        xe = tx + BAY * bays;
        east = Math.max(length - 1, xe + 12);
        ci = ni - 2;
        ah = Math.max(7, (int) Math.round(h * 0.5));
        // Never more than three steps over the roofs beside it.
        ch = Math.min(Math.max(ah + (aisle(arc) - 1) / 2 + 2, h - 4), ah + aisle(ci + 3) / 2 + 3);
        ringing = h - 2;
        clock = (int) Math.floor(nave(0));
        ht = Math.max(h * 3, clock + 24);
        belfry = clock + clamp((int) Math.round((ht - clock) * 0.36), 8, 14);
        side = roll("side") < 0.5 ? 1 : -1;
        porch = p.bool(Params.PORCH);
        porchBay = bays > 4 && roll("porch bay") < 0.5 ? 2 : 1;
        tracery = p.get(Params.TRACERY) != Tracery.LANCET;
        cap = p.get(Params.TOWER_CAP);
    }

    /** Blocks from the aisle's parapet gutter in to {@code a}, never less than none. */
    private int aisle(int a) {
        return Math.max(0, hv - 1 - a);
    }

    /** The lead's surface {@code a} from the axis: aisles, nave, chancel. */
    private double aisleRoof(int a) {
        return ah + 0.5 * aisle(a);
    }

    private double nave(int a) {
        return h + 0.5 * Math.max(0, arc - a);
    }

    private double chancel(int a) {
        return ch + 0.5 * Math.max(0, ci + 1 - a);
    }

    private int pier(int i) {
        return tx + BAY * i;
    }

    @Override
    void build() {
        aisles();
        naveWalls();
        chancelWalls();
        flank(-side, xe + 2 + clamp((int) Math.round((east - xe) * 0.36), 6, 8), false);
        flank(side, xe + 2 + clamp((int) Math.round((east - xe) * 0.62), 8, 13), true);
        roofs();
        tower();
        if (porch) porch();
        turret();
        rood();
        fittings();
        lights();
        doorstep(-3, -2, -1, 2);
        // No patch of bare ground is left in the nooks where the turrets stand against the walls.
        base(tx - 2, -1, -side * (th + 1));
        if (porch) base(pier(porchBay) + BAY / 2 - 5, -1, side * (hv + 1));
        plinth();
        place("tower base", 3, 0, 1);
        place("ringing chamber", th, ringing, 1);
        place("clock chamber", th, clock, -1);
        place("belfry", th, belfry, 1);
        place("tower top", 2, ht, th - 2);
        place("nave", pier(1), 0, 1);
        place("chancel", xe + 3, 1, 0);
        for (int s : new int[]{-1, 1}) {
            place("aisle", pier(1), 0, s * (arc + 3));
            place("aisle roof", pier(2), ah, s * (hv - 1));
            place("by the chancel", xe + 3, 0, s * (ci + 4));
        }
        place("nave roof", pier(2), h, arc);
        place("chancel roof", east - 4, ch, ci + 1);
        if (furnished) {
            place("rood loft", xe - 1, 5, 2);
            place("altar", east - 5, 2, 1);
        }
        if (porch) {
            int c = pier(porchBay) + BAY / 2;
            place("porch", c, 0, side * (hv + 2));
            place("parvise", c, ah - 2, side * (hv + 2));
        }
    }

    private Face north(int a) {
        return new Face(0, -a, 1, 0, 0, -1);
    }

    private Face flankFace(int s, int a) {
        return new Face(0, s * a, 1, 0, 0, s);
    }

    // ---- body ---------------------------------------------------------------------------------

    private void aisles() {
        for (int x = tx + 1; x < xe; x++) for (int z = -hv + 2; z <= hv - 2; z++) {
            base(x, -2, z);
            flag(x, -1, z, x == tx + 1 || Math.abs(z) == hv - 2 || Math.abs(z) == arc || Math.abs(z) == arc + 1);
        }
        for (int s : new int[]{-1, 1}) {
            block(tx - 1, -1, s * (hv - 1), xe + 1, ah - 1, s * hv);
            block(tx - 1, -1, s * (th + 1), tx, ah - 1, s * hv);
            // A gable end rising with the lead behind it.
            for (int a = arc + 1; a <= hv - 2; a++) for (int x = tx - 1; x <= tx; x++) {
                int top = (int) Math.ceil(aisleRoof(a));
                for (int y = ah; y <= top; y++) wall(x, y, s * a);
                trimSlab(x, top + 1, s * a, false);
            }
            Face f = flankFace(s, hv);
            int sill = ah >= 9 ? 3 : 2, crown = ah - 3;
            for (int i = 0; i < bays; i++) {
                int c = pier(i) + BAY / 2;
                if (porch && s == side && i == porchBay) continue;
                window(f, c, 1, sill, crown, false, tracery);
            }
            for (int i = 0; i <= bays; i++) if (i > 0 || s == side) buttress(pier(i), s * hv, 0, s, (ah + 1) / 2, ah - 2);
            if (hv - arc - 3 >= 2) {
                // The west window of the aisle, where the stair turret does not stand in front of it.
                Face west = new Face(tx - 1, 0, 0, 1, -1, 0);
                int lo = s > 0 ? arc + 2 + (hv - arc - 5) / 2 : -(arc + 3 + (hv - arc - 5) / 2);
                if (s == side) twoLight(west, lo, sill, crown, false);
            }
            ledge(f, tx - 1, xe + 1, ah - 1, true);
            parapet(s, tx - 1, xe + 1, hv, ah);
        }
    }

    /** Battlements stepped to the bay: a merlon over each pier and one between, the same about every bay's middle. */
    private void parapet(int s, int x0, int x1, int a, int y) {
        for (int x = x0; x <= x1; x++) {
            int o = Math.floorMod(x - tx, BAY);
            battlement(x, y, s * a, o != 2 && o != 4);
        }
    }

    private void naveWalls() {
        int spring = ah - 3;
        for (int s : new int[]{-1, 1}) {
            block(tx + 1, 0, s * arc, xe - 1, h - 1, s * (arc + 1));
            Face in = new Face(0, s * arc, 1, 0, 0, -s), out = flankFace(s, arc + 1);
            for (int i = 0; i < bays; i++) {
                int c = pier(i) + BAY / 2;
                arch(in, 0, c, 2, 0, spring + 2, false);
                arch(out, 0, c, 2, 0, spring + 2, false);
                for (int o = -2; o <= 2; o++) for (Face f : new Face[]{in, out}) trim(fx(f, c + o, 0), head(o, spring + 2) + 1, fz(f, c + o, 0));
                // The clerestory: two lights and two to a bay, so that the wall is more glass than stone.
                int lo = (int) Math.ceil(aisleRoof(arc + 2)) + 2, hi = h - 3;
                if (hi - lo >= 1) for (int o : new int[]{-2, 1}) twoLight(out, c + o, lo, hi, false);
                if (hi - lo >= 1) for (int o : new int[]{-2, 1}) for (int j = 0; j < 2; j++) for (int y = lo; y <= hi; y++) {
                    // Glass is a block back from the outer face, which here is the inner face: leave it flush with a sill.
                    if (y == lo) dressed(c + o + j, lo - 1, s * arc);
                }
                // Not over the first bay, where the stair comes out under it.
                if (i > 0) ledge(out, pier(i) + 1, pier(i) + BAY - 1, lo - 1, false);
            }
            for (int i = 0; i <= bays; i++) {
                int x = pier(i);
                if (i > 0 && i < bays) {
                    for (int y = 0; y < spring; y++) for (int a = arc; a <= arc + 1; a++) trim(x, y, s * a);
                    for (int a = arc; a <= arc + 1; a++) {
                        baseStairs(x - 1, 0, s * a, "east", false);
                        baseStairs(x + 1, 0, s * a, "west", false);
                    }
                    trimStairs(x, 0, s * (arc + 2), side(s, -1), false);
                }
                // A shaft up the nave face from the capital to the corbel the roof stands on.
                if (i > 0 && i < bays) {
                    trimStairs(x, spring - 1, s * ni, side(s, 1), true);
                    for (int y = spring; y < h - 5; y++) trimWall(x, y, s * ni);
                    trimStairs(x, h - 5, s * ni, side(s, 1), true);
                }
                // Outside, a slim buttress between the windows, up to a pinnacle through the parapet.
                if (i > 0) {
                    int foot = (int) Math.ceil(aisleRoof(arc + 2));
                    for (int y = foot; y < h - 2; y++) wall(x, y, s * (arc + 2));
                    trimStairs(x, h - 2, s * (arc + 2), side(s, -1), false);
                }
            }
            string(in, tx + 1, xe - 1, ah + 1);
            ledge(out, tx + 1, xe + 1, h - 1, true);
            parapet(s, tx - 1, xe + 1, arc + 1, h);
            for (int i = 1; i <= bays; i++) {
                for (int o : new int[]{-1, 1}) trimStairs(pier(i) + o, h + 2, s * (arc + 1), o < 0 ? "east" : "west", false);
                pinnacle(pier(i), h + 2, s * (arc + 1), 2, false);
            }
        }
        // The west wall beside the tower and the east wall, with its chancel arch.
        for (int s : new int[]{-1, 1}) block(tx - 1, 0, s * (th + 1), tx, h - 1, s * (arc + 1));
        block(xe, -1, -arc - 1, xe + 1, h - 1, arc + 1);
        for (int s : new int[]{-1, 1}) {
            block(xe, 0, s * (arc + 2), xe + 1, ah - 1, s * hv);
            // Paved through, for the arch that opens here.
            for (int x = xe; x <= xe + 1; x++) for (int a = arc + 2; a <= hv; a++) base(x, -1, s * a);
        }
        for (int x = xe; x <= xe + 1; x++) for (int a = -arc - 1; a <= arc + 1; a++) {
            int top = (int) Math.ceil(nave(Math.abs(a)) - 1e-6);
            for (int y = h; y <= top; y++) wall(x, y, a);
            if (Math.abs(a) <= arc) trimSlab(x, top + 1, a, false);
        }
        Face e = new Face(xe, 0, 0, 1, -1, 0);
        int k = ci - 1, crown = Math.min(ch - 1, ah + 2);
        arch(e, 0, 0, k, 1, crown, true);
        arch(new Face(xe + 1, 0, 0, 1, -1, 0), 0, 0, k, 1, crown, true);
        for (int o = -k; o <= k; o++) {
            trimStairs(xe, 0, o, "east", false);
            m.set(xe + 1, 0, o, st.sanctuary.block(seed, xe + 1, 0, o, 0));
        }
        // A little bell over the gable between nave and chancel.
        int top = (int) Math.ceil(nave(0)) + 1;
        for (int z : new int[]{-1, 1}) for (int y = top; y <= top + 3; y++) trim(xe, y, z);
        m.clear(xe, top, 0);
        trim(xe, top - 1, 0);
        trim(xe, top + 3, 0);
        m.set(xe, top + 2, 0, "minecraft:bell", "attachment", "ceiling", "facing", "east");
        trimStairs(xe, top + 4, -1, "south", false);
        trimStairs(xe, top + 4, 1, "north", false);
        trim(xe, top + 4, 0);
        cross(xe, top + 5, 0, false);
    }

    /** North or south, {@code out} blocks from the axis on side {@code s}. */
    private static String side(int s, int out) {
        return Mason.dir(0, s * out);
    }

    /** A dressed course flush in a wall. */
    private void string(Face f, int a, int b, int y) {
        for (int o = a; o <= b; o++) dressed(fx(f, o, 0), y, fz(f, o, 0));
    }

    private void chancelWalls() {
        int co = ci + 2, x0 = xe + 2, bay = 6;
        for (int s : new int[]{-1, 1}) block(x0, -1, s * (ci + 1), east, ch - 1, s * co);
        block(east - 1, -1, -co, east, ch - 1, co);
        for (int x = x0; x < east - 1; x++) for (int z = -ci; z <= ci; z++) {
            base(x, -1, z);
            m.set(x, 0, z, (Math.abs(z) == ci ? st.floorBorder : Math.floorMod(x + z, 2) == 0 ? st.sanctuary : st.floorField).block(seed, x, 0, z, 0));
        }
        for (int s : new int[]{-1, 1}) {
            Face f = flankFace(s, co);
            for (int c = east - 4; c - 3 > x0; c -= bay) window(f, c, 1, 4, ch - 3, true, tracery);
            for (int x = east - 1; x > x0 + 2; x -= bay) buttress(x, s * co, 0, s, ch / 2, ch - 3);
            ledge(f, x0, east, ch - 1, true);
            for (int x = x0; x <= east; x++) battlement(x, ch, s * co, Math.floorMod(east - x, 4) != 2);
            buttress(east, s * (co - 1), 1, 0, ch / 2, ch - 3);
        }
        for (int x = east - 1; x <= east; x++) for (int a = -co + (x == east ? 0 : 1); a <= co - (x == east ? 0 : 1); a++) {
            int top = (int) Math.ceil(chancel(Math.abs(a)) - 1e-6);
            for (int y = ch; y <= top; y++) wall(x, y, a);
            if (x == east) {
                wall(x, top + 1, a);
                trimSlab(x, top + 2, a, false);
            }
        }
        for (int s : new int[]{-1, 1}) pinnacle(east, ch + 2, s * co, 2, false);
        cross(east, (int) Math.ceil(chancel(0)) + 2, 0, false);
        Face e = new Face(east, 0, 0, 1, 1, 0);
        int k = Math.min(3, ci - 1);
        window(e, 0, k, 4, ch, true, tracery);
    }

    /**
     * What stands beside the chancel in line with an aisle: the side chapel, open to aisle and chancel, or the vestry, shut off
     * from both by doors.
     */
    private void flank(int s, int x1, boolean chapel) {
        x1 = Math.min(x1, east - 4);
        int co = ci + 2, x0 = xe + 2, end = x1 - 1;
        block(x0, -1, s * (hv - 1), x1, ah - 1, s * hv);
        for (int x = end; x <= x1; x++) for (int a = co + 1; a <= hv; a++) {
            base(x, -1, s * a);
            int top = a >= hv - 1 ? ah - 1 : (int) Math.ceil(aisleRoof(a));
            for (int y = 0; y <= top; y++) wall(x, y, s * a);
            if (a < hv - 1) trimSlab(x, top + 1, s * a, false);
        }
        for (int x = x0; x < end; x++) for (int a = co + 1; a <= hv - 2; a++) {
            base(x, -2, s * a);
            flag(x, -1, s * a, a == co + 1 || a == hv - 2);
        }
        int mid = (x0 + end - 1) / 2, sill = ah >= 9 ? 3 : 2;
        // No window of the chancel's is left looking into a roof.
        for (int x = x0; x <= x1; x++) for (int y = 1; y < ch; y++) {
            wall(x, y, s * (ci + 1));
            wall(x, y, s * co);
            if (!m.air(x, y, s * (co + 1)) && y > 0 && x < end) m.clear(x, y, s * (co + 1));
        }
        for (int x = x0; x < end; x++) for (int a = co + 1; a <= hv - 2; a++) for (int y = 0; y < ah; y++) m.clear(x, y, s * a);
        Face f = flankFace(s, hv);
        int across = (co + 1 + hv - 2) / 2, half = Math.min(2, (hv - 2 - co - 1) / 2);
        if (chapel) {
            for (int c = x0 + 2; c + 2 < end; c += 6) {
                window(f, c, 1, sill, ah - 3, true, tracery);
                if (c + 5 < end) buttress(c + 3, s * hv, 0, s, (ah + 1) / 2, ah - 2);
            }
            // To the chancel, an arch over a tomb or a step through; to the aisle, a wide arch with a screen.
            Face w = new Face(xe, 0, 0, 1, -1, 0), w2 = new Face(xe + 1, 0, 0, 1, -1, 0);
            arch(w, 0, s * across, half, 0, ah - 2, true);
            arch(w2, 0, s * across, half, 0, ah - 2, true);
            Face c = new Face(0, s * (ci + 1), 1, 0, 0, -s), c2 = new Face(0, s * co, 1, 0, 0, -s);
            for (int at = x0 + 2; at + 2 < end; at += 6) {
                arch(c, 0, at, 1, 1, ah - 3, true);
                arch(c2, 0, at, 1, 1, ah - 3, true);
                trimStairs(at, 0, s * co, side(s, -1), false);
            }
            Face e = new Face(x1, 0, 0, 1, 1, 0);
            window(e, s * across, Math.min(half, 2), sill, ah - 2, true, tracery);
            if (furnished) {
                int az = s * across;
                for (int o = -1; o <= 1; o++) trim(end - 1, 0, az + o);
                candles(end - 1, 1, az - 1, 3);
                candles(end - 1, 1, az + 1, 3);
                trimWall(end - 1, 1, az);
                if (end - x0 >= 9) effigy(end - 6, 0, s * (hv - 3));
            }
        } else {
            window(f, mid, 1, sill, ah - 3, false, tracery);
            passage(xe, s * across, 1, 0, 2, 0, 2);
            door(xe, 0, s * across, "east");
            int dx = x0 + 1;
            for (int y = 1; y <= 2; y++) for (int a = ci + 1; a <= co; a++) m.clear(dx, y, s * a);
            trim(dx, 0, s * (ci + 1));
            trimStairs(dx, 0, s * co, side(s, -1), false);
            m.clear(dx, 3, s * co);
            door(dx, 1, s * (ci + 1), side(s, -1));
            if (furnished) {
                // Vestments and plate: a long press against the wall, a table, a candle.
                for (int x = x0 + 2; x < end; x++) m.set(x, 0, s * (hv - 2), "minecraft:chest", "facing", side(s, -1), "type", "single");
                m.set(end - 1, 0, s * (co + 2), "minecraft:cartography_table");
                candles(end - 1, 1, s * (co + 2), 2);
                m.set(end - 1, 0, s * (co + 1), "minecraft:bookshelf");
                m.set(end - 1, 1, s * (co + 1), "minecraft:bookshelf");
            }
        }
        ledge(f, x0, x1, ah - 1, true);
        Face e = new Face(x1, 0, 0, 1, 1, 0);
        parapet(s, x0, x1, hv, ah);
        buttress(x1 - 1, s * hv, 0, s, (ah + 1) / 2, ah - 2);
        buttress(x1, s * (hv - 1), 1, 0, (ah + 1) / 2, ah - 2);
        pinnacle(x1, ah + 2, s * hv, 1, false);
        // The lead over it, and the steps from there up on to the chancel's.
        for (int x = xe; x < end; x++) for (int a = co + 1; a <= hv - 1; a++) {
            if (x < x0 && a <= arc + 1) continue;
            lead(x, s * a, aisleRoof(a), x - tx);
        }
        int up = x0 + 1;
        double from = aisleRoof(co + 1);
        int sy = (int) Math.floor(from);
        int gap = ch - sy;
        for (int y = Math.min(sy, ch); y <= ch + 3; y++) m.clear(up, y, s * co);
        for (int y = sy; y < ch; y++) wall(up, y, s * co);
        // Room at its foot, where a buttress of the chancel may come through the lead.
        if (up + gap < end) for (int a = co + 1; a <= co + 2; a++) {
            int y0 = (int) Math.floor(aisleRoof(a)), from0 = aisleRoof(a) - y0 > 0.25 ? y0 + 1 : y0;
            for (int y = from0; y <= y0 + 3; y++) m.clear(up + gap, y, s * a);
        }
        // A little flight up the lead against the chancel wall.
        for (int i = 0; i < gap; i++) {
            int x = up + (gap - 1 - i), y = sy + i;
            if (i == gap - 1) wallStairs(up, ch - 1, s * co, side(s, -1), false);
            else {
                for (int yy = sy; yy < y; yy++) wall(x, yy, s * (co + 1));
                m.clear(x, y, s * (co + 1));
                wallStairs(x, y, s * (co + 1), "west", false);
            }
        }
        if (gap > 1) {
            for (int yy = sy; yy < ch - 1; yy++) wall(up, yy, s * (co + 1));
            if (from - sy > 0.25 && gap == 2) m.clear(up, sy + 1, s * (co + 1));
        }
    }

    private void roofs() {
        for (int x = tx + 1; x < xe; x++) {
            for (int a = -arc; a <= arc; a++) lead(x, a, nave(Math.abs(a)), x - tx);
            for (int s : new int[]{-1, 1}) for (int a = arc + 2; a <= hv - 1; a++) if (m.air(x, (int) Math.floor(aisleRoof(a)), s * a))
                lead(x, s * a, aisleRoof(a), x - tx);
        }
        for (int s : new int[]{-1, 1}) for (int x = xe; x <= xe + 1; x++) for (int a = arc + 2; a <= hv - 1; a++) lead(x, s * a, aisleRoof(a), x - tx);
        for (int x = xe + 2; x < east; x++) for (int a = -ci - 1; a <= ci + 1; a++) {
            if (x == east - 1 && Math.abs(a) > ci) wall(x, ch - 1, a);
            else if (x < east - 1) lead(x, a, chancel(Math.abs(a)), x - tx);
        }
        for (int a = -ci - 1; a <= ci + 1; a++) {
            int top = (int) Math.ceil(chancel(Math.abs(a)) - 1e-6);
            double s = chancel(Math.abs(a));
            for (int y = ch; y <= top + 2; y++) m.clear(east - 1, y, a);
            for (int y = ch; y < Math.floor(s); y++) wall(east - 1, y, a);
            lead(east - 1, a, s, east - 1 - tx);
        }
        // The open timber roof: a cambered beam on arched braces at every pier, a king post, and rafters between.
        for (int i = 1; i < bays; i++) truss(pier(i), ni, h, this::nave);
        for (int x = xe + 5; x < east - 2; x += 5) truss(x, ci, ch, this::chancel);
        for (int i = 1; i < bays; i++) for (int s : new int[]{-1, 1}) {
            for (int a = arc + 2; a <= hv - 2; a++) beam(pier(i), ah - 1, s * a, false);
            timberStairs(pier(i), ah - 2, s * (hv - 2), side(s, 1), true);
            timberStairs(pier(i), ah - 2, s * (arc + 2), side(s, -1), true);
        }
    }

    private void truss(int x, int a, int eaves, java.util.function.IntToDoubleFunction surface) {
        for (int z = -a; z <= a; z++) beam(x, eaves - 1, z, false);
        for (int z = -a; z <= a; z++) {
            int under = (int) Math.floor(surface.applyAsDouble(Math.abs(z)) + 1e-6) - 1;
            for (int y = eaves; y < under; y++) if (z == 0 || Math.abs(z) == 3) post(x, y, z);
        }
        for (int s : new int[]{-1, 1}) {
            m.set(x, eaves - 2, s * a, st.timber);
            timberStairs(x, eaves - 3, s * a, side(s, 1), true);
            timberStairs(x, eaves - 2, s * (a - 1), side(s, 1), true);
        }
    }

    // ---- tower --------------------------------------------------------------------------------

    private List<Face> towerFaces() {
        return List.of(new Face(0, 0, 0, 1, -1, 0), new Face(th, -th, 1, 0, 0, -1), new Face(th, th, 1, 0, 0, 1), new Face(tx, 0, 0, 1, 1, 0));
    }

    private void tower() {
        int in = th - 2;
        for (int x = 0; x <= tx; x++) for (int z = -th; z <= th; z++) {
            boolean shell = x < 2 || x > tx - 2 || Math.abs(z) > in;
            base(x, -1, z);
            for (int y = 0; y < ht; y++) {
                if (shell) wall(x, y, z);
                else m.clear(x, y, z);
            }
            if (shell) continue;
            base(x, -2, z);
            flag(x, -1, z, x == 2 || x == tx - 2 || Math.abs(z) == in);
            for (int y : new int[]{ringing, clock, belfry}) m.set(x, y - 1, z, st.timber);
            roof(x, ht - 1, z);
            m.set(x, ht - 2, z, st.timber);
        }
        // Joists under the upper floors; the lowest is the ceiling behind the west window.
        for (int y : new int[]{clock, belfry}) for (int x = 3; x <= tx - 3; x += 3) for (int z = -in; z <= in; z++) beam(x, y - 2, z, false);

        // Angle buttresses two broad, stepping back three times; those to the east stand on the nave's own walls.
        int broad = th >= 5 ? 2 : 1;
        int[] steps = {(int) (ht * 0.74), (int) (ht * 0.46), (int) (ht * 0.2)};
        for (int s : new int[]{-1, 1}) for (int i = 0; i < broad; i++) {
            buttress(0, s * (th - i), -1, 0, steps);
            buttress(i, s * th, 0, s, steps);
            buttress(tx - i, s * th, 0, s, steps[0], Math.min(steps[1], h + 4));
        }
        List<Face> faces = towerFaces();
        int face = th - broad;
        for (int i = 0; i < 4; i++) {
            Face f = faces.get(i);
            for (int y : new int[]{ringing - 1, belfry - 1}) if (i != 3 || y > h + 4) ledge(f, -th, th, y, false);
            ledge(f, -th, th, ht - 1, true);
            for (int o = -th + 1; o < th; o += 2) if (m.air(fx(f, o, -1), ht - 2, fz(f, o, -1))) trimStairs(fx(f, o, -1), ht - 2, fz(f, o, -1), f.inward(), true);
            belfryLights(f, face);
            if (i == 3) {
                window(f, 0, 0, clock + 4, belfry - 4, false, false);
                continue;
            }
            if (i == 0) {
                window(f, 0, Math.min(2, face - 1), 7, ringing - 3, true, tracery);
                if (clock - ringing >= 5) window(f, 0, 0, ringing + 1, clock - 2, false, false);
            } else {
                window(f, 0, 0, 5, ringing - 4, false, false);
                window(f, 0, 0, ringing + 1, clock - 2, false, false);
            }
            if (face >= 4 && belfry - clock >= 9 && (i == 0 || i == (side > 0 ? 2 : 1))) dial(f, clock + (belfry - clock) / 2);
            else window(f, 0, 0, clock + 2, belfry - 4, false, false);
        }
        portal(faces.get(0));
        // The tower arch, as tall as the nave allows.
        int k = Math.min(3, in - 1), crown = ringing - 3;
        for (int x : new int[]{tx - 1, tx}) {
            Face f = new Face(x, 0, 0, 1, x == tx ? 1 : -1, 0);
            arch(f, 0, 0, k, 0, crown, true);
            for (int o = -k; o <= k; o++) flag(x, -1, o, true);
        }
        // From the ringers' floor a small window looks down the nave, and from the clock chamber a door gives on to its roof.
        for (int x = tx - 1; x <= tx; x++) {
            m.clear(x, clock, 0);
            m.clear(x, clock + 1, 0);
            trim(x, clock + 2, 0);
            trim(x, clock - 1, 0);
        }
        // The lead outside may stand half a block higher: the outer lintel is set up to let a head through.
        m.clear(tx, clock + 2, 0);
        trim(tx, clock + 3, 0);
        door(tx - 1, clock, 0, "west");
        // The bells: a frame of heavy timber with three hung in it.
        int by = belfry + 5;
        for (int z : new int[]{-1, 1}) if (in >= 3) {
            for (int x = 2; x <= tx - 2; x++) beam(x, by, z * 2, true);
            for (int x : new int[]{3, tx - 3}) for (int y = belfry; y < by; y++) post(x, y, z * 2);
        }
        for (int x = th - 2; x <= th + 2; x += 2) {
            for (int z = -in; z <= in; z++) if (Math.abs(z) <= 2 || in < 3) beam(x, by + 1, z, false);
            m.set(x, by, 0, "minecraft:bell", "attachment", "ceiling", "facing", "north");
        }
        crown();
    }

    /** Two tall openings to a face, each of two lights, filled with sloping boards. */
    private void belfryLights(Face f, int face) {
        int lo = belfry + 2, hi = ht - 5, k = face >= 5 ? 1 : 0;
        int c = face >= 5 ? face - 2 : face >= 4 ? 2 : 2;
        if (face == 4) k = 1;
        for (int s : new int[]{-1, 1}) {
            arch(f, 0, s * c, k, lo, hi, true);
            for (int o = -k; o <= k; o++) for (int y = lo; y <= head(o, hi); y++) {
                m.set(fx(f, s * c + o, 1), y, fz(f, s * c + o, 1), st.timberSlab, "type", "top");
                if (o == 0 && k == 1 && y < hi) trimWall(fx(f, s * c, 0), y, fz(f, s * c, 0));
            }
            if (k == 1) {
                trim(fx(f, s * c, 0), hi, fz(f, s * c, 0));
                int transom = lo + (hi - lo) / 2;
                for (int o = -1; o <= 1; o++) trimWall(fx(f, s * c + o, 0), transom, fz(f, s * c + o, 0));
            }
            hood(f, s * c, k, hi);
        }
        ledge(f, -face, face, lo - 1, false);
        // A shaft between the pair.
        trimStairs(fx(f, 0, -1), lo, fz(f, 0, -1), f.inward(), true);
        for (int y = lo + 1; y < hi; y++) trimWall(fx(f, 0, -1), y, fz(f, 0, -1));
        trimStairs(fx(f, 0, -1), hi, fz(f, 0, -1), f.inward(), true);
    }

    /** A clock: a pale round on a dark ring with its hands. */
    private void dial(Face f, int y) {
        for (int a = -3; a <= 3; a++) for (int b = -3; b <= 3; b++) {
            double r = Math.hypot(a, b);
            if (r > 3.4) continue;
            boolean hand = a == 0 && b >= 0 && b <= 2 || b == 0 && a == (f.ax() + f.az() > 0 ? 1 : -1);
            m.set(fx(f, a, 0), y + b, fz(f, a, 0), r > 2.4 || hand ? "minecraft:polished_deepslate" : "minecraft:calcite");
        }
    }

    /** The west door, in three orders under a square label. */
    private void portal(Face f) {
        int ph = 4;
        for (int o = -3; o <= 3; o++) for (int y = 0; y <= ph + 2; y++) if (m.air(fx(f, o, -1), y, fz(f, o, -1))) wall(fx(f, o, -1), y, fz(f, o, -1));
        arch(f, -1, 0, 2, 0, ph + 1, true);
        for (int o = -3; o <= 3; o++) {
            int x = fx(f, o, -1), z = fz(f, o, -1);
            trim(x, ph + 2, z);
            trimSlab(x, ph + 3, z, false);
            foot(x, z);
        }
        arch(f, 0, 0, 1, 0, ph, true);
        for (int o = -1; o <= 1; o++) for (int y = 0; y <= ph; y++) trim(fx(f, o, 1), y, fz(f, o, 1));
        door(fx(f, 0, 1), 0, fz(f, 0, 1), f.inward());
        m.set(fx(f, 0, 1), 2, fz(f, 0, 1), pane(true, 0, 2));
        m.set(fx(f, 0, 1), 3, fz(f, 0, 1), pane(true, 0, 4));
        for (int o = -2; o <= 2; o++) flag(fx(f, o, 0), -1, fz(f, o, 0), true);
    }

    private void crown() {
        for (int x = 0; x <= tx; x++) for (int z = -th; z <= th; z++) {
            boolean ew = x == 0 || x == tx, ns = Math.abs(z) == th;
            if (!ew && !ns) continue;
            int in = ns ? Math.min(x, tx - x) : th - Math.abs(z);
            // Counted from the corners; whatever is left over falls to the middle merlon.
            boolean merlon = Math.floorMod(in, 4) < 2 || in == th;
            battlement(x, ht, z, merlon);
        }
        for (int x : new int[]{0, tx}) for (int z : new int[]{-th, th}) pinnacle(x, ht + 2, z, 2, true);
        int top = th - 3;
        switch (cap) {
            case SPIRE -> spire(th, top, ht, Math.max(12, (int) Math.round(ht * 0.42)));
            case SADDLEBACK -> {
                for (int k = 0; k <= top; k++) for (int x = th - top; x <= th + top; x++) for (int s : new int[]{-1, 1}) {
                    int z = s * (top - k);
                    boolean gable = Math.abs(x - th) == top;
                    if (gable) for (int zz = -(top - k); zz <= top - k; zz++) wall(x, ht + 1 + k, zz);
                    if (k == 0) wall(x, ht, z);
                    if (k == 0 && gable) for (int zz = -top; zz <= top; zz++) wall(x, ht, zz);
                    if (top - k == 0) m.slab(x, ht + 1 + k, 0, st.ridge.slab(seed, x, 0, 0, 0), false);
                    else if (gable) trimStairs(x, ht + 1 + k, z, side(s, -1), false);
                    else roofStairs(x, ht + 1 + k, z, side(s, -1), false);
                }
            }
            default -> {
                // A low lead cap, and the flagstaff.
                for (int x = th - 1; x <= th + 1; x++) for (int z = -1; z <= 1; z++) m.slab(x, ht, z, st.roof.slab(seed, x, ht, z, 0), false);
                roof(th, ht, 0);
                for (int y = ht + 1; y <= ht + 8; y++) m.set(th, y, 0, st.timberFence);
            }
        }
    }

    /** An eight-sided lead spire inside the parapet, hollow. */
    private void spire(int cx, int half, int y0, int high) {
        for (int k = 0; k < high; k++) for (int dx = -half; dx <= half; dx++) for (int dz = -half; dz <= half; dz++) {
            if (!within(dx, dz, half, k, high)) continue;
            boolean shell = false;
            for (int[] d : SIDES) shell |= !within(dx + d[0], dz + d[1], half, k + 1, high);
            if (!shell) continue;
            int x = cx + dx, y = y0 + k;
            if (within(dx, dz, half, k + 1, high)) roof(x, y, dz);
            else roofStairs(x, y, dz, Math.abs(dx) >= Math.abs(dz) ? Mason.dir(-dx, 0) : Mason.dir(0, -dz), false);
        }
        trim(cx, y0 + high, 0);
        cross(cx, y0 + high + 1, 0, false);
    }

    private static boolean within(int dx, int dz, int half, int k, int high) {
        double r = (half + 0.4) * (1 - k / (double) high);
        int a = Math.abs(dx), b = Math.abs(dz);
        return k < high && a <= r && b <= r && a + b <= r * 1.42;
    }

    /** The tower's stair, in a turret of its own on the side away from the porch. */
    private void turret() {
        int s = -side, cx = tx - 4, cz = s * (th + 3);
        int toTower = s > 0 ? NORTH : SOUTH;
        int door = (int) Math.floor(aisleRoof(Math.abs(cz)));
        boolean out = Math.abs(cz) <= hv - 2;
        List<Stop> stops = new ArrayList<>();
        stops.add(new Stop(0, toTower));
        if (out) stops.add(new Stop(door, EAST));
        stops.add(new Stop(ringing, toTower));
        stops.add(new Stop(clock, toTower));
        stops.add(new Stop(belfry, toTower));
        stops.add(new Stop(ht, toTower));
        // Nothing of the tower's own dressing is left in the way.
        for (int x = cx - 2; x <= cx + 2; x++) for (int a = th + 1; a <= th + 5; a++) for (int y = 0; y < ht + 5; y++) m.clear(x, y, s * a);
        newel(cx, cz, ht + 4, stops, (x, z) -> z * s > th + 1 && !(x >= tx - 1 && Math.abs(z) <= hv + 1));
        for (Stop stop : stops) {
            if (stop.side() == EAST) {
                passage(cx + 2, cz, 1, 0, 3, stop.level(), 2);
                door(tx, stop.level(), cz, "west");
                // Out on to a level slab first, so the half step up is taken under the sky.
                m.clear(tx + 1, stop.level(), cz);
                lead(tx + 1, cz, stop.level(), 1);
            } else {
                passage(cx, s * (th + 1), 0, -s, stop.level() == ht ? 2 : 3, stop.level(), 2);
                if (stop.level() < ht) door(cx, stop.level(), s * (th - 1), side(s, 1));
                else for (int y = ht + 2; y < ht + 4; y++) m.clear(cx, y, s * th);
            }
        }
        cap(cx, cz, ht + 4);
        for (int y : new int[]{ringing - 1, belfry - 1}) collar(cx, cz, y);
    }

    /** A string round a turret. */
    private void collar(int cx, int cz, int y) {
        for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) {
            if (Math.abs(dx) == 2 && Math.abs(dz) == 2 || Math.abs(dx) < 2 && Math.abs(dz) < 2) continue;
            dressed(cx + dx, y, cz + dz);
        }
    }

    /** A turret's own little battlements over a corbel course, round a pointed lead cap. */
    private void cap(int cx, int cz, int y) {
        for (int dx = -3; dx <= 3; dx++) for (int dz = -3; dz <= 3; dz++) {
            int a = Math.abs(dx), b = Math.abs(dz);
            if (a + b > 4) continue;
            boolean edge = a == 3 || b == 3;
            int x = cx + dx, z = cz + dz;
            if (edge) {
                if (m.air(x, y - 1, z)) trimStairs(x, y - 1, z, a == 3 ? Mason.dir(-dx, 0) : Mason.dir(0, -dz), true);
            } else if (a == 2 || b == 2) {
                wall(x, y, z);
                if (a == 0 || b == 0 || a == 2 && b == 2) wall(x, y + 1, z);
                trimSlab(x, a == 0 || b == 0 ? y + 2 : y + 1, z, false);
            } else {
                roof(x, y, z);
                if (a + b == 2) roofStairs(x, y + 1, z, Mason.dir(-dx, 0), false);
                else roof(x, y + 1, z);
                if (a + b == 1) roofStairs(x, y + 2, z, Mason.dir(-dx, -dz), false);
            }
        }
        roof(cx, y + 2, cz);
        roof(cx, y + 3, cz);
        trimWall(cx, y + 4, cz);
        trimWall(cx, y + 5, cz);
    }

    // ---- porch --------------------------------------------------------------------------------

    /**
     * Two storeys: an open vaulted porch with benches, and over it the parvise, a room for the priest, the school or the town's
     * chest. Its own stair turret opens from the aisle and goes on to the aisle roof.
     */
    private void porch() {
        int s = side, c = pier(porchBay) + BAY / 2, a0 = hv + 1, a1 = hv + 6, up = ah - 2, top = up + 5;
        for (int x = c - 4; x <= c + 4; x++) for (int a = a0; a <= a1; a++) {
            boolean shell = Math.abs(x - c) >= 3 || a >= a1 - 1;
            base(x, -1, s * a);
            for (int y = 0; y < top; y++) {
                if (shell) wall(x, y, s * a);
                else m.clear(x, y, s * a);
            }
            if (!shell) {
                flag(x, -1, s * a, Math.abs(x - c) == 2);
                trim(x, up - 1, s * a);
                m.set(x, top - 1, s * a, st.timber);
                roof(x, top, s * a);
            }
        }
        // Ribs under the parvise floor.
        for (int a = a0; a < a1 - 1; a++) for (int x : new int[]{c - 2, c + 2}) if (up >= 5) trimStairs(x, up - 2, s * a, x < c ? "west" : "east", true);
        Face f = flankFace(s, a1);
        int crown = up - 2;
        arch(f, 0, c, 2, 0, crown, true);
        arch(f, 1, c, 1, 0, Math.min(crown, 4), true);
        hood(f, c, 2, crown);
        for (int o = -2; o <= 2; o++) for (int d = 0; d <= 1; d++) base(fx(f, c + o, d), -1, fz(f, c + o, d));
        // A two-light window between niches.
        for (int y = up + 1; y <= up + 2; y++) {
            m.clear(c, y, s * a1);
            m.set(c, y, s * (a1 - 1), pane(true, 0, y));
            for (int o : new int[]{-1, 1}) trim(c + o, y, s * a1);
        }
        trimStairs(c, up + 3, s * a1, side(s, -1), true);
        for (int o : new int[]{-2, 2}) {
            m.clear(c + o, up + 1, s * a1);
            m.clear(c + o, up + 2, s * a1);
            trim(c + o, up + 1, s * (a1 - 1));
            trim(c + o, up + 2, s * (a1 - 1));
            trimWall(c + o, up + 1, s * a1);
            trimStairs(c + o, up + 3, s * a1, side(s, -1), true);
        }
        ledge(f, c - 4, c + 4, up - 1, false);
        for (int x : new int[]{c - 4, c + 4}) {
            buttress(x, s * a1, 0, s, 3, up + 1);
            Face g = new Face(x, 0, 0, 1, x < c ? -1 : 1, 0);
            ledge(g, Math.min(s * a0, s * a1), Math.max(s * a0, s * a1), top - 1, true);
        }
        ledge(f, c - 4, c + 4, top - 1, true);
        window(new Face(c + 4, 0, 0, 1, 1, 0), s * (a0 + 2), 0, up + 1, up + 2, false, false);
        for (int x = c - 4; x <= c + 4; x++) battlement(x, top, s * a1, Math.floorMod(x - c, 4) != 2);
        for (int a = a0 - 1; a < a1; a++) for (int x : new int[]{c - 4, c + 4}) battlement(x, top, s * a, Math.floorMod(a1 - a, 4) != 2);
        for (int x = c - 3; x <= c + 3; x++) for (int a = a0; a < a1; a++) roof(x, top - (Math.abs(x - c) == 3 || a == a1 - 1 ? 1 : 0), s * a);
        for (int x = c - 3; x <= c + 3; x++) for (int a = a0; a < a1; a++) if (Math.abs(x - c) < 3 && a < a1 - 1) {
            m.clear(x, top, s * a);
            roof(x, top - 1, s * a);
            m.set(x, top - 2, s * a, st.timber);
        }
        for (int x : new int[]{c - 4, c + 4}) pinnacle(x, top + 2, s * a1, 1, false);
        // The church door, and the way through at the head of the stair.
        Face door = flankFace(s, hv);
        arch(door, 0, c, 1, 0, 4 <= up - 2 ? 4 : 3, true);
        for (int o = -1; o <= 1; o++) for (int y = 0; y <= 4; y++) if (y < up - 1) trim(c + o, y, s * (hv - 1));
        door(c, 0, s * (hv - 1), side(s, -1));
        for (int o = -1; o <= 1; o++) flag(c + o, -1, s * hv, true);
        doorstep(c - 2, s * (a1 + 1), c + 2, s * (a1 + 2));
        if (furnished) {
            for (int a = a0; a < a1 - 1; a++) {
                trimStairs(c - 2, 0, s * a, "west", false);
                trimStairs(c + 2, 0, s * a, "east", false);
            }
            // The parvise: a table and stool, shelves, the parish chest, a mat.
            m.set(c + 2, up, s * a0, "minecraft:bookshelf");
            m.set(c + 2, up + 1, s * a0, "minecraft:bookshelf");
            m.set(c + 2, up, s * (a0 + 1), "minecraft:lectern", "facing", "west");
            m.set(c + 2, up, s * (a1 - 2), "minecraft:chest", "facing", "west", "type", "single");
            m.set(c - 1, up, s * a0, "minecraft:cartography_table");
            candles(c - 1, up + 1, s * a0, 2);
        }
        lamp(c, up - 2, up - 2, s * (a0 + 1));
        m.set(c, top - 3, s * (a0 + 1), "minecraft:lantern", "hanging", "true");
        // The stair, tucked between porch and aisle on the tower's side.
        int cx = c - 7, cz = s * (hv + 3);
        int toAisle = s > 0 ? NORTH : SOUTH;
        List<Stop> stops = List.of(new Stop(0, toAisle), new Stop(up, EAST), new Stop(ah, toAisle));
        for (int x = cx - 2; x <= cx + 2; x++) for (int a = hv + 1; a <= hv + 5; a++) for (int y = 0; y < top + 4; y++) m.clear(x, y, s * a);
        newel(cx, cz, ah + 5, stops, (x, z) -> z * s > hv + 1 && x < c - 5);
        for (int a = hv + 1; a >= hv - 1; a--) {
            for (int y = 0; y <= 1; y++) m.clear(cx, y, s * a);
            for (int y = ah; y <= ah + 2; y++) m.clear(cx, y, s * a);
            trim(cx, ah - 1, s * a);
        }
        flag(cx, -1, s * hv, true);
        flag(cx, -1, s * (hv - 1), true);
        dressed(cx, 2, s * (hv - 1));
        door(cx, 0, s * (hv - 1), side(s, 1));
        door(cx, ah, s * (hv + 1), side(s, 1));
        passage(cx + 2, cz, 1, 0, 3, up, 2);
        door(c - 3, up, cz, "west");
        roofAt(cx, s);
        cap(cx, cz, ah + 5);
        collar(cx, cz, ah - 1);
    }

    /** The lead where a door comes out on the gutter. */
    private void roofAt(int x, int s) {
        lead(x, s * (hv - 1), ah, 1);
    }

    // ---- inside -------------------------------------------------------------------------------

    /** The rood screen: a loft over the last bay on open tracery, reached by a stair against the arcade. */
    private void rood() {
        if (!furnished) return;
        int loft = 5, x0 = xe - 3, s = side;
        for (int x = x0; x < xe; x++) for (int z = -ni; z <= ni; z++) m.set(x, loft - 1, z, st.timber);
        for (int z = -ni; z <= ni; z++) {
            m.set(x0, loft, z, st.timberFence);
            if (Math.abs(z) % 2 == 0 && Math.abs(z) != 0) {
                for (int y = 0; y < loft - 1; y++) post(x0 + 1, y, z);
            } else if (Math.abs(z) > 1) {
                m.set(x0 + 1, 0, z, st.timber);
                m.set(x0 + 1, 1, z, st.timberFence);
                m.set(x0 + 1, 2, z, st.timberFence);
            }
            if (Math.abs(z) % 2 == 1) m.set(x0 + 1, 3, z, st.timberSlab, "type", "top");
        }
        // The rood itself, over the doorway.
        for (int y = loft + 1; y <= loft + 4; y++) post(x0, y, 0);
        for (int z : new int[]{-1, 1}) beam(x0, loft + 3, z, false);
        m.set(x0, loft, 0, st.timber);
        for (int z : new int[]{-2, 2}) candles(x0 + 1, loft, z, 3);
        // Steps: up against the arcade, open below.
        for (int i = 0; i < loft; i++) {
            int x = x0 - loft + i;
            timberStairs(x, i, s * ni, "east", false);
            if (i > 0) timberStairs(x, i - 1, s * ni, "west", true);
            for (int y = i + 1; y <= i + 3; y++) m.clear(x, y, s * ni);
        }
        m.clear(x0, loft, s * ni);
    }

    private void fittings() {
        int door = pier(porchBay) + BAY / 2;
        for (int x = 3; x < xe; x++) m.set(x, 0, 0, runner());
        if (!furnished) return;
        int first = tx + 6, last = xe - (roll("pulpit") < 0.5 ? 9 : 8);
        for (int x = first; x <= last; x += 2) {
            if (Math.abs(x - door) <= 1) continue;
            for (int s : new int[]{-1, 1}) for (int a = 2; a < ni; a++) timberStairs(x, 0, s * a, "west", false);
        }
        // The pulpit, across from the rood stair: a tub on a stem with its own steps.
        int px = xe - 6, pz = -side * (ni - 1);
        for (int[] d : new int[][]{{0, 0}, {1, 0}, {0, 1}, {1, 1}}) m.set(px + d[0], 1, pz + side * d[1], st.timber);
        post(px, 0, pz);
        post(px + 1, 0, pz + side);
        post(px + 1, 0, pz);
        post(px, 0, pz + side);
        timberStairs(px + 2, 1, pz, "west", false);
        timberStairs(px + 3, 0, pz, "west", false);
        m.set(px + 2, 0, pz, st.timber);
        m.set(px, 2, pz + side, st.timberFence);
        m.set(px + 1, 2, pz + side, st.timberFence);
        timberStairs(px - 1, 1, pz, "east", true);
        m.set(px - 1, 2, pz, st.timberTrapdoor, "facing", "west", "open", "true", "half", "bottom");
        // The font, stepped, at the west end.
        int fx = tx + 3;
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
            m.clear(fx + dx, 0, dz);
            m.slab(fx + dx, 0, dz, st.trim.slab(seed, fx + dx, 0, dz, 0), false);
        }
        trim(fx, 0, 0);
        m.set(fx, 1, 0, "minecraft:water_cauldron", "level", "3");
        // Aisles: a bench along the wall under each window, and by the seed a tomb, candles or a bookstand between.
        for (int s : new int[]{-1, 1}) for (int i = 0; i < bays; i++) {
            int c = pier(i) + BAY / 2;
            if (s == side && porch && Math.abs(i - porchBay) <= 1) continue;
            double r = roll("aisle", s, i);
            int a = hv - 2;
            if (r < 0.35 && hv - arc >= 6) effigy(c, 0, s * a);
            else if (r < 0.5) {
                m.set(c, 0, s * a, "minecraft:lectern", "facing", side(s, -1));
                candles(c - 1, 0, s * a, 4);
                candles(c + 1, 0, s * a, 2);
            } else for (int x = c - 1; x <= c + 1; x++) timberStairs(x, 0, s * a, side(s, 1), false);
        }
        // Chancel: stalls facing each other, the altar up two steps with a carved screen behind.
        int up = east - 6;
        for (int x = up; x < east - 1; x++) for (int z = -ci; z <= ci; z++) {
            if (x == up) trimStairs(x, 1, z, "east", false);
            else m.set(x, 1, z, st.sanctuary.block(seed, x, 1, z, 0));
        }
        altar(east - 3, 2, Math.min(1, ci - 1));
        for (int s : new int[]{-1, 1}) for (int x = xe + 5; x < up - 1; x++) {
            if (!m.air(x, 2, s * (ci + 1))) timberStairs(x, 1, s * ci, side(s, 1), false);
        }
        // Upstairs in the tower: ropes and a bench for the ringers, the clock's works, and a table over it.
        for (int x = th - 2; x <= th + 2; x += 2) for (int y = ringing + 2; y < clock - 1; y++) m.set(x, y, 0, "minecraft:iron_chain", "axis", "y");
        for (int z = -1; z <= 1; z++) timberStairs(2, ringing, z, "west", false);
        int cy = clock + (belfry - clock) / 2;
        for (int x = th - 1; x <= th + 1; x++) {
            m.set(x, clock, 1, st.timber);
            m.set(x, clock + 1, 1, "minecraft:polished_deepslate_wall");
        }
        m.set(th, clock + 2, 1, "minecraft:polished_deepslate_wall");
        m.set(2, clock, th - 3, "minecraft:barrel", "facing", "up");
        m.set(2, clock, -(th - 3), "minecraft:chest", "facing", "east", "type", "single");
    }

    private void lights() {
        for (int i = 1; i < bays; i++) corona(pier(i), h - 2, 6, 0);
        for (int i = 1; i < bays; i++) for (int s : new int[]{-1, 1}) {
            int z = s * ((arc + 2 + hv - 2) / 2);
            if (hv - arc >= 6) m.set(pier(i), ah - 2, z, "minecraft:lantern", "hanging", "true");
        }
        for (int x = xe + 5; x < east - 2; x += 5) lamp(x, ch - 2, 5, 0);
        // Lamps in the tower arch and over the font, on chains low enough to light the floor.
        for (int x : new int[]{4, tx - 2}) for (int y = 6; y < ringing; y++) if (!m.air(x, y, 0)) {
            if (Blockstates.isFullCube(m.get(x, y, 0))) lamp(x, y - 1, 5, 0);
            break;
        }
        hang(th, clock - 4, -2);
        for (int z = -th + 2; z <= th - 2; z++) beam(th, belfry - 2, z, false);
        lamp(th, belfry - 3, belfry - 4, 0);
        hang(3, ht - 5, 0);
        for (int s : new int[]{-1, 1}) {
            int a = (ci + 3 + hv - 2) / 2;
            hang(xe + 4, 3, s * a);
        }
    }
}
