package io.github.tjhgibbs.capella.core.small;

import io.github.tjhgibbs.capella.core.params.BuildingParams;
import io.github.tjhgibbs.capella.core.params.Params;

/**
 * Halls for building and laying up galleys, side by side behind one front: each has a berth down the middle that runs
 * out through a great pointed gate, quays along it, and galleries over them. Arches in every tier join a hall to the
 * next, stairs at both ends join the tiers, and a walk among the roof trusses comes out by dormers on the leads between
 * the roofs. The halls take turns at holding a hull, stores and open water ({@link BoatHallFittings}).
 */
final class BoatHall extends Yard {
    enum Use { HULL, STORES, WATER }

    /** Halls, and the clear half-width of one: its walls stand at hw + 1 from its middle. */
    final int n, hw;
    /** Planes of the landward and seaward fronts. */
    final int a, b;
    final int bay, bays;
    /** Half-width of the berth; first x of it. */
    final int c, head;
    final boolean piers, highWalk;
    /** Standing levels: the quay, the galleries, and last the leads. */
    final int[] level;
    /** Inner edge of the galleries, their rail on it, and the places a flight takes along the wall. */
    final int edge, wallLane, flightWidth;
    final int margin, base;

    BoatHall(BuildingParams p) {
        super(p);
        n = p.integer(Params.HALL_BAYS);
        hw = (w - 1) / 2;
        margin = hw >= 8 ? 4 : 2;
        a = l < 40 ? 2 : 3;
        int room = l - 1 - a - (l < 40 ? 3 : l < 60 ? 5 : 6), best = 6;
        for (int size : hw >= 9 ? new int[]{8, 10} : new int[]{6, 8}) {
            if (room / size >= 3 && (room % size < room % best || best == 6 && hw >= 9 && room >= 24)) best = size;
        }
        bay = best;
        bays = room / bay;
        b = a + bays * bay;
        c = Math.round((w - 1) / 4f);
        head = a + Math.max(6, (b - a) / 5) + 1;
        piers = hw >= 7;
        highWalk = hw >= 7;
        int tiers = Math.max(2, (int) Math.ceil(h / 8.01));
        level = new int[tiers + 1];
        for (int i = 0; i <= tiers; i++) level[i] = q + Math.round(i * h / (float) tiers);
        base = q + h;
        edge = hw - (hw >= 15 ? 5 : hw >= 11 ? 4 : hw >= 7 ? 3 : 2);
        wallLane = piers ? hw - 1 : hw;
        flightWidth = hw >= 11 ? 2 : 1;
    }

    int centre(int i) {
        return (2 * i - n + 1) * (hw + 1);
    }

    /** Wall lines, 0 .. n. */
    int wallLine(int i) {
        return (2 * i - n) * (hw + 1);
    }

    Use use(int i) {
        boolean ship = p.get(Params.HULL_STAGE) != Params.HullStage.EMPTY;
        if (i % 2 == 0) return ship ? Use.HULL : Use.WATER;
        return n >= 3 && i % 4 == 1 ? Use.STORES : Use.WATER;
    }

    /** A hull not yet planked stands on a slip; everything else lies in water. */
    boolean slip(int i) {
        return use(i) == Use.HULL && p.get(Params.HULL_STAGE) != Params.HullStage.PLANKED;
    }

    private int hallAt(int z) {
        return Math.max(0, Math.min(n - 1, Math.floorDiv(z - wallLine(0), 2 * hw + 2)));
    }

    /** Height of a building slip's floor, in half blocks so that it can be walked. */
    private int slope(int x) {
        return Math.max(-8, 2 * q - Math.round((x - head + 1) * 2f * (q + 4) / (l - 1 - head)));
    }

    /** Standing level of the ground, the berths and the water stairs beside them included. */
    int ground(int x, int z) {
        int i = hallAt(z), o = z - centre(i);
        if (use(i) == Use.STORES || x < head) return q;
        if (Math.abs(o) <= c) return slip(i) ? Math.floorDiv(slope(x), 2) : -4;
        // Water stairs in the front quay, down to a landing a boat can come alongside.
        int down = x - (b + 2);
        if (o == c + 1 && !slip(i) && down >= 0 && b + 2 + q + 2 < l) return Math.max(0, q - 1 - down);
        return q;
    }

    @Override
    void build() {
        int z0 = wallLine(0) - margin, z1 = wallLine(n) + margin;
        quay(0, l - 1, z0, z1, this::ground);
        quayFace(new Face(true, z0, -1), 0, l - 1, 7);
        quayFace(new Face(true, z1, 1), 0, l - 1, 7);
        for (int i = 0; i < n; i++) berth(i);
        landSteps(0, hw >= 8 ? 2 : 1);
        floors();
        for (int i = 0; i <= n; i++) wall(i);
        for (int i = 0; i < n; i++) {
            fronts(i);
            roof(a + 1, b - 1, centre(i) - hw + 2, centre(i) + hw - 2, base);
        }
        for (int i = 0; i <= n; i++) leads(i);
        for (int i = 0; i < n; i++) {
            trusses(i);
            galleries(i);
        }
        for (int i = 0; i < n; i++) stairs(i);
        if (highWalk) for (int i = 0; i < n; i++) {
            dormers(i, a + 4);
            dormers(i, b - 5);
        }
        new BoatHallFittings(this).fill();
    }

    private void floors() {
        for (int x = a; x <= b; x++) for (int z = wallLine(0); z <= wallLine(n); z++) {
            if (ground(x, z) != q) continue;
            int o = Math.abs(z - centre(hallAt(z)));
            boolean lip = x >= head && o == c + 1 || x == head - 1 && o <= c;
            if (use(hallAt(z)) != Use.STORES && lip) trim(x, q - 1, z);
            else m.set(x, q - 1, z, ((x - a) % bay == 0 || o > wallLane ? s.floorBorder : s.floorField).block(seed, x, q - 1, z, 0));
        }
    }

    /** Half steps and timber ways on a slip; ways out of the water of a wet berth. */
    private void berth(int i) {
        if (use(i) == Use.STORES) return;
        int zc = centre(i);
        if (slip(i)) {
            for (int x = head; x < l; x++) for (int o = -c; o <= c; o++) {
                int y = Math.floorDiv(slope(x), 2);
                boolean way = Math.abs(o) == Math.max(1, c - 2);
                if (Math.floorMod(slope(x), 2) == 1) m.slab(x, y, zc + o, way ? s.timberSlab : s.plinth.slab(seed, x, y, zc + o, 0), false);
                else if (way) log(x, y - 1, zc + o, "x");
            }
            return;
        }
        for (int side : new int[]{-1, 1}) for (int y = -3; y < q; y++) m.set(head, y, zc + side * (c - 1), "minecraft:ladder", "facing", "east");
        if (b + 2 + q + 2 >= l) return;
        int z = centre(i) + c + 1;
        for (int k = 0; k < q; k++) m.stairs(b + 2 + k, q - 1 - k, z, s.plinth.stairs(seed, b + 2 + k, 0, z, 0), "west", false);
    }

    // ---- Walls --------------------------------------------------------------------------------

    int line(int k) {
        return a + k * bay;
    }

    /** One long wall: tiers of open arches between halls, windows and buttresses where it faces out. */
    private void wall(int i) {
        int z = wallLine(i);
        boolean outer = i == 0 || i == n;
        int out = i == 0 ? -1 : 1;
        Face f = new Face(true, z, out);
        for (int x = a; x <= b; x++) for (int y = q; y < base; y++) {
            boolean low = y < q + 2, course = piers && isLevel(y + 1);
            if (low) plinth(x, y, z);
            else if (course) trim(x, y, z);
            else stone(x, y, z);
        }
        int half = (bay - 4) / 2;
        for (int k = 0; k < bays; k++) {
            int mid = line(k) + bay / 2;
            for (int t = 0; t + 1 < level.length; t++) {
                int y = level[t], tall = level[t + 1] - y - 2, rise = Math.min(half + 1, Math.max(1, tall - 2));
                if (!outer) f.arch(mid, half, y, y + tall - rise, rise, 0, 0);
                else if (t == 0) {
                    f.set(mid, y + 2, 0, "minecraft:iron_bars");
                    for (int u = mid - 1; u <= mid + 1; u++) for (int v = y + 1; v <= y + 3; v++) if (u != mid || v != y + 2) f.trim(u, v, 0);
                } else {
                    int wide = half >= 2 ? 1 : 0, top = Math.min(tall - 1, 6), r = wide + 1;
                    if (top > r) f.window(mid, wide, y + 1, y + 1 + top - r, r, 0, 0, 0, "minecraft:glass_pane");
                }
            }
        }
        for (int k = 0; k <= bays; k++) {
            int x = line(k);
            if (piers) for (int side : new int[]{-1, 1}) {
                if (outer && side == out) continue;
                Face in = new Face(true, z, side);
                for (int u = x - 1; u <= x + 1; u++) {
                    if (u < a || u > b) continue;
                    for (int y = q; y < base - 1; y++) {
                        if (y == q || isLevel(y + 1) || isLevel(y + 2)) in.trim(u, y, 1);
                        else in.stone(u, y, 1);
                    }
                }
            }
            if (outer) {
                int at = Math.max(a + 1, Math.min(b - 1, x));
                f.buttress(at, hw >= 11 ? 1 : 0, q, base - 1, margin - 1, piers ? 4 : 0);
            }
        }
        if (outer) for (int x = a; x <= b; x++) {
            f.ledge(x, base - 1, 1, true);
            if (f.air(x, q, 1)) f.ledge(x, q, 1, false);
            for (int t = 1; t + 1 < level.length; t++) if (f.air(x, level[t] - 1, 1)) f.ledge(x, level[t] - 1, 1, true);
        }
    }

    private boolean isLevel(int y) {
        for (int v : level) if (v == y) return true;
        return false;
    }

    /** The walk on top of a wall between two roofs, corbelled out to three blocks, a parapet on its outer side. */
    private void leads(int i) {
        int z = wallLine(i);
        for (int x = a + 1; x < b; x++) for (int side : new int[]{-1, 1}) {
            boolean outer = i == 0 && side < 0 || i == n && side > 0;
            if (outer) continue;
            trim(x, base - 1, z + side);
            if (m.air(x, base - 2, z + side)) trimStairs(x, base - 2, z + side, side < 0 ? "south" : "north", true);
        }
        for (int x = a + 1; x < b; x++) {
            trim(x, base - 1, z);
            if (i != 0 && i != n) continue;
            int out = i == 0 ? -1 : 1;
            // The parapet stands on the cornice, notched between the pinnacles.
            stone(x, base, z + out);
            m.set(x, base - 1, z + out, s.trim.block(seed, x, base - 1, z + out, 0));
            if (Math.floorMod(x - a, 4) < 2) {
                stone(x, base + 1, z + out);
                trimSlab(x, base + 2, z + out, false);
            }
        }
    }

    // ---- Fronts -------------------------------------------------------------------------------

    private void fronts(int i) {
        Face sea = new Face(false, b, 1), land = new Face(false, a, -1);
        int zc = centre(i);
        for (Face f : new Face[]{land, sea}) {
            int back = f == sea && piers ? -1 : 0;
            for (int o = -hw - 1; o <= hw + 1; o++) for (int d = back; d <= 0; d++) {
                int top = Math.abs(o) >= hw ? base : base + hw - Math.abs(o);
                for (int y = q; y <= top; y++) {
                    if (y < q + 2) plinth(f.x(zc + o, d), y, zc + o);
                    else f.stone(zc + o, y, d);
                }
                // Coped slopes, moulded on the face.
                if (Math.abs(o) < hw) {
                    String up = o < 0 ? "south" : "north";
                    if (o == 0) f.trim(zc, top + 1, d);
                    else trimStairs(f.x(zc + o, d), top + 1, zc + o, up, false);
                } else f.trim(zc + o, base + 1, d);
            }
            for (int o = -hw + 1; o < hw; o++) {
                int y = base + hw - Math.abs(o);
                if (o == 0) f.trim(zc, y, 1);
                else trimStairs(f.x(zc + o, 1), y, zc + o, o < 0 ? "north" : "south", true);
            }
            for (int o = -hw - 1; o <= hw + 1; o++) f.ledge(zc + o, base - 1, 1, true);
            for (int y = 1; y <= 2; y++) f.trim(zc, base + hw + 1 + y - 1, 0);
            trimWall(f.x(zc, 0), base + hw + 3, zc);
            trimWall(f.x(zc, 0), base + hw + 4, zc);
            int r = Math.max(1, hw / 4 + (hw >= 11 ? 1 : 0));
            if (hw >= 7) f.rose(zc, base + r + 1, r, back, 0, 0);
            else f.window(zc, 0, base, base + 2, 1, 0, 0, 0, "minecraft:glass_pane");
        }
        gate(sea, i);
        landward(land, zc);
        if (i == 0) pier(sea, land, wallLine(0));
        pier(sea, land, wallLine(i + 1));
    }

    /** The great buttresses on the wall lines, which carry pinnacles up past the leads. */
    private void pier(Face sea, Face land, int z) {
        boolean outer = Math.abs(z) == wallLine(n);
        int half = hw >= 8 && !outer ? 1 : 0;
        sea.buttress(z, half, q, base + (piers ? 1 : -2), hw >= 11 ? 3 : 2, piers ? hw / 2 : 0);
        land.buttress(z, half, q, base + (piers ? 1 : -2), hw >= 11 && a > 2 ? 2 : 1, piers ? hw / 2 : 0);
    }

    /** Head of the water gate's sides and how far it rises from there. */
    int gateSpring() {
        return q + Math.max(2, Math.min(h - gateRise() - 1, h * 3 / 5));
    }

    int gateRise() {
        return Math.min(c + 2, Math.max(2, h / 2 - 1));
    }

    private void gate(Face f, int i) {
        int zc = centre(i), back = piers ? -1 : 0, spring = gateSpring(), rise = gateRise();
        boolean dry = use(i) == Use.STORES;
        f.arch(zc, c, dry ? q : Math.min(0, q), spring, rise, back, 0);
        // A hood mould over the voussoirs.
        for (int t = -c - 1; t <= c + 1; t++) {
            int y = spring + (Math.abs(t) > c ? 0 : f.rise(t, c, rise)) + 1;
            if (y < base - 1) f.ledge(zc + t, y, 1, true);
        }
        if (dry) shutGate(f, zc, spring, rise);
        else for (int t = -c; t <= c; t++) {
            // The portcullis hangs in the head of the arch.
            int top = spring + f.rise(t, c, rise) - 1;
            for (int y = Math.max(q + 3, Math.max(top - (h < 12 ? 1 : 3), spring - 1)); y <= top; y++) if (f.air(zc + t, y, back)) f.set(zc + t, y, back, "minecraft:iron_bars");
        }
        // Posterns from the quays inside to the one in front.
        int o = (c + 1 + wallLane) / 2 + (hw >= 11 ? 1 : 0), half = hw >= 11 ? 1 : 0;
        for (int side : new int[]{-1, 1}) {
            f.arch(zc + side * o, half, q, q + 2, half + 1, back, 0);
            int y = level[1] + 1, tall = level[2] - level[1] - 3;
            if (hw >= 8 && tall >= 3) f.window(zc + side * (o + (hw >= 11 ? 0 : 1)), 0, y, y + tall - 1, 1, back, 0, 0, "minecraft:glass_pane");
        }
    }

    /** Boarded leaves closing the gate of a hall used for stores, with a wicket in them. */
    private void shutGate(Face f, int zc, int spring, int rise) {
        int back = piers ? -1 : 0;
        for (int t = -c; t <= c; t++) {
            int top = spring + f.rise(t, c, rise) - 1;
            for (int y = q; y <= top; y++) {
                if (!f.air(zc + t, y, back) || Math.abs(t) <= 1 && y < q + 3) continue;
                if (Math.abs(t) == c || t == 0 || (y - q) % 4 == 3) f.set(zc + t, y, back, s.timberLog, "axis", (y - q) % 4 == 3 ? "z" : "y");
                else f.set(zc + t, y, back, s.lining);
            }
        }
    }

    private void landward(Face f, int zc) {
        int half = hw >= 8 ? 2 : 1, tall = level[1] - q - 2;
        int rise = Math.min(half + 1, Math.max(1, tall - 2));
        f.arch(zc, half, q, q + tall - rise, rise, 0, 0);
        for (int t = -half - 2; t <= half + 2; t++) if (Math.abs(t) > half) for (int y = q; y < q + Math.min(4, tall); y++) {
            f.set(zc + t, y, 1, s.timberTrapdoor, "facing", f.outward, "open", "true", "half", "bottom");
        }
        for (int side : new int[]{-1, 1}) {
            f.ledge(zc + side * (half + 3), q + 4, 1, true);
            f.set(zc + side * (half + 3), q + 3, 1, "minecraft:lantern", "hanging", "true");
        }
        // Stepped lancets over the door, the middle one highest.
        int y = level[1] + 1, room = base - y - 2;
        if (room < 3) return;
        int wide = hw >= 11 ? 1 : 0, gap = hw >= 11 ? 5 : 3;
        f.window(zc, wide, y, y + Math.min(room - wide - 1, 9), wide + 1, 0, 0, 0, "minecraft:glass_pane");
        for (int side : new int[]{-1, 1}) if (gap + wide < hw - 1) {
            f.window(zc + side * gap, wide, y, y + Math.max(2, Math.min(room - wide - 1, 9) - 2), wide + 1, 0, 0, 0, "minecraft:glass_pane");
        }
    }

    // ---- Roof timbers and the high walk -------------------------------------------------------

    private int underside(int o) {
        return base + hw - 2 - Math.abs(o);
    }

    /** Tie beam, king post and arched braces on every bay line. */
    private void trusses(int i) {
        int zc = centre(i);
        for (int k = 1; k < bays; k++) {
            int x = line(k), collar = base + hw / 2;
            for (int o = -hw; o <= hw; o++) if (m.air(x, base - 1, zc + o)) log(x, base - 1, zc + o, "z");
            for (int y = base; y < underside(0); y++) log(x, y, zc, "y");
            if (hw >= 7) for (int o = -hw; o <= hw; o++) if (o != 0 && collar < underside(o)) log(x, collar, zc + o, "z");
            // Braces from the wall posts up to the tie, where the top gallery leaves the height for them.
            if (base - (hw >= 8 ? 4 : 3) < level[level.length - 2] + 3) continue;
            for (int side : new int[]{-1, 1}) for (int d = 0; d < (hw >= 8 ? 3 : 2); d++) {
                int z = zc + side * ((piers ? hw - 1 : hw) - d), y = base - 2 - ((hw >= 8 ? 2 : 1) - d);
                for (int v = y; v < base - 1; v++) if (m.air(x, v, z)) {
                    if (v == y) m.stairs(x, v, z, s.timberStairs, side < 0 ? "north" : "south", true);
                    else log(x, v, z, "y");
                }
            }
        }
    }

    /** The way out from the walk among the trusses to the leads on both sides, under a small gabled roof. */
    private void dormers(int i, int x) {
        int zc = centre(i);
        for (int side : new int[]{-1, 1}) for (int o = hw - 1; o >= hw - 7 && o > 0; o--) {
            int surface = base + hw - 1 - o, z = zc + side * o;
            String along = side < 0 ? "south" : "north";
            for (int dx = -2; dx <= 2; dx++) {
                int cap = base + 5 - Math.abs(dx);
                for (int y = base; y < cap; y++) {
                    if (Math.abs(dx) == 2) {
                        if (y >= surface) stone(x + dx, y, z);
                    } else if (y < base + 3) m.clear(x + dx, y, z);
                    else if (y >= surface - 1) m.set(x + dx, y, z, s.lining);
                }
                if (cap < surface) continue;
                if (dx == 0) {
                    m.set(x, cap, z, s.roof.block(seed, x, cap, z, 0));
                    m.slab(x, cap + 1, z, s.ridge.slab(seed, x, cap + 1, z, 0), false);
                } else m.stairs(x + dx, cap, z, s.roof.stairs(seed, x + dx, cap, z, 0), dx < 0 ? "east" : "west", false);
            }
        }
        for (int o = -hw + 1; o < hw; o++) for (int dx = -1; dx <= 1; dx++) plank(x + dx, base - 1, zc + o);
        for (int o = -hw + 4; o <= hw - 4; o++) for (int dx : new int[]{-2, 2}) {
            if (dx < 0 && x == a + 4 || spine(i) && Math.abs(o) <= 1) continue;
            if (m.air(x + dx, base - 1, zc + o)) plank(x + dx, base - 1, zc + o);
            fence(x + dx, base, zc + o);
        }
    }

    /** Whether a gangway runs the length of the hall among the king posts, over the hull. */
    boolean spine(int i) {
        return highWalk && use(i) == Use.HULL;
    }

    // ---- Galleries and stairs -----------------------------------------------------------------

    private void galleries(int i) {
        int zc = centre(i);
        for (int t = 1; t + 1 < level.length; t++) {
            int y = level[t] - 1;
            for (int x = a + 1; x < b - (piers ? 1 : 0); x++) for (int o = -hw; o <= hw; o++) {
                boolean bridge = x <= a + 4, side = Math.abs(o) >= edge;
                if (!bridge && !side) continue;
                boolean rail = !bridge && Math.abs(o) == edge || bridge && x == a + 4 && Math.abs(o) <= edge;
                if (!m.air(x, y, zc + o)) continue;
                if (rail || (x - a) % bay == 0) log(x, y, zc + o, rail && !bridge ? "x" : "z");
                else plank(x, y, zc + o);
                if (rail) fence(x, y + 1, zc + o);
            }
            // Brackets from the piers, or posts from the quay where the gallery stands far out.
            for (int k = 1; k < bays; k++) for (int side : new int[]{-1, 1}) {
                int x = line(k);
                for (int o = edge; o < (piers ? hw : hw + 1); o++) if (m.air(x, y - 1, zc + side * o)) {
                    if (o == edge && t == 1 && hw >= 11) for (int v = q; v < y; v++) log(x, v, zc + side * o, "y");
                    else if (o > edge) m.stairs(x, y - 1, zc + side * o, s.timberStairs, side < 0 ? "north" : "south", true);
                }
            }
        }
    }

    private void stairs(int i) {
        int zc = centre(i);
        for (int t = 1; t + 1 < level.length; t++) for (int side : new int[]{-1, 1}) {
            boolean landward = (t % 2 == 1) == (side < 0);
            int rise = level[t] - level[t - 1], x = landward ? a + 5 : b - 3;
            // In a short hall flights over one another would meet: every other one keeps to the inner lane.
            int lane = wallLane - (t % 2 == 0 && b - a < 2 * rise + 9 ? flightWidth : 0);
            int z = side < 0 ? zc - lane : zc + lane - flightWidth + 1;
            for (int k = 0; k < rise; k++) for (int f = 0; f < flightWidth; f++) for (int v = 1; v <= 3; v++) {
                int fx = x + (landward ? k : -k);
                if (m.is(fx, level[t - 1] + k + v, z + f, s.timberFence)) m.clear(fx, level[t - 1] + k + v, z + f);
            }
            flight(x, level[t - 1], z, landward ? "east" : "west", rise, flightWidth, s.timberStairs);
            // The gallery is railed where the flight comes up through it, unless that is all the way there is past it.
            int guard = side < 0 ? z + flightWidth : z - 1;
            for (int k = 0; k < rise - 1; k++) {
                int fx = x + (landward ? k : -k);
                if (m.is(fx, level[t], guard + (side < 0 ? 1 : -1), s.timberFence)) continue;
                if (level[t - 1] + k + 3 >= level[t] - 1 && m.air(fx, level[t] - 1, z) && m.air(fx, level[t], guard)) m.set(fx, level[t], guard, s.timberTrapdoor, "facing", side < 0 ? "south" : "north", "open", "true", "half", "bottom");
            }
        }
        if (highWalk) highStairs(i);
    }

    /** From the head of the top gallery two flights cross the end of the hall to the walk among the trusses. */
    private void highStairs(int i) {
        int zc = centre(i), from = level[level.length - 2], rise = base - from, foot = wallLane - 1;
        int width = foot - rise >= 1 ? 2 : 1;
        for (int side : new int[]{-1, 1}) {
            int x = width == 2 ? a + 1 : side < 0 ? a + 1 : a + 2;
            flight(x, from, zc + side * foot, side < 0 ? "south" : "north", rise, width, s.timberStairs);
            for (int o = foot - rise; o >= (width == 2 ? 0 : -hw + 4); o--) for (int f = 0; f < width; f++) plank(x + f, base - 1, zc + side * o);
        }
        if (!spine(i)) return;
        for (int x = a + 6; x <= b - 6; x++) for (int o = -2; o <= 2; o++) {
            boolean rail = Math.abs(o) == 2;
            if (m.air(x, base - 1, zc + o)) {
                if (rail) log(x, base - 1, zc + o, "x");
                else plank(x, base - 1, zc + o);
            }
            if (rail && m.air(x, base, zc + o)) fence(x, base, zc + o);
        }
    }
}
