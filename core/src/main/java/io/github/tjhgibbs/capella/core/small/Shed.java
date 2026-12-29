package io.github.tjhgibbs.capella.core.small;

import io.github.tjhgibbs.capella.core.hash.Hash;

import java.util.ArrayList;
import java.util.List;

/**
 * A timber-framed quayside building under a gabled roof: a net store, a cargo shed with a loft, or a market shelter with
 * no walls at all. It is set out in a frame with u along the ridge; its outer walls stand on the rectangle's edge cells.
 */
final class Shed {
    /** Standing level of a loft above the floor. */
    static final int LOFT = 5;
    private final Mason m;
    private final Style s;
    private final HarbourKit.Frame f;
    private final double seed;
    /** Cells along and across the ridge, walls included. */
    final int lu, lv;
    private int eave = 4;
    private boolean open, loft, stone, furnish = true, front = true, back = true;
    private final List<int[]> sideDoors = new ArrayList<>();
    /** Posts keep their bark, so that the frame stands out from the boards. */
    private final String liningStairs, post;

    Shed(Mason m, Style s, Wharf.Rect r, int y, boolean alongX) {
        this.m = m;
        this.s = s;
        seed = m.seed;
        f = alongX ? HarbourKit.Frame.facing(m, r.x0(), y, r.z0(), "east") : HarbourKit.Frame.facing(m, r.x1(), y, r.z0(), "south");
        lu = alongX ? r.x1() - r.x0() + 1 : r.z1() - r.z0() + 1;
        lv = alongX ? r.z1() - r.z0() + 1 : r.x1() - r.x0() + 1;
        post = HarbourKit.bark(s);
        liningStairs = s.lining.replace("_planks", "_stairs");
    }

    Shed eave(int blocks) {
        eave = blocks;
        return this;
    }

    /** Posts and a roof only. */
    Shed open() {
        open = true;
        return this;
    }

    /** A floor in the roof, with a stair and a hoist door in the front gable. */
    Shed loft() {
        loft = true;
        eave = LOFT + 1;
        return this;
    }

    Shed stoneBase() {
        stone = true;
        return this;
    }

    Shed furnish(boolean yes) {
        furnish = yes;
        return this;
    }

    /** Which gables have a way in. */
    Shed gables(boolean front, boolean back) {
        this.front = front;
        this.back = back;
        return this;
    }

    /** A way in through a long wall: {@code right} is the wall at the greater v. */
    Shed side(int u, boolean right) {
        sideDoors.add(new int[]{u, right ? lv - 1 : 0});
        return this;
    }

    void build() {
        frame();
        roof();
        if (loft) loftFloor();
        if (!open) {
            for (int[] a : sideDoors) sideDoor(a[0], a[1]);
            if (front) gableDoor(0);
            if (back) gableDoor(lu - 1);
        }
        lights();
        if (furnish && !open) goods();
    }

    private boolean post(int u) {
        int bays = Math.max(1, Math.round((lu - 1) / 4f));
        for (int i = 0; i <= bays; i++) if (Math.round(i * (lu - 1) / (float) bays) == u) return true;
        return false;
    }

    private void frame() {
        for (int u = 0; u < lu; u++) for (int v = 0; v < lv; v++) {
            boolean side = v == 0 || v == lv - 1, end = u == 0 || u == lu - 1;
            if (!side && !end) continue;
            boolean upright = side && post(u) || end && (lv > 6 && (v == lv / 2 - 2 || v == lv - 1 - (lv / 2 - 2)));
            if (open) {
                if (side && post(u)) {
                    f.post(u, 0, eave - 1, v, post);
                    int in = v == 0 ? 1 : -1;
                    if (u > 0) f.stairs(u - 1, eave - 1, v, s.timberStairs, 1, 0, true);
                    if (u < lu - 1) f.stairs(u + 1, eave - 1, v, s.timberStairs, -1, 0, true);
                    if (lv > 4) f.stairs(u, eave - 1, v + in, s.timberStairs, 0, -in, true);
                }
                continue;
            }
            for (int h = 0; h < eave; h++) {
                if (h == 0 && stone) f.set(u, h, v, s.wall.block(seed, f.wx(u, v), f.y(), f.wz(u, v), .1));
                else if (upright) f.set(u, h, v, post, "axis", "y");
                else if (h == 0 || h == eave - 1 || loft && h == LOFT - 2) f.beam(u, h, v, s.timberLog, side);
                else f.set(u, h, v, s.lining);
            }
            // Small barred lights high in the wall, midway between posts.
            if (side && !upright && !post(u - 1) && !post(u + 1) && eave > 3) f.set(u, 2, v, "minecraft:iron_bars");
        }
    }

    private void roof() {
        for (int v = -1; v <= lv; v++) {
            int a = v + 1, b = lv - v, dv = Math.min(a, b), h = eave + dv;
            for (int u = -1; u <= lu; u++) {
                int wx = f.wx(u, v), wz = f.wz(u, v), wy = f.y() + h;
                boolean verge = u == -1 || u == lu, gable = u == 0 || u == lu - 1;
                if (a == b) {
                    f.set(u, h, v, verge ? s.timber : s.roof.block(seed, wx, wy, wz, 0));
                    f.slab(u, h + 1, v, s.ridge.slab(seed, wx, wy, wz, 0), false);
                } else f.stairs(u, h, v, verge ? s.timberStairs : s.roof.stairs(seed, wx, wy, wz, 0), 0, a < b ? 1 : -1, false);
                if (verge || v < 0 || v >= lv) continue;
                if (dv == 1) f.beam(u, eave, v, s.timberLog, true);
                else if (gable) {
                    f.beam(u, eave, v, s.timberLog, false);
                    for (int i = eave + 1; i < h; i++) f.set(u, i, v, s.lining);
                } else if (a == b) f.set(u, h - 1, v, s.lining);
                else f.stairs(u, h - 1, v, liningStairs, 0, a < b ? -1 : 1, true);
            }
            // Tie beams on the posts, unless there is a loft to walk in.
            if (!loft && v > 0 && v < lv - 1) for (int u = 1; u < lu - 1; u++) if (post(u)) f.beam(u, eave, v, s.timberLog, false);
        }
    }

    /** Cells the stair takes at the foot of the far wall. */
    private boolean stairCell(int u, int v) {
        return loft && v >= lv - 1 - stairWidth() && v < lv - 1 && u >= 1 && u <= LOFT + 1;
    }

    private int stairWidth() {
        return lv >= 9 ? 2 : 1;
    }

    private void loftFloor() {
        for (int u = 1; u < lu - 1; u++) for (int v = 1; v < lv - 1; v++) {
            if (post(u)) f.beam(u, LOFT - 1, v, s.timberLog, false);
            else f.set(u, LOFT - 1, v, s.timber);
        }
        for (int i = 0; i < LOFT; i++) for (int k = 1; k <= stairWidth(); k++) {
            int u = 2 + i, v = lv - 1 - k;
            if (i < LOFT - 1) for (int h = i + 1; h <= i + 3; h++) if (h <= LOFT) f.clear(u, h, v);
            f.stairs(u, i, v, s.timberStairs, 1, 0, false);
            if (i > 0) f.stairs(u, i - 1, v, s.timberStairs, -1, 0, true);
        }
        int rail = lv - 2 - stairWidth();
        for (int i = 0; i < LOFT - 1; i++) f.rail(2 + i, LOFT, rail, s.timberTrapdoor, 0, 1);
        // A hoist door over the front, with its beam and rope.
        int c = lv / 2;
        for (int h = LOFT; h <= LOFT + 1; h++) f.clear(0, h, c);
        f.beam(-1, LOFT + 3, c, s.timberLog, true);
        f.beam(-2, LOFT + 3, c, s.timberLog, true);
        f.beam(0, LOFT + 2, c, s.timberLog, false);
        f.set(-2, LOFT + 2, c, "minecraft:iron_chain", "axis", "y");
        f.set(-2, LOFT + 1, c, "minecraft:lantern", "hanging", "true");
    }

    /** Cart doors in a gable: as wide as the wall takes, with the leaves folded back outside. */
    private void gableDoor(int u) {
        int out = u == 0 ? -1 : 1, half = lv >= 7 ? 1 : 0, a = (lv - 1) / 2 - half, b = lv / 2 + half, top = lv >= 7 && eave > 3 ? 3 : 2;
        for (int v = a - 1; v <= b + 1; v++) {
            if (v == a - 1 || v == b + 1) f.post(u, 0, top, v, post);
            else {
                for (int h = 0; h < top; h++) f.clear(u, h, v);
                f.beam(u, top, v, s.timberLog, false);
            }
        }
        if (half == 0) {
            if (a == b) hang(u, a, -out, 0);
            return;
        }
        for (int v : new int[]{a - 2, b + 2}) {
            if (v < 0 || v >= lv) continue;
            for (int h = 0; h < top; h++) if (f.air(u + out, h, v)) f.set(u + out, h, v, s.timberTrapdoor, "facing", f.dir(out, 0), "open", "true", "half", "bottom");
        }
    }

    private void sideDoor(int u, int v) {
        for (int k = -1; k <= 1; k++) {
            if (k != 0) f.post(u + k, 0, 2, v, post);
            else f.beam(u, 2, v, s.timberLog, true);
        }
        hang(u, v, 0, v == 0 ? 1 : -1);
    }

    /** A plank door, standing open to whoever comes. */
    private void hang(int u, int v, int du, int dv) {
        for (int h = 0; h < 2; h++) f.set(u, h, v, s.door, "facing", f.dir(du, dv), "half", h == 0 ? "lower" : "upper", "hinge", "left", "open", "true");
    }

    private void lights() {
        int c = lv / 2;
        for (int u = 1; u < lu - 1; u++) {
            if (!post(u) && lu > 6 || lu <= 6 && u != lu / 2) continue;
            if (loft) {
                if (!stairCell(u, c) && Hash.hash(seed, "shed-lamp", f.wx(u, 0), f.wz(u, 0)) < .6) f.set(u, LOFT - 2, c, "minecraft:lantern", "hanging", "true");
            } else if (!f.air(u, eave, c)) f.set(u, eave - 1, c, "minecraft:lantern", "hanging", "true");
        }
    }

    private boolean nearDoor(int u, int v) {
        if (front && u <= 1 && Math.abs(v - (lv - 1) / 2.0) <= (lv >= 7 ? 2 : 1) || back && u >= lu - 2 && Math.abs(v - (lv - 1) / 2.0) <= (lv >= 7 ? 2 : 1)) return true;
        for (int[] a : sideDoors) if (Math.abs(u - a[0]) <= 1 && Math.abs(v - a[1]) <= 2) return true;
        return false;
    }

    /** Stacks along both walls, broken at every post, that leave the middle and the doors clear. */
    private void goods() {
        int deep = lv >= 9 ? 2 : 1;
        if (lv >= 5) for (int level : loft ? new int[]{0, LOFT} : new int[]{0}) for (int u = 1; u < lu - 1; u++) for (int v = 1; v < lv - 1; v++) {
            int in = Math.min(v, lv - 1 - v);
            if (in > deep || nearDoor(u, v) || stairCell(u, v) || stairCell(u - 1, v) || stairCell(u, v + 1) && level > 0 || !f.air(u, level, v)) continue;
            double bay = Hash.hash(seed, "bay", f.wx(u / 3 * 3, v < lv / 2 ? 0 : 9), level, f.wz(u / 3 * 3, v < lv / 2 ? 0 : 9));
            if (bay < .3 || post(u) && lv < 7) continue;
            int tall = Math.max(1, (bay < .6 ? 1 : bay < .85 ? 2 : 3) - (in - 1) - (Hash.hash(seed, "gap", f.wx(u, v), level, f.wz(u, v)) < .3 ? 1 : 0));
            if (level > 0) tall = 1;
            for (int h = 0; h < tall; h++) {
                if (!f.air(u, level + h, v) || !f.air(u, level + h + 1, v) && level == 0) break;
                if (bay < .6) f.set(u, level + h, v, "minecraft:barrel", "facing", "up");
                else if (bay < .85) f.set(u, level + h, v, s.timber);
                else f.set(u, level + h, v, "minecraft:hay_block", "axis", "y");
            }
        }
        if (lv < 5) return;
        // One chest, in the corner farthest from the front door.
        int v = nearDoor(lu - 2, 1) ? lv - 2 : 1;
        int level = loft ? LOFT : 0;
        if (!stairCell(lu - 2, v)) f.set(lu - 2, level, v, "minecraft:chest", "facing", f.dir(-1, 0));
    }
}
