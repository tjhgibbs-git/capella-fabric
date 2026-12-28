package io.github.tjhgibbs.capella.core.small;

import io.github.tjhgibbs.capella.core.params.BuildingParams;
import io.github.tjhgibbs.capella.core.params.Params;
import io.github.tjhgibbs.capella.core.params.Params.PartRoof;

import java.util.function.IntBinaryOperator;

/**
 * Naves crossing transepts, as many of each as asked for, with a tower where they meet and open courts between.
 * Every crossing has a floor level of its own, so the whole thing can go up a hillside: the arms between two
 * crossings run level in the middle and climb to each end by a flight of steps inside.
 */
public final class Grid {
    /** Crossings east to west and north to south, blocks between their centres, a nave's half width, the eaves. */
    public final int nx, nz, span, half, eaves;
    /** Half a crossing's side, and how far a front stands out past the last crossing. */
    private final int tower, front;
    private final BuildingParams p;

    public Grid(BuildingParams source) {
        p = source.copy();
        Params.clampSizes(p);
        nx = p.integer(Params.GRID_NAVES_ALONG);
        nz = p.integer(Params.GRID_NAVES_ACROSS);
        half = p.integer(Params.WIDTH) / 2;
        eaves = p.integer(Params.HEIGHT);
        tower = half + 1;
        front = 10;
        // Always room between two crossings for a court, and for steps.
        span = Math.max(p.integer(Params.GRID_SPAN), 2 * tower + 14);
    }

    /** Centre of a crossing, in the building's own frame. */
    int cx(int i) {
        return front + tower + i * span;
    }

    int cz(int j) {
        return (2 * j - nz + 1) * span / 2;
    }

    /** A crossing's centre in the turned frame. */
    public int[] centre(int i, int j, int turns) {
        int x = cx(i), z = cz(j);
        for (int t = 0; t < Math.floorMod(turns, 4); t++) {
            int n = -z;
            z = x;
            x = n;
        }
        return new int[]{x, z};
    }

    /** The most two neighbouring crossings can differ by and still have steps between them. */
    private int most() {
        int clear = span - 2 * tower - 1;
        return 2 * (clear / 2 - 2);
    }

    /**
     * Floor levels that suit the land, relative to {@code base}. {@code height} gives the top solid block at a
     * column relative to the placement point, turned as the building is.
     */
    public int[] levels(IntBinaryOperator height, int turns, int base) {
        int[] out = new int[nx * nz];
        for (int j = 0; j < nz; j++) for (int i = 0; i < nx; i++) {
            int[] h = new int[25];
            for (int k = 0; k < 25; k++) {
                int x = cx(i) + (k % 5 - 2) * tower / 2, z = cz(j) + (k / 5 - 2) * tower / 2;
                for (int t = 0; t < Math.floorMod(turns, 4); t++) {
                    int n = -z;
                    z = x;
                    x = n;
                }
                h[k] = height.applyAsInt(x, z);
            }
            java.util.Arrays.sort(h);
            out[j * nx + i] = h[17] + 1 - base;
        }
        // Raise whatever is too far below a neighbour for steps to reach.
        for (int pass = 0; pass < nx + nz; pass++) for (int j = 0; j < nz; j++) for (int i = 0; i < nx; i++) {
            int at = j * nx + i, need = out[at];
            if (i > 0) need = Math.max(need, out[at - 1] - most());
            if (i < nx - 1) need = Math.max(need, out[at + 1] - most());
            if (j > 0) need = Math.max(need, out[at - nx] - most());
            if (j < nz - 1) need = Math.max(need, out[at + nx] - most());
            out[at] = need;
        }
        return out;
    }

    private static final int OPEN = Integer.MIN_VALUE;

    /**
     * The floor level under a column of the building, in its turned frame: a crossing's, or an arm's where one runs.
     * {@code Integer.MIN_VALUE} out in the courts.
     */
    public int floor(int x, int z, int turns, int[] level) {
        for (int t = 0; t < Math.floorMod(-turns, 4); t++) {
            int n = -z;
            z = x;
            x = n;
        }
        int best = OPEN, reach = tower + 3;
        for (int j = 0; j < nz; j++) for (int i = 0; i < nx; i++) {
            int dx = x - cx(i), dz = z - cz(j), at = j * nx + i;
            if (Math.abs(dx) <= reach && Math.abs(dz) <= reach) return level[at];
            if (Math.abs(dz) <= half + 3) {
                if (dx > 0 && i < nx - 1 && dx < span) best = run(level[at], level[at + 1], dx);
                if (dx > 0 && i == nx - 1 && dx <= tower + front + 3 || dx < 0 && i == 0 && -dx <= tower + front + 3) best = level[at];
            }
            if (Math.abs(dx) <= half + 3) {
                if (dz > 0 && j < nz - 1 && dz < span) best = run(level[at], level[at + nx], dz);
                if (dz > 0 && j == nz - 1 && dz <= tower + front + 3 || dz < 0 && j == 0 && -dz <= tower + front + 3) best = level[at];
            }
        }
        return best;
    }

    /** An arm's lowest tread at {@code along} from the first crossing: its own floor, or the flight down to a lower one. */
    private int run(int from, int to, int along) {
        int floor = Math.floorDiv(from + to, 2), a = along - tower - 1, b = span - tower - 1 - along;
        return Math.min(floor, Math.min(from + Math.max(0, a), to + Math.max(0, b)));
    }

    void build(Masses b, int[] given) {
        int[] level = given == null || given.length != nx * nz ? new int[nx * nz] : given;
        // Arms first, so the towers close their ends.
        for (int j = 0; j < nz; j++) for (int i = 0; i < nx; i++) {
            int at = j * nx + i;
            if (i < nx - 1) arm(b, cx(i) + tower + 1, cx(i + 1) - tower - 1, cz(j), true, level[at], level[at + 1]);
            if (j < nz - 1) arm(b, cz(j) + tower + 1, cz(j + 1) - tower - 1, cx(i), false, level[at], level[at + nx]);
            if (i == 0) front(b, i, j, 3, level[at]);
            if (i == nx - 1) front(b, i, j, 1, level[at]);
            if (j == 0) front(b, i, j, 0, level[at]);
            if (j == nz - 1) front(b, i, j, 2, level[at]);
        }
        for (int j = 0; j < nz; j++) for (int i = 0; i < nx; i++) crossing(b, i, j, level[j * nx + i]);
        // Steps last: the arches opened in the towers would cut into them.
        for (int j = 0; j < nz; j++) for (int i = 0; i < nx; i++) {
            int at = j * nx + i;
            if (i < nx - 1) flights(b, cx(i) + tower + 1, cx(i + 1) - tower - 1, cz(j), true, level[at], level[at + 1]);
            if (j < nz - 1) flights(b, cz(j) + tower + 1, cz(j + 1) - tower - 1, cx(i), false, level[at], level[at + nx]);
        }
    }

    private Masses.Mass nave(Masses b, int a0, int a1, int c, boolean alongX, int y, int top) {
        Masses.Mass a = alongX ? b.mass(a0, c - half, a1, c + half, y, top) : b.mass(c - half, a0, c + half, a1, y, top);
        a.thick = 2;
        a.bay = 8;
        a.roof = PartRoof.GABLE;
        a.ridgeX = alongX;
        a.pitch = 1.6;
        a.corners = false;
        a.windows = new Masses.Window[]{Masses.Window.valueOf(p.get(Params.PART_WINDOWS).name())};
        a.gable = p.bool(Params.ROSE) ? Masses.Window.ROSE : Masses.Window.LANCETS;
        return a;
    }

    /** The run between two crossings. */
    private void arm(Masses b, int a0, int a1, int c, boolean alongX, int from, int to) {
        // Level at the middle; the odd block, if there is one, goes to the far flight.
        int y = Math.floorDiv(from + to, 2);
        Masses.Mass a = nave(b, a0, a1, c, alongX, y, Math.max(from, to) + eaves);
        a.walls = alongX ? new boolean[]{true, false, true, false} : new boolean[]{false, true, false, true};
        a.foot = 1 + y - Math.min(from, to);
        a.build();
    }

    private void flights(Masses b, int a0, int a1, int c, boolean alongX, int from, int to) {
        int y = Math.floorDiv(from + to, 2);
        flight(b, a0, 1, c, alongX, y, from);
        flight(b, a1, -1, c, alongX, y, to);
    }

    /** Steps the full width of an arm from its floor to a crossing's, starting at the crossing's edge. */
    private void flight(Masses b, int at, int into, int c, boolean alongX, int floor, int target) {
        int n = Math.abs(target - floor);
        String up = alongX ? Mason.dir(into * (target > floor ? -1 : 1), 0) : Mason.dir(0, into * (target > floor ? -1 : 1));
        for (int k = 0; k < n; k++) for (int w = -half + 2; w <= half - 2; w++) {
            int along = at + into * k, x = alongX ? along : c + w, z = alongX ? c + w : along;
            if (target > floor) {
                int top = target - 1 - k;
                for (int y = floor - 1; y < top; y++) b.plinth(x, y, z);
                b.steps(x, top, z, up);
            } else {
                int top = target + k;
                for (int y = top + 1; y < floor; y++) b.open(x, y, z);
                b.steps(x, top, z, up);
                b.plinth(x, top - 1, z);
            }
        }
    }

    /** A gabled front with its own door, past the last crossing on one side. */
    private void front(Masses b, int i, int j, int side, int y) {
        boolean alongX = side % 2 == 1;
        int centre = alongX ? cx(i) : cz(j), out = side == 1 || side == 2 ? 1 : -1;
        int a = centre + out * (tower + 1), z = centre + out * (tower + front);
        Masses.Mass m = nave(b, Math.min(a, z), Math.max(a, z), alongX ? cz(j) : cx(i), alongX, y, y + eaves);
        m.walls = new boolean[]{true, true, true, true};
        m.walls[side ^ 2] = false;
        m.doors[side] = true;
        m.thick = 3;
        m.corners = true;
        m.build();
    }

    private void crossing(Masses b, int i, int j, int y) {
        int x = cx(i), z = cz(j), extra = rise(i, j), top = y + eaves + half + 8 + extra;
        Masses.Mass a = b.mass(x - tower, z - tower, x + tower, z + tower, y, top);
        a.thick = 2;
        a.bay = 2 * tower + 1;
        a.lines = new int[]{y, y + eaves + 4, top};
        a.floors = true;
        a.windows = new Masses.Window[]{Masses.Window.NONE, Masses.Window.valueOf(p.get(Params.PART_WINDOWS).name())};
        a.roof = p.get(Params.PART_ROOF);
        a.pitch = a.roof == PartRoof.SPIRE ? 3 : 1.8;
        a.turrets = p.get(Params.TURRETS);
        a.foot = 2;
        a.build();
        b.lantern(a, eaves - 2);
    }

    /** How much a tower gains over the lowest: all alike, or higher toward the middle or the edges. */
    private int rise(int i, int j) {
        int h = p.integer(Params.GRID_TOWER);
        double x = nx == 1 ? 1 : 1 - Math.abs(2.0 * i / (nx - 1) - 1), z = nz == 1 ? 1 : 1 - Math.abs(2.0 * j / (nz - 1) - 1);
        // An even grid has no middle crossing; measure from the innermost ones.
        double mx = nx % 2 == 0 && nx > 1 ? 1 - 1.0 / (nx - 1) : 1, mz = nz % 2 == 0 && nz > 1 ? 1 - 1.0 / (nz - 1) : 1;
        double in = Math.min(1, (x / mx + z / mz) / 2);
        return switch (p.get(Params.GRID_TOWERS)) {
            case EQUAL -> h;
            case RISING -> (int) Math.round(h * (0.35 + 0.65 * in));
            case FALLING -> (int) Math.round(h * (1 - 0.65 * in));
            case LOW -> 0;
        };
    }
}
