package io.github.tjhgibbs.capella.core.small;

import io.github.tjhgibbs.capella.core.hash.Hash;
import io.github.tjhgibbs.capella.core.params.BuildingParams;
import io.github.tjhgibbs.capella.core.params.Params;
import io.github.tjhgibbs.capella.core.small.TowerRoom.Use;

import java.util.ArrayList;
import java.util.List;

/**
 * The round watchtower: a drum on a battered foot, a stone stair winding round the inside of its wall (as at Conisbrough
 * and Coucy, if more open), a room to every turn of it, and a beacon house under a steep cone in the middle of the
 * fighting deck, like the upper drum of a Rhenish butter-churn tower.
 */
final class RoundTower extends CastleTower {
    private final int wall;
    /** Radius of the room, and of the part of it the stair leaves free. */
    private final double in, core;
    private final RoundStair stair;

    RoundTower(BuildingParams source) {
        super(source);
        wall = w >= 25 ? 3 : 2;
        in = w / 2.0 - wall;
        core = in - 2;
        stair = plan();
    }

    /** Starts beside the door, to one side or the other, where the stair can come round over the doorway high enough to pass under. */
    private RoundStair plan() {
        int way = Hash.hash(p.seed(), "stair-way") < 0.5 ? 1 : -1;
        double off = Math.asin(Math.min(1, 2.6 / (core + 0.5)));
        int turn = (int) (Hash.hash(p.seed(), "stair-start") * 8);
        for (int i = 0; i < 8; i++) {
            RoundStair s = new RoundStair(cx, cz, core, Math.PI + way * (off + (turn + i) % 8 * 0.3), way, floors);
            if (clearsDoor(s)) return s;
        }
        return new RoundStair(cx, cz, core, Math.PI + way * off, way, floors);
    }

    private boolean clearsDoor(RoundStair s) {
        for (int x = 0; x < w / 2; x++) for (int z = -1; z <= 1; z++) {
            if (!ring(x, z)) continue;
            for (RoundStair.Tread t : s.over(x, z)) if (!(t.landing() && t.storey() == 0) && t.half() < 8) return false;
        }
        return true;
    }

    private double out(int x, int z) {
        return Math.hypot(x - cx, z - cz);
    }

    @Override
    boolean room(int x, int z) {
        return out(x, z) <= in;
    }

    private boolean ring(int x, int z) {
        double d = out(x, z);
        return d > core && d <= in;
    }

    @Override
    int[] ladder() {
        // Against a post that stands at the edge of the room, clear of the stair and of the way in.
        int x = (int) Math.floor(cx) + 1, z = (int) Math.floor(cz + Math.sqrt(core * core - (x - cx) * (x - cx)));
        return new int[]{x, z - 1, 0, 1};
    }

    @Override
    void raise() {
        shell();
        foot();
        crown();
        floors();
        loops();
        portal(wall);
        for (int x = 0; x < wall + 1; x++) for (int z = -1; z <= 1; z++) for (int y = 0; y < 2; y++) m.clear(x, y, z);
        if (p.get(Params.ACCESS).stairs()) stairs();
        if (p.get(Params.ACCESS).ladder()) climb();
        boolean house = w >= 17;
        if (house) beacon();
        if (p.get(Params.ACCESS).stairs()) rails();
        if (p.bool(Params.FURNISHINGS)) for (int i = 0; i < floors.size() - 1; i++) furnish(i);
        if (!house && p.bool(Params.FURNISHINGS)) brazier();
    }

    private void shell() {
        double r = w / 2.0;
        for (int x = 0; x < w; x++) for (int z = z0; z <= z1; z++) {
            double d = out(x, z);
            if (d > r) continue;
            for (int y = -1; y < h; y++) if (y == -1 || d > in) stone(x, y, z, false);
        }
    }

    /** The battered foot, and a string course where the first and the top storey begin. */
    private void foot() {
        double r = w / 2.0;
        int high = Math.max(3, Math.min(7, h / 7));
        for (int x = -2; x < w + 2; x++) for (int z = z0 - 2; z <= z1 + 2; z++) {
            double d = out(x, z);
            if (d <= r || d > r + 2) continue;
            int top = d > r + 1 ? high / 3 : high;
            for (int y = -1; y < top; y++) m.set(x, y, z, style.plinth.block(p.seed(), x, y, z, 0.1));
            m.stairs(x, top, z, style.plinth.stairs(p.seed(), x, top, z, 0.1), toCentre(x, z), false);
            if (d > r + 1) continue;
            for (int i = 1; i < floors.size() - 1; i++)
                if ((i == 1 || i == floors.size() - 2) && floors.get(i) - 1 > high + 1) trimSlab(x, floors.get(i) - 1, z, true);
        }
    }

    private String toCentre(int x, int z) {
        double dx = cx - x, dz = cz - z;
        return Math.abs(dx) >= Math.abs(dz) ? dx > 0 ? "east" : "west" : dz > 0 ? "south" : "north";
    }

    /** Parapet on two courses of corbels; a merlon over each corbel, one on every axis, so the ring mirrors every way. */
    private void crown() {
        double r = w / 2.0;
        int periods = 4 * Math.max(2, (int) Math.round(Math.PI * (w + 4) / 12.0));
        for (int x = -2; x <= w + 1; x++) for (int z = z0 - 2; z <= z1 + 2; z++) {
            double d = out(x, z);
            if (d > r + 2) continue;
            double t = Math.atan2(z - cz, x - cx) * periods / (2 * Math.PI);
            boolean merlon = Math.abs(t - Math.rint(t)) < 0.3;
            if (d <= r) {
                if (d > in) stone(x, h - 1, z, true);
                continue;
            }
            stone(x, h - 1, z, true);
            if (d <= r + 1) {
                stone(x, h - 2, z, true);
                if (merlon) {
                    stone(x, h - 3, z, true);
                    trimStairs(x, h - 4, z, toCentre(x, z), true);
                }
            } else {
                if (merlon) trimStairs(x, h - 2, z, toCentre(x, z), true);
                stone(x, h, z, false);
                if (merlon) {
                    stone(x, h + 1, z, false);
                    trimSlab(x, h + 2, z, false);
                }
            }
        }
    }

    private Use use(int i) {
        return use(i, Use.STORE, Use.GALLERY, Use.LODGING, Use.ARMOURY, Use.MUNIMENT, Use.GAOL);
    }

    /** Half the width of the well through a gallery's floor, or 0. */
    private int well(int i) {
        return i > 0 && i < floors.size() - 1 && core >= 4.5 && use(i) == Use.GALLERY ? (int) Math.max(2, core * 0.45) : 0;
    }

    private void floors() {
        for (int i = 0; i < floors.size(); i++) {
            int y = floors.get(i) - 1, well = well(i);
            boolean stone = i == 0 || i == floors.size() - 1;
            for (int[] c : roomCells()) {
                int x = c[0], z = c[1];
                double d = out(x, z);
                int ax = (int) Math.round(Math.abs(x - cx)), az = (int) Math.round(Math.abs(z - cz));
                // A well to see and shoot down through, with one bridge over it.
                if (well > 0 && d <= well + 0.5 && az > 1) continue;
                boolean band = d > in - 1 || stone && Math.abs(d - core) < 0.5;
                if (stone) m.set(x, y, z, (band ? style.floorAccent : style.floorField).block(p.seed(), x, y, z, 0));
                else if (d > in - 1) m.set(x, y, z, style.floorBorder.block(p.seed(), x, y, z, 0));
                else m.set(x, y, z, style.timber);
                // Joists, where there is height for them.
                if (i > 0 && floors.get(i) - floors.get(i - 1) >= 6 && Math.floorMod(ax, 3) == (w % 2 == 1 ? 0 : 1)) m.set(x, y - 1, z, style.timberLog, "axis", "z");
            }
            if (well == 0) continue;
            for (int[] c : roomCells()) {
                if (m.air(c[0], y, c[1])) continue;
                for (int[] q : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}})
                    if (room(c[0] + q[0], c[1] + q[1]) && m.air(c[0] + q[0], y, c[1] + q[1]) && !ring(c[0] + q[0], c[1] + q[1]))
                        m.set(c[0], y + 1, c[1], style.trim.wall(p.seed(), c[0], y + 1, c[1], 0));
            }
        }
    }

    /**
     * Loops on the four axes of every storey, and on broad towers to either side: a slit outside, widening to a recess
     * with a floor one can step into and shoot from. The watch's storey has broader lights.
     */
    private void loops() {
        for (int i = 0; i < floors.size() - 1; i++) for (int f = 0; f < 4; f++) {
            boolean top = i == floors.size() - 2 && i > 0;
            int[] at = w >= 25 && i > 0 ? new int[]{-w / 4, 0, w / 4} : new int[]{0};
            for (int u : at) {
                if (i == 0 && f == 0) continue;
                int shift = u < 0 && w % 2 == 0 ? u + 1 : u;
                loop(f, w % 2 == 0 ? shift - (u <= 0 ? 1 : 0) : u, floors.get(i), floors.get(i + 1) - floors.get(i), top && u == 0);
            }
        }
    }

    private void loop(int f, int u, int feet, int gap, boolean broad) {
        int rise = Math.min(3, gap - 3), first = 0;
        while (out(face(f, u, first)[0], face(f, u, first)[1]) > w / 2.0) first++;
        int last = first;
        while (!room(face(f, u, last + 1)[0], face(f, u, last + 1)[1])) last++;
        for (int d = first - 1; d <= last; d++) {
            int half = d > first || broad ? 1 : 0;
            boolean slit = d <= first;
            for (int k = -half; k <= half; k++) {
                int[] c = face(f, u + k, d);
                if (room(c[0], c[1])) continue;
                if (d < first) {
                    // Only what the string courses put in front of it.
                    for (int y = feet + 1; y <= feet + rise; y++) m.clear(c[0], y, c[1]);
                    continue;
                }
                for (int y = slit ? feet + 1 : feet; y <= feet + rise; y++) m.clear(c[0], y, c[1]);
                stone(c[0], feet + rise + 1, c[1], true);
                if (slit) stone(c[0], feet, c[1], true);
                else if (k != 0) faceStairs(f, u + k, feet + rise, d, sideways(f, k), true);
            }
            if (d == first) for (int k : new int[]{-half - 1, half + 1}) for (int y = feet; y <= feet + rise + 1; y++) {
                int[] c = face(f, u + k, d);
                if (out(c[0], c[1]) <= w / 2.0 && !room(c[0], c[1])) stone(c[0], y, c[1], true);
            }
            if (d == first && broad) {
                int[] c = face(f, u, d);
                for (int y = feet + 1; y <= feet + rise; y++) m.set(c[0], y, c[1], style.trim.wall(p.seed(), c[0], y, c[1], 0));
            }
        }
    }

    private void stairs() {
        List<int[]> cells = new ArrayList<>();
        for (int[] c : roomCells()) if (ring(c[0], c[1])) cells.add(c);
        for (int[] c : cells) for (RoundStair.Tread t : stair.over(c[0], c[1])) for (int k = 0; k < 3; k++) {
            m.clear(c[0], t.clearFrom() + k, c[1]);
            kept.add(TowerRoom.voxel(c[0], t.clearFrom() + k, c[1]));
        }
        for (int[] c : cells) for (RoundStair.Tread t : stair.over(c[0], c[1])) {
            if (t.landing()) continue;
            int x = c[0], z = c[1], feet = floors.get(t.storey()), y = Math.floorDiv(t.half(), 2);
            if (t.half() % 2 == 1) trimSlab(x, y, z, false);
            else stone(x, y - 1, z, true);
            // Solid at the foot; where one can walk beneath, a flight a block thick, held by the wall.
            int under = t.half() % 2 == 1 ? y - 1 : y - 2;
            if (under >= feet - 1 && m.air(x, under, z) && t.half() % 2 == 1) stone(x, under, z, false);
            if (y - feet <= 3) for (int k = feet; k < y; k++) if (m.air(x, k, z)) stone(x, k, z, false);
        }
        lights(cells);
    }

    /** Lamps in little recesses of the outer wall, above the treads, every few steps. */
    private void lights(List<int[]> cells) {
        List<int[]> lit = new ArrayList<>();
        for (int[] c : cells) for (RoundStair.Tread t : stair.over(c[0], c[1])) {
            if (out(c[0], c[1]) < in - 1) continue;
            int y = t.clearFrom() + 1;
            if (lit.stream().anyMatch(l -> Math.abs(l[0] - c[0]) + Math.abs(l[1] - c[1]) + Math.abs(l[2] - y) < 8)) continue;
            double dx = c[0] - cx, dz = c[1] - cz;
            int ox = Math.abs(dx) >= Math.abs(dz) ? (int) Math.signum(dx) : 0, oz = ox == 0 ? (int) Math.signum(dz) : 0;
            int x = c[0] + ox, z = c[1] + oz;
            if (room(x, z) || out(x + ox, z + oz) > w / 2.0 || m.air(x, y, z) || m.air(x, y - 1, z) || m.air(x, y + 1, z) || m.air(x + ox, y, z + oz)) continue;
            m.set(x, y, z, "minecraft:lantern", "hanging", "false");
            lit.add(new int[]{c[0], c[1], y});
        }
    }

    /** A kerb of stone posts wherever a floor ends at the stairwell, and up the open side of the flights if asked for. */
    private void rails() {
        for (int i = 1; i < floors.size(); i++) {
            int feet = floors.get(i);
            for (int x = 0; x < w; x++) for (int z = z0; z <= z1; z++) {
                if (m.air(x, feet - 1, z) || !m.air(x, feet, z) || on(x, z, feet)) continue;
                boolean edge = false;
                for (int[] q : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) edge |= drop(x + q[0], z + q[1], feet);
                if (edge) m.set(x, feet, z, style.trim.wall(p.seed(), x, feet, z, 0));
            }
        }
        if (!p.bool(Params.HANDRAILS)) return;
        for (int[] c : roomCells()) {
            if (ring(c[0], c[1])) continue;
            for (int[] q : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                int x = c[0] + q[0], z = c[1] + q[1];
                if (!ring(x, z)) continue;
                for (RoundStair.Tread t : stair.over(x, z)) {
                    int y = t.clearFrom();
                    if (t.landing() || y - floors.get(t.storey()) < 2 || floors.get(t.storey() + 1) - y < 2 || !m.air(c[0], y, c[1])) continue;
                    m.set(c[0], y, c[1], style.timberTrapdoor, "facing", Mason.dir(-q[0], -q[1]), "open", "true", "half", "bottom");
                }
            }
        }
    }

    /** Whether the cell is a tread or landing one steps onto from this level. */
    private boolean on(int x, int z, int feet) {
        return ring(x, z) && stair.over(x, z).stream().anyMatch(t -> Math.abs(t.half() - 2 * feet) <= 1 || t.landing() && t.half() == 2 * feet);
    }

    private boolean drop(int x, int z, int feet) {
        return ring(x, z) && m.air(x, feet - 1, z) && stair.over(x, z).stream().noneMatch(t -> Math.abs(t.half() - 2 * feet) <= 1);
    }

    private void furnish(int i) {
        int feet = floors.get(i);
        List<int[]> ways = new ArrayList<>();
        int mx = (int) Math.round(cx), mz = (int) Math.round(cz);
        if (i == 0) for (int x = wall; x <= mx - (core < 4 ? 1 : 3); x++) for (int z = -1; z <= 1; z++) ways.add(new int[]{x, z});
        ladderWays(ways);
        for (int[] c : roomCells()) {
            boolean keep = false;
            for (int[] q : new int[][]{{0, 0}, {1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                int x = c[0] + q[0], z = c[1] + q[1];
                keep |= p.get(Params.ACCESS).stairs() && ring(x, z) && on(x, z, feet);
                // The step up to a loop.
                keep |= !room(x, z) && m.air(x, feet, z) && m.air(x, feet + 1, z);
            }
            if (keep) ways.add(c);
        }
        if (ways.isEmpty()) ways.add(new int[]{mx, mz});
        new TowerRoom(m, style, cx, cz, i, feet, kept, roomCells(), ways).furnish(use(i));
    }

    /** A round house for the beacon: piers and arches open all round, a stone hearth in the middle, and a steep cone over. */
    private void beacon() {
        double r = Math.floor(w * 0.22) + (w % 2 == 1 ? 0.5 : 0);
        int high = w >= 23 ? 6 : 5;
        for (int x = 0; x < w; x++) for (int z = z0; z <= z1; z++) {
            double d = out(x, z);
            if (d > r + 1) continue;
            double ax = Math.abs(x - cx), az = Math.abs(z - cz), across = Math.min(ax, az);
            boolean shell = d > r - 1 && d <= r;
            if (shell) for (int y = h; y < h + high; y++) {
                // Openings three wide on the axes, arched; breast walls between the piers on big ones.
                boolean gap = across <= 1.1;
                if (gap && y < h + 3) continue;
                if (gap && y == h + 3) {
                    if (across > 0.6) trimStairs(x, y, z, ax < az ? x < cx ? "west" : "east" : z < cz ? "north" : "south", true);
                    continue;
                }
                stone(x, y, z, y == h || y >= h + high - 1 || Math.abs(across - 2) < 0.6);
            }
        }
        // The cone, two courses to a block of slope, over eaves a block out.
        for (int k = 0; ; k++) {
            double out = r + 1 - Math.max(0, k - 1) * 0.5, y = h + high + k;
            if (out < 0.4) {
                int top = h + high + k;
                if (w % 2 == 1) {
                    int x = (int) cx, z = (int) cz;
                    m.set(x, top, z, style.ridge.wall(p.seed(), x, top, z, 0));
                    m.set(x, top + 1, z, "minecraft:lightning_rod", "facing", "up");
                }
                break;
            }
            for (int x = -1; x <= w; x++) for (int z = z0 - 1; z <= z1 + 1; z++) {
                double d = out(x, z);
                if (d > out || d <= out - 1.6) continue;
                m.set(x, (int) y, z, style.roof.block(p.seed(), x, (int) y, z, 0));
            }
        }
        if (p.bool(Params.FURNISHINGS)) brazier();
    }

    /** The beacon itself, in the middle of the deck, and lamps for the watch. */
    private void brazier() {
        for (int x = (int) Math.floor(cx); x <= Math.ceil(cx); x++) for (int z = (int) Math.floor(cz); z <= Math.ceil(cz); z++) {
            if (kept.contains(TowerRoom.voxel(x, h, z)) || m.air(x, h - 1, z)) continue;
            stone(x, h, z, true);
            m.set(x, h + 1, z, "minecraft:campfire", "lit", "true", "signal_fire", "true", "facing", "west");
            for (int[] q : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                int a = x + q[0], b = z + q[1];
                if (!m.air(a, h, b) || m.air(a, h - 1, b) || kept.contains(TowerRoom.voxel(a, h, b))) continue;
                trimStairs(a, h, b, Mason.dir(-q[0], -q[1]), false);
            }
        }
    }
}
