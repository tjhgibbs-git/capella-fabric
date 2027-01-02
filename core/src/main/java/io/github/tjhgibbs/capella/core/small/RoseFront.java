package io.github.tjhgibbs.capella.core.small;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * A west front with nothing behind it, after Strasbourg and Reims: a gabled porch, an open gallery over it, a great rose above that
 * and a gable between two stair turrets. It is two walls with a walk between them on every level, so the rose is seen from inside
 * against the light of the one opposite. Both faces are drawn alike; only the porch to the west stands further out.
 *
 * <p>Floors are four blocks apart or a multiple of that, which is one turn of the turret stairs, so every door is in the same place.
 */
final class RoseFront {
    private static final int DEEP = 7, MID = DEEP / 2;
    private final Masses b;
    private final Mason m;
    private final Style s;
    private final int half, turret, inner;
    /** Half widths: of the rose's glass, of the bay it is in, and of the gable. */
    private final int rose, bay, gable;
    /** Floor levels from the ground to the rose, the loft under the gable, the look-out in the turrets. */
    private final List<Integer> floors = new ArrayList<>();
    private final int walk, loft, look, eye;
    /** Whether an open gallery goes between the door and the rose. */
    private final boolean gallery;
    private final Masses.Mass a;
    private final Masses.Window window;

    RoseFront(Masses b, int width, int height, Masses.Window window) {
        this.b = b;
        this.window = window;
        m = b.m;
        s = b.s;
        half = width / 2;
        turret = width >= 21 ? 4 : 3;
        inner = half - turret - 1;
        loft = height / 4 * 4;
        int r = Math.clamp(Math.min(inner - 1, (loft - 16) / 2), 3, 13), at = loft - 2 * r - 8;
        gallery = at >= 8;
        rose = r;
        walk = Math.max(8, at / 4 * 4);
        look = loft + 8;
        int low = gallery ? walk + 6 : walk, high = loft - 2;
        eye = (low + high) / 2;
        // Where there is width to spare, a bay with its own windows goes to either side of the rose.
        boolean aisles = inner - r - 3 >= 7;
        bay = aisles ? r + 2 : inner;
        gable = aisles ? bay + 2 : half - turret;
        int storeys = Math.max(1, Math.round(walk / 14f));
        for (int i = 0; i <= storeys; i++) floors.add(i == storeys ? walk : Math.max(i == 0 ? 0 : 8, Math.round(walk / 4f * i / storeys) * 4));
        a = b.mass(0, -half, DEEP - 1, half, 0, loft);
    }

    void build(boolean furnish) {
        walls();
        for (int f = 0; f < 2; f++) face(f);
        gable();
        if (gable < half - turret) leads();
        for (int side = -1; side <= 1; side += 2) turret(side);
        for (int f = 0; f < 2; f++) door(f);
        inside(furnish);
    }

    private int x(int f, int d) {
        return f == 0 ? d : DEEP - 1 - d;
    }

    private static String in(int f) {
        return f == 0 ? "east" : "west";
    }

    private void wall(int x, int y, int z) {
        b.set(b.calm, x, y, z);
    }

    /** A moulding one block proud of a face, unless something stands there already. */
    private void string(int f, int z, int y) {
        if (m.air(x(f, -1), y, z)) b.stairs(s.trim, x(f, -1), y, z, in(f), true);
    }

    private void walls() {
        for (int x = 0; x < DEEP; x++) for (int z = -half; z <= half; z++) {
            b.plinth(x, -1, z);
            boolean skin = x < 2 || x > DEEP - 3;
            for (int y = 0; y < loft; y++) if (skin) wall(x, y, z);
            if (skin) continue;
            for (int l : floors) b.floorTile(x, l - 1, z, true);
            b.floorTile(x, loft - 1, z, false);
        }
    }

    // ---- The faces -------------------------------------------------------------------------------

    private void face(int f) {
        for (int z = -inner; z <= inner; z++) {
            b.plinth(x(f, -1), -1, z);
            b.plinth(x(f, -1), 0, z);
            b.stairs(s.trim, x(f, -1), 1, z, in(f), false);
            for (int i = 1; i < floors.size(); i++) {
                b.trim(x(f, 0), floors.get(i) - 1, z);
                string(f, z, floors.get(i) - 1);
            }
            b.trim(x(f, 0), loft - 1, z);
            string(f, z, loft - 1);
        }
        if (gallery) arcade(f);
        rose(f);
        for (int side = -1; side <= 1; side += 2) {
            for (int i = 0; i + 1 < floors.size(); i++) lights(f, side, i);
            if (bay == inner) continue;
            pier(f, side);
            aisle(f, side);
        }
    }

    /** What is to either side of the door, and the tall windows of any storey between it and the gallery. */
    private void lights(int f, int side, int i) {
        int from = floors.get(i) + (i == 0 ? 3 : 2), to = floors.get(i + 1) - 3;
        if (i == 0) {
            int z0 = doorHalf() + 4, z1 = bay - 1;
            if (z1 - z0 >= 2) panels(f, side * z0, side * z1, from, to);
            return;
        }
        for (int k = 0; k <= bay - 3; k += 3) if (k > 0 || side > 0) lancet(f, side * k, from, to - (k % 2 == 0 ? 0 : 2));
    }

    private void lancet(int f, int z, int from, int to) {
        for (int y = from; y <= to; y++) {
            m.clear(x(f, 0), y, z);
            glass(x(f, 1), y, z, y == from || y == to ? "red" : (y - from) % 5 == 2 ? "yellow" : "blue");
        }
        b.stairs(s.trim, x(f, 0), to + 1, z, in(f), true);
        b.stairs(s.trim, x(f, 0), from - 1, z, in(f), false);
    }

    /** Blind arches, two wide and a slim shaft between them. */
    private void panels(int f, int z0, int z1, int from, int to) {
        int a = Math.min(z0, z1), c = Math.max(z0, z1);
        for (int z = a; z <= c; z++) {
            boolean shaft = Math.floorMod(Math.abs(z) - Math.abs(z0), 3) == 2;
            for (int y = from; y <= to; y++) if (shaft) b.trim(x(f, 0), y, z);
            else if (y == to) b.stairs(s.trim, x(f, 0), y, z, in(f), true);
            else m.clear(x(f, 0), y, z);
            b.trim(x(f, 0), from - 1, z);
        }
    }

    /** An open gallery right across, between slim shafts: somewhere to shoot from and to look down on whoever comes in. */
    private void arcade(int f) {
        for (int z = -inner; z <= inner; z++) {
            boolean pier = bay < inner && Math.abs(Math.abs(z) - bay - 1.5) < 1;
            b.trim(x(f, 0), walk, z);
            for (int d = 0; d < 2; d++) for (int y = walk + 1; y <= walk + 3; y++) if (!pier) m.clear(x(f, d), y, z);
            if (!pier && Math.floorMod(z, 2) == 1) for (int y = walk + 1; y <= walk + 2; y++) b.trimWall(x(f, 0), y, z);
            if (!pier) b.stairs(s.trim, x(f, 0), walk + 3, z, Math.floorMod(z, 2) == 1 ? in(1 - f) : in(f), true);
            b.trim(x(f, 0), walk + 4, z);
            string(f, z, walk + 4);
            m.clear(x(f, 1), walk, z);
            b.floorTile(x(f, 1), walk - 1, z, true);
        }
    }

    /** The wheel: an eye, petals round it, and twice as many lights in a ring round those. Slim bars, so that it is glass more than stone. */
    private void rose(int f) {
        int r = rose, petals = r >= 11 ? 12 : r >= 7 ? 8 : r >= 5 ? 6 : 8;
        double hub = r >= 5 ? Math.max(1.1, r * 0.2) : 0.5, ring = r >= 5 ? r * 0.6 : 99;
        for (int z = -r - 2; z <= r + 2; z++) for (int v = -r - 2; v <= r + 2; v++) {
            double d = Math.hypot(z, v);
            int y = eye + v;
            if (d > r + 1.35) {
                // A hood over the upper half and a sill under the lower one.
                if (d <= r + 2.3 && Math.abs(z) <= r + 1 && m.air(x(f, -1), y, z)) b.stairs(s.trim, x(f, -1), y, z, in(f), v < 0);
                continue;
            }
            if (d > r + 0.35) {
                b.trim(x(f, 0), y, z);
                if (m.air(x(f, -1), y, z)) b.trim(x(f, -1), y, z);
                continue;
            }
            m.clear(x(f, 0), y, z);
            int spokes = d > ring ? 2 * petals : petals;
            double turn = Math.atan2(v, z) / (2 * Math.PI) * spokes, off = Math.abs(turn - Math.rint(turn)) / spokes * 2 * Math.PI * d;
            if (Math.abs(d - ring) < 0.45) b.trim(x(f, 1), y, z);
            else if (d > hub && off < 0.45) b.trimWall(x(f, 1), y, z);
            else glass(x(f, 1), y, z, d <= hub ? "yellow" : d < ring ? "blue" : Math.floorMod((int) Math.floor(turn), 2) == 0 ? "red" : "blue");
        }
        for (int c = -1; c <= 1; c += 2) b.glow(x(f, -2), eye - r, c * (r - 1));
    }

    private void glass(int x, int y, int z, String colour) {
        m.set(x, y, z, "minecraft:" + colour + "_stained_glass_pane");
    }

    /** A buttress between the rose and the windows beside it, drawn in at each floor and ending in a pinnacle. */
    private void pier(int f, int side) {
        for (int k = bay + 1; k <= bay + 2; k++) {
            int z = side * k;
            for (int y = -1; y < loft + 2; y++) {
                int out = y < walk ? 2 : 1;
                for (int d = 1; d <= out; d++) {
                    if (y < 1) b.plinth(x(f, -d), y, z);
                    else wall(x(f, -d), y, z);
                }
                if (y < 1) b.plinth(x(f, -out - 1), y, z);
            }
            b.stairs(s.trim, x(f, -3), 1, z, in(f), false);
            b.stairs(s.trim, x(f, -2), walk, z, in(f), false);
            for (int l : new int[]{floors.get(1) - 1, loft - 1}) {
                int out = l < walk - 1 ? 2 : 1;
                b.trim(x(f, -out), l, z);
                b.stairs(s.trim, x(f, -out - 1), l, z, in(f), true);
            }
            b.trim(x(f, -1), loft + 1, z);
        }
    }

    private void aisle(int f, int side) {
        int z0 = bay + 3, z1 = inner, mid = (z0 + z1) / 2, wide = z1 - z0 + 1;
        int n = half + (f == 0 ? -1 : 1) * side * mid, r = (wide - 1) / 2;
        int top = loft - 4, from = gallery ? walk + 7 : walk + 2;
        a.window(f == 0 ? 3 : 1, n - r, n + r, from, Math.min(top, from + 26), window);
    }

    // ---- Porch and doors -------------------------------------------------------------------------

    private int doorHalf() {
        return rose >= 9 ? 3 : rose >= 5 ? 2 : 1;
    }

    private void door(int f) {
        int h = doorHalf(), high = Math.min(floors.get(1) - (gallery ? 2 : 3), 3 * h + 3), spring = Math.max(2, high - Masses.arch(h)), out = f == 0 && gallery ? 2 : 1;
        // The porch: a block with a steep gable, cut by an arch a little wider at every step outwards.
        int span = h + out + 1, foot = high + out - 1;
        for (int d = 1; d <= out; d++) for (int z = -span; z <= span; z++) {
            int top = gallery ? foot + span - Math.abs(z) : foot;
            for (int y = -1; y <= top; y++) {
                if (y < 1) b.plinth(x(f, -d), y, z);
                else wall(x(f, -d), y, z);
            }
            if (d == out || d == 1) {
                if (z == 0 || !gallery) b.trim(x(f, -d), top + 1, z);
                else b.stairs(s.trim, x(f, -d), top + 1, z, Mason.dir(0, -Integer.signum(z)), false);
            } else b.stairs(s.roof, x(f, -d), top, z, z == 0 ? in(f) : Mason.dir(0, -Integer.signum(z)), false);
        }
        for (int d = -out; d < 2; d++) {
            int w = h + Math.max(0, -d), tall = high + Math.max(0, -d), sp = Math.max(2, spring);
            for (int z = -w - 1; z <= w + 1; z++) for (int y = 0; y <= tall + 1; y++) {
                if (Masses.arch(z, y, w, sp)) m.clear(x(f, d), y, z);
                else if (d <= 0 && Masses.arch(z, y, w + 1, sp) && y > 0) b.trim(x(f, d), y, z);
            }
        }
        for (int d = -out - 1; d < 2; d++) for (int z = -h - Math.max(0, -d); z <= h + Math.max(0, -d); z++) if (d >= -out) b.floorTile(x(f, d), -1, z, true);
        if (out > 1) {
            m.set(x(f, -1), high, 0, "minecraft:iron_chain", "axis", "y");
            m.set(x(f, -1), high - 1, 0, "minecraft:lantern", "hanging", "true");
        }
    }

    // ---- The top ---------------------------------------------------------------------------------

    private double pitch() {
        return gable > 12 ? 1.6 : 1.9;
    }

    /** The top of the gable's wall over a place, without its coping. */
    private int slope(int z) {
        return loft + 3 + (int) Math.floor((gable - Math.abs(z)) * pitch());
    }

    private void gable() {
        int peak = slope(0);
        for (int z = -gable; z <= gable; z++) {
            int top = slope(z), next = z == 0 ? top : slope(Math.abs(z) - 1);
            String up = Mason.dir(0, -Integer.signum(z));
            for (int x = 0; x < DEEP; x++) {
                boolean end = x == 0 || x == DEEP - 1, skin = x == 1 || x == DEEP - 2;
                boolean cheek = Math.abs(z) == gable;
                for (int y = loft; y < next; y++) {
                    if (end && y <= top || skin && y < top - 1 || cheek && y <= loft + 2) wall(x, y, z);
                }
                if (end) {
                    for (int y = top + 1; y < next; y++) b.trim(x, y, z);
                    if (z == 0) b.trim(x, top + 1, z);
                    else b.stairs(s.trim, x, next, z, up, false);
                } else {
                    int tile = top - 1;
                    for (int y = tile; y < Math.max(tile + 1, next - 1); y++) m.set(x, y, z, s.roof.block(b.seed, x, y, z, 0));
                    if (z != 0) b.stairs(s.roof, x, next - 1, z, up, false);
                    else m.set(x, top, z, s.ridge.block(b.seed, x, top, z, 0));
                }
            }
        }
        for (int f = 0; f < 2; f++) {
            for (int z = -gable + 1; z < gable; z++) {
                b.trim(x(f, 0), loft + 2, z);
                string(f, z, loft + 2);
                if (Math.floorMod(z, 2) == 1) m.clear(x(f, 0), loft, z);
                if (Math.floorMod(z, 2) == 1) b.stairs(s.trim, x(f, 0), loft + 1, z, in(f), true);
            }
            crown(f, peak);
            b.finial(x(f, 0), peak + 2, 0);
        }
    }

    /** In the gable: a row of stepped lights, and an eye over it. */
    private void crown(int f, int peak) {
        int rise = peak - loft - 3, n = Math.max(1, gable / 5), tall = rise * 2 / 5;
        for (int k = -n; k <= n; k++) {
            int to = loft + 4 + tall - Math.abs(k) * 3;
            if (to < loft + 6) continue;
            lancet(f, 2 * k, loft + 4, to);
        }
        int cy = loft + 4 + tall + 5, r = rise >= 24 ? 2 : 1;
        if (cy + r + 3 > peak - 2) return;
        for (int z = -r - 1; z <= r + 1; z++) for (int v = -r - 1; v <= r + 1; v++) {
            double d = Math.hypot(z, v);
            if (d <= r + (r == 1 ? 0.1 : 0.45)) {
                m.clear(x(f, 0), cy + v, z);
                glass(x(f, 1), cy + v, z, d < 0.5 ? "yellow" : "blue");
            } else if (d <= r + 1.45) b.trim(x(f, 0), cy + v, z);
        }
    }

    /** Beside the gable of a broad front the walk is open to the sky, behind a battlement on either hand. */
    private void leads() {
        for (int side = -1; side <= 1; side += 2) for (int k = gable + 1; k <= half; k++) for (int x = 0; x < DEEP; x++) {
            int z = side * k;
            b.floorTile(x, loft - 1, z, true);
            if (x != 0 && x != DEEP - 1) continue;
            b.trim(x, loft, z);
            if (Math.floorMod(k, 4) < 2) b.trim(x, loft + 1, z);
        }
        for (int side = -1; side <= 1; side += 2) {
            for (int f = 0; f < 2; f++) b.pinnacle(x(f, -1), loft + 2, side * (bay + 1), 4);
            for (int y = 0; y < 3; y++) m.clear(MID, loft + y, side * gable);
            b.trim(MID, loft + 3, side * gable);
        }
    }

    // ---- Turrets ---------------------------------------------------------------------------------

    private void turret(int side) {
        int cz = side * half, top = look + 5;
        double edge = turret + 0.35;
        b.turret(MID, cz, turret, 0, top, true);
        for (int x = -turret - 1; x <= turret + 1; x++) for (int z = -turret - 1; z <= turret + 1; z++) {
            double d = Math.hypot(x, z);
            int wx = MID + x, wz = cz + z;
            if (d <= edge) for (int y = 0; y < top; y++) {
                if (d > edge - 1.3) wall(wx, y, wz);
                else m.clear(wx, y, wz);
            }
            if (d > edge && d <= edge + 1) {
                String to = Math.abs(x) >= Math.abs(z) ? Mason.dir(-x, 0) : Mason.dir(0, -z);
                if (m.air(wx, 0, wz)) b.plinth(wx, 0, wz);
                if (m.air(wx, -1, wz)) b.plinth(wx, -1, wz);
                if (m.air(wx, 1, wz)) b.stairs(s.trim, wx, 1, wz, to, false);
                for (int l : bands()) if (m.air(wx, l, wz)) b.stairs(s.trim, wx, l, wz, to, true);
            } else if (d <= edge && d > edge - 1.3) for (int l : bands()) b.trim(wx, l, wz);
        }
        stair(side, cz);
        // Doors to every level, and openings all round at the top.
        List<Integer> doors = new ArrayList<>(floors);
        doors.add(loft);
        for (int l : doors) for (int d = turret - 1; d <= turret + 1; d++) for (int y = l; y < l + 3; y++) {
            int z = cz - side * d;
            m.clear(MID, y, z);
            b.floorTile(MID, l - 1, z, true);
        }
        for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) for (int c = -1; c <= 1; c += 2) for (int y = look + 1; y < look + 4; y++) {
            int wx = MID + d[0] * turret + d[1] * c, wz = cz + d[1] * turret + d[0] * c;
            if (y == look + 3) b.stairs(s.trim, wx, y, wz, Mason.dir(-d[0], -d[1]), true);
            else {
                m.clear(wx, y, wz);
                m.clear(wx - d[0], y, wz - d[1]);
            }
        }
        // The lamp hangs from the point of the cone.
        for (int y = top; m.air(MID, y, cz); y++) m.set(MID, y, cz, "minecraft:iron_chain", "axis", "y");
        m.set(MID, top - 1, cz, "minecraft:lantern", "hanging", "true");
    }

    private List<Integer> bands() {
        List<Integer> out = new ArrayList<>();
        for (int i = 1; i < floors.size(); i++) out.add(floors.get(i) - 1);
        out.add(loft - 1);
        out.add(look - 1);
        return out;
    }

    /** Eight treads of half a block to a turn round a newel, mirrored from one turret to the other, each landing facing the walk. */
    private void stair(int side, int cz) {
        int reach = turret - 1;
        for (int x = -reach; x <= reach; x++) for (int k = -reach; k <= reach; k++) {
            if (Math.hypot(x, k) > turret - 0.95) continue;
            int z = cz + side * k;
            if (x == 0 && k == 0) {
                for (int y = 0; y < look; y++) {
                    if (y % 8 == 5) m.set(MID, y, z, "minecraft:lantern", "hanging", "false");
                    else b.trim(MID, y, z);
                }
                b.trimWall(MID, look, z);
                continue;
            }
            // Counted from the landing, which is on the side of the walk.
            int eighth = Math.floorMod((int) Math.round(Math.atan2(k, x) * 4 / Math.PI) + 2, 8);
            for (int t = eighth; t <= 2 * look + 2; t += 8) {
                int at = Math.min(t, 2 * look), y = at % 2 == 0 ? at / 2 - 1 : at / 2;
                m.slab(MID + x, y, z, s.trim.slab(b.seed, MID + x, y, z, 0), at % 2 == 0);
            }
        }
        // Loops that follow the treads, on the three sides that look out.
        for (int[] d : new int[][]{{-1, 0}, {1, 0}, {0, 1}}) {
            int eighth = Math.floorMod((int) Math.round(Math.atan2(d[1], d[0]) * 4 / Math.PI) + 2, 8);
            for (int turn = 1; eighth / 2 + 4 * turn < look - 3; turn += 2) for (int k = 0; k < 3; k++) {
                int y = eighth / 2 + 4 * turn + 1 + k;
                if (bands().contains(y)) continue;
                m.set(MID + d[0] * turret, y, cz + side * d[1] * turret, "minecraft:yellow_stained_glass_pane");
            }
        }
    }

    // ---- Inside ----------------------------------------------------------------------------------

    /** Uses of the closed storeys from the ground up, for the rooms to the left and the right, and the one between them. */
    private static final TowerRoom.Use[][] USES = {
            {TowerRoom.Use.GALLERY, null, TowerRoom.Use.STORE},
            {TowerRoom.Use.MUNIMENT, TowerRoom.Use.GALLERY, TowerRoom.Use.ARMOURY},
            {TowerRoom.Use.STORE, TowerRoom.Use.CHAPEL, TowerRoom.Use.BUNKS},
            {TowerRoom.Use.ARMOURY, TowerRoom.Use.WORKSHOP, TowerRoom.Use.MUNIMENT}};

    private void inside(boolean furnish) {
        int storeys = floors.size() - 1;
        for (int i = 0; i < storeys; i++) {
            int f = floors.get(i), ceil = floors.get(i + 1) - 2, cut = cut();
            TowerRoom.Use[] use = USES[i == 0 ? 0 : 1 + (i - 1) % 3];
            if (cut == 0) {
                room(f, ceil, -inner, inner, use[1], furnish);
                continue;
            }
            for (int side = -1; side <= 1; side += 2) cross(f, ceil, side * cut);
            room(f, ceil, -inner, -cut - 1, use[0], furnish);
            room(f, ceil, 1 - cut, cut - 1, use[1], furnish);
            room(f, ceil, cut + 1, inner, use[2], furnish);
        }
        room(walk, loft - 2, -inner, inner, TowerRoom.Use.GALLERY, furnish);
        int end = Math.min(inner, gable - 1);
        room(loft, slope(0) - 2, -end, end, TowerRoom.Use.LOFT, furnish);
        if (!furnish) return;
        // Something to find at the very top, beside the head of each stair.
        int k = turret == 4 ? 2 : 1;
        m.set(MID + k, look, -half + k, "minecraft:chest", "facing", "west");
        m.set(MID + k, look, half - k, "minecraft:barrel", "facing", "up");
    }

    /** Where walls divide the closed storeys into three, or 0 if they are too short for that. */
    private int cut() {
        if (bay < inner) return bay + 1;
        if (inner < 8) return 0;
        int c = Math.max(doorHalf() + 2, inner / 3);
        return c % 3 == 0 ? c + 1 : c;
    }

    private void cross(int f, int ceil, int z) {
        for (int x = 2; x <= DEEP - 3; x++) for (int y = f; y <= ceil; y++) {
            if (x == MID && y < f + 3) continue;
            if (y == f + 3) b.trim(x, y, z);
            else wall(x, y, z);
        }
    }

    /** Lamps down the middle, and furniture along both walls with the way between left clear. */
    private void room(int f, int ceil, int z0, int z1, TowerRoom.Use use, boolean furnish) {
        int n = Math.max(1, Math.round((z1 - z0 + 1) / 8f));
        for (int i = 0; i < n && (!furnish || use == null || ceil - f >= 12 || f == loft); i++) {
            int z = z0 + (int) Math.floor((i + 0.5) * (z1 - z0 + 1) / n);
            if (i * 2 >= n) z = z0 + z1 - (z0 + (int) Math.floor((n - 1 - i + 0.5) * (z1 - z0 + 1) / n));
            int top = f == loft ? Math.min(ceil, slope(z) - 2) : ceil, at = Math.min(top, f + 5);
            if (at < f + 3) continue;
            for (int y = at + 1; y <= top; y++) m.set(MID, y, z, "minecraft:iron_chain", "axis", "y");
            m.setIfAir(MID, at, z, "minecraft:lantern", "hanging", "true");
        }
        if (!furnish || use == null) return;
        List<int[]> floor = new ArrayList<>(), ways = new ArrayList<>();
        for (int z = z0; z <= z1; z++) {
            for (int x = 2; x <= DEEP - 3; x++) floor.add(new int[]{x, z});
            ways.add(new int[]{MID, z});
        }
        new TowerRoom(m, s, MID, (z0 + z1) / 2.0, f + z0, f, Set.of(), floor, ways).heated().furnish(use);
    }
}
