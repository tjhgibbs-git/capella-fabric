package io.github.tjhgibbs.capella.core.small;

import io.github.tjhgibbs.capella.core.params.Params.PartRoof;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;

/**
 * A gatehouse like the front of a great church: two towers, and between them a tall arch with a rose at the back of it over the
 * road, after Peterborough and the gates of Lincoln. The towers rise a storey above the arch.
 *
 * <p>Over the road is one high room with a rose at either end, where the grating is drawn up. Its floor, the bridge that crosses it and
 * the loft over it are level with floors of the towers and open into both.
 */
final class GateFront {
    private final Masses b;
    private final Mason m;
    private final Style s;
    private final int l, half, h, tower, gap;
    private final int[] lines;
    private final int over, top;
    private final Masses.Mass mid;
    /** How far the middle stands back inside its arch. */
    private final int recess;

    GateFront(Masses b, int length, int width, int height, int stages) {
        this.b = b;
        m = b.m;
        s = b.s;
        l = length;
        h = height;
        half = width / 2;
        int t = Math.clamp(Math.round(width * 0.27f), 9, 17);
        tower = t % 2 == 0 ? t - 1 : t;
        gap = half - tower;
        lines = b.mass(0, 0, 1, 1, 0, h).stages(Math.max(3, stages)).lines;
        top = lines[lines.length - 2];
        int best = lines[1];
        for (int i = 1; i < lines.length - 2; i++) if (Math.abs(lines[i] - top * 0.4) < Math.abs(best - top * 0.4)) best = lines[i];
        over = best;
        recess = l >= 17 ? 2 : 1;
        mid = b.mass(1, -gap - 2, l - 2, gap + 2, 0, top);
        mid.thick = recess + 2;
    }

    void build(boolean furnish) {
        mid.bay = 200;
        mid.shafts = false;
        mid.windows = new Masses.Window[]{Masses.Window.NONE};
        mid.roof = PartRoof.GABLES;
        mid.pitch = 1.6;
        mid.walls[0] = mid.walls[2] = false;
        mid.gable = Masses.Window.LANCETS;
        mid.shell = true;
        mid.build();
        for (int side = -1; side <= 1; side += 2) tower(side);
        for (int f = 1; f <= 3; f += 2) front(f);
        middle(furnish);
    }

    // ---- Towers ----------------------------------------------------------------------------------

    private void tower(int side) {
        int a = side < 0 ? -half : gap + 1;
        Masses.Mass t = b.mass(0, a, l - 1, a + tower - 1, 0, h);
        t.thick = tower < 13 ? 2 : 3;
        t.bay = Math.max(l, tower);
        t.stages(lines.length - 1);
        t.floors = true;
        t.windows = new Masses.Window[lines.length - 1];
        Arrays.fill(t.windows, lines[1] < 9 ? Masses.Window.LANCETS : Masses.Window.PAIR);
        t.windows[0] = Masses.Window.SLIT;
        for (int i = 2; i < t.windows.length; i += 2) t.windows[i] = Masses.Window.LANCETS;
        t.windows[t.windows.length - 1] = Masses.Window.OCULUS;
        t.rich = true;
        t.roof = PartRoof.HIP;
        t.pitch = 2;
        t.shell = true;
        t.build();
        // The side towards the road has the middle against it up to the roof there, and wants no windows.
        int in = side < 0 ? 2 : 0;
        for (int u = 0; u < l; u++) for (int y = 0; y < top; y++) for (int d = -3; d < t.thick; d++) {
            int x = t.x(in, u, d), z = t.z(in, u, d);
            if (d >= 0) b.set(b.calm, x, y, z);
            else if (x > mid.x0 + mid.thick - 1 && x < mid.x1 - mid.thick + 1) m.clear(x, y, z);
        }
        eyes(t, in);
        List<Integer> levels = doors();
        new GabledKeepRooms(b, new GabledKeepFront(b)).joined(levels).fit(List.of(t), GabledKeepRooms.TOWER, GabledKeepRooms.LORD);
        GabledKeepFront front = new GabledKeepFront(b);
        for (int y : levels) front.door(t, in, y, 0, 3, y == 0 || y >= top ? 1 : 2);
    }

    /** Levels at which both towers open into the middle. */
    private List<Integer> doors() {
        List<Integer> out = new ArrayList<>(List.of(0, over, top));
        out.addAll(bridges());
        return out;
    }

    private List<Integer> bridges() {
        List<Integer> out = new ArrayList<>();
        for (int y : lines) if (y >= over + 6 && y <= top - 5) out.add(y);
        return out;
    }

    /** A cross of stone in each round window, so that it is a window and not a lamp. */
    private void eyes(Masses.Mass t, int in) {
        int i = lines.length - 2, from = lines[i] + 2, to = lines[i + 1] - 3;
        for (int side = 0; side < 4; side++) {
            int n = t.length(side), cy = (from + to) / 2, c = (n - 1) / 2;
            // In a small one there would be nothing left to see through.
            if (!pane(t, side, c + 2, cy)) continue;
            for (int k = -4; k <= 4; k++) {
                if (pane(t, side, c, cy + k)) b.trimWall(t.x(side, c, 1), cy + k, t.z(side, c, 1));
                if (k != 0 && pane(t, side, c + k, cy)) b.trimWall(t.x(side, c + k, 1), cy, t.z(side, c + k, 1));
            }
        }
    }

    private boolean pane(Masses.Mass t, int side, int u, int y) {
        var at = m.get(t.x(side, u, 1), y, t.z(side, u, 1));
        return at != null && at.name.endsWith("glass_pane");
    }

    // ---- The great arch --------------------------------------------------------------------------

    private int road() {
        return Math.clamp(gap - 2, 2, 4);
    }

    /** The head of the way through, under the vault that carries the room above. */
    private int head() {
        return over - 3;
    }

    private void front(int f) {
        int c0 = mid.length(f) / 2, wide = gap - 1, crown = top - 3, spring = Math.max(2, crown - Masses.arch(wide));
        String in = f == 3 ? "east" : "west";
        int[] rose = rose(wide, spring, crown);
        // Where a pointed head leaves no room for a rose the recess is square, with brackets in its corners.
        boolean square = rose == null;
        if (square) {
            crown = top - 2;
            int r = Math.min(wide - 1, (crown - over) / 2);
            rose = new int[]{crown - r - 1, r};
        }
        for (int c = -gap; c <= gap; c++) for (int d = 0; d < recess; d++) for (int y = 0; y <= crown + 1; y++) {
            int x = mid.x(f, c0 + c, d), z = mid.z(f, c0 + c, d), w = d == 0 ? wide : wide - (recess > 1 && wide > 4 ? 1 : 0);
            if (square) {
                if (Math.abs(c) <= wide && y <= crown) m.clear(x, y, z);
                if (Math.abs(c) == wide && y == crown && d == 0) b.stairs(s.trim, x, y, z, Mason.dir(0, Integer.signum(z)), true);
            } else if (Masses.arch(c, y, w, spring)) m.clear(x, y, z);
            else if (Masses.arch(c, y, w + 1, spring)) b.trim(x, y, z);
        }
        for (int c = -wide; c <= wide; c++) for (int d = -1; d < recess; d++) {
            m.clear(mid.x(f, c0 + c, d), 0, mid.z(f, c0 + c, d));
            m.clear(mid.x(f, c0 + c, d), 1, mid.z(f, c0 + c, d));
            b.floorTile(mid.x(f, c0 + c, d), -1, mid.z(f, c0 + c, d), true);
        }
        // The way through, its arch moulded, with the grating drawn up in its head.
        int hw = road(), high = head(), sp = Math.max(2, high - Masses.arch(hw));
        for (int c = -hw - 1; c <= hw + 1; c++) for (int y = 0; y <= high + 1; y++) for (int d = recess - 1; d < mid.thick; d++) {
            int x = mid.x(f, c0 + c, d), z = mid.z(f, c0 + c, d);
            boolean open = Masses.arch(c, y, hw, sp);
            if (open) m.clear(x, y, z);
            else if (Masses.arch(c, y, hw + 1, sp)) b.trim(x, y, z);
            if (open && d == mid.thick - 1 && y >= Math.max(4, high - 4)) m.set(x, y, z, "minecraft:iron_bars");
        }
        // A string at the floor of the room above, and the rose as large as will go in the arch over it.
        for (int c = -wide; c <= wide; c++) {
            int x = mid.x(f, c0 + c, recess - 1), z = mid.z(f, c0 + c, recess - 1);
            if (m.air(x, over - 1, z)) b.stairs(s.trim, x, over - 1, z, in, true);
        }
        for (int c = hw + 3; c < wide; c++) for (int sgn = -1; sgn <= 1; sgn += 2) {
            // Blind arches beside the way in.
            int x = mid.x(f, c0 + sgn * c, recess), z = mid.z(f, c0 + sgn * c, recess);
            if ((c - hw) % 3 == 2) {
                for (int y = 3; y < over - 3; y++) b.trim(x, y, z);
                continue;
            }
            for (int y = 3; y < over - 4; y++) m.clear(x, y, z);
            b.trim(x, 2, z);
            b.stairs(s.trim, x, over - 4, z, in, true);
        }
        // The gable: the one light the roof gave it makes way for a group.
        int peak = mid.height(mid.x(f, c0, 0), 0);
        for (int y = top; y < peak - 2; y++) for (int d = 0; d < 2; d++) b.set(b.calm, mid.x(f, c0, d), y, mid.z(f, c0, d));
        new GableLights(b, mid, f, c0, top, peak, gap).draw();
        if (rose[1] >= 2) new RoseWindow(b, mid, f, c0, rose[0], rose[1], recess).draw();
    }

    /** {height of the middle, radius} of the largest rose that goes inside the arch, or null. */
    private int[] rose(int wide, int spring, int crown) {
        for (int r = Math.min(wide - 1, 11); r >= 2; r--) for (int cy = crown - r - 1; cy >= over + r + 1; cy--) {
            boolean in = true;
            for (int c = 0; c <= r + 1 && in; c++) for (int v = 0; v <= r + 1; v++) {
                if (Math.hypot(c, v) <= r + 1.35 && !Masses.arch(c, cy + v, wide, spring)) in = false;
            }
            if (in) return new int[]{Math.max(over + r + 1, cy - 1), r};
        }
        return null;
    }

    // ---- Between the towers ----------------------------------------------------------------------

    private void middle(boolean furnish) {
        int x0 = mid.x0 + mid.thick, x1 = mid.x1 - mid.thick, cx = l / 2;
        for (int x = 1; x < l - 1; x++) for (int z = -gap; z <= gap; z++) {
            b.floorTile(x, -1, z, true);
            if (x < x0 || x > x1) continue;
            b.floorTile(x, over - 1, z, true);
            m.set(x, over - 2, z, b.calm.block(b.seed, x, over - 2, z, 0) == null ? s.timber : b.calm.block(b.seed, x, over - 2, z, 0));
            m.set(x, top - 1, z, s.timber);
        }
        ribs(x0, x1);
        windlass(x0, x1, cx, furnish);
        for (int y : bridges()) bridge(cx, y);
        lamps(x0, x1, cx);
        if (furnish) fitted(x0, x1, top, TowerRoom.Use.LOFT);
    }

    /** Arches across the road that carry the room over it, and holes in the floor between them to shoot through. */
    private void ribs(int x0, int x1) {
        for (int x = x0; x <= x1; x++) {
            boolean rib = (x - x0) % 4 == 0 || x == x1;
            for (int z = -gap; z <= gap; z++) {
                int edge = gap - Math.abs(z);
                if (rib) {
                    b.trim(x, over - 3, z);
                    if (edge < 2) b.stairs(s.trim, x, over - 4, z, Mason.dir(0, z < 0 ? -1 : 1), true);
                    if (edge == 0) b.trim(x, over - 4, z);
                }
            }
            if (!rib && (x - x0) % 4 == 2) for (int z = -1; z <= 1; z++) {
                m.clear(x, over - 2, 2 * z);
                m.set(x, over - 1, 2 * z, s.timberTrapdoor, "half", "top", "open", "false", "facing", "east");
            }
        }
    }

    /** The drum the gratings hang from stands across the middle of the room. */
    private void windlass(int x0, int x1, int cx, boolean furnish) {
        int reach = Math.min(3, gap - 3), y = over + 1;
        for (int z = -reach; z <= reach; z++) {
            boolean post = Math.abs(z) == reach;
            if (post) for (int k = 0; k < 3; k++) m.set(cx, over + k, z, s.timberLog, "axis", "y");
            else m.set(cx, y, z, s.timberLog, "axis", "z");
        }
        for (int z = -reach + 1; z < reach; z += Math.max(1, 2 * reach - 2)) {
            m.set(cx, y + 1, z, s.timberFence);
            m.set(cx, y - 1, z, s.timberFence);
        }
        if (!furnish) return;
        fitted(x0, x1, over, TowerRoom.Use.GUARD);
    }

    /** A gangway from tower to tower through the height of the room, with a rose before and behind. */
    private void bridge(int cx, int y) {
        // Across a broad room it stands on two piers, which are also something to get behind.
        if (gap >= 13 && y == bridges().get(0)) for (int z = -gap / 2; z <= gap / 2; z += gap / 2 * 2) for (int c = -1; c <= 1; c++) for (int k = over; k < y - 1; k++) {
            if (k == over || k == y - 2) b.trim(cx + c, k, z);
            else b.set(b.calm, cx + c, k, z);
        }
        for (int z = -gap; z <= gap; z++) {
            for (int c = -1; c <= 1; c++) {
                m.set(cx + c, y - 1, z, s.timber);
                if (c != 0) m.set(cx + c, y, z, s.timberFence);
            }
            int edge = gap - Math.abs(z);
            if (edge < 3) for (int c = -1; c <= 1; c++) m.stairs(cx + c, y - 2, z, s.timberStairs, Mason.dir(0, z < 0 ? -1 : 1), true);
            if (edge == 0) for (int c = -1; c <= 1; c++) b.stairs(s.trim, cx + c, y - 2, z, Mason.dir(0, z < 0 ? -1 : 1), true);
        }
    }

    /** Over the road, in the room above it, along the gangways and in the loft, near enough together to leave no dark corner. */
    private void lamps(int x0, int x1, int cx) {
        int nx = Math.max(2, (x1 - x0 + 9) / 9), nz = Math.max(1, (2 * gap + 9) / 9);
        List<Integer> levels = new ArrayList<>(List.of(over - 4, over + 5, top + 5));
        for (int y : bridges()) levels.add(y + 4);
        for (int i = 0; i < nx; i++) for (int k = 0; k < nz; k++) {
            int x = at(x0, x1, i, nx), z = at(-gap, gap, k, nz);
            if (Math.abs(x - cx) < 2) x = i * 2 < nx ? cx - 2 : cx + 2;
            for (int y : levels) hang(x, y, z);
        }
        // The lofts of narrow towers have no beams of their own to hang a lamp from.
        int n = (l + 3) / 7;
        if (tower < 13) for (int i = 0; i < n; i++) for (int side = -1; side <= 1; side += 2) hang(at(2, l - 3, i, n), h + 4, side * (gap + tower / 2 + 1));
    }

    /** The middle of part {@code i} of {@code n}, mirrored about the middle of the whole. */
    private static int at(int a, int b, int i, int n) {
        return i * 2 < n ? a + (int) ((i + 0.5) * (b - a + 1) / n) : b - (int) ((n - 1 - i + 0.5) * (b - a + 1) / n);
    }

    /** A lantern at {@code y} on a chain from whatever is overhead. */
    private void hang(int x, int y, int z) {
        int up = y;
        while (up < y + 60 && m.air(x, up, z)) up++;
        if (up == y || up == y + 60) return;
        for (int k = y + 1; k < up; k++) m.set(x, k, z, "minecraft:iron_chain", "axis", "y");
        m.set(x, y, z, "minecraft:lantern", "hanging", "true");
    }

    /** Furniture on a floor between the towers, off the way from the one to the other. */
    private void fitted(int x0, int x1, int y, TowerRoom.Use use) {
        List<int[]> floor = new ArrayList<>(), ways = new ArrayList<>();
        for (int z = -gap; z <= gap; z++) {
            for (int x = x0; x <= x1; x++) floor.add(new int[]{x, z});
            ways.add(new int[]{l / 2 + (y == over && Math.abs(z) < gap - 1 ? 1 : 0), z});
        }
        new TowerRoom(m, s, l / 2.0, 0, 90, y, Set.of(), floor, ways).heated().furnish(use);
    }
}
