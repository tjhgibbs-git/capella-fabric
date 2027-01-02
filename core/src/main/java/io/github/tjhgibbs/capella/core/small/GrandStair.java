package io.github.tjhgibbs.capella.core.small;

import java.util.Set;

/**
 * A stair of state in the middle of an entrance hall: one broad flight to a landing across the far end, and two back from it
 * along the sides to the gallery. There is a way through under the landing.
 */
final class GrandStair {
    private final Masses b;
    private final Mason m;
    private final Set<Long> keep;

    GrandStair(Masses b, Set<Long> keep) {
        this.b = b;
        m = b.m;
        this.keep = keep;
    }

    /** In a hall open up to the gallery at {@code deck}. Left out where it will not go. */
    void build(GabledKeepRooms.Rect r, int y, int deck) {
        int rise = deck - y, first = Math.max(4, rise / 2), second = rise - first, broad = r.l() >= 15 ? 2 : 1, side = r.l() >= 13 ? 3 : 2, back = 3;
        // The stair stands at the far end; the near end of a long hall stays open.
        int land = r.x1() - back + 1;
        if (land - first - 3 < r.x0() || land - second - 1 < r.x0() || 2 * (side + 1) + 2 * broad + 1 > r.l() || first > 9) return;
        int cz = r.cz();
        for (int i = 0; i < first; i++) for (int c = -broad - 1; c <= broad + 1; c++) {
            int x = land - first + i, z = cz + c;
            if (Math.abs(c) > broad) {
                for (int h = 0; h <= i; h++) b.set(b.calm, x, y + h, z);
                b.trimWall(x, y + i + 1, z);
                continue;
            }
            for (int h = 0; h < i; h++) b.set(b.calm, x, y + h, z);
            b.stairs(b.s.trim, x, y + i, z, "east", false);
        }
        for (int c = -1; c <= 1; c += 2) {
            b.trim(land - first - 1, y, cz + c * (broad + 1));
            b.trim(land - first - 1, y + 1, cz + c * (broad + 1));
            m.set(land - first - 1, y + 2, cz + c * (broad + 1), "minecraft:lantern", "hanging", "false");
        }
        // The landing, on an arched passage from side to side.
        for (int x = land; x <= r.x1(); x++) for (int z = r.z0(); z <= r.z1(); z++) {
            b.floorTile(x, y + first - 1, z, true);
            int c = Math.abs(z - cz);
            boolean wall = x == land && c > broad + 1 && (c - broad) % 4 == 0;
            if (x == land && c <= broad + 1 || wall) for (int h = 0; h < first - 1; h++) b.set(b.calm, x, y + h, z);
            if (x == land && c > broad && c < r.l() / 2 - side + 1) b.trimWall(x, y + first, z);
        }
        for (int i = 0; i < second; i++) for (int w = 0; w < side; w++) for (int c = -1; c <= 1; c += 2) {
            int x = land - 1 - i, z = c < 0 ? r.z0() + w : r.z1() - w, h = y + first + i;
            b.stairs(b.s.trim, x, h, z, "west", false);
            b.stairs(b.s.trim, x, h - 1, z, "east", true);
            if (w == side - 1) {
                b.trimWall(x, h + 1, z);
                if (i % 4 == 1) for (int k = y; k < h - 1; k++) b.trimWall(x, k, z);
            }
            for (int k = 1; k <= 3; k++) if (w < side - 1) m.clear(x, h + k, z);
        }
        // The head of each, and the way off it through the arcade.
        int head = land - 1 - second;
        for (int x = Math.max(r.x0(), head - 2); x <= head; x++) for (int w = -3; w < side; w++) for (int c = -1; c <= 1; c += 2) {
            int z = c < 0 ? r.z0() + w : r.z1() - w;
            if (w >= 0) {
                b.floorTile(x, deck - 1, z, true);
                if (w == side - 1 || x == Math.max(r.x0(), head - 2)) b.trimWall(x, deck, z);
            } else if (m.is(x, deck, z, b.s.trim.wall(b.seed, x, deck, z, 0)) && w == -2) m.clear(x, deck, z);
            for (int k = 0; k < 3; k++) keep.add(Masses.key(x, deck + k, z));
        }
        for (int x = r.x0(); x <= r.x1(); x++) for (int z = r.z0(); z <= r.z1(); z++) for (int h = 0; h < 3; h++) {
            boolean axis = Math.abs(z - cz) <= broad + 2;
            if (axis || x >= land - second - 1) keep.add(Masses.key(x, y + h, z));
        }
    }
}
