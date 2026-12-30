package io.github.tjhgibbs.capella.core.ruin;

import io.github.tjhgibbs.capella.core.hash.Hash;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Where a building gives way. Walls fail from the top down in V-shaped bites that start at the joins: a corner, a tower against
 * a nave, a gable against a roof. Roofs, vaults and floors fail at the middle of their span, in holes that narrow storey by
 * storey. Both are drawn from the same scars, so a roof is open where the wall under it went. Noise only frays the edges.
 */
final class Scars {
    /** Blocks this far off their support, and no thicker than this, are spans: roofs, vaults and floors. */
    private static final int SPAN = 2, THIN = 5;

    final RuinGrid g;
    final RuinProfile r;
    final double seed;
    /** Per column: the top of what stood there, smoothed over parapets and steps; -1 outside. */
    final int[] mass;
    /** Per column: the share of its height a wall keeps. */
    final double[] keep;
    /** Per column, 0 to 1: how near it is to a bite. */
    final double[] scar;
    /** The bites' places: {x, z}. */
    final List<int[]> joins = new ArrayList<>();
    /** The building as one ruin, where its family asks for that; null otherwise. */
    final Composition whole;

    Scars(RuinGrid g, RuinProfile r, double seed) {
        this.g = g;
        this.r = r;
        this.seed = seed;
        mass = masses();
        keep = new double[mass.length];
        scar = new double[mass.length];
        whole = r.composed ? new Composition(g, r, mass, seed) : null;
        if (r.fall != null) return;
        chooseJoins();
        fields();
    }

    private int[] masses() {
        int[] top = new int[g.sx * g.sz], out = new int[top.length];
        Arrays.fill(top, -1);
        for (int z = 0; z < g.sz; z++) for (int x = 0; x < g.sx; x++)
            for (int y = g.sy - 1; y >= g.ground; y--) if (RuinGrid.solid(g.was[g.at(x, y, z)]) && !g.apart[g.at(x, y, z)]) {
                top[z * g.sx + x] = y;
                break;
            }
        for (int z = 0; z < g.sz; z++) for (int x = 0; x < g.sx; x++) {
            int i = z * g.sx + x;
            out[i] = top[i];
            if (top[i] < 0) continue;
            for (int dz = -2; dz <= 2; dz++) for (int dx = -2; dx <= 2; dx++) {
                int nx = x + dx, nz = z + dz;
                if (nx >= 0 && nz >= 0 && nx < g.sx && nz < g.sz) out[i] = Math.max(out[i], top[nz * g.sx + nx]);
            }
        }
        return out;
    }

    /** Whether a wall runs up most of this column. */
    boolean wall(int x, int z) {
        int m = mass[z * g.sx + x], n = 0;
        if (m < 0) return false;
        int to = Math.min(g.foot + 6, m);
        for (int y = g.foot; y < to; y++) if (RuinGrid.solid(g.before(x, y, z))) n++;
        return n >= Math.max(3, (to - g.foot) * 2 / 3);
    }

    private void chooseJoins() {
        int count = r.bites + (int) Math.round(r.bites * Math.min(2, (g.sx + g.sz) / 160.0));
        if (r.bites == 0) return;
        List<double[]> found = new ArrayList<>();
        for (int z = 0; z < g.sz; z++) for (int x = 0; x < g.sx; x++) {
            if (!wall(x, z)) continue;
            int m = mass[z * g.sx + x], open = 0, step = 0;
            for (int dz = -3; dz <= 3; dz += 3) for (int dx = -3; dx <= 3; dx += 3) {
                int nx = x + dx, nz = z + dz;
                int o = nx < 0 || nz < 0 || nx >= g.sx || nz >= g.sz ? -1 : mass[nz * g.sx + nx];
                if (o < 0) open++;
                else step = Math.max(step, Math.abs(o - m));
            }
            // A corner has open ground on most sides; a join has a neighbour of another height.
            double score = (open >= 5 ? 1 : open >= 3 ? 0.45 : 0.15) + Math.min(1, step / 10.0) * 0.7;
            found.add(new double[]{score * (0.35 + Hash.hash(seed, "ruin-join", x, z)), x, z});
        }
        found.sort((a, b) -> Double.compare(b[0], a[0]));
        double apart = Math.max(5, Math.min(24, Math.sqrt(g.sx * (double) g.sz) / 4));
        for (double[] f : found) {
            if (joins.size() >= count) break;
            boolean clear = true;
            for (int[] j : joins) clear &= Math.hypot(j[0] - f[1], j[1] - f[2]) >= apart;
            if (clear) joins.add(new int[]{(int) f[1], (int) f[2]});
        }
    }

    private void fields() {
        double turn = Hash.hash(seed, "ruin-weather") * Math.PI * 2, wx = Math.cos(turn), wz = Math.sin(turn);
        double half = Math.max(1, Math.abs(wx) * g.sx / 2 + Math.abs(wz) * g.sz / 2);
        double wave = Math.max(7, Math.min(18, Math.sqrt(g.sx * (double) g.sz) / 4));
        List<int[]> tall = survivors();
        for (int z = 0; z < g.sz; z++) for (int x = 0; x < g.sx; x++) {
            int i = z * g.sx + x;
            if (mass[i] < 0) continue;
            double side = ((x - g.sx / 2.0) * wx + (z - g.sz / 2.0) * wz) / half;
            double broad = spread(Hash.noise2(seed, "ruin-wall", x, z, wave)), fine = spread(Hash.noise2(seed, "ruin-edge", x, z, 3.5));
            double k = r.wallKeep + r.wallWander * (0.92 * broad + 0.08 * fine) - r.weather * side;
            if (whole != null) k = whole.keep(x, z);
            // Corners and buttresses are thick: they outlast the wall between.
            else k += 0.03 * Math.min(6, Math.max(0, thickness(x, z) - 9));
            for (int n = 0; n < tall.size(); n++) {
                double d = Math.hypot(x - tall.get(n)[0], z - tall.get(n)[1]);
                k += (0.95 - r.wallKeep) * Math.max(0, 1 - d / (wave * 0.8));
            }
            for (int n = 0; n < joins.size(); n++) {
                int[] j = joins.get(n);
                double reach = r.biteReach * (0.7 + 0.8 * Hash.hash(seed, "ruin-reach", n)) * Math.max(1, Math.min(2.2, mass[j[1] * g.sx + j[0]] / 40.0));
                double d = Math.hypot(x - j[0], z - j[1]);
                // A bite belongs to the mass it started in; a neighbour of another height is only grazed.
                int a = mass[j[1] * g.sx + j[0]], b = mass[i];
                if (Math.abs(a - b) > 0.35 * Math.max(a, b)) d += reach * 0.55;
                d += 0.9 * fine;
                if (d >= reach || whole != null && whole.kept(x, z)) continue;
                double floor = r.biteFloor + 0.25 * (1 - r.biteFloor) * Hash.hash(seed, "ruin-deep", n);
                k = Math.min(k, floor + (1 - floor) * Math.max(0, d) / reach);
                scar[i] = Math.max(scar[i], 1 - Math.max(0, d) / reach);
            }
            keep[i] = k;
        }
    }

    private List<int[]> survivors() {
        List<double[]> found = new ArrayList<>();
        List<int[]> out = new ArrayList<>();
        if (r.survivors == 0) return out;
        for (int z = 0; z < g.sz; z++) for (int x = 0; x < g.sx; x++) {
            if (!wall(x, z)) continue;
            double near = Double.MAX_VALUE;
            for (int[] j : joins) near = Math.min(near, Math.hypot(j[0] - x, j[1] - z));
            if (near < r.biteReach) continue;
            found.add(new double[]{(0.3 + Hash.hash(seed, "ruin-tall", x, z)) * (mass[z * g.sx + x] - g.foot), x, z});
        }
        found.sort((a, b) -> Double.compare(b[0], a[0]));
        for (double[] f : found) {
            if (out.size() >= r.survivors) break;
            boolean clear = true;
            for (int[] o : out) clear &= Math.hypot(o[0] - f[1], o[1] - f[2]) >= Math.max(g.sx, g.sz) / 3.0;
            if (clear) out.add(new int[]{(int) f[1], (int) f[2]});
        }
        return out;
    }

    /** Solid columns round this one at head height, itself included, out of 25. */
    private int thickness(int x, int z) {
        int n = 0, y = g.foot + 2;
        for (int dz = -2; dz <= 2; dz++) for (int dx = -2; dx <= 2; dx++) if (RuinGrid.solid(g.before(x + dx, y, z + dz))) n++;
        return n;
    }

    /** Value noise bunches round a half: this is -1 to 1 and reaches its ends. */
    static double spread(double noise) {
        return Math.max(-1, Math.min(1, (noise - 0.5) * 3.2));
    }

    /** Lowers the walls to their line, which runs in steps a mason would know and not in needles. */
    void walls() {
        int[] line = r.fall != null ? r.fall.line(this) : new int[mass.length];
        if (r.fall == null) for (int i = 0; i < line.length; i++)
            line[i] = mass[i] < 0 || keep[i] >= 1 ? g.sy : g.foot + (int) Math.round((mass[i] - g.foot + 1) * Math.max(0, keep[i]));
        if (whole != null) for (int i = 0; i < line.length; i++) {
            int x = i % g.sx, z = i / g.sx, c = whole.course;
            if (mass[i] < 0) continue;
            if (whole.inTower(i)) line[i] = whole.towerLine(x, z);
            else if (line[i] < g.sy) {
                line[i] = whole.stepped(line[i], x / c * c, z / c * c);
                // Low walls still show the plan, and give cover.
                line[i] = Math.max(line[i], Math.min(mass[i], g.ground + 1 + (int) (2.6 * Hash.noise2(seed, "ruin-stump", x / c * c, z / c * c, 9))));
            }
        }
        for (int round = 0; round < 2; round++) line = middling(line);
        if (whole != null) line = whole.broad(line);
        for (int z = 0; z < g.sz; z++) for (int x = 0; x < g.sx; x++)
            for (int y = Math.max(0, line[z * g.sx + x]); y < g.sy; y++) if (!g.apart[g.at(x, y, z)]) g.clear(x, y, z);
    }

    /** Each column at the middle height of itself and its neighbours of the same mass. */
    private int[] middling(int[] line) {
        int[] out = new int[line.length], near = new int[9];
        for (int z = 0; z < g.sz; z++) for (int x = 0; x < g.sx; x++) {
            int i = z * g.sx + x, n = 0;
            for (int dz = -1; dz <= 1; dz++) for (int dx = -1; dx <= 1; dx++) {
                int nx = x + dx, nz = z + dz;
                if (nx < 0 || nz < 0 || nx >= g.sx || nz >= g.sz || mass[nz * g.sx + nx] < 0) continue;
                near[n++] = line[nz * g.sx + nx];
            }
            if (n == 0) {
                out[i] = line[i];
                continue;
            }
            Arrays.sort(near, 0, n);
            out[i] = near[n / 2];
        }
        return out;
    }

    /** Opens the roof and, in smaller and smaller holes, the vaults and floors under it; then the decks underfoot. */
    void spans() {
        open(g.foot, g.sy, r.roofLoss, r.punch);
        open(g.ground, g.foot, r.deckLoss, 0.5);
    }

    /** Opens the spans whose undersides are from {@code from} up to {@code to}, at the weakest places first. */
    private void open(int from, int to, double loss, double punch) {
        if (loss <= 0 || from >= to) return;
        double[] weak = new double[mass.length];
        List<Double> all = new ArrayList<>();
        double wave = Math.max(6, Math.min(15, Math.sqrt(g.sx * (double) g.sz) / 5));
        for (int z = 0; z < g.sz; z++) for (int x = 0; x < g.sx; x++) {
            int i = z * g.sx + x, far = 0;
            weak[i] = -1;
            for (int[] s : layers(x, z, from, to)) far = Math.max(far, Math.min(12, g.hang[g.at(x, s[0], z)]));
            if (far == 0) continue;
            if (whole != null) weak[i] = whole.roof(x, z) + 0.05 * Hash.noise2(seed, "ruin-fray", x, z, 3) + 0.30 * scar[i];
            else weak[i] = 0.62 * Hash.noise2(seed, "ruin-roof", x, z, wave) + 0.16 * Hash.noise2(seed, "ruin-fray", x, z, 3)
                    + 0.30 * scar[i] + 0.14 * far / 12;
            all.add(weak[i]);
        }
        if (all.isEmpty()) return;
        all.sort(null);
        for (int z = 0; z < g.sz; z++) for (int x = 0; x < g.sx; x++) {
            int i = z * g.sx + x;
            if (weak[i] < 0) continue;
            double share = loss;
            // A tower is already open along its cut. Its floors and stairs are the way up what is left.
            if (whole != null && whole.inTower(i)) share *= 0.3;
            for (int[] s : layers(x, z, from, to)) {
                if (whole != null && whole.cap(i, s[0])) continue;
                if (weak[i] < all.get(Math.min(all.size() - 1, (int) ((1 - share) * all.size())))) break;
                for (int y = s[1]; y <= s[0]; y++) g.clear(x, y, z);
                share *= punch;
            }
        }
    }

    /** The spans over a column's floor from the top down, as {top, bottom}. */
    private List<int[]> layers(int x, int z, int from, int to) {
        List<int[]> out = new ArrayList<>();
        for (int y = g.sy - 1; y >= from; y--) {
            if (!RuinGrid.solid(g.was[g.at(x, y, z)]) || g.apart[g.at(x, y, z)]) continue;
            int low = y;
            while (low > g.ground && RuinGrid.solid(g.was[g.at(x, low - 1, z)])) low--;
            if (low > g.ground && low >= from && low < to && y - low < THIN && g.hang[g.at(x, low, z)] >= SPAN) out.add(new int[]{y, low});
            y = low;
        }
        return out;
    }
}
