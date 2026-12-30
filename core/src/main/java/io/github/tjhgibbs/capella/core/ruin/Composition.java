package io.github.tjhgibbs.capella.core.ruin;

import io.github.tjhgibbs.capella.core.hash.Hash;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * How a great church comes down as a whole, so that it reads as one ruin and not as even decay. It is worst at one end and
 * best at the other, one long side stands higher than the other, a gable may stand alone at the fallen end, and every tower
 * and spire has a fate of its own: a tip lost, a shard left on one side, a corner down, or one tower soaring over the stumps
 * of the rest. Towers are found in the blocks, as what rises over a mass too narrow to be a nave or a transept.
 *
 * <p>Towers are cut along steep slants in blocks of height, never as a share of each column: a share of a cone is a flat top.
 */
final class Composition {
    /** A tower or spire: middle, foot (where it clears the roofs round it), eaves of its cap, and tip. */
    private record Tower(double x, double z, double half, int foot, int eaves, int tip) {
    }

    private final RuinGrid g;
    private final RuinProfile r;
    private final double seed;
    private final int[] mass;
    /** Which tower each column belongs to, or -1. */
    private final int[] tower;
    private final List<Tower> towers = new ArrayList<>();
    /** The side of a stone as the break shows it: breaks run in steps this wide and this high. */
    final int course;
    /** The tower that is left tallest (or in BREACHED, hit hardest); -1 when there is none. */
    private int chosen = -1;
    private final boolean alongX;
    /** The place that stands best, and how far the farthest is from it. */
    private final double anchorX, anchorZ, dirX, dirZ, far;
    private final double tallSide;
    /** The gable left standing at the fallen end: which end it is, or 0 for none. */
    private final int gable;
    private final int[] ends;

    Composition(RuinGrid g, RuinProfile r, int[] mass, double seed) {
        this.g = g;
        this.r = r;
        this.mass = mass;
        this.seed = seed;
        int high = g.ground;
        for (int m : mass) high = Math.max(high, m);
        course = high - g.ground > 110 ? 4 : high - g.ground > 45 ? 3 : 2;
        tower = new int[mass.length];
        findTowers(high);
        if (!towers.isEmpty()) {
            double best = -1;
            for (int t = 0; t < towers.size(); t++) {
                double luck = (0.6 + Hash.hash(seed, "ruin-tower", t)) * (towers.get(t).tip - g.ground);
                if (luck > best) {
                    best = luck;
                    chosen = t;
                }
            }
        }
        alongX = g.sx >= g.sz;
        double turn = Hash.hash(seed, "ruin-anchor") * Math.PI * 2;
        boolean square = Math.min(g.sx, g.sz) > 0.8 * Math.max(g.sx, g.sz);
        dirX = square ? Math.cos(turn) : alongX ? 1 : 0;
        dirZ = square ? Math.sin(turn) : alongX ? 0 : 1;
        double end = Hash.hash(seed, "ruin-end") < 0.5 ? -0.5 : 0.5;
        boolean led = chosen >= 0 && towers.size() < 9 && towers.get(chosen).half * 3 < Math.max(g.sx, g.sz);
        anchorX = led ? towers.get(chosen).x : g.sx / 2.0 + end * dirX * g.sx;
        anchorZ = led ? towers.get(chosen).z : g.sz / 2.0 + end * dirZ * g.sz;
        double reach = 1;
        for (int cx = 0; cx <= 1; cx++) for (int cz = 0; cz <= 1; cz++)
            reach = Math.max(reach, Math.abs((cx * g.sx - anchorX) * dirX + (cz * g.sz - anchorZ) * dirZ));
        far = reach;
        tallSide = Hash.hash(seed, "ruin-side") < 0.5 ? -1 : 1;
        double at = alongX ? anchorX / g.sx : anchorZ / g.sz;
        gable = r.gable <= 0 || Hash.hash(seed, "ruin-gable") > 0.8 ? 0 : at < 0.5 ? 1 : -1;
        ends = ends();
    }

    /** The first and last wall along each line of the long way, by which an end wall is known from a side wall. */
    private int[] ends() {
        int across = alongX ? g.sz : g.sx, along = alongX ? g.sx : g.sz;
        int[] out = new int[across];
        Arrays.fill(out, -1);
        for (int c = 0; c < across; c++) for (int n = 0; n < along; n++) {
            int a = gable > 0 ? along - 1 - n : n;
            if (mass[alongX ? c * g.sx + a : a * g.sx + c] - g.ground > 6) {
                out[c] = a;
                break;
            }
        }
        return out;
    }

    // ---- towers -------------------------------------------------------------------------------

    private void findTowers(int high) {
        Arrays.fill(tower, -1);
        int size = Math.max(g.sx, g.sz), run = Math.max(9, (int) Math.round(0.36 * size));
        if (high - g.ground > 1.45 * size) {
            allTower(high);
            return;
        }
        int[] ridge = ridges(run);
        boolean[] over = new boolean[mass.length];
        for (int i = 0; i < over.length; i++) over[i] = mass[i] - ridge[i] >= Math.max(5, 0.16 * (ridge[i] - g.ground));
        boolean[] seen = new boolean[mass.length];
        for (int s = 0; s < mass.length; s++) {
            if (!over[s] || seen[s]) continue;
            List<Integer> all = new ArrayList<>();
            ArrayDeque<Integer> q = new ArrayDeque<>();
            q.add(s);
            seen[s] = true;
            double mx = 0, mz = 0;
            int tip = 0;
            while (!q.isEmpty()) {
                int i = q.poll(), x = i % g.sx, z = i / g.sx;
                all.add(i);
                mx += x;
                mz += z;
                tip = Math.max(tip, mass[i]);
                for (int d = 0; d < 4; d++) {
                    int nx = x + RuinGrid.SIDES[d][0], nz = z + RuinGrid.SIDES[d][2], n = nz * g.sx + nx;
                    if (nx < 0 || nz < 0 || nx >= g.sx || nz >= g.sz || !over[n] || seen[n]) continue;
                    seen[n] = true;
                    q.add(n);
                }
            }
            int[] feet = new int[all.size()], tops = new int[all.size()];
            int n = 0, e = 0;
            for (int i : all) {
                feet[n++] = Math.max(g.ground, ridge[i]);
                int x = i % g.sx, z = i / g.sx;
                boolean edge = false;
                for (int d = 0; d < 4; d++) {
                    int nx = x + 3 * RuinGrid.SIDES[d][0], nz = z + 3 * RuinGrid.SIDES[d][2];
                    edge |= nx < 0 || nz < 0 || nx >= g.sx || nz >= g.sz || !over[nz * g.sx + nx];
                }
                if (edge) tops[e++] = mass[i];
            }
            Arrays.sort(feet);
            Arrays.sort(tops, 0, e);
            int foot = feet[n / 2];
            // What rises from the ground beside a wall is a buttress, and belongs to the wall.
            if (n < 30 || tip - foot < Math.max(8, 0.2 * (foot - g.ground)) || foot - g.ground < 0.2 * (tip - g.ground)) continue;
            for (int i : all) tower[i] = towers.size();
            towers.add(new Tower(mx / n, mz / n, Math.sqrt(n) / 2, foot, tops[e / 2], tip));
        }
        if (towers.isEmpty() && high - g.ground > Math.max(30, size)) allTower(high);
    }

    /** The whole building is one tower, however many turrets stand round it. */
    private void allTower(int high) {
        for (int i = 0; i < tower.length; i++) if (mass[i] >= 0) tower[i] = 0;
        towers.add(new Tower(g.sx / 2.0, g.sz / 2.0, Math.max(g.sx, g.sz) / 2.0, g.ground, high - (int) (0.3 * (high - g.ground)), high));
    }

    /** The height of the longest masses only: the ridge of a nave or a transept, but nothing shorter than {@code run} both ways. */
    private int[] ridges(int run) {
        int[] out = new int[mass.length];
        Arrays.fill(out, -1);
        for (int way = 0; way < 2; way++) {
            int lines = way == 0 ? g.sz : g.sx, along = way == 0 ? g.sx : g.sz;
            for (int c = 0; c < lines; c++) for (int a = 0; a + run <= along; a++) {
                int low = Integer.MAX_VALUE;
                for (int k = 0; k < run && low >= 0; k++) low = Math.min(low, mass[way == 0 ? c * g.sx + a + k : (a + k) * g.sx + c]);
                if (low < 0) continue;
                for (int k = 0; k < run; k++) {
                    int i = way == 0 ? c * g.sx + a + k : (a + k) * g.sx + c;
                    out[i] = Math.max(out[i], low);
                }
            }
        }
        return out;
    }

    boolean inTower(int i) {
        return tower[i] >= 0;
    }

    /** Whether this is a spire, dome or cap, which breaks with its tower and not like the roof of a room. */
    boolean cap(int i, int y) {
        return tower[i] >= 0 && y >= towers.get(tower[i]).eaves - 2;
    }

    /** The height above which nothing of a tower is left at a column. */
    int towerLine(int x, int z) {
        int t = tower[z * g.sx + x];
        Tower w = towers.get(t);
        double turn = Hash.hash(seed, "ruin-slant", t) * Math.PI * 2;
        if (w.foot <= g.ground && Math.min(g.sx, g.sz) < 0.7 * Math.max(g.sx, g.sz)) turn = (alongX ? 0 : Math.PI / 2) + (turn < Math.PI ? 0.25 : Math.PI - 0.25);
        double dx = Math.cos(turn), dz = Math.sin(turn);
        double a = Hash.hash(seed, "ruin-fate", t), cap = w.tip - w.eaves, shaft = w.eaves - w.foot, below = w.foot - g.ground;
        boolean mine = t == chosen, alone = below < 1;
        // From the middle of the cut towards the side that stands.
        int cx = Math.floorDiv(x, course) * course + course / 2, cz = Math.floorDiv(z, course) * course + course / 2;
        double d = (cx - w.x) * dx + (cz - w.z) * dz;
        double middle, steep, low, top = w.tip + 1;
        if (alone) {
            double h = w.tip - g.ground;
            switch (r.state) {
                case WEATHERED -> {
                    middle = w.tip - h * (0.05 + 0.05 * a);
                    steep = 2.5;
                    low = w.tip - 0.3 * h;
                }
                case BREACHED -> {
                    middle = w.tip - h * (0.2 + 0.12 * a);
                    steep = 0.36 * h / w.half;
                    low = g.ground + 0.4 * h;
                }
                case RUINED -> {
                    middle = g.ground + h * (0.4 + 0.1 * a);
                    steep = 0.42 * h / w.half;
                    low = g.ground + (0.14 + 0.1 * a) * h;
                    top = g.ground + (0.74 + 0.1 * a) * h;
                }
                default -> {
                    middle = g.ground + h * (0.12 + 0.06 * a);
                    steep = 0.42 * h / w.half;
                    low = g.ground + 0.05 * h;
                    top = g.ground + (0.42 + 0.14 * a) * h;
                }
            }
        } else switch (r.state) {
            case WEATHERED -> {
                boolean spire = cap > 0.6 * w.half;
                middle = spire ? w.tip - cap * (0.15 + 0.2 * a) : w.eaves + w.half * 2.2;
                steep = 2.6;
                low = w.eaves - 0.25 * shaft;
            }
            case BREACHED -> {
                boolean spire = cap > 0.6 * w.half;
                middle = !mine ? spire ? w.tip - cap * (0.25 + 0.3 * a) : w.eaves + 1.4 * w.half : spire ? w.eaves + cap * 0.35 : w.eaves + 0.2 * w.half;
                steep = 3;
                low = w.eaves - (mine ? 0.45 : 0.2) * shaft;
            }
            case RUINED -> {
                middle = mine ? w.foot + 0.45 * shaft : w.foot + shaft * (0.5 * a - 0.25);
                steep = mine ? Math.max(2.4, 0.62 * shaft / w.half) : 2.2;
                low = mine ? w.foot - 0.1 * below : g.ground + 0.55 * below;
                top = mine ? w.eaves + 0.35 * cap : w.foot + 0.6 * shaft;
            }
            default -> {
                middle = mine ? g.ground + 0.75 * below : g.ground + below * (0.12 + 0.3 * a);
                steep = mine ? Math.max(3, (0.8 * shaft + 0.25 * below) / w.half) : 1.2;
                low = g.ground + (mine ? 0.28 : 0.1) * below;
                top = mine ? w.foot + 0.62 * shaft : g.ground + 0.6 * below;
            }
        }
        double rough = course * 1.5 * Scars.spread(Hash.noise2(seed, "ruin-jag", cx, cz, course * 2.2));
        return stepped(Math.max(low, Math.min(top, middle + steep * d + rough)), cx, cz);
    }

    // ---- the body -----------------------------------------------------------------------------

    /** 0 where the building stands best to 1 at the end that has fallen. */
    double fallen(int x, int z) {
        double a = Math.min(1, Math.abs((x - anchorX) * dirX + (z - anchorZ) * dirZ) / far);
        return a * a * (3 - 2 * a);
    }

    /** Share of its height a column of the body keeps, before any bite. */
    double keep(int x, int z) {
        int cx = Math.floorDiv(x, course) * course + course / 2, cz = Math.floorDiv(z, course) * course + course / 2;
        double wave = Math.max(7, Math.min(20, Math.sqrt(g.sx * (double) g.sz) / 4));
        double k = r.keepBest + (r.keepWorst - r.keepBest) * fallen(cx, cz) + r.wallWander * Scars.spread(Hash.noise2(seed, "ruin-wall", cx, cz, wave));
        double off = alongX ? (cz - g.sz / 2.0) / (g.sz / 2.0) : (cx - g.sx / 2.0) / (g.sx / 2.0);
        k += r.weather * tallSide * Math.max(-1, Math.min(1, 2.5 * off));
        return Math.max(k, gable(x, z));
    }

    /** What a gable left at the fallen end keeps at this column, highest near its middle; negative elsewhere. */
    private double gable(int x, int z) {
        if (gable == 0) return -1;
        int a = alongX ? x : z, c = alongX ? z : x, w = alongX ? g.sz : g.sx;
        if (ends[c] < 0 || Math.abs(a - ends[c]) > 3 + course) return -1;
        double middle = w / 2.0 + 0.16 * w * (Hash.hash(seed, "ruin-gable-off") - 0.5), out = Math.abs(Math.floorDiv(c, course) * course + course / 2.0 - middle);
        return r.gable - Math.max(0, out - 0.1 * w) * 1.7 / Math.max(1, mass[z * g.sx + x] - g.ground);
    }

    /** Whether no bite reaches here, because this is the piece that outlives the rest. */
    boolean kept(int x, int z) {
        return gable(x, z) > 0.3;
    }

    /** A height brought to the courses, each stone of the break at its own. */
    int stepped(double h, int cx, int cz) {
        double joint = 0.5 + 0.5 * Scars.spread(Hash.noise2(seed, "ruin-joint", cx, cz, course * 2.6));
        return g.ground + (int) Math.floor(((h - g.ground) / course) + joint) * course;
    }

    /** Clears away tops narrower than a course: what is left of a break has some breadth to it. */
    int[] broad(int[] line) {
        int reach = course - 1;
        return spread(spread(line, reach, false), reach, true);
    }

    private int[] spread(int[] line, int reach, boolean most) {
        int[] from = line;
        for (int way = 0; way < 2; way++) {
            int[] out = new int[line.length];
            for (int z = 0; z < g.sz; z++) for (int x = 0; x < g.sx; x++) {
                int i = z * g.sx + x, v = from[i];
                for (int d = -reach; d <= reach; d++) {
                    int nx = way == 0 ? x + d : x, nz = way == 0 ? z : z + d;
                    if (nx < 0 || nz < 0 || nx >= g.sx || nz >= g.sz || mass[nz * g.sx + nx] < 0) continue;
                    v = most ? Math.max(v, from[nz * g.sx + nx]) : Math.min(v, from[nz * g.sx + nx]);
                }
                out[i] = v;
            }
            from = out;
        }
        return from;
    }

    /**
     * How weak the roof is at a column, 0 to about 1. A roof goes bay by bay, from eaves to eaves across its ridge, so what is
     * left spans from wall to wall; and it lasts longest by the end that stands.
     */
    double roof(int x, int z) {
        int c = Math.max(3, course), cx = Math.floorDiv(x, c) * c, cz = Math.floorDiv(z, c) * c;
        double wave = Math.max(6, Math.min(16, Math.sqrt(g.sx * (double) g.sz) / 5));
        int alongRise = slope(x, z, 1, 0), acrossRise = slope(x, z, 0, 1);
        double sx = 1, sz = 1;
        if (acrossRise > alongRise + 2) sz = 0.22;
        else if (alongRise > acrossRise + 2) sx = 0.22;
        return 0.72 * Hash.noise2(seed, "ruin-roof", sx < 1 ? x * sx : cx, sz < 1 ? z * sz : cz, wave) + 0.42 * fallen(cx, cz);
    }

    private int slope(int x, int z, int dx, int dz) {
        int most = 0;
        for (int s = -1; s <= 1; s += 2) {
            int nx = x + 4 * s * dx, nz = z + 4 * s * dz;
            if (nx < 0 || nz < 0 || nx >= g.sx || nz >= g.sz || mass[nz * g.sx + nx] < 0) continue;
            most = Math.max(most, Math.abs(mass[nz * g.sx + nx] - mass[z * g.sx + x]));
        }
        return most;
    }
}
