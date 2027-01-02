package io.github.tjhgibbs.capella.core.small;

import io.github.tjhgibbs.capella.core.params.BuildingParams;
import io.github.tjhgibbs.capella.core.params.Params;
import io.github.tjhgibbs.capella.core.small.TowerRoom.Use;

import java.util.ArrayList;
import java.util.List;

/**
 * A stone sentry tower: a slim shaft between clasping buttresses, one loop to a storey and face, a corbelled parapet with
 * slots under it, and a fire basket on the deck.
 */
final class SentryTower extends CompactTower {
    SentryTower(BuildingParams p) {
        super(p, levels(p.integer(Params.HEIGHT)));
    }

    /** A storey every five blocks. What is left below the deck goes to the topmost if it would be too low to stand up in. */
    private static List<Integer> levels(int h) {
        List<Integer> out = new ArrayList<>(List.of(0));
        for (int y = 5; h - y >= 4; y += 5) out.add(y);
        out.add(h);
        return List.copyOf(out);
    }

    @Override
    void raise() {
        shell();
        buttresses();
        crown();
        for (int i = 0; i < floors.size() - 1; i++) loops(i);
        entrance();
        if (p.get(Params.ACCESS).ladder()) climb();
        ladderHead(h);
        if (!p.bool(Params.FURNISHINGS)) return;
        for (int i = 0; i < floors.size() - 1; i++) furnish(i, use(i, Use.STORE, Use.LODGING, Use.ARMOURY));
        brazier();
        furnish(floors.size() - 1, Use.DECK);
    }

    private void shell() {
        for (int x = 0; x < w; x++) for (int z = z0; z <= z1; z++) {
            boolean edge = !room(x, z);
            for (int y = -1; y < h; y++) {
                if (edge && y < 2) foot(x, y, z);
                else if (edge) stone(x, y, z, y == h - 1);
            }
            if (edge) continue;
            m.set(x, -1, z, style.floorField.block(p.seed(), x, -1, z, 0));
            m.set(x, h - 1, z, style.floorField.block(p.seed(), x, h - 1, z, 0));
        }
        for (int i = 1; i < floors.size() - 1; i++) boards(floors.get(i));
    }

    private void foot(int x, int y, int z) {
        m.set(x, y, z, style.plinth.block(p.seed(), x, y, z, 0));
    }

    /** Buttresses that clasp the corners from the ground to the corbels, and between them a sloped foot and one string course. */
    private void buttresses() {
        for (int f = 0; f < 4; f++) for (int i = 0; i < w; i++) {
            int[] q = at(f, i, -1);
            foot(q[0], -1, q[1]);
            if (i < 2 || i > w - 3) {
                for (int y = 0; y < h - 2; y++) {
                    if (y < 2) foot(q[0], y, q[1]);
                    else stone(q[0], y, q[1], Math.floorMod(y, 4) < 2);
                }
                continue;
            }
            m.stairs(q[0], 0, q[1], style.plinth.stairs(p.seed(), q[0], 0, q[1], 0), inward(f), false);
            if (h > 11) trimSlab(q[0], 4, q[1], true);
        }
    }

    /** Crown positions 0..w+1 along a face, mirrored from both corners so that every corner carries a full merlon. */
    private boolean crenel(int along) {
        return Math.min(along, w + 1 - along) % 3 == 2;
    }

    private void crown() {
        for (int f = 0; f < 4; f++) for (int i = 0; i < w; i++) {
            if (crenel(i + 1)) continue;
            int[] q = at(f, i, -1);
            if (i > 1 && i < w - 2) trimStairs(q[0], h - 3, q[1], inward(f), true);
            stone(q[0], h - 2, q[1], true);
        }
        for (int x = -1; x <= w; x++) for (int z = z0 - 1; z <= z1 + 1; z++) {
            boolean ends = x == -1 || x == w, sides = z == z0 - 1 || z == z1 + 1;
            if (!ends && !sides) continue;
            stone(x, h - 1, z, true);
            stone(x, h, z, false);
            if (ends && sides) {
                // The corners stand a block higher and carry the lamps.
                trimStairs(x, h - 3, z, x < 0 ? "east" : "west", true);
                stone(x, h - 2, z, true);
                stone(x, h + 1, z, false);
                stone(x, h + 2, z, true);
                m.set(x, h + 3, z, "minecraft:lantern", "hanging", "false");
            } else if (!crenel(ends ? z - (z0 - 1) : x + 1)) {
                stone(x, h + 1, z, false);
                trimSlab(x, h + 2, z, false);
            }
        }
    }

    /** One slit in the middle of each face, from the floor up so that one can lie and shoot down it. The door's storey stays shut. */
    private void loops(int i) {
        int feet = floors.get(i), gap = floors.get(i + 1) - feet;
        if (i == 0) {
            if (gap < 7) return;
            feet = gap - 4;
        }
        for (int f = 0; f < 4; f++) for (int k = 0; k < w; k++) {
            int[] q = at(f, k, 0);
            if (!middle(k)) continue;
            stone(q[0], feet - 1, q[1], true);
            stone(q[0], feet + 2, q[1], true);
            for (int y = feet; y < feet + 2; y++) m.clear(q[0], y, q[1]);
        }
    }

    /** A door in a dressed frame under a pointed arch a block proud of the wall. */
    private void entrance() {
        for (int z = -1; z <= 1; z++) for (int y = 0; y <= 3; y++) stone(0, y, z, true);
        for (int z = -2; z <= 2; z++) for (int y = 0; y <= 3; y++) {
            if (Math.abs(z) == 2 || y == 3) stone(-1, y, z, true);
            else m.clear(-1, y, z);
        }
        for (int z = -1; z <= 1; z++) stone(-1, -1, z, true);
        trimStairs(-1, 2, -1, "north", true);
        trimStairs(-1, 2, 1, "south", true);
        door();
    }
}
