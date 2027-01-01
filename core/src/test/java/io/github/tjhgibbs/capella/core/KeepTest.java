package io.github.tjhgibbs.capella.core;

import io.github.tjhgibbs.capella.core.params.BuildingParams;
import io.github.tjhgibbs.capella.core.params.Params;
import io.github.tjhgibbs.capella.core.params.Presets;
import io.github.tjhgibbs.capella.core.raster.Volume;
import io.github.tjhgibbs.capella.core.small.Fortification;
import io.github.tjhgibbs.capella.core.small.KeepPlan;
import org.junit.jupiter.api.Test;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/** The square keep: every floor and turret top reached on foot by more than one way, at every size. */
class KeepTest {
    private static BuildingParams keep(int width, int height, long seed) {
        return Presets.get("squarekeep").params(seed).set(Params.WIDTH, width).set(Params.HEIGHT, height);
    }

    private static Walker.World world(Volume v) {
        return (x, y, z) -> Math.abs(x) > 70 || Math.abs(z) > 70 ? "minecraft:stone"
                : !v.contains(x, y, z) || v.isAirAt(x, y, z) ? y < 0 ? "minecraft:stone" : "minecraft:air" : v.keyAt(x, y, z);
    }

    private interface Visit {
        void at(int x, int y, int z, String state);
    }

    private static void each(Volume v, Visit f) {
        for (int y = v.minY; y < v.minY + v.sizeY; y++) for (int z = v.minZ; z < v.minZ + v.sizeZ; z++) for (int x = v.minX; x < v.minX + v.sizeX; x++)
            if (!v.isAirAt(x, y, z)) f.at(x, y, z, v.keyAt(x, y, z));
    }

    private static List<BuildingParams> sizes() {
        List<BuildingParams> out = new ArrayList<>();
        for (int width : new int[]{13, 14, 16, 17, 18, 20, 21, 22, 23, 24, 27, 30, 35}) for (int height : new int[]{12, 23, 34, 61, 96})
            out.add(keep(width, height, 1 + (width + height) % 5).set(Params.FLOOR_HEIGHT, 5 + (width * 3 + height) % 8));
        return out;
    }

    /** From the ground door without a jump: to the middle of every floor, every gallery, the wall walk and the tops of the stair turrets. */
    @Test
    void everyFloorIsReachedOnFoot() {
        for (BuildingParams p : sizes()) {
            KeepPlan k = new KeepPlan(p);
            Set<Long> seen = Walker.walk(world(Fortification.build(p, 0)), 0, 0, 0, 1_000_000);
            String at = p.integer(Params.WIDTH) + "x" + k.h + " " + k.floors + " ";
            for (KeepPlan.Storey s : k.storeys) {
                for (int z : new int[]{k.ma, k.mb}) assertTrue(seen.contains(Walker.key(k.x0 + 1, s.floor(), z)), at + s + " front");
                assertTrue(seen.contains(Walker.key(k.x1 - 4, s.floor(), k.ma)), at + s + " back");
                // All four turrets open onto it.
                for (boolean east : new boolean[]{false, true}) for (boolean south : new boolean[]{false, true}) {
                    int[] c = k.corner(east, south);
                    assertTrue(seen.contains(Walker.key(c[0] + c[2], s.floor(), c[1])), at + s + " turret " + east + south);
                }
                if (s.gallery() >= 0) for (int face = 0; face < 4; face++) {
                    int n = 0;
                    for (int u = 6; u < k.w - 6; u++) for (int d = 1; d <= k.t; d++) {
                        int[] c = face == 0 ? new int[]{d, k.z0 + u} : face == 1 ? new int[]{k.w - 1 - d, k.z0 + u} : face == 2 ? new int[]{u, k.z0 + d} : new int[]{u, k.z1 - d};
                        if (seen.contains(Walker.key(c[0], s.gallery(), c[1]))) n++;
                    }
                    assertTrue(n >= k.w - 12, at + "gallery on face " + face + ": " + n);
                }
            }
            for (int[] c : new int[][]{{0, k.ma}, {k.w - 1, k.ma}, {(k.w - 1) / 2, k.z0}, {(k.w - 1) / 2, k.z1}})
                assertTrue(seen.contains(Walker.key(c[0], k.h, c[1])), at + "wall walk " + c[0] + "," + c[1]);
            for (KeepPlan.Newel n : k.newels) assertTrue(seen.contains(Walker.key(n.cx() + n.ix(), k.turretTop, n.cz())), at + "turret top");
        }
    }

    /** Each newel climbs from the ground to its turret's top by itself, with room for a player over every tread. */
    @Test
    void newelStairsClimbAlone() {
        for (BuildingParams p : sizes()) {
            KeepPlan k = new KeepPlan(p);
            Walker.World w = world(Fortification.build(p, 0));
            assertEquals(2, k.newels.size());
            for (KeepPlan.Newel n : k.newels) {
                Walker.World shut = (x, y, z) -> Math.abs(x - n.cx()) > 1 || Math.abs(z - n.cz()) > 1 ? "minecraft:stone" : w.at(x, y, z);
                Set<Long> seen = Walker.walk(shut, n.cx() + n.ix(), 0, n.cz(), 100_000);
                for (int f : k.floors) assertTrue(seen.contains(Walker.key(n.cx() + n.ix(), f, n.cz())), p.encode() + " at " + f);
                assertTrue(seen.contains(Walker.key(n.cx() + n.ix(), k.turretTop, n.cz())), p.encode() + " top");
            }
        }
    }

    /** The main flights are two abreast all the way, with three clear blocks over both lanes. */
    @Test
    void mainFlightsAreBroadAndClear() {
        int flights = 0;
        for (BuildingParams p : sizes()) {
            KeepPlan k = new KeepPlan(p);
            Volume v = Fortification.build(p, 0);
            for (KeepPlan.Flight f : k.flights) {
                flights++;
                assertEquals(0, f.steps().size() % 2);
                for (KeepPlan.Step s : f.steps()) {
                    assertTrue(s.stair() == v.keyAt(s.x(), s.y(), s.z()).contains("_stairs"), p.encode() + " " + s);
                    for (int up = 1; up <= 3; up++) assertTrue(v.isAirAt(s.x(), s.y() + up, s.z()), p.encode() + " over " + s + ": " + v.keyAt(s.x(), s.y() + up, s.z()));
                }
            }
        }
        assertTrue(flights > 10, "flights " + flights);
    }

    @Test
    void accessIsWhatWasAskedFor() {
        for (int width : new int[]{13, 20, 27}) for (Params.Access access : Params.Access.values()) {
            BuildingParams p = keep(width, 40, 3).set(Params.ACCESS, access).set(Params.FOREBUILDING, false);
            KeepPlan k = new KeepPlan(p);
            Volume v = Fortification.build(p, 0);
            Set<Long> seen = climb(v);
            boolean up = access != Params.Access.NONE;
            for (KeepPlan.Storey s : k.storeys) if (s.floor() > 0) assertEquals(up, seen.contains(Walker.key(k.x0 + 1, s.floor(), k.ma)), width + " " + access + " " + s);
            for (boolean east : new boolean[]{false, true}) for (boolean south : new boolean[]{false, true}) {
                int[] c = k.corner(east, south);
                assertEquals(up, seen.contains(Walker.key(c[0] + c[2], k.turretTop, c[1])), width + " " + access + " turret top");
            }
            // Ladders have something behind them in every turn.
            each(v, (x, y, z, s) -> {
                if (!s.contains("ladder")) return;
                String f = v.at(x, y, z).props.get("facing");
                int dz = f.equals("north") ? 1 : f.equals("south") ? -1 : 0, dx = f.equals("west") ? 1 : f.equals("east") ? -1 : 0;
                assertFalse(v.isAirAt(x + dx, y, z + dz), access + " ladder at " + x + "," + y + "," + z);
            });
        }
    }

    /** The outside stair leads over the drawbridge to the hall without the ground door. */
    @Test
    void theForebuildingLeadsToTheHall() {
        for (int width : new int[]{13, 17, 20, 22, 24, 27, 35}) for (int height : new int[]{20, 34, 80}) {
            BuildingParams p = keep(width, height, 2).set(Params.ACCESS, Params.Access.NONE);
            KeepPlan k = new KeepPlan(p);
            Walker.World w = world(Fortification.build(p, 0));
            Set<Long> seen = Walker.walk((x, y, z) -> x == 0 && y < 3 && Math.abs(z) < 4 ? "minecraft:stone" : w.at(x, y, z), -25, 0, k.z0 - 20, 1_000_000);
            int hall = k.storeys.get(1).floor();
            assertTrue(seen.contains(Walker.key(k.x0 + 2, hall, k.ma)), width + "x" + height + " to the hall at " + hall);
            assertFalse(Walker.walk(world(Fortification.build(p.copy().set(Params.FOREBUILDING, false), 0)), -25, 0, k.z0 - 20, 1_000_000)
                    .contains(Walker.key(k.x0 + 2, hall, k.ma)));
        }
    }

    /** Glass stands in an opening: daylight in front of it and the room behind. */
    @Test
    void windowsAreOpenBothWays() {
        for (BuildingParams p : sizes()) {
            KeepPlan k = new KeepPlan(p);
            Volume v = Fortification.build(p, 0);
            int[] n = {0};
            each(v, (x, y, z, s) -> {
                if (!s.contains("glass_pane")) return;
                n[0]++;
                int dx = x == 1 ? 1 : x == k.w - 2 ? -1 : 0, dz = z == k.z0 + 1 ? 1 : z == k.z1 - 1 ? -1 : 0;
                assertTrue(dx == 0 ^ dz == 0, p.encode() + " pane at " + x + "," + y + "," + z);
                assertTrue(v.isAirAt(x - 2 * dx, y, z - 2 * dz), p.encode() + " blocked outside at " + x + "," + y + "," + z + ": " + v.keyAt(x - 2 * dx, y, z - 2 * dz));
                for (int d = 2; d < k.t; d++) assertTrue(v.isAirAt(x + (d - 1) * dx, y, z + (d - 1) * dz) || v.keyAt(x + (d - 1) * dx, y, z + (d - 1) * dz).contains("candle"), p.encode() + " blocked inside at " + x + "," + y + "," + z);
            });
            assertTrue(n[0] >= 4 || k.storeys.size() == 1, p.encode() + " has " + n[0] + " panes");
        }
    }

    /** Nothing hangs in the air, whatever is switched on. */
    @Test
    void nothingFloats() {
        for (BuildingParams p : sizes()) for (boolean on : new boolean[]{false, true}) {
            BuildingParams q = p.copy().set(Params.HOARDING, on).set(Params.FOREBUILDING, !on).set(Params.HANDRAILS, on)
                    .set(Params.TURRET_TOPS, on ? Params.TurretTops.POINTED : Params.TurretTops.BATTLEMENTS);
            Volume v = Fortification.build(q, 0);
            Set<Long> seen = new HashSet<>();
            ArrayDeque<int[]> todo = new ArrayDeque<>(List.of(new int[]{0, -1, 0}));
            seen.add(Walker.key(0, -1, 0));
            while (!todo.isEmpty()) {
                int[] c = todo.poll();
                for (int dx = -1; dx <= 1; dx++) for (int dy = -1; dy <= 1; dy++) for (int dz = -1; dz <= 1; dz++) {
                    if (Math.abs(dx) + Math.abs(dy) + Math.abs(dz) > 2) continue;
                    int x = c[0] + dx, y = c[1] + dy, z = c[2] + dz;
                    if (v.contains(x, y, z) && !v.isAirAt(x, y, z) && seen.add(Walker.key(x, y, z))) todo.add(new int[]{x, y, z});
                }
            }
            each(v, (x, y, z, s) -> assertTrue(seen.contains(Walker.key(x, y, z)), q.encode() + " " + s + " at " + x + "," + y + "," + z));
        }
    }

    /** No two storeys of the default keep serve the same purpose, and the hall rises through two. */
    @Test
    void everyStoreyHasItsOwnPurpose() {
        for (long seed = 1; seed < 6; seed++) {
            KeepPlan k = new KeepPlan(Presets.get("squarekeep").params(seed));
            assertEquals(k.storeys.size(), k.storeys.stream().map(KeepPlan.Storey::room).distinct().count());
            assertTrue(k.storeys.get(1).gallery() > 0 && k.storeys.get(1).tall() >= 10);
            assertEquals(k.h, k.storeys.getLast().top());
            assertFalse(k.flights.isEmpty());
        }
    }

    /** Walks, jumps one up and climbs ladders, from the ground door. */
    private static Set<Long> climb(Volume v) {
        Walker.World w = world(v);
        Set<Long> seen = new HashSet<>();
        ArrayDeque<int[]> q = new ArrayDeque<>(List.of(new int[]{0, 0, 0}));
        seen.add(Walker.key(0, 0, 0));
        while (!q.isEmpty()) {
            int[] c = q.poll();
            List<int[]> next = new ArrayList<>();
            for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) for (int dy = 1; dy >= -2; dy--) next.add(new int[]{c[0] + d[0], c[1] + dy, c[2] + d[1]});
            boolean on = w.at(c[0], c[1], c[2]).contains("ladder");
            if (on) next.add(new int[]{c[0], c[1] + 1, c[2]});
            if (on || w.at(c[0], c[1] - 1, c[2]).contains("ladder")) next.add(new int[]{c[0], c[1] - 1, c[2]});
            for (int[] o : next) {
                if (!v.contains(o[0], o[1], o[2]) || !Walker.clear(w.at(o[0], o[1], o[2])) || !Walker.clear(w.at(o[0], o[1] + 1, o[2]))) continue;
                boolean ladder = w.at(o[0], o[1], o[2]).contains("ladder") || w.at(o[0], o[1] - 1, o[2]).contains("ladder");
                if (!ladder && Double.isNaN(Walker.stand(w, o[0], o[1], o[2]))) continue;
                if (seen.add(Walker.key(o[0], o[1], o[2]))) q.add(o);
            }
        }
        return seen;
    }
}
