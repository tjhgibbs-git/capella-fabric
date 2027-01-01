package io.github.tjhgibbs.capella.core.small;

import io.github.tjhgibbs.capella.core.params.BuildingParams;
import io.github.tjhgibbs.capella.core.params.Params;
import io.github.tjhgibbs.capella.core.small.TowerRoom.Use;

import java.util.ArrayList;
import java.util.List;

/**
 * A timber watchtower on a stone foot: posts and rails with boarded panels between, a shuttered window to every storey and
 * face, and a railed lookout on brackets all round under a hipped roof, with an alarm bell.
 */
final class TimberTower extends CompactTower {
    /** Feet level of the lookout. */
    private final int lookout;
    private final String post;

    TimberTower(BuildingParams p) {
        super(p, levels(p.integer(Params.HEIGHT) - 4));
        lookout = h - 4;
        post = style.timberLog.replace("stripped_", "");
    }

    /** Storeys of four to six blocks, as even as they come, the taller below. */
    private static List<Integer> levels(int top) {
        int n = Math.max(1, (int) Math.round(top / 5.0));
        List<Integer> out = new ArrayList<>(List.of(0));
        for (int i = 0, y = 0; i < n; i++) out.add(y += top / n + (i < top % n ? 1 : 0));
        return List.copyOf(out);
    }

    @Override
    void raise() {
        foot();
        frame();
        for (int i = 0; i < floors.size() - 1; i++) windows(i);
        gallery();
        roof();
        for (int y = 0; y < 3; y++) m.clear(0, y, 0);
        for (int z = -1; z <= 1; z++) for (int y = 0; y < 3; y++) if (z != 0 || y == 2) stone(0, y, z, true);
        door();
        if (p.get(Params.ACCESS).ladder()) {
            climb();
            for (int y = 3; y < lookout; y++) log(w - 1, y, 1, "y");
        }
        ladderHead(lookout);
        if (!p.bool(Params.FURNISHINGS)) return;
        for (int i = 0; i < floors.size() - 1; i++) furnish(i, use(i, Use.LODGING, Use.STORE, Use.ARMOURY));
        bell();
    }

    private void log(int x, int y, int z, String axis) {
        m.set(x, y, z, post, "axis", axis);
    }

    private static String along(int face) {
        return face < 2 ? "z" : "x";
    }

    /** Three courses of stone to keep the timber off the ground. */
    private void foot() {
        for (int x = 0; x < w; x++) for (int z = z0; z <= z1; z++) {
            if (room(x, z)) m.set(x, -1, z, style.floorField.block(p.seed(), x, -1, z, 0));
            else for (int y = -1; y < 3; y++) stone(x, y, z, y == 2);
        }
        for (int f = 0; f < 4; f++) for (int i = -1; i <= w; i++) {
            int[] q = at(f, i, -1);
            m.set(q[0], -1, q[1], style.plinth.block(p.seed(), q[0], -1, q[1], 0));
            if (f == 0 && Math.abs(q[1]) <= 1) continue;
            boolean corner = i < 0 || i == w;
            m.stairs(q[0], 0, q[1], style.plinth.stairs(p.seed(), q[0], 0, q[1], 0), inward(f), false);
            if (corner && f < 2) m.set(q[0], 0, q[1], m.get(q[0], 0, q[1]).name, "facing", inward(f), "half", "bottom", "shape", turn(f, i < 0));
        }
    }

    /** The shape of a stair at an outer corner of a west or east face, rising inward: the first end of the face is the north one. */
    private static String turn(int face, boolean north) {
        return (face == 0) == north ? "outer_right" : "outer_left";
    }

    /** Whether a post stands here along a face: at the corners and to either side of the middle. */
    private boolean post(int i) {
        return i == 0 || i == w - 1 || !middle(i) && (middle(i - 1) || middle(i + 1));
    }

    private void frame() {
        for (int f = 0; f < 4; f++) for (int i = 0; i < w; i++) {
            int[] q = at(f, i, 0);
            for (int y = 3; y < lookout; y++) {
                boolean rail = y == 3 && lookout > 5 || floors.contains(y + 1);
                if (i == 0 || i == w - 1 || post(i) && !rail) log(q[0], y, q[1], "y");
                else if (rail) log(q[0], y, q[1], along(f));
                else m.set(q[0], y, q[1], style.timber);
            }
        }
        for (int i = 1; i < floors.size(); i++) boards(floors.get(i));
    }

    /** An opening in the middle of each face, a shutter folded back to either side. The door's storey has one only if it is tall. */
    private void windows(int i) {
        int gap = floors.get(i + 1) - floors.get(i), from = floors.get(i) + 1, high = gap > 4 ? 2 : 1;
        if (i == 0) {
            if (gap < 6) return;
            from = 4;
            high = gap - 5;
        }
        for (int f = 0; f < 4; f++) for (int k = 1; k < w - 1; k++) for (int y = from; y < from + high; y++) {
            int[] q = at(f, k, 0), o = at(f, k, -1);
            if (middle(k)) m.clear(q[0], y, q[1]);
            else if (post(k)) m.set(o[0], y, o[1], style.timberTrapdoor, "facing", outward(f), "open", "true", "half", "bottom");
        }
    }

    /** The lookout's deck runs out a block past the walls on brackets, with a boarded rail at its edge. */
    private void gallery() {
        for (int f = 0; f < 4; f++) for (int i = -1; i <= w; i++) {
            int[] q = at(f, i, -1);
            boolean corner = i < 0 || i == w;
            m.set(q[0], lookout - 1, q[1], style.timber);
            if (!corner || f < 2) m.set(q[0], lookout, q[1], style.timberTrapdoor, "facing", inward(f), "open", "true", "half", "bottom");
            if (!corner && post(i)) m.stairs(q[0], lookout - 2, q[1], style.timberStairs, inward(f), true);
            if (corner) continue;
            // The posts go on up to the plate that carries the roof, with a brace to either side of each.
            int[] in = at(f, i, 0);
            log(in[0], h, in[1], i == 0 || i == w - 1 ? "y" : along(f));
            if (i == 0 || i == w - 1) for (int y = lookout; y < h; y++) log(in[0], y, in[1], "y");
            else if (i == 1 || i == w - 2) m.stairs(in[0], h - 1, in[1], style.timberStairs, sideways(f, i == 1 ? -1 : 1), true);
        }
    }

    /** A hipped roof with its eaves over the rail, closed at the top by a knob. */
    private void roof() {
        for (int k = 0; -1 + k <= w - k; k++) {
            int lo = -1 + k, hi = w - k, y = h + k;
            if (lo == hi) {
                int[] q = at(0, lo, lo);
                m.set(q[0], y, q[1], style.ridge.block(p.seed(), q[0], y, q[1], 0));
                m.set(q[0], y + 1, q[1], style.ridge.wall(p.seed(), q[0], y + 1, q[1], 0));
                return;
            }
            for (int f = 0; f < 4; f++) for (int i = lo; i <= hi; i++) {
                int[] q = at(f, i, lo);
                boolean corner = i == lo || i == hi;
                String tile = style.roof.stairs(p.seed(), q[0], y, q[1], 0);
                if (!corner) m.stairs(q[0], y, q[1], tile, inward(f), false);
                else if (f < 2) m.set(q[0], y, q[1], tile, "facing", inward(f), "half", "bottom", "shape", turn(f, i == lo));
            }
        }
    }

    /** The bell hangs from a beam across the lookout, a lamp to either side of it; shot and a seat stand by the posts. */
    private void bell() {
        int z = (int) Math.floor(cz), x = (int) Math.floor(cx);
        for (int a = 0; a < w; a++) log(a, h, z, "x");
        m.set(x, h - 1, z, "minecraft:bell", "attachment", "ceiling", "facing", "north");
        for (int a : new int[]{2, w - 3}) if (a != x) m.set(a, h - 1, z, "minecraft:lantern", "hanging", "true");
        m.set(1, lookout, z0 + 1, "minecraft:barrel", "facing", "up");
        m.set(1, lookout, z1 - 1, style.timberStairs, "facing", "west", "half", "bottom");
        m.set(w - 2, lookout, z0 + 1, style.lining);
        m.slab(w - 2, lookout + 1, z0 + 1, style.timberSlab, false);
    }
}
