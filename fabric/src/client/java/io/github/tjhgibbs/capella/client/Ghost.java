package io.github.tjhgibbs.capella.client;

import io.github.tjhgibbs.capella.core.compose.Composer;
import io.github.tjhgibbs.capella.core.compose.Piece;
import io.github.tjhgibbs.capella.core.compose.StateIds;
import io.github.tjhgibbs.capella.core.preview.BlockColors;
import io.github.tjhgibbs.capella.core.voxel.BlockVolume;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * A see-through stand-in for a building while it is being placed or moved: its outer faces at a coarse grain in
 * its own colours, merged into few enough rectangles to draw every frame. Worked out off-thread and kept.
 */
final class Ghost {
    /** Coarse cells along the longest side. */
    private static final int GRAIN = 40;

    private record Quad(float[] at, int axis, boolean positive, int colour) {
    }

    /** Relative to the placement point. */
    final List<Quad> quads = new ArrayList<>();
    final Composer.Shape shape;
    /** From the placement point to the middle of the footprint, and the footprint's box. */
    final int cx, cz, x0, y0, z0, x1, y1, z1;
    /** A scattering of the columns that stand on the ground, as x, z pairs. */
    final int[] feet;

    private static final Map<String, CompletableFuture<Ghost>> CACHE = new LinkedHashMap<>(16, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, CompletableFuture<Ghost>> e) {
            return size() > 16;
        }
    };

    /** The ghost, or null while it is still being worked out. */
    static Ghost of(String params, int turns) {
        CompletableFuture<Ghost> f = CACHE.computeIfAbsent(turns + "|" + params, k -> CompletableFuture.supplyAsync(() -> new Ghost(Composer.shape(params, turns))));
        return f.isDone() && !f.isCompletedExceptionally() ? f.join() : null;
    }

    /** The same with its doors as they have been changed; without the changes until that has been worked out. */
    static Ghost of(Piece p) {
        if (p.doors.isEmpty()) return of(p.params, p.turns);
        CompletableFuture<Ghost> f = CACHE.computeIfAbsent(p.look(), k -> {
            Piece mine = p.copy();
            return CompletableFuture.supplyAsync(() -> new Ghost(Composer.shape(mine)));
        });
        return f.isDone() && !f.isCompletedExceptionally() ? f.join() : of(p.params, p.turns);
    }

    private Ghost(Composer.Shape shape) {
        this.shape = shape;
        BlockVolume v = shape.volume();
        x0 = -v.originX;
        y0 = -v.originY;
        z0 = -v.originZ;
        x1 = x0 + v.width;
        y1 = y0 + v.height;
        z1 = z0 + v.length;
        cx = x0 + v.width / 2;
        cz = z0 + v.length / 2;
        int f = Math.max(1, (int) Math.ceil(Math.max(v.width, Math.max(v.length, v.height)) / (double) GRAIN));
        int w = (v.width + f - 1) / f, h = (v.height + f - 1) / f, l = (v.length + f - 1) / f;
        int[] cells = new int[w * h * l];
        int[] colour = new int[v.palette().size()];
        for (int i = 1; i < colour.length; i++) {
            String s = v.palette().get(i);
            if (StateIds.isAir(s) || s.equals("minecraft:structure_void")) continue;
            int c = BlockColors.rgb(s);
            // Few enough shades that neighbours merge.
            colour[i] = 0xFF000000 | round(c >> 16) << 16 | round(c >> 8) << 8 | round(c);
        }
        List<Integer> feet = new ArrayList<>();
        for (int y = 0; y < v.height; y++) for (int z = 0; z < v.length; z++) for (int x = 0; x < v.width; x++) {
            int c = colour[v.idAt(x, y, z)];
            if (c == 0) continue;
            cells[(y / f * l + z / f) * w + x / f] = c;
            if (y == v.originY - 1 && x % 4 == 0 && z % 4 == 0) {
                feet.add(x + x0);
                feet.add(z + z0);
            }
        }
        this.feet = feet.stream().mapToInt(i -> i).toArray();
        boolean[] outside = outside(cells, w, h, l);
        int[] size = {w, h, l};
        for (int axis = 0; axis < 3; axis++) for (int side = 0; side < 2; side++) {
            int u = axis == 0 ? 2 : 0, t = axis == 1 ? 2 : 1;
            int[] mask = new int[size[u] * size[t]];
            int[] p = new int[3];
            for (int layer = 0; layer < size[axis]; layer++) {
                for (int b = 0; b < size[t]; b++) for (int a = 0; a < size[u]; a++) {
                    p[axis] = layer;
                    p[u] = a;
                    p[t] = b;
                    int here = cells[(p[1] * l + p[2]) * w + p[0]];
                    p[axis] += side == 1 ? 1 : -1;
                    boolean open = p[axis] < 0 || p[axis] >= size[axis] || outside[(p[1] * l + p[2]) * w + p[0]];
                    mask[b * size[u] + a] = open ? here : 0;
                }
                merge(mask, size[u], size[t], axis, u, t, layer + side, side == 1, f);
            }
        }
    }

    /** Open cells the sky can reach: only the faces on them are drawn, so no rooms show through the walls. */
    private static boolean[] outside(int[] cells, int w, int h, int l) {
        boolean[] seen = new boolean[cells.length];
        int[] queue = new int[cells.length];
        int n = 0;
        for (int y = 0; y < h; y++) for (int z = 0; z < l; z++) for (int x = 0; x < w; x++) {
            int i = (y * l + z) * w + x;
            if ((x == 0 || z == 0 || x == w - 1 || z == l - 1 || y == h - 1) && cells[i] == 0) {
                seen[i] = true;
                queue[n++] = i;
            }
        }
        for (int at = 0; at < n; at++) {
            int i = queue[at], x = i % w, z = i / w % l, y = i / w / l;
            for (int d = 0; d < 6; d++) {
                int nx = x + (d == 0 ? 1 : d == 1 ? -1 : 0), ny = y + (d == 2 ? 1 : d == 3 ? -1 : 0), nz = z + (d == 4 ? 1 : d == 5 ? -1 : 0);
                if (nx < 0 || ny < 0 || nz < 0 || nx >= w || ny >= h || nz >= l) continue;
                int j = (ny * l + nz) * w + nx;
                if (seen[j] || cells[j] != 0) continue;
                seen[j] = true;
                queue[n++] = j;
            }
        }
        return seen;
    }

    private static int round(int c) {
        return Math.min(255, ((c & 255) + 20) / 40 * 40);
    }

    private void merge(int[] mask, int w, int h, int axis, int u, int t, int layer, boolean positive, int f) {
        for (int b = 0; b < h; b++) for (int a = 0; a < w; a++) {
            int c = mask[b * w + a];
            if (c == 0) continue;
            int aw = 1, bh = 1;
            while (a + aw < w && mask[b * w + a + aw] == c) aw++;
            grow:
            while (b + bh < h) {
                for (int k = 0; k < aw; k++) if (mask[(b + bh) * w + a + k] != c) break grow;
                bh++;
            }
            for (int y = 0; y < bh; y++) for (int x = 0; x < aw; x++) mask[(b + y) * w + a + x] = 0;
            float[] at = new float[12];
            for (int k = 0; k < 4; k++) {
                float[] q = new float[3];
                q[axis] = layer * f;
                q[u] = (a + (k == 1 || k == 2 ? aw : 0)) * f;
                q[t] = (b + (k >= 2 ? bh : 0)) * f;
                at[k * 3] = q[0] + x0;
                at[k * 3 + 1] = q[1] + y0;
                at[k * 3 + 2] = q[2] + z0;
            }
            // Lit from above, as the preview is.
            double lit = axis == 1 ? positive ? 1.15 : 0.6 : axis == 0 ? 0.85 : 1;
            int shade = shade(c >> 16, lit) << 16 | shade(c >> 8, lit) << 8 | shade(c, lit);
            quads.add(new Quad(at, axis, positive, shade));
        }
    }

    private static int shade(int c, double by) {
        return Math.min(255, (int) ((c & 255) * by) + 24);
    }

    /** Draws it with the placement point at a block, tinted toward {@code tint}. */
    void draw(int x, int y, int z, Vec3 eye, int tint) {
        AABB all = new AABB(x + x0, y + y0, z + z0, x + x1, y + y1, z + z1);
        if (all.inflate(1).contains(eye)) {
            // From inside it would be a wall across the view.
            Gizmos.cuboid(all, GizmoStyle.stroke(0xFF000000 | tint, 3));
            return;
        }
        for (Quad q : quads) {
            float plane = q.at[q.axis] + (q.axis == 0 ? x : q.axis == 1 ? y : z);
            double from = q.axis == 0 ? eye.x : q.axis == 1 ? eye.y : eye.z;
            if (from > plane != q.positive) continue;
            int c = 0xE6000000 | mix(q.colour >> 16, tint >> 16) << 16 | mix(q.colour >> 8, tint >> 8) << 8 | mix(q.colour, tint);
            Gizmos.rect(corner(q, 0, x, y, z), corner(q, 1, x, y, z), corner(q, 2, x, y, z), corner(q, 3, x, y, z), GizmoStyle.fill(c));
        }
    }

    private static int mix(int a, int b) {
        return ((a & 255) * 3 + (b & 255)) / 4;
    }

    private static Vec3 corner(Quad q, int k, int x, int y, int z) {
        return new Vec3(q.at[k * 3] + x, q.at[k * 3 + 1] + y, q.at[k * 3 + 2] + z);
    }
}
