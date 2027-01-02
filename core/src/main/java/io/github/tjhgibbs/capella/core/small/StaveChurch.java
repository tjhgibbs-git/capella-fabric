package io.github.tjhgibbs.capella.core.small;

import io.github.tjhgibbs.capella.core.params.BuildingParams;
import io.github.tjhgibbs.capella.core.params.Params;
import io.github.tjhgibbs.capella.core.small.SmallChurch.Face;

import java.util.ArrayList;
import java.util.List;

/**
 * A Norse stave church: tarred timber on a low stone sill, its steep roofs stacked one on another. An open gallery runs
 * right round the foot; over it stand the aisles, then the raised nave with dragons on its gables, then a turret in two
 * stages and a spirelet. Inside it is one tall dim room in a ring of staves, with a second gallery round it above the aisles.
 *
 * <p>The plan is a nave, a chancel and an apse, each narrower than the last, and everything outside is set out by distance
 * from that plan ({@link #out}): the gallery is {@code g} wide, its posts stand at {@code g + 1}, its eaves hang at
 * {@code g + 2}. The upper gallery's floor is at 6, the aisle eaves at {@code a1}, the raised nave's at {@code h}.
 */
final class StaveChurch extends ChurchKit {
    private static final int UP = 6;

    private final int hv, g, w, ni, cw, aw, xw, xn, xc, xe, x0, x1, a1, h, cx, ridge, stairSide;
    private final int[] rowX, rowZ;
    private final String plank, log, stairs, slab, fence, tile, tileStairs, tileSlab;
    private final boolean ownRoof;

    StaveChurch(BuildingParams p) {
        super(p);
        hv = (odd(size(Params.WIDTH)) - 1) / 2;
        int length = size(Params.LENGTH);
        h = size(Params.HEIGHT);
        g = hv < 10 ? 1 : 2;
        w = hv - g - 1;
        ni = w - 3;
        cw = Math.min(w - 2, 5);
        aw = Math.max(2, cw - 2);
        xw = g + 1;
        xe = length - 1 - g - 1;
        xc = xe - 3;
        xn = xc - 5 - Math.max(0, length - 26) / 4;
        x0 = xw + 3;
        x1 = xn - 3;
        a1 = Math.max(8, Math.min(10, h - 8));
        cx = (x0 + x1) / 2;
        ridge = nave(0);
        stairSide = roll("stair") < 0.5 ? -1 : 1;
        rowX = row(x0, x1);
        int q = ni < 4 ? ni : ni < 7 ? 2 : 3;
        rowZ = q == ni ? new int[]{-ni, ni} : new int[]{-ni, -q, q, ni};
        String wood = "minecraft:" + p.get(Params.SHIP_TIMBER).name().toLowerCase(java.util.Locale.ROOT);
        // Tarred: dark shingles over walls a shade browner. The other timbers keep to one wood under a darker roof.
        String walls = p.get(Params.SHIP_TIMBER) == Params.ShipTimber.DARK_OAK ? "minecraft:spruce" : wood;
        String over = p.get(Params.SHIP_TIMBER) == Params.ShipTimber.OAK ? "minecraft:spruce" : "minecraft:dark_oak";
        plank = walls + "_planks";
        stairs = walls + "_stairs";
        slab = walls + "_slab";
        fence = over + "_fence";
        log = over + "_log";
        tile = over + "_planks";
        tileStairs = over + "_stairs";
        tileSlab = over + "_slab";
        ownRoof = p.get(Params.ROOFING) == Params.Roofing.MATCH;
    }

    /** Places about four apart from {@code a} to {@code b}, both ends in. */
    private static int[] row(int a, int b) {
        int n = Math.max(1, (int) Math.round((b - a) / 4.0));
        int[] at = new int[n + 1];
        for (int i = 0; i <= n; i++) at[i] = a + Math.round(i * (b - a) / (float) n);
        return at;
    }

    private static boolean in(int[] row, int v) {
        for (int r : row) if (r == v) return true;
        return false;
    }

    // ---- setting out --------------------------------------------------------------------------

    private static int rect(int x, int z, int a, int b, int half) {
        return Math.max(Math.max(a - x, x - b), Math.abs(z) - half);
    }

    /** Distance outside the plan: 0 is the wall itself, less is indoors. */
    private int out(int x, int z) {
        return Math.min(rect(x, z, xw, xn, w), Math.min(rect(x, z, xn, xc, cw), rect(x, z, xc, xe, aw)));
    }

    /** Heights of the roofs' upper surfaces: the lean-to round the foot, the aisles, the chancel, the apse and the nave. */
    private int foot(int d) {
        return 4 + g + 2 - d;
    }

    private int aisle(int in) {
        return a1 + (int) Math.floor(in * 1.34);
    }

    private int chancel(int a) {
        return a1 + (int) Math.floor((cw + 1 - a) * 1.5);
    }

    private int apse(int d) {
        return a1 + (int) Math.floor(d * 1.7);
    }

    private int nave(int a) {
        return h + (int) Math.floor((ni + 1 - a) * 1.7);
    }

    // ---- timber -------------------------------------------------------------------------------

    private void plank(int x, int y, int z) {
        m.set(x, y, z, plank);
    }

    private void log(int x, int y, int z) {
        m.set(x, y, z, log, "axis", "y");
    }

    private void rail(int x, int y, int z, boolean alongX) {
        m.set(x, y, z, log, "axis", alongX ? "x" : "z");
    }

    private void shingle(int x, int y, int z) {
        if (ownRoof) m.set(x, y, z, tile);
        else roof(x, y, z);
    }

    private void shingles(int x, int y, int z, String facing, boolean top) {
        if (ownRoof) m.stairs(x, y, z, tileStairs, facing, top);
        else roofStairs(x, y, z, facing, top);
    }

    /** One column of roof: a stair at {@code y} on enough shingle to close the step down to {@code below}, boarded under. */
    private void slope(int x, int y, int z, int below, String up) {
        for (int k = Math.min(below, y - 1); k < y; k++) shingle(x, k, z);
        shingles(x, y, z, up, false);
    }

    @Override
    void build() {
        floors();
        walls();
        lean();
        aisles();
        east();
        nave();
        turret();
        gallery();
        doors();
        loft();
        if (furnished) furnish();
        lights();
        doorstep(-3, -1, -1, 1);
        plinth();
        places();
    }

    private void places() {
        place("nave", cx, 0, 1);
        place("chancel", xn + 2, 0, 0);
        place("outer gallery", cx, 0, w + g);
        place("outer gallery", cx, 0, -w - g);
        place("behind the apse", xe + 1, 0, 0);
        place("upper gallery", xw + 1, UP, 0);
        place("upper gallery", x1, UP, stairSide * (ni + 1));
        place("upper gallery", x1, UP, -stairSide * (ni + 1));
        place("upper gallery", xn - 1, UP, 2);
    }

    // ---- shell --------------------------------------------------------------------------------

    private void floors() {
        for (int x = xw - g - 1; x <= xe + g + 1; x++) for (int z = -hv; z <= hv; z++) {
            int d = out(x, z);
            if (d > g + 1) continue;
            base(x, -2, z);
            if (d == 0 || d == g + 1) base(x, -1, z);
            else if (d > 0) m.set(x, -1, z, plank);
            else if (Math.abs(z) <= 1 && x < xc) m.set(x, -1, z, tile);
            else m.set(x, -1, z, st.timber.equals(plank) || Math.floorMod(x, 3) != 0 ? plank : tile);
        }
    }

    /** Whether a wall cell carries a stave: every fourth along, and at every corner. */
    private boolean stave(int x, int z) {
        int free = 0;
        for (int[] d : SIDES) if (out(x + d[0], z + d[1]) == 1) free++;
        boolean alongX = out(x, z - 1) != out(x, z + 1) && out(x, z - 1) != 0;
        if (free == 2 || (Math.abs(z) == w && (x == xw || x == xn))) return true;
        return alongX ? in(rowX, x) || x > xn && Math.floorMod(xc - x, 3) == 0 : Math.abs(z) == ni || Math.abs(z) == 2;
    }

    private void walls() {
        for (int x = xw; x <= xe; x++) for (int z = -w; z <= w; z++) {
            int d = out(x, z);
            if (d > 0) continue;
            if (d < 0) {
                for (int y = 0; y < a1; y++) m.clear(x, y, z);
                continue;
            }
            boolean stave = stave(x, z);
            for (int y = 0; y < a1; y++) {
                if (y == 0) base(x, y, z);
                else if (stave) log(x, y, z);
                else plank(x, y, z);
            }
            if (!stave) rail(x, a1 - 1, z, out(x, z + 1) != 0 || out(x, z - 1) != 0);
        }
        // The wall between the nave and the chancel, with a broad arch below and an opening from the upper gallery.
        for (int z = -cw + 1; z < cw; z++) {
            int top = chancel(Math.abs(z));
            for (int y = 0; y < top; y++) {
                boolean arch = Math.abs(z) <= 2 && y <= (Math.abs(z) == 2 ? 3 : 4), above = Math.abs(z) <= 1 && y >= UP && y <= UP + 1;
                if (arch) m.clear(xn, y, z);
                else if (above) {
                    if (y == UP) m.set(xn, y, z, fence);
                    else m.clear(xn, y, z);
                } else if (Math.abs(z) == 3 && y < 6) log(xn, y, z);
                else plank(xn, y, z);
            }
            m.set(xn, -1, z, tile);
        }
        for (int s : new int[]{-1, 1}) m.stairs(xn, 3, 2 * s, tileStairs, Mason.dir(0, s), true);
        // Slits low down, and a few panes by the upper gallery.
        for (int s : new int[]{-1, 1}) for (int i = 0; i + 1 < rowX.length; i++) {
            int x = (rowX[i] + rowX[i + 1]) / 2;
            m.set(x, 2, s * w, pane(false, 0, 2));
            if (a1 > UP + 2) m.set(x, UP + 1, s * w, pane(false, 0, 7));
        }
        for (int s : new int[]{-1, 1}) {
            for (int x = xc - 1; x > xn + 1; x -= 3) for (int y = 2; y <= 3; y++) m.set(x - 1, y, s * cw, pane(true, 0, y));
        }
        for (int y = 2; y <= 4; y++) m.set(xe, y, 0, pane(true, 0, y));
    }

    /** The gallery round the foot: posts on a sill, a boarded breastwork, round-headed openings and a shingled lean-to. */
    private void lean() {
        for (int x = xw - g - 3; x <= xe + g + 3; x++) for (int z = -hv - 2; z <= hv + 2; z++) {
            int d = out(x, z);
            if (d < 1 || d > g + 2) continue;
            int[] in = inward(x, z);
            String up = Mason.dir(in[0], in[1]);
            if (d <= g + 1) for (int y = 0; y < foot(d); y++) m.clear(x, y, z);
            if (d <= g + 1) shingle(x, foot(d) - 1, z);
            shingles(x, foot(d), z, up, false);
            if (d != g + 1) continue;
            boolean post = post(x, z);
            if (post) for (int y = 0; y < 5; y++) log(x, y, z);
            else {
                plank(x, 0, z);
                rail(x, 4, z, in[0] == 0);
                for (int[] s : in[0] == 0 ? new int[][]{{1, 0}, {-1, 0}} : new int[][]{{0, 1}, {0, -1}})
                    if (out(x + s[0], z + s[1]) == g + 1 && post(x + s[0], z + s[1])) m.stairs(x, 3, z, tileStairs, Mason.dir(s[0], s[1]), true);
            }
        }
    }

    /** The way in from a cell outside the plan, across the nearest wall. */
    private int[] inward(int x, int z) {
        int d = out(x, z);
        for (int[] s : new int[][]{{0, z > 0 ? -1 : 1}, {x > cx ? -1 : 1, 0}}) if (out(x + s[0], z + s[1]) < d) return s;
        return new int[]{x > cx ? -1 : 1, z > 0 ? -1 : 1, 0}[0] != 0 && Math.abs(z) <= aw ? new int[]{x > cx ? -1 : 1, 0} : new int[]{0, z > 0 ? -1 : 1};
    }

    private boolean post(int x, int z) {
        int k = g + 1, corners = 0;
        for (int[] s : SIDES) if (out(x + s[0], z + s[1]) == g + 2) corners++;
        if (corners == 2) return true;
        boolean alongX = out(x, z - 1) > k || out(x, z + 1) > k;
        if (alongX) return x <= xn + k ? Math.floorMod(x - cx, 4) == 2 : Math.floorMod(xe + k - x, 4) == 0;
        return Math.abs(z) % 4 == 2 && Math.abs(z) < hv - 1;
    }

    /** The aisle roofs, against the raised nave on every side. */
    private void aisles() {
        for (int x = xw - 1; x <= xn + 1; x++) for (int z = -w - 1; z <= w + 1; z++) {
            int d = rect(x, z, xw, xn, w), in = 1 - d;
            if (rect(x, z, x0, x1, ni) <= 0) continue;
            int byX = Math.min(x - xw, xn - x), byZ = w - Math.abs(z);
            String up = byZ <= byX ? Mason.dir(0, -z) : x < cx ? "east" : "west";
            int y = aisle(in);
            if (in == 0) shingles(x, y, z, up, false);
            else slope(x, y, z, aisle(in - 1), up);
            if (in > 1) m.set(x, Math.min(aisle(in - 1), y - 1) - 1, z, plank);
        }
    }

    /** The chancel's gabled roof and the apse's hipped one. */
    private void east() {
        for (int x = xn - 2; x <= xc + 1; x++) for (int z = -cw - 1; z <= cw + 1; z++) {
            int a = Math.abs(z), y = chancel(a);
            if (x <= xn + 1 && y <= aisle(1 - rect(x, z, xw, xn, w))) continue;
            // Never through the raised nave's own windows: the ridge stops below them.
            if (a == 0) {
                shingle(x, y - 1, z);
                shingle(x, y, z);
                m.slab(x, y + 1, z, ownRoof ? tileSlab : st.ridge.slab(seed, x, y, z, 0), false);
            } else if (a == cw + 1) shingles(x, y, z, Mason.dir(0, -z), false);
            else slope(x, y, z, chancel(a + 1), Mason.dir(0, -z));
            if (x == xc && a <= cw) for (int k = a1 - (a <= aw - 1 ? 1 : 0); k < Math.min(chancel(a + 1), y - 1); k++) plank(x, k, z);
        }
        for (int z = -cw + 1; z < cw; z++) for (int y = 0; y < a1; y++) {
            boolean open = Math.abs(z) < aw && y < (Math.abs(z) == aw - 1 ? 4 : 5);
            if (open) m.clear(xc, y, z);
            else if (Math.abs(z) == aw) log(xc, y, z);
            else plank(xc, y, z);
        }
        dragon(xc + 1, chancel(0), 0, 1, 0, false);
        for (int x = xc + 1; x <= xe + 1; x++) for (int z = -aw - 1; z <= aw + 1; z++) {
            int byZ = aw + 1 - Math.abs(z), byX = xe + 1 - x, d = Math.min(byX, byZ), y = apse(d);
            if (y >= chancel(Math.abs(z)) + 1 && x == xc + 1) continue;
            String up = byZ <= byX ? Mason.dir(0, -z) : "west";
            if (d == 0) shingles(x, y, z, up, false);
            else if (z == 0 && byX >= aw + 1) shingle(x, y - 1, z);
            else slope(x, y, z, apse(d - 1), up);
        }
    }

    /** The raised nave: planked walls on the staves, its steep gabled roof, and dragons at both ends of the ridge. */
    private void nave() {
        int low = aisle(4);
        for (int x = x0; x <= x1; x++) for (int z = -ni; z <= ni; z++) {
            if (rect(x, z, x0, x1, ni) != 0) continue;
            boolean stave = Math.abs(z) == ni ? in(rowX, x) : in(rowZ, z) && Math.abs(z) > 1;
            for (int y = UP + 4; y < h; y++) {
                if (stave) log(x, y, z);
                else plank(x, y, z);
            }
            // Below, a stave is a slim shaft on a block, with a capital under the gallery beam; the corners stay whole.
            if (stave) {
                boolean corner = Math.abs(z) == ni && (x == x0 || x == x1);
                for (int y = 0; y < UP + 4; y++) {
                    if (!corner && y > 0 && y < UP - 2) m.set(x, y, z, fence);
                    else log(x, y, z);
                }
            } else {
                rail(x, UP - 1, z, Math.abs(z) == ni);
                rail(x, UP + 3, z, Math.abs(z) == ni);
            }
            if (!stave) rail(x, h - 1, z, Math.abs(z) == ni);
            // A tall wall is girt halfway.
            if (!stave && h - low > 6) rail(x, (h + low) / 2, z, Math.abs(z) == ni);
        }
        // Small lights high up between the staves.
        int sill = Math.min(low + 1, h - 3);
        if (sill >= low) for (int y = sill; y <= h - 2; y++) {
            for (int s : new int[]{-1, 1}) for (int i = 0; i + 1 < rowX.length; i++) m.set((rowX[i] + rowX[i + 1]) / 2, y, s * ni, pane(false, 0, y));
        }
        for (int x = x0 - 1; x <= x1 + 1; x++) for (int z = -ni - 1; z <= ni + 1; z++) {
            int a = Math.abs(z), y = nave(a);
            String up = Mason.dir(0, -z);
            if (a == 0) {
                shingle(x, y - 2, z);
                shingle(x, y - 1, z);
                shingle(x, y, z);
                m.slab(x, y + 1, z, ownRoof ? tileSlab : st.ridge.slab(seed, x, y, z, 0), false);
            } else if (a == ni + 1) shingles(x, y, z, up, false);
            else slope(x, y, z, nave(a + 1), up);
            if ((x == x0 || x == x1) && a <= ni) for (int k = h; k < Math.min(nave(a + 1), y - 1); k++) {
                if (a % 3 == 0) log(x, k, z);
                else plank(x, k, z);
            }
        }
        // Three round lights in each gable.
        for (int x : new int[]{x0, x1}) {
            m.set(x, h + 4, 0, pane(true, 0, h + 4));
            m.set(x, h + 5, 0, pane(true, 0, h + 5));
            for (int z : new int[]{-2, 2}) m.set(x, h + 2, z, pane(true, 0, h + 2));
        }
        dragon(x0 - 1, ridge, 0, -1, 0, true);
        dragon(x1 + 1, ridge, 0, 1, 0, true);
        // Arched braces under the gallery and St Andrew's crosses over it, from stave to stave.
        for (int s : new int[]{-1, 1}) {
            for (int i = 0; i + 1 < rowX.length; i++) bay(rowX[i], rowX[i + 1], s * ni, true);
            for (int i = 0; i + 1 < rowZ.length; i++) bay(rowZ[i], rowZ[i + 1], s < 0 ? x0 : x1, false);
        }
        for (int s : new int[]{-1, 1}) for (int x : rowX) {
            // Hammer braces to the roof.
            m.stairs(x, h, s * (ni - 1), tileStairs, Mason.dir(0, s), true);
            rail(x, h, s * ni, false);
        }
    }

    /**
     * What fills the space between two staves: braces arching up to the gallery beam, and over it a St Andrew's cross, its
     * arms four carved knees and its middle a boss on a short post. The bays on the axis have only a rail, to keep the view to the altar.
     */
    private void bay(int a, int b, int at, boolean alongX) {
        boolean middle = !alongX && a < 0 && b > 0;
        for (int i = a + 1; i < b; i++) {
            int x = alongX ? i : at, z = alongX ? at : i;
            boolean first = i == a + 1, end = first || i == b - 1;
            String to = alongX ? (first ? "west" : "east") : first ? "north" : "south";
            if (end && b - a > 2) {
                m.stairs(x, UP - 2, z, tileStairs, to, true);
                m.stairs(x, UP + 2, z, tileStairs, to, true);
            }
            if (middle) m.set(x, UP, z, fence);
            else if (end && b - a > 2) m.stairs(x, UP, z, tileStairs, to, false);
            else if (b - a > 2 && !end) {
                m.set(x, UP, z, fence);
                if (b - a > 5 && i > a + 2 && i < b - 2) continue;
                rail(x, UP + 1, z, !alongX);
            } else m.set(x, UP, z, fence);
        }
    }

    /** A dragon's head rearing from the end of a ridge at {@code (x, y, z)}, looking out along {@code (dx, dz)}. */
    private void dragon(int x, int y, int z, int dx, int dz, boolean great) {
        String back = Mason.dir(-dx, -dz), on = Mason.dir(dx, dz);
        int a = x + dx, b = z + dz, c = a + dx, e = b + dz;
        if (!great) {
            // Only a beast's head on a short neck.
            m.stairs(a, y, b, tileStairs, back, true);
            m.stairs(x, y + 1, z, tileStairs, on, false);
            m.set(a, y + 1, b, tile);
            m.slab(c, y + 1, e, tileSlab, true);
            m.stairs(a, y + 2, b, tileStairs, back, false);
            return;
        }
        // A neck curving up and out, thin at the throat.
        m.stairs(a, y, b, tileStairs, back, true);
        m.set(x, y + 1, z, tile);
        m.stairs(x - dx, y + 1, z - dz, tileStairs, on, false);
        m.stairs(a, y + 1, b, tileStairs, back, true);
        m.stairs(x, y + 2, z, tileStairs, on, false);
        m.set(a, y + 2, b, tile);
        m.set(a, y + 3, b, tile);
        // The head: an open jaw, the snout, and a horn lying back.
        m.slab(c, y + 3, e, tileSlab, false);
        m.set(a, y + 4, b, tile);
        m.set(c, y + 4, e, tile);
        m.stairs(c + dx, y + 4, e + dz, tileStairs, back, true);
        m.stairs(a, y + 5, b, tileStairs, on, false);
        m.slab(c, y + 5, e, tileSlab, false);
        m.set(x, y + 4, z, fence);
    }

    /** The turret astride the ridge: two boarded stages under skirts of shingle, then the spirelet. */
    private void turret() {
        int y = ridge - 3, half = ni >= 4 ? 2 : 1;
        for (int stage = 0; half >= 1; stage++, half--) {
            int tall = stage == 0 ? 7 : 5;
            for (int k = y; k < y + tall; k++) for (int dx = -half; dx <= half; dx++) for (int dz = -half; dz <= half; dz++) {
                boolean ex = Math.abs(dx) == half, ez = Math.abs(dz) == half;
                int x = cx + dx;
                if (!ex && !ez) {
                    m.clear(x, k, dz);
                    continue;
                }
                if (ex && ez) log(x, k, dz);
                else if (k == y + tall - 1) rail(x, k, dz, ez);
                else if (k >= y + tall - 3) m.set(x, k, dz, k == y + tall - 3 ? slab : fence, k == y + tall - 3 ? new String[]{"type", "bottom"} : new String[0]);
                else plank(x, k, dz);
            }
            y += tall;
            // A skirt of roof in to the next stage.
            for (int r = half + 1; r >= half - 1 && r >= 1; r--) {
                int at = y + (int) Math.floor((half + 1 - r) * 1.6);
                for (int dx = -r; dx <= r; dx++) for (int dz = -r; dz <= r; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != r) continue;
                    String up = Math.abs(dx) >= Math.abs(dz) ? Mason.dir(-dx, 0) : Mason.dir(0, -dz);
                    if (r <= half) for (int k = y; k < at; k++) shingle(cx + dx, k, dz);
                    shingles(cx + dx, at, dz, up, false);
                }
            }
            // A little gable with a beast's head to each quarter.
            if (stage == 0 && half == 2) for (int[] d : SIDES) {
                int x = cx + d[0] * 3, z = d[1] * 3;
                m.set(x, y, z, tile);
                m.stairs(x, y + 1, z, tileStairs, Mason.dir(-d[0], -d[1]), false);
                m.stairs(cx + d[0] * 4, y, d[1] * 4, tileStairs, Mason.dir(-d[0], -d[1]), true);
                m.slab(cx + d[0] * 4, y + 1, d[1] * 4, tileSlab, false);
            }
            y += half == 1 ? 0 : 2;
            if (half > 1) for (int dx = -half; dx <= half; dx++) for (int dz = -half; dz <= half; dz++) m.set(cx + dx, y, dz, tile);
            if (half > 1) y += 1;
        }
        for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}, {1, 1}, {1, -1}, {-1, 1}, {-1, -1}}) shingle(cx + d[0], y, d[1]);
        // The spirelet.
        for (int k = 0; k < 4; k++) shingle(cx, y + k, 0);
        for (int[] d : SIDES) {
            shingle(cx + d[0], y + 1, d[1]);
            shingles(cx + d[0], y + 2, d[1], Mason.dir(-d[0], -d[1]), false);
        }
        shingle(cx, y + 4, 0);
        m.set(cx, y + 5, 0, fence);
        m.set(cx, y + 6, 0, fence);
        cross(cx, y + 7, 0, false);
    }

    // ---- inside -------------------------------------------------------------------------------

    /** The gallery over the aisles, all the way round, and the flight up to it along one wall. */
    private void gallery() {
        for (int x = xw + 1; x < xn; x++) for (int z = -w + 1; z < w; z++) {
            int d = rect(x, z, x0, x1, ni);
            if (d < 0) continue;
            if (d > 0) m.set(x, UP - 1, z, plank);
        }
        // The flight rises east along the wall, its lane open above.
        int z = stairSide * (w - 1), foot = Math.max(xw + 2, cx - 4);
        for (int k = 0; k < UP; k++) {
            int x = foot + k;
            m.stairs(x, k, z, tileStairs, "east", false);
            for (int y = 0; y < k; y++) if (y == k - 1 || k == UP - 1) m.set(x, y, z, plank);
            for (int y = k + 1; y < UP + 3; y++) if (y <= k + 3 || y >= UP - 1) if (y < aisle(2) - 1) m.clear(x, y, z);
        }
        // Boarded over only where a head still clears it on the way up.
        for (int k = 0; k < 2; k++) m.set(foot + k, UP - 1, z, plank);
    }

    /** Doors to the west and to one side, under gabled porches, and a priest's door in the chancel. */
    private void doors() {
        porch(new Face(xw, 0, 0, 1, -1, 0));
        int side = -stairSide, i = rowX.length / 2, at = (rowX[i - 1] + rowX[i]) / 2;
        porch(new Face(at, side * w, 1, 0, 0, side));
    }

    private void porch(Face f) {
        String in = f.inward();
        // The way through the breastwork.
        for (int o = -1; o <= 1; o++) for (int y = 0; y <= 3; y++) m.clear(fx(f, o, -g - 1), y, fz(f, o, -g - 1));
        for (int s : new int[]{-1, 1}) {
            for (int y = 0; y < 5; y++) log(fx(f, 2 * s, -g - 1), y, fz(f, 2 * s, -g - 1));
            m.stairs(fx(f, s, -g - 1), 3, fz(f, s, -g - 1), tileStairs, f.along(s), true);
            m.set(fx(f, 3 * s, -g - 1), 0, fz(f, 3 * s, -g - 1), plank);
        }
        // Its gable, running back into the lean-to, whose eaves are cut for it.
        for (int o = -2; o <= 2; o++) m.clear(fx(f, o, -g - 2), 4, fz(f, o, -g - 2));
        for (int d = -g - 2; d <= -1; d++) for (int o = -3; o <= 3; o++) {
            int x = fx(f, o, d), z = fz(f, o, d), y = 4 + 3 - Math.abs(o);
            if (d > -g - 2 && foot(-d) > y) continue;
            if (d >= -g - 1) for (int k = 4; k < y; k++) if (d == -g - 1 && k >= 4) plank(x, k, z);
            else m.clear(x, k, z);
            if (o == 0) {
                if (d != -g - 2) shingle(x, y - 1, z);
                shingle(x, y, z);
            } else {
                if (Math.abs(o) < 3 && d != -g - 2) shingles(x, y - 1, z, f.along(o > 0 ? 1 : -1), true);
                shingles(x, y, z, f.along(o > 0 ? -1 : 1), false);
            }
        }
        dragon(fx(f, 0, -g - 2), 7, fz(f, 0, -g - 2), f.nx(), f.nz(), false);
        // The portal: a door in a broad carved frame.
        for (int o = -2; o <= 2; o++) for (int y = 0; y <= 4; y++) {
            int x = fx(f, o, 0), z = fz(f, o, 0);
            if (Math.abs(o) == 2 || y == 4 && Math.abs(o) == 1) log(x, y, z);
            else if (o == 0) m.set(x, y, z, tile);
            else m.set(x, y, z, "minecraft:stripped_" + log.substring("minecraft:".length()), "axis", "y");
        }
        for (int s : new int[]{-1, 1}) {
            m.stairs(fx(f, s, -1), 3, fz(f, s, -1), tileStairs, f.along(s), true);
            if (g < 2) continue;
            m.set(fx(f, 2 * s, -1), 0, fz(f, 2 * s, -1), log, "axis", "y");
            for (int y = 1; y <= 3; y++) m.set(fx(f, 2 * s, -1), y, fz(f, 2 * s, -1), y == 3 ? tile : fence);
        }
        door(fx(f, 0, 0), 0, fz(f, 0, 0), in, tile.replace("_planks", "_door"));
    }

    /** Tie beams over the nave, the bell in the turret and a ladder up a stave to a walk beneath it. */
    private void loft() {
        for (int x : rowX) if (x > x0 && x < x1) for (int z = -ni + 1; z < ni; z++) if (m.air(x, h, z)) rail(x, h, z, false);
        for (int x = x0 + 1; x < x1; x++) for (int z = -1; z <= 1; z++) m.set(x, h, z, plank);
        for (int x = x0 + 1; x < x1; x++) for (int z : new int[]{-1, 1}) if (nave(1) - 3 > h + 2) m.set(x, h + 1, z, fence);
        // The ladder, on a western stave near the middle: at the corner it would come up under the slope of the roof.
        int zs = Math.min(2, ni - 2), s = roll("ladder") < 0.5 ? -1 : 1, lx = x0 + 1;
        for (int y = 0; y <= h; y++) log(x0, y, s * zs);
        for (int y = 0; y <= h; y++) m.set(lx, y, s * zs, "minecraft:ladder", "facing", "east");
        m.clear(lx, h + 1, s);
        place("loft walk", lx + 1, h + 1, 0);
        if (furnished) {
            // At the far end, what the parish would not want found.
            m.set(x1 - 1, h + 1, 0, "minecraft:chest", "facing", "west", "type", "single");
            for (int z : new int[]{-1, 1}) m.set(x1 - 1, h + 1, z, "minecraft:barrel", "facing", "up");
        }
        for (int x : new int[]{x0 + 3, x1 - 3}) hang(x, h + 4, 0);
        // On from the walk a second ladder goes up a post into the turret: a floor to stand on under the bell, with the whole country to see.
        boolean lookout = ni >= 4;
        if (lookout) {
            m.set(cx, h, -2 * s, plank);
            for (int y = h + 1; y < ridge - 3; y++) log(cx, y, -2 * s);
            for (int dx = -1; dx <= 1; dx++) for (int z = -1; z <= 1; z++) m.set(cx + dx, ridge - 1, z, plank);
            for (int y = h + 1; y < ridge; y++) m.set(cx, y, -s, "minecraft:ladder", "facing", s > 0 ? "south" : "north");
            m.set(cx, ridge + 2, s, "minecraft:lantern", "hanging", "true");
            place("turret", cx + 1, ridge, 0);
        }
        // The bell.
        int by = ridge + (lookout ? 3 : 2);
        for (int z = -1; z <= 1; z++) rail(cx, by, z, false);
        m.set(cx, by - 1, 0, "minecraft:bell", "attachment", "ceiling", "facing", "north");
    }

    private void furnish() {
        // Benches down the aisles, the middle left open as it was; an altar in the apse, a cross over the chancel arch.
        for (int s : new int[]{-1, 1}) for (int x = xw + 1; x < xn; x++) {
            int z = s * (w - 1);
            if (s != stairSide && m.air(x, 0, z) && Math.abs(x - (rowX[rowX.length / 2 - 1] + rowX[rowX.length / 2]) / 2) > 2) m.stairs(x, 0, z, stairs, Mason.dir(0, s), false);
        }
        for (int x = x0 + 3; x <= x1 - 2; x += 2) for (int s : new int[]{-1, 1}) for (int a = 2; a < ni - 1 + (roll("pews") < 0.5 ? 1 : 0); a++) if (m.air(x, 0, s * a)) m.stairs(x, 0, s * a, stairs, "west", false);
        for (int x = x0; x < xc; x++) if (m.air(x, 0, 0)) m.set(x, 0, 0, "minecraft:red_carpet");
        for (int z = -aw + 1; z < aw; z++) m.set(xc + 1, 0, z, slab, "type", "bottom");
        for (int x = xc + 2; x < xe; x++) for (int z = -aw + 1; z < aw; z++) m.set(x, 0, z, plank);
        altar(xe - 1, 1, 1);
        for (int s : new int[]{-1, 1}) for (int x = xn + 2; x < xc; x++) if (m.air(x, 0, s * (cw - 1))) m.stairs(x, 0, s * (cw - 1), stairs, Mason.dir(0, s), false);
        // Chests and a loom's worth of clutter in the upper gallery, by the seed.
        for (int i = 0; i + 1 < rowX.length; i++) {
            int x = (rowX[i] + rowX[i + 1]) / 2, z = -stairSide * (w - 1);
            double r = roll("chest", i);
            if (r < 0.3) m.set(x, UP, z, "minecraft:barrel", "facing", "up");
            else if (r < 0.5) m.stairs(x, UP, z, stairs, Mason.dir(0, z), false);
        }
    }

    private void lights() {
        // Hoops down the middle, low enough to light the floor, and lamps along both levels of the aisles.
        int hoops = Math.max(1, (int) Math.round((x1 - x0) / 8.0));
        for (int i = 0; i < hoops; i++) corona(x0 + Math.round((2 * i + 1) * (x1 - x0) / (2f * hoops)), h - 1, UP, 0);
        int lamps = Math.max(2, (int) Math.round((xn - xw - 4) / 6.0));
        for (int s : new int[]{-1, 1}) for (int i = 0; i <= lamps; i++) {
            int x = xw + 2 + Math.round(i * (xn - xw - 4) / (float) lamps);
            hang(x, 3, s * (ni + 1));
            hang(x, UP + 2, s * (ni + 1));
            hang(x, 3, s * (w + 1));
        }
        hang(xw + 1, 3, 0);
        hang(xn - 1, UP + 2, 0);
        hang(xw + 1, UP + 2, 0);
        for (int x = xn + 3; x <= xc; x += 4) lamp(x, chancel(0) - 2, 4, 0);
        hang(xw - 1, 3, 3);
        hang(xe + 1, 3, 0);
    }
}
