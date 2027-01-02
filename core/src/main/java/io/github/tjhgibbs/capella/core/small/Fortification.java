package io.github.tjhgibbs.capella.core.small;

import io.github.tjhgibbs.capella.core.params.BuildingParams;
import io.github.tjhgibbs.capella.core.hash.Hash;
import io.github.tjhgibbs.capella.core.params.Params;
import io.github.tjhgibbs.capella.core.params.Params.BuildingType;
import io.github.tjhgibbs.capella.core.raster.Volume;

/** Independent block builders for pristine castles, using the existing stone mixes and placement frame.
 * Tower origin: west doorway at floor level. Wall origin: centre of the west end at ground level.
 * Heights measure to the fighting deck; parapets, turrets and roofs rise above it.
 */
public final class Fortification {
    private final BuildingParams p;
    private final Mason m;
    private final Style style;
    private final BuildingType type;
    private final int w, h, length;

    private Fortification(BuildingParams source) {
        p = source.copy();
        Params.clampSizes(p);
        type = p.get(Params.TYPE);
        w = p.integer(Params.WIDTH);
        h = p.integer(Params.HEIGHT);
        length = p.integer(Params.LENGTH);
        m = new Mason(p.seed());
        style = Style.of(p.get(Params.STONE));
    }

    public static Volume build(BuildingParams p, int turns) {
        if (!p.get(Params.TYPE).fortification()) throw new IllegalArgumentException("Not a fortification");
        if (p.get(Params.TYPE).bridge()) return Bridge.build(p, turns);
        BuildingType type = p.get(Params.TYPE);
        if (type.outbuilding() || type.compactTower()) return Garrison.build(p, turns);
        if (type == BuildingType.SQUARE_KEEP) return SquareKeep.build(p, turns);
        if (!type.wall()) return CastleTower.build(p, turns);
        Fortification f = new Fortification(p);
        f.wall();
        return f.m.toVolume(turns);
    }

    private void stone(int x, int y, int z, boolean trim) {
        stone(m, style, x, y, z, trim);
    }

    /** Castle masonry, also for the gatehouse and what is inside the wall. */
    static void stone(Mason m, Style style, int x, int y, int z, boolean trim) {
        // Keep large surfaces coherent; reserve the noisier mix for broad weathered patches.
        String block = trim ? style.trim.block(m.seed, x, y, z, 0)
                : Hash.noise3(m.seed, "castle-masonry", x, y, z, 5) < 0.36
                ? style.wall.block(m.seed, x, y, z, 0) : style.wall.blocks().get(1);
        m.set(x, y, z, block);
    }

    /**
     * A struck two-centred opening over columns x0..x1: plain jambs up to the springing, then
     * each side an arc whose centre lies (k-1) half-spans beyond the far springer (k = 2 is
     * equilateral, 1 a round arch). The same construction as the Gothic bridge's arcades.
     */
    record Pointed(int x0, int x1, int spring, double k) {
        double rise(double dx) {
            double a = (x1 - x0 + 1) / 2.0, e = (k - 1) * a, q = k * a * k * a - (dx + e) * (dx + e);
            return q < 0 ? -1 : Math.sqrt(q);
        }

        boolean open(int x, int y) {
            if (x < x0 || x > x1) return false;
            return y < spring || y - spring + 0.5 <= rise(Math.abs(x - (x0 + x1) / 2.0));
        }

        /** Solid, and touching the opening at or above the springing: a voussoir. */
        boolean ring(int x, int y) {
            if (y < spring || open(x, y)) return false;
            for (int dx = -1; dx <= 1; dx++) for (int dy = -1; dy <= 1; dy++) if (open(x + dx, y + dy)) return true;
            return false;
        }

        /** Where the intrados steps: -1 or 1 for the side the haunch stair backs onto, else 0. */
        int step(int x, int y) {
            if (open(x, y)) return 0;
            int side = x > (x0 + x1) / 2.0 ? 1 : -1;
            return open(x, y - 1) && open(x - side, y) ? side : 0;
        }

        /** The steepest arch whose crown course is {@code crown} and whose jambs stand {@code jamb} above {@code base}. */
        static Pointed fit(int x0, int x1, int base, int crown, int jamb) {
            Pointed arch = null;
            for (double k : new double[]{2.0, 1.4, 1.0}) {
                Pointed probe = new Pointed(x0, x1, 0, k);
                int rise = (int) Math.floor(probe.rise((x1 - x0 + 1) % 2 == 0 ? 0.5 : 0) - 0.5);
                arch = new Pointed(x0, x1, crown - rise, k);
                if (arch.spring >= base + jamb) break;
            }
            return arch;
        }
    }

    /**
     * The clear bays between a wall's piers, mirrored about its middle: about eight to a bay,
     * two-block piers between, and one block of plain wall at each end so the module finishes
     * flush for a tower or the next length of wall.
     */
    private java.util.List<int[]> wallBays(int from, int to) {
        int run = to - from + 1;
        java.util.List<int[]> out = new java.util.ArrayList<>();
        if (run < 6) return out;
        int n = Math.max(1, (int) Math.round(run / 8.0));
        while (n > 1 && run - 2 - 2 * (n - 1) < 4 * n) n--;
        int clear = run - 2 - 2 * (n - 1);
        int[] spans = new int[n];
        java.util.Arrays.fill(spans, clear / n);
        int r = clear % n;
        if (n % 2 == 1 && r % 2 == 1) { spans[n / 2]++; r--; }
        for (int j = 0; r >= 2; j++, r -= 2) {
            int a = (n - 1) / 2 - (n % 2 == 1 ? 1 : 0) - j;
            if (n % 2 == 1 && a < 0) { spans[n / 2] += 2; continue; }
            spans[a]++; spans[n - 1 - a]++;
        }
        int x = from + 1;
        for (int i = 0; i < n; i++) {
            out.add(new int[]{x, x + spans[i] - 1});
            // An odd block left over widens the middle pier.
            x += spans[i] + 2 + (r == 1 && i == n / 2 - 1 ? 1 : 0);
        }
        return out;
    }

    private boolean tiers() {
        return type == BuildingType.CURTAIN_WALL && h >= 18;
    }

    /** Buttresses set off once, at this course: the lowest string course of a tall wall, which marks a floor inside. */
    private int wallSetOff() {
        return tiers() ? WallChambers.levels(h)[1] - 1 : Math.max(1, (h - 3) / 2);
    }

    private int wallButtressReach(int y) {
        return type == BuildingType.PLAIN_WALL || y >= wallSetOff() ? 1 : 2;
    }

    /** Counted out from the middle of the wall, so both ends finish alike: merlons of three with gaps of two between. 0 gap, 1 merlon, 2 its middle. */
    private int wallMerlon(int x) {
        int k = Math.abs(2 * x - (length - 1)) / 2 + (length % 2 == 0 ? 3 : 0), r = k % 5;
        return r == 0 ? 2 : r == 1 || r == 4 ? 1 : 0;
    }

    /**
     * The outer (field) face is -z, on the builder's left when the wall is laid away from them:
     * buttresses, the corbel table and the battlements stand on that face only. The inner
     * (court) face is flush, with a one-block parapet behind the walk.
     */
    private void wall() {
        int z0 = -w / 2, z1 = z0 + w - 1;
        boolean walk = p.bool(Params.WALKABLE);
        boolean plain = type == BuildingType.PLAIN_WALL;
        // A gatehouse parts the wall into two runs, each with its own whole bays.
        java.util.List<int[]> bays = new java.util.ArrayList<>();
        boolean[] pier = new boolean[length];
        int[][] runs = {{0, length - 1}};
        if (p.bool(Params.GATEHOUSE)) {
            CastleGatehouse.Layout gate = CastleGatehouse.layout(p);
            runs = new int[][]{{0, gate.x0() - 1}, {gate.x1() + 1, length - 1}};
        }
        // Gate towers take one up to the walk; everywhere else the wall has its own stair.
        boolean stair = !p.bool(Params.GATEHOUSE) || CastleGatehouse.layout(p).compact();
        java.util.List<WallChambers> insides = new java.util.ArrayList<>();
        for (int[] run : runs) {
            java.util.List<int[]> part = wallBays(run[0], run[1]);
            insides.add(new WallChambers(m, style, p, run, part));
            for (int i = 0; i + 1 < part.size(); i++)
                for (int x = part.get(i)[1] + 1; x < part.get(i + 1)[0]; x++) pier[x] = true;
            bays.addAll(part);
        }
        int[] sides = plain ? new int[]{-1, 1} : new int[]{-1};
        for (int x = 0; x < length; x++) for (int y = -1; y < h; y++) for (int z = z0; z <= z1; z++)
            stone(x, y, z, y == h - 2 || y == 1);

        if (type == BuildingType.ARCADED_WALL) {
            // Pointed openings through the wall, crowns level, at least three courses of spandrel
            // over them; the voussoirs are dressed on both faces and the intrados is smoothed.
            int crown = Math.max(1, h - (h >= 9 ? 5 : 4));
            for (int[] bay : bays) {
                // The stair to the walk fills one bay, which keeps its arch in outline.
                boolean shut = false;
                for (WallChambers in : insides) {
                    int[] taken = stair ? in.stairSpan() : null;
                    shut |= taken != null && taken[0] <= bay[1] && taken[1] >= bay[0];
                }
                Pointed arch = Pointed.fit(bay[0], bay[1], 0, crown, 2);
                int cap = Math.max(6, h / 2);
                // Very tall walls keep the openings in proportion rather than slot-like.
                if (arch.spring() > cap) arch = new Pointed(bay[0], bay[1], cap, arch.k());
                for (int x = bay[0] - 1; x <= bay[1] + 1; x++) for (int y = h - 3; y >= 0; y--) {
                    if (arch.open(x, y)) { if (!shut) for (int z = z0; z <= z1; z++) m.clear(x, y, z); continue; }
                    if (!arch.ring(x, y)) continue;
                    if (shut) { for (int z : new int[]{z0, z1}) stone(x, y, z, true); continue; }
                    int step = arch.step(x, y);
                    for (int z = z0; z <= z1; z++) {
                        if (step != 0) m.stairs(x, y, z, style.trim.stairs(p.seed(), x, y, z, 0), step > 0 ? "east" : "west", true);
                        else if (z == z0 || z == z1) stone(x, y, z, true);
                    }
                }
            }
        }

        // Blind pointed panels between the buttresses give the outer face its bays. A tall wall
        // takes two tiers, parted by a string course at the buttress set-off.
        boolean tiers = tiers();
        int[] levels = WallChambers.levels(h);
        if (type == BuildingType.CURTAIN_WALL && h >= 9) {
            int[][] ranges = {{2, h - 5}};
            if (tiers) {
                ranges = new int[levels.length - 1][];
                for (int i = 0; i < ranges.length; i++) ranges[i] = new int[]{levels[i] + (i == 0 ? 2 : 1), i == ranges.length - 1 ? h - 5 : levels[i + 1] - 3};
            }
            for (int[] bay : bays) for (int[] range : ranges) {
                Pointed panel = Pointed.fit(bay[0], bay[1], range[0], range[1], 1);
                for (int x = bay[0]; x <= bay[1]; x++) for (int y = range[0]; y <= range[1] + 1; y++) {
                    int step = panel.step(x, y);
                    if (panel.open(x, y) && y <= range[1]) m.clear(x, y, z0);
                    else if (step != 0) m.stairs(x, y, z0, style.trim.stairs(p.seed(), x, y, z0, 0), step > 0 ? "east" : "west", true);
                }
            }
        }

        for (int side : sides) {
            int edge = side < 0 ? z0 : z1;
            String back = side < 0 ? "south" : "north";
            for (int x = 0; x < length; x++) {
                if (pier[x]) {
                    for (int y = -1; y <= h - 3; y++) {
                        int reach = wallButtressReach(y);
                        for (int d = 1; d <= reach; d++) stone(x, y, edge + side * d, y == 1 || y == h - 3);
                        // Weather the exposed shoulder where the buttress sets back.
                        for (int d = reach + 1; y >= 0 && d <= wallButtressReach(y - 1); d++)
                            m.stairs(x, y, edge + side * d, style.trim.stairs(p.seed(), x, y, edge, 0), back, false);
                    }
                    stone(x, h - 2, edge + side, true);
                } else if (tiers) {
                    for (int i = 1; i < levels.length - 1; i++)
                        m.stairs(x, levels[i] - 1, edge + side, style.trim.stairs(p.seed(), x, levels[i] - 1, edge, 0), back, true);
                }
                if (plain) {
                    // Bottom slabs sit directly on the capital; top slabs left a half-block gap.
                    m.slab(x, h - 1, edge + side, style.trim.slab(p.seed(), x, h, edge, 0), false);
                } else {
                    // A corbel table: every other block a bracket under the continuous cornice.
                    if (!pier[x] && x % 2 == 1)
                        m.stairs(x, h - 2, edge + side, style.trim.stairs(p.seed(), x, h, edge, 0), back, true);
                    stone(x, h - 1, edge + side, true);
                }
            }
        }

        // The wall spreads at its foot: a weathered course between the buttresses, and one round each of them.
        for (int side : sides) for (int x = 0; x < length; x++) {
            int edge = side < 0 ? z0 : z1, out = edge + side * (pier[x] ? wallButtressReach(0) + 1 : 1);
            if (m.air(x, 0, edge)) continue;
            stone(x, -1, out, false);
            m.stairs(x, 0, out, style.trim.stairs(p.seed(), x, 0, out, 0), side < 0 ? "south" : "north", false);
        }
        for (WallChambers in : insides) if (in.passages()) in.courtArcade();

        if (walk) for (int x = 0; x < length; x++) {
            if (plain) for (int z : new int[]{z0, z1}) {
                stone(x, h, z, false);
                m.slab(x, h + 1, z, style.trim.slab(p.seed(), x, h, z, 0), false);
            } else {
                stone(x, h, z0, false);
                if (wallMerlon(x) > 0) {
                    // A slot through the middle of each merlon, just under eye level from the walk.
                    if (wallMerlon(x) == 1) stone(x, h + 1, z0, false);
                    else m.slab(x, h + 1, z0, style.trim.slab(p.seed(), x, h, z0, 0), true);
                    m.slab(x, h + 2, z0, style.trim.slab(p.seed(), x, h, z0, 0), false);
                } else m.slab(x, h + 1, z0, style.trim.slab(p.seed(), x, h, z0, 0), false);
                // The court side is a plain kerb: the walk reads as a walk behind a battlement.
                stone(x, h, z1, true);
            }
        }
        if (!walk) {
            // Saddleback coping: weathered outer stairs and a second set-back course to a level ridge.
            // Every course is closed end to end, so the joining ends show a clean profile.
            for (int x = 0; x < length; x++) for (int z = z0; z <= z1; z++) {
                int in = Math.min(z - z0, z1 - z);
                String facing = z - z0 < z1 - z ? "south" : "north";
                if (in == 0) m.stairs(x, h, z, style.trim.stairs(p.seed(), x, h, z, 0), facing, false);
                else {
                    stone(x, h, z, true);
                    if (in == 1 && w >= 5) m.stairs(x, h + 1, z, style.trim.stairs(p.seed(), x, h, z, 0), facing, false);
                    else if (in > 1) stone(x, h + 1, z, true);
                    else m.slab(x, h + 1, z, style.trim.slab(p.seed(), x, h, z, 0), false);
                }
            }
        }
        for (WallChambers in : insides) in.build(stair);
        if (p.bool(Params.GATEHOUSE)) CastleGatehouse.build(m, style, p);
    }
}
