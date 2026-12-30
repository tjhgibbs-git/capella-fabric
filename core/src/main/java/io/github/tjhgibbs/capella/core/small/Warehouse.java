package io.github.tjhgibbs.capella.core.small;

import io.github.tjhgibbs.capella.core.params.BuildingParams;
import io.github.tjhgibbs.capella.core.params.Params;

import java.util.ArrayList;
import java.util.List;

/**
 * A stone harbour store, gable end to the water: an arcade on the quay, a loading door on every floor under one hoist,
 * and a steep loft over all. Inside, goods stand between rows of posts round a hoist well that drops through the floors,
 * and stairs at opposite ends keep the way round open. What each floor holds decides how it plays: see {@link Stock}.
 */
final class Warehouse extends Yard {
    static final int STOREY = 5;

    /** What a floor is given over to. */
    enum Stock {
        GROUND,
        /** Tall boarded bins with lanes between them. */
        BINS,
        /** The floor over the bins: gangways, with the open bins to fall into. */
        GANGWAYS,
        /** A maze of heaps. */
        SACKS,
        /** Ranks of casks across the building. */
        CASKS,
        /** Long shelves, long lines of sight. */
        RACKS,
        /** Little floor: a gallery round a great well, and bridges. */
        WELL
    }

    /** Planes of the landward and seaward walls. */
    final int a, b;
    /** Half the width, wall to centre. */
    final int hw;
    final int n, eaves, loft;
    final int[] bays;
    final Stock[] stock;
    /** Rows of posts stand this far from the centre; 0 for none. */
    final int row;
    final boolean loggia, turret, twoStairs, office;
    /** Hoist well: x0..x1, |z| to {@code wellHalf}. */
    final int well0, well1, wellHalf;
    final int stairWidth;

    Warehouse(BuildingParams p) {
        super(p);
        int apron = Math.max(3, Math.min(9, Math.round(l / 6f)));
        a = 1;
        b = l - 1 - apron;
        hw = (w - 1) / 2;
        n = Math.max(1, h / STOREY);
        loft = q + n * STOREY;
        // Heights between whole storeys go into the loft, as a low wall under its roof.
        eaves = q + h;
        int nb = Math.max(2, Math.round((b - a) / 5f));
        bays = new int[nb + 1];
        for (int i = 0; i <= nb; i++) bays[i] = a + Math.round(i * (b - a) / (float) nb);
        row = hw >= 11 ? 4 : hw >= 7 ? 3 : 0;
        loggia = l >= 25 && n > 1;
        turret = hw >= 10 && l >= 33;
        twoStairs = l >= 29;
        office = l >= 25 && hw >= 7;
        stairWidth = hw >= 10 ? 2 : 1;
        int mid = nb / 2;
        // In a short store the well is small and dead centre, to leave a way past it at both ends.
        boolean snug = b - a < 20;
        well0 = snug ? (a + b) / 2 - 1 : bays[mid] + 1;
        well1 = snug ? well0 + 2 : Math.min(bays[mid + 1] - 1, well0 + (hw >= 10 ? 4 : 2));
        wellHalf = hw >= 10 && !snug ? 2 : 1;
        stock = stock();
    }

    private Stock[] stock() {
        Stock[] out = new Stock[n];
        out[0] = Stock.GROUND;
        List<Stock> left = new ArrayList<>(List.of(Stock.SACKS, Stock.RACKS, Stock.CASKS));
        if (hw >= 7 && l >= 29) left.add(1, Stock.WELL);
        int i = 1;
        if (n >= 5 && row > 0 && l >= 25) {
            out[i++] = Stock.BINS;
            out[i++] = Stock.GANGWAYS;
        }
        // A great well at the top would only be another loft; keep it for the middle of the climb.
        for (; i < n; i++) {
            if (left.isEmpty()) left.addAll(List.of(Stock.CASKS, Stock.SACKS, Stock.RACKS));
            int k = (int) (chance("stock", i, 0, 0) * left.size());
            out[i] = left.remove(Math.min(k, left.size() - 1));
        }
        return out;
    }

    int level(int i) {
        return q + i * STOREY;
    }

    @Override
    void build() {
        quay(0, l - 1, -hw - 3, hw + 3, (x, z) -> q);
        quayFace(new Face(true, -hw - 3, -1), 0, l - 1, 7);
        quayFace(new Face(true, hw + 3, 1), 0, l - 1, 7);
        quayFace(new Face(false, l - 1, 1), -hw - 3, hw + 3, 6);
        landSteps(0, hw >= 10 ? 2 : 1);
        shell();
        for (int i = 1; i <= n; i++) floor(i);
        int ridge = roof(a, b, -hw, hw, eaves);
        gable(new Face(false, a, -1));
        gable(new Face(false, b, 1));
        dormers();
        windows();
        landwardFront();
        seawardFront();
        if (turret) turret();
        posts();
        stairs();
        loft(ridge);
        well();
        new WarehouseStores(this).fill();
        lights();
        apron();
    }

    // ---- Shell --------------------------------------------------------------------------------

    private void shell() {
        for (int x = a; x <= b; x++) for (int z = -hw; z <= hw; z++) {
            boolean edge = x == a || x == b || Math.abs(z) == hw;
            if (!edge) {
                boolean border = x == a + 1 || x == b - 1 || Math.abs(z) == hw - 1;
                m.set(x, q - 1, z, (border ? s.floorBorder : s.floorField).block(seed, x, q - 1, z, 0));
                continue;
            }
            boolean corner = (x == a || x == b) && Math.abs(z) == hw;
            for (int y = q; y < eaves; y++) {
                if (corner && (y - q) % 2 == 0) trim(x, y, z);
                else if (y < q + 2) plinth(x, y, z);
                else stone(x, y, z);
            }
        }
        for (int side : new int[]{-1, 1}) {
            Face f = new Face(true, side * hw, side);
            for (int u = a; u <= b; u++) {
                f.ledge(u, q, 1, false);
                if (n > 1) f.ledge(u, level(1) - 1, 1, true);
                f.ledge(u, eaves - 1, 1, true);
            }
            for (int k = 0; k < bays.length; k++) {
                int u = bays[k];
                if (k == 0) u++;
                if (k == bays.length - 1) u--;
                f.buttress(u, 0, q, eaves - 2, hw >= 10 ? 2 : 1, 0);
            }
            if (n > 1) for (int k = 0; k + 1 < bays.length; k++) giantArch(f, bays[k] + (k == 0 ? 2 : 1), bays[k + 1] - (k + 2 == bays.length ? 2 : 1), eaves);
        }
    }

    /** One tall blind arch from buttress to buttress, so that the storeys read as a single order. */
    private void giantArch(Face f, int u0, int u1, int head) {
        for (int u = u0; u <= u1; u++) {
            int t = Math.min(u - u0, u1 - u), low = head - 2 - (t == 0 ? 1 : 0);
            for (int y = head - 2; y > low; y--) f.stone(u, y, 1);
            if (t < 2 && u0 + t < u1 - t) trimStairs(f.x(u, 1), low, f.z(u, 1), u - u0 < u1 - u ? f.minus : f.plus, true);
            else f.trim(u, low, 1);
        }
    }

    /** Two lights under one pointed head, filling a bay between {@code u0} and {@code u1}. */
    private void lights(Face f, int u0, int u1, int y) {
        int mid = u0 + (u1 - u0) / 2;
        if (u1 - u0 < 3) {
            f.window(mid, 0, y, y + 1, 1, 0, 0, 0, "minecraft:glass_pane");
            return;
        }
        boolean odd = (u1 - u0) % 2 == 0;
        int a0 = odd ? mid - 1 : mid, a1 = mid + 1;
        for (int u = a0 - 1; u <= a1 + 1; u++) {
            boolean jamb = u < a0 || u > a1;
            for (int v = y; v <= y + 2; v++) {
                if (jamb) {
                    if (v != y + 1) f.trim(u, v, 0);
                } else if (odd && u == mid) trimWall(f.x(u, 0), v, f.z(u, 0));
                else if (v < y + 2) f.set(u, v, 0, "minecraft:glass_pane");
                else trimStairs(f.x(u, 0), v, f.z(u, 0), u == a0 ? f.minus : f.plus, true);
            }
            if (!jamb && f.air(u, y - 1, 1)) f.ledge(u, y - 1, 1, true);
        }
        if (odd) f.trim(mid, y + 2, 0);
    }

    /** Crow-stepped gable over an end wall, a string course at its foot and a light in its head. */
    private void gable(Face f) {
        for (int z = -hw; z <= hw; z++) {
            int d = hw + 1 - Math.abs(z), step = Math.min(hw + 1, 2 * ((d + 1) / 2)), top = eaves + step + 1;
            for (int y = eaves; y <= top; y++) {
                if (y >= top - 1) f.trim(z, y, 0);
                else f.stone(z, y, 0);
            }
            trimSlab(f.x(z, 0), top + 1, z, false);
            f.ledge(z, eaves - 1, 1, true);
        }
        // The kneelers the steps start from.
        for (int side : new int[]{-1, 1}) {
            f.trim(side * (hw + 1), eaves - 1, 0);
            f.trim(side * (hw + 1), eaves, 0);
            trimSlab(f.x(0, 0), eaves + 1, side * (hw + 1), false);
        }
        int top = eaves + hw + 2;
        trimWall(f.x(0, 0), top + 1, 0);
        trimWall(f.x(0, 0), top + 2, 0);
    }

    private boolean byWell(int x) {
        return x >= well0 - 3 && x <= well1 + 3;
    }

    private boolean byCockStair(int x) {
        if (cockLoft()) for (int[] f : cockStairs()) if (x >= Math.min(f[0], f[0] + 6 * f[1]) - 3 && x <= Math.max(f[0], f[0] + 6 * f[1]) + 3) return true;
        return false;
    }

    /** Whether the cheeks of a dormer here would stand in a stair that comes up to the loft under it. */
    private boolean overStair(int x, int side) {
        for (int dx = -1; dx <= 1; dx++) for (int o = hw - 4; o < hw; o++) if (stairwell(x + dx, side * o)) return true;
        return false;
    }

    private void dormers() {
        if (hw < 6) return;
        for (int k = 1; k + 2 < bays.length; k += 2) {
            int x = (bays[k] + bays[k + 1]) / 2;
            // Their cheeks come down to the floor, and in a narrow loft would close the way past the well.
            if (hw < 10 && byWell(x)) continue;
            for (int side : new int[]{-1, 1}) if (!(turret && side < 0 && x < a + 10) && !overStair(x, side)) dormer(x, side, -hw, hw, eaves);
        }
        // A steep roof has a second row of lights, over the upper loft.
        if (hw >= 11) for (int k = 2; k + 2 < bays.length; k += 2) for (int side : new int[]{-1, 1}) {
            int x = (bays[k] + bays[k + 1]) / 2;
            if (!byWell(x) && !byCockStair(x) && !(turret && side < 0 && x < a + 10)) dormer(x, side, -hw + 6, hw - 6, eaves + 6);
        }
    }

    private void windows() {
        for (int i = 0; i < n; i++) {
            int y = level(i) + 1;
            for (int side : new int[]{-1, 1}) {
                Face f = new Face(true, side * hw, side);
                for (int k = 0; k + 1 < bays.length; k++) {
                    int u = (bays[k] + bays[k + 1]) / 2;
                    if (i == 0 && k == sideDoorBay()) continue;
                    if (i == 0) {
                        // Barred lights in a blind arch: nobody climbs in from the quay.
                        for (int v = y; v <= y + 1; v++) f.set(u, v, 0, "minecraft:iron_bars");
                        for (int t = -1; t <= 1; t++) f.trim(u + t, y + 2, 0);
                        for (int t : new int[]{-1, 1}) for (int v = y - 1; v <= y + 1; v++) f.trim(u + t, v, 0);
                        f.ledge(u, y + 2, 1, true);
                    } else if (stock[i] == Stock.BINS) {
                        // Grain wants air, not light.
                        if (k % 2 == 1) f.window(u, 0, y, y + 1, 1, 0, 0, 0, "minecraft:iron_bars");
                    } else lights(f, bays[k] + 1, bays[k + 1] - 1, i == n - 1 ? y - 1 : y);
                }
            }
        }
        if (l >= 25) for (int side : new int[]{-1, 1}) {
            // A side door to the strip of quay along the wall.
            int u = (bays[sideDoorBay()] + bays[sideDoorBay() + 1]) / 2;
            doorway(new Face(true, side * hw, side), u);
        }
    }

    int sideDoorBay() {
        return l >= 25 ? (bays.length - 1) / 2 : -1;
    }

    /** A plank door in a dressed frame, with a hood over it. */
    private void doorway(Face f, int u) {
        for (int t = -1; t <= 1; t++) {
            for (int y = q; y <= q + 2; y++) f.trim(u + t, y, 0);
            f.clear(u + t, q, 1);
            f.ledge(u + t, q + 2, 1, true);
        }
        f.set(u, q, 0, s.door, "facing", f.inward, "half", "lower", "hinge", "left", "open", "false");
        f.set(u, q + 1, 0, s.door, "facing", f.inward, "half", "upper", "hinge", "left", "open", "false");
    }

    // ---- Fronts -------------------------------------------------------------------------------

    private void landwardFront() {
        Face f = new Face(false, a, -1);
        for (int z = -hw; z <= hw; z++) {
            if (n > 1) f.ledge(z, level(1) - 1, 1, true);
            f.ledge(z, loft - 1, 1, true);
        }
        // Piers divide the front into the door's bay, a bay of lights and the stair tower.
        int in = hw >= 10 ? 4 : hw >= 7 ? 3 : 0;
        for (int side : new int[]{-1, 1}) {
            f.buttress(side * hw, 0, q, turret && side < 0 ? loft + 8 : loft - 2, 1, 0);
            if (in == 0) continue;
            f.buttress(side * (in + (turret && side < 0 ? 2 : 0)), 0, q, turret && side < 0 ? loft + 8 : loft - 2, 1, 0);
        }
        if (n > 1 && in > 0) {
            if (!turret) giantArch(f, -in + 1, in - 1, loft);
            else giantArch(f, -in - 1, in - 1, loft);
            for (int side : new int[]{-1, 1}) if (!(turret && side < 0)) giantArch(f, side < 0 ? -hw + 1 : in + 1, side < 0 ? -in - 1 : hw - 1, loft);
        }
        // Cart door: a pointed arch with its leaves swung back.
        int half = hw >= 10 ? 2 : 1;
        f.arch(0, half, q, q + 2, half + 1, 0, 0);
        for (int t = -half - 2; t <= half + 2; t++) if (Math.abs(t) > half) for (int y = q; y <= q + 2; y++) {
            f.set(t, y, 1, s.timberTrapdoor, "facing", f.outward, "open", "true", "half", "bottom");
        }
        for (int i = 1; i < n; i++) {
            int y = level(i) + (i == n - 1 ? 0 : 1);
            int c = turret ? -1 : 0;
            if (in == 0) f.window(0, 0, y, y + 1, 1, 0, 0, 0, "minecraft:glass_pane");
            else lights(f, c - 2, c + 2, y);
            for (int side : new int[]{-1, 1}) if (in > 0 && !(turret && side < 0)) {
                int u = side * ((in + hw) / 2);
                lights(f, u - 1 - hw % 2, u + 2 - hw % 2, y);
            }
        }
        if (hw >= 7) f.rose(0, eaves + 5, 1, 0, 0, 0);
        else f.window(0, 0, eaves + 1, eaves + 2, 1, 0, 0, 0, "minecraft:glass_pane");
        f.set(-half - 1, q + 4, 1, "minecraft:lantern", "hanging", "true");
        // Whole blocks for corbels: a lantern will not hang from the underside of a stair.
        f.trim(-half - 1, q + 5, 1);
        f.set(half + 1, q + 4, 1, "minecraft:lantern", "hanging", "true");
        f.trim(half + 1, q + 5, 1);
    }

    /** Arcade on the quay, loading doors one over another, windows either side, and the hoist's hood in the gable. */
    private void seawardFront() {
        Face f = new Face(false, b, 1);
        for (int z = -hw; z <= hw; z++) for (int i = 1; i <= n; i++) f.ledge(z, level(i) - 1, 1, true);
        int[] piers = hw >= 10 ? new int[]{3, 8} : hw >= 7 ? new int[]{3} : new int[0];
        for (int u : piers) for (int side : new int[]{-1, 1}) f.buttress(side * u, 0, q, eaves - 3, 1, 0);
        for (int side : new int[]{-1, 1}) f.buttress(side * hw, 0, q, eaves - 3, 1, 0);
        // The ground floor opens by arches between those piers.
        f.arch(0, hw >= 7 ? 2 : 1, q, q + 2, 2, 0, 0);
        if (loggia) {
            if (hw >= 10) for (int side : new int[]{-1, 1}) f.arch(side * 5, 1, q, q + 2, 2, 0, 0);
            else if (hw >= 7) for (int side : new int[]{-1, 1}) f.arch(side * 5, 1, q, q + 2, 1, 0, 0);
        }
        for (int i = 1; i <= n; i++) {
            int y = level(i);
            for (int t = -2; t <= 2; t++) for (int v = y; v <= y + 3; v++) if (Math.abs(t) == 2 || v == y + 3) f.trim(t, v, 0);
            for (int t = -1; t <= 1; t++) {
                for (int v = y; v <= y + 2; v++) f.clear(t, v, 0);
                trimSlab(f.x(t, 1), y - 1, t, true);
            }
            for (int t : new int[]{-2, 2}) for (int v = y; v <= y + 2; v++) {
                f.set(t, v, 1, s.timberTrapdoor, "facing", f.outward, "open", "true", "half", "bottom");
            }
            f.ledge(-2, y - 1, 1, true);
            f.ledge(2, y - 1, 1, true);
            if (i < n) for (int side : new int[]{-1, 1}) {
                int u = side * (hw >= 7 ? 5 : 4);
                if (Math.abs(u) < hw - 1 + (hw < 7 ? 1 : 0)) f.window(u, 0, y + 1, y + 2, 1, 0, 0, 0, "minecraft:glass_pane");
                if (hw >= 12) f.window(side * 10, 0, y + 1, y + 2, 1, 0, 0, 0, "minecraft:glass_pane");
            }
        }
        if (hw >= 9) f.rose(0, eaves + 7, 1, 0, 0, 0);
        if (hw >= 9) for (int side : new int[]{-1, 1}) f.window(side * 5, 0, eaves + 1, eaves + 2, 1, 0, 0, 0, "minecraft:glass_pane");
        if (crane) hoist(f);
    }

    /** A gabled hood over the topmost door with the hoist beam under it, a load on the hook. */
    private void hoist(Face f) {
        int y = loft + 4;
        for (int d = -3; d <= 3; d++) f.set(0, y, d, s.timberLog, "axis", "x");
        for (int d = 1; d <= 3; d++) for (int t = -2; t <= 2; t++) {
            int cap = y + 2 - Math.abs(t);
            int x = f.x(t, d);
            if (t == 0) {
                m.set(x, y + 1, t, s.lining);
                m.set(x, cap, t, s.roof.block(seed, x, cap, t, 0));
                m.slab(x, cap + 1, t, s.ridge.slab(seed, x, cap + 1, t, 0), false);
            } else m.stairs(x, cap, t, s.roof.stairs(seed, x, cap, t, 0), t < 0 ? "south" : "north", false);
        }
        for (int t : new int[]{-1, 1}) f.set(t, y, 1, s.timberStairs, "facing", f.inward, "half", "top");
        int load = q + Math.max(3, Math.min(h - 3, h / 2));
        for (int v = load + 1; v < y; v++) chain(f.x(0, 2), v, 0);
        f.set(0, load, 2, "minecraft:barrel", "facing", "up");
    }

    private void apron() {
        int x = l - 2;
        for (int z : new int[]{-hw, 0, hw}) HarbourKit.bollard(m, s, x, q, z);
        for (int side : new int[]{-1, 1}) lamp(l - 2, q, side * (hw + 2));
        if (!furnish || b + 5 > l - 2) return;
        Goods g = new Goods(this);
        g.crate(b + 3, b + 4, hw - 3, hw - 2, q, 2);
        g.casks(b + 3, b + 4, -hw + 1, -hw + 3, q, 2, false);
    }

    // ---- Floors -------------------------------------------------------------------------------

    /** Whether this place is taken up by a stair (its enclosing partitions included). */
    boolean stairwell(int x, int z) {
        if (turret && x <= a + 6 && z <= -hw + 6) return true;
        if (!turret && x <= a + 5 && z <= -hw + 2 * stairWidth + 2) return true;
        return twoStairs && x >= seaStair() - 4 && x <= seaStair() && z >= hw - 2 * stairWidth - 2;
    }

    /** Foot of the seaward stair, which climbs landwards from there. */
    int seaStair() {
        return loggia ? b - 6 : b - 3;
    }

    boolean inWell(int i, int x, int z) {
        if (i >= 1 && i < n && stock[i] == Stock.WELL) return x >= greatWell0() && x <= greatWell1() && Math.abs(z) <= row + (hw >= 10 ? 2 : 0) - (row == 0 ? 0 : 1) && !bridge(x);
        return i <= n && x >= well0 && x <= well1 && Math.abs(z) <= wellHalf;
    }

    /** Whether there is a bin in this bay of the bin floor: clear of the stairs, the hoist and the loading door. */
    boolean binAt(int k, int side) {
        int x0 = bays[k] + 1, x1 = bays[k + 1] - 1, o0 = row - 1, o1 = hw - 3;
        if (x1 - x0 < 2 || o1 - o0 < 2 || x1 > b - 3) return false;
        for (int x = x0 - 1; x <= x1 + 1; x++) for (int o = o0 - 1; o <= o1 + 1; o++) {
            // Clear of the well's rails too, or the lane between would be shut at both ends.
            if (stairwell(x, side * o) || x >= well0 - 2 && x <= well1 + 2 && o <= wellHalf + 2) return false;
        }
        return true;
    }

    /** Inside the boards of a bin. */
    private boolean inBin(int x, int z) {
        if (Math.abs(z) < row || Math.abs(z) > hw - 4) return false;
        for (int k = 0; k + 1 < bays.length; k++) if (x > bays[k] + 1 && x < bays[k + 1] - 1) return binAt(k, z < 0 ? -1 : 1);
        return false;
    }

    int greatWell0() {
        return Math.min(well0, a + 9);
    }

    int greatWell1() {
        return Math.max(well1, b - 9 - (loggia ? 3 : 0));
    }

    /** Gangways over the great well, either side of the hoist. */
    private boolean bridge(int x) {
        return x == well0 - 2 || x == well0 - 1 || x == well1 + 1 || x == well1 + 2;
    }

    private void floor(int i) {
        int y = level(i) - 1;
        for (int x = a + 1; x < b; x++) for (int z = -hw + 1; z < hw; z++) {
            if (stairwell(x, z) || inWell(i, x, z) || i < n && stock[i] == Stock.GANGWAYS && inBin(x, z)) continue;
            if (isBay(x)) log(x, y, z, "z");
            else plank(x, y, z);
        }
        // Rails, with a gap on the landward side of the small well where the hoist is worked.
        int g = i < n && stock[i] == Stock.WELL ? 1 : 0;
        for (int x = a + 1; x < b; x++) for (int z = -hw + 1; z < hw; z++) {
            if (stairwell(x, z) || inWell(i, x, z) || g == 1 && bridge(x)) continue;
            boolean by = inWell(i, x + 1, z) || inWell(i, x - 1, z) || inWell(i, x, z + 1) || inWell(i, x, z - 1);
            if (by && !(z == 0 && x < well0)) fence(x, y + 1, z);
        }
    }

    boolean isBay(int x) {
        for (int k : bays) if (k == x) return true;
        return false;
    }

    /** Posts on every bay line with bolsters under the joists. Bins need none: their walls carry the floor. */
    private void posts() {
        if (row == 0) return;
        for (int i = 0; i < n; i++) {
            int top = level(i + 1) - 1;
            for (int k = 1; k + 1 < bays.length; k++) for (int side : new int[]{-1, 1}) {
                int x = bays[k], z = side * row;
                if (stairwell(x, z) || m.air(x, top, z) || m.air(x, level(i) - 1, z)) continue;
                for (int y = level(i); y < top; y++) log(x, y, z, "y");
                for (int d : new int[]{-1, 1}) if (m.air(x, top - 1, z + d)) m.stairs(x, top - 1, z + d, s.timberStairs, d > 0 ? "north" : "south", true);
            }
        }
    }

    private void stairs() {
        for (int i = 0; i < n; i++) {
            if (!turret) enclosed(a + 1, 1, level(i), -hw + 1, 1);
            if (twoStairs) enclosed(seaStair(), -1, level(i), hw - 1, -1);
        }
        if (!turret) head(a + 1, 1, -hw + 1, 1);
        if (twoStairs) head(seaStair(), -1, hw - 1, -1);
    }

    /**
     * A stair behind a boarded partition, open at its foot. The first flight is against the wall, at z0, and the second
     * further in, so that nobody comes up into the loft under the eaves.
     */
    private void enclosed(int x0, int dir, int y, int z0, int in) {
        dogleg(x0, dir, y, z0, in, stairWidth, s.timberStairs, s.timber);
        int zp = z0 + in * (2 * stairWidth + 1);
        for (int k = 1; k <= 4; k++) for (int v = 0; v < STOREY; v++) {
            if (k == 1 || k == 4) log(x0 + dir * k, y + v, zp, "y");
            else m.set(x0 + dir * k, y + v, zp, s.lining);
        }
        // Landing over the foot, on every storey this stair reaches.
        for (int k = 0; k <= 2 * stairWidth + 1; k++) plank(x0, y + STOREY - 1, z0 + in * k);
        for (int k = stairWidth; k <= 2 * stairWidth; k++) plank(x0 + dir, y + STOREY - 1, z0 + in * k);
    }

    /** Boards and a rail round the last flight's opening in the loft. */
    private void head(int x0, int dir, int z0, int in) {
        for (int k = 0; k < stairWidth; k++) {
            plank(x0 + dir, loft - 1, z0 + in * k);
            fence(x0 + dir, loft, z0 + in * k);
        }
        int zp = z0 + in * (2 * stairWidth + 1);
        for (int k = 1; k <= 4; k++) {
            plank(x0 + dir * k, loft - 1, zp);
            fence(x0 + dir * k, loft, zp);
        }
    }

    /** A square stair tower in the landward corner, lit by slits, standing clear of the roof under a steep cap. */
    private void turret() {
        int x1 = a + 6, z0 = -hw, z1 = -hw + 6, top = loft + 15;
        for (int x = a; x <= x1; x++) for (int z = z0; z <= z1; z++) {
            boolean edge = x == a || x == x1 || z == z0 || z == z1, corner = (x == a || x == x1) && (z == z0 || z == z1);
            for (int y = q; y < top; y++) {
                if (!edge) m.clear(x, y, z);
                else if (corner && (y - q) % 2 == 0) trim(x, y, z);
                else if (x == a || z == z0 || y >= eaves) stone(x, y, z);
                else m.set(x, y, z, s.wall.block(seed, x, y, z, 0));
            }
        }
        // The stair goes on past the loft for two more turns, to a lookout over the roofs.
        int look = loft + 2 * STOREY;
        for (int y = q; y < look; y += STOREY) {
            dogleg(a + 1, 1, y, z0 + 1, 1, 2, s.trim.stairs(seed, a, y, z0, 0), s.trim.block(seed, a, y, z0, 0));
            for (int z = z0 + 1; z < z1; z++) trim(a + 1, y + STOREY - 1, z);
            for (int z = z0 + 3; z < z1; z++) trim(a + 2, y + STOREY - 1, z);
            if (y > loft) continue;
            for (int v = y; v <= y + 2; v++) {
                m.clear(a + 1, v, z1);
                trim(a + 2, v, z1);
            }
            trim(a + 1, y + 3, z1);
            plank(a + 1, y - 1, z1);
        }
        for (int x = a + 2; x <= a + 3; x++) for (int z = z0 + 1; z <= z0 + 2; z++) trim(x, look - 1, z);
        for (int z = z0 + 1; z <= z0 + 3; z++) fence(a + 3, look, z);
        fence(a + 4, look, z0 + 3);
        Face west = new Face(false, a, -1), north = new Face(true, z0, -1);
        for (int y = q + 6; y < look - 1; y += 5) {
            for (int v = y; v <= y + 1; v++) {
                west.set(z0 + 3, v, 0, "minecraft:iron_bars");
                north.set(a + 4, v, 0, "minecraft:iron_bars");
            }
        }
        // The lookout: paired openings each way under a corbelled eave.
        for (int side = 0; side < 4; side++) {
            Face f = side == 0 ? west : side == 1 ? north : side == 2 ? new Face(false, x1, 1) : new Face(true, z1, 1);
            int c = side % 2 == 0 ? z0 + 3 : a + 3;
            for (int t = -3; t <= 3; t++) {
                f.ledge(c + t, look - 1, 1, true);
                f.trim(c + t, look - 1, 0);
                f.ledge(c + t, top - 1, 1, true);
            }
            for (int t : new int[]{-1, 1}) f.arch(c + t, 0, look + 1, look + 2, 1, 0, 0);
            f.trim(c, look + 3, 0);
        }
        spire(a, x1, z0, z1, top, true);
        // A tie across the foot of the spire, and the lantern on it.
        for (int x = a + 1; x < x1; x++) log(x, top, z0 + 3, "x");
        if (furnish) hang(a + 3, top, z0 + 3, 1);
    }

    // ---- The loft -----------------------------------------------------------------------------

    private int cockHalf() {
        return Math.min(hw - 3, hw - 7 + eaves - loft);
    }

    private int cockStart() {
        return bays[1] + (turret ? 2 : 0);
    }

    private int cockEnd() {
        return bays[bays.length - 2];
    }

    /** Whether there is a second loft: the roof must be broad enough for a lane past the well, and a stair must find room beside the well. */
    boolean cockLoft() {
        return cockHalf() >= wellHalf + 3 && cockEnd() - cockStart() >= 12 && !cockStairs().isEmpty();
    }

    /** Foot, direction and near side of each stair to the second loft: by the middle, or outside the well's rails. */
    List<int[]> cockStairs() {
        int x0 = cockStart(), x1 = cockEnd();
        List<int[]> out = new ArrayList<>();
        for (int side : new int[]{1, -1}) {
            int foot = side > 0 ? Math.min(x0 + 3, x1 - 8) : x1 - 3, top = foot + side * 6;
            if (top <= x0 || top >= x1) continue;
            boolean beside = Math.max(foot, top) >= well0 - 2 && Math.min(foot, top) <= well1 + 2;
            int near = beside ? wellHalf + 2 : 1;
            if (beside && near + 1 >= cockHalf()) continue;
            out.add(new int[]{foot, side, side > 0 ? near : -near - 1});
        }
        return out;
    }

    /** Open trusses, a windlass by the loading door, and in a broad roof a second loft up among the collars. */
    private void loft(int ridge) {
        int knee = eaves - loft, half = cockHalf();
        boolean cock = cockLoft();
        int deck = loft + 6;
        for (int k = 1; k + 1 < bays.length; k++) {
            int x = bays[k];
            if (!cock) {
                if (hw + knee >= 5) {
                    int c = loft + 3 + (hw + knee >= 7 ? 1 : 0);
                    for (int z = -hw; z <= hw; z++) if (c < roofTop(z, -hw, hw, eaves) - 1) log(x, c, z, "z");
                    for (int y = c + 1; y < ridge - 2; y++) log(x, y, 0, "y");
                }
                continue;
            }
            for (int side : new int[]{-1, 1}) {
                if (stairwell(x, side * half)) continue;
                for (int y = loft; y < deck - 1; y++) log(x, y, side * half, "y");
            }
        }
        if (!cock) return;
        int x0 = cockStart(), x1 = cockEnd();
        for (int x = x0; x <= x1; x++) for (int z = -half; z <= half; z++) {
            if (x >= well0 && x <= well1 && Math.abs(z) <= wellHalf) continue;
            if (Math.abs(z) == half || isBay(x)) log(x, deck - 1, z, isBay(x) ? "z" : "x");
            else plank(x, deck - 1, z);
            boolean end = x == x0 || x == x1, edge = Math.abs(z) == half;
            if (edge || end && z != 0) fence(x, deck, z);
        }
        for (int x = well0 - 1; x <= well1 + 1; x++) for (int z = -wellHalf - 1; z <= wellHalf + 1; z++) {
            boolean in = x >= well0 && x <= well1 && Math.abs(z) <= wellHalf;
            if (!in && Math.abs(z) < half && !(z == 0 && x < well0)) fence(x, deck, z);
        }
        for (int[] f : cockStairs()) {
            flight(f[0], loft, f[2], f[1] > 0 ? "east" : "west", 6, 2, s.timberStairs);
            int rail = f[2] > 0 ? f[2] - 1 : f[2] + 2;
            for (int i = 2; i < 6; i++) {
                int x = f[0] + f[1] * i;
                if (!m.air(x, deck - 1, rail)) fence(x, deck, rail);
            }
        }
        for (int k = 1; k + 1 < bays.length; k++) for (int y = deck + 3; y < ridge - 2; y++) if (y == deck + 3) {
            for (int z = -hw; z <= hw; z++) if (y < roofTop(z, -hw, hw, eaves) - 1) log(bays[k], y, z, "z");
        } else log(bays[k], y, 0, "y");
    }

    /** The well's own hoist: a drum over the loft floor, a chain all the way down and a load part of the way. */
    private void well() {
        boolean cock = cockLoft();
        int cx = (well0 + well1) / 2, top = loft + (cock ? 9 : 4);
        if (hw < 5) return;
        int beam = Math.min(top, roofTop(0, -hw, hw, eaves) - 3);
        for (int z = -hw; z <= hw; z++) if (beam < roofTop(z, -hw, hw, eaves) - 1) log(cx, beam, z, "z");
        if (!crane) return;
        int load = level(Math.max(0, n / 2)) + 1;
        if (n == 1) load = q + 3;
        for (int y = load + 1; y < beam; y++) chain(cx, y, 0);
        m.set(cx, load, 0, "minecraft:barrel", "facing", "up");
        m.set(cx, load - 1, 0, s.timberSlab, "type", "top");
    }

    private void lights() {
        for (int i = 0; i < n; i++) {
            int top = level(i + 1) - 1;
            for (int k = 0; k + 1 < bays.length; k++) {
                // Every other bay is left dark, a different one on each floor.
                if ((k + i) % 2 == 0 && bays.length > 4) continue;
                int x = (bays[k] + bays[k + 1]) / 2;
                for (int z : row >= 4 ? new int[]{-row - 2, row + 2} : new int[]{0}) {
                    if (!stairwell(x, z)) lantern(x, top - 1, z);
                }
            }
        }
        for (int k = 1; k + 1 < bays.length; k += 2) {
            int x = bays[k];
            boolean cock = cockLoft();
            int y = cock ? loft + 4 : loft + 2 + (hw + eaves - loft >= 7 ? 1 : 0), z = cock ? cockHalf() - 1 : 1;
            lantern(x, y, z);
        }
        if (loggia) for (int side : new int[]{-1, 1}) if (hw >= 7) hang(b - 2, level(1) - 1, side * 3, 0);
    }
}
