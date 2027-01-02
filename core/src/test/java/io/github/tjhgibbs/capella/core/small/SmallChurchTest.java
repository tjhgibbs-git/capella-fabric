package io.github.tjhgibbs.capella.core.small;

import io.github.tjhgibbs.capella.core.Walker;
import io.github.tjhgibbs.capella.core.blockstate.BlockState;
import io.github.tjhgibbs.capella.core.blockstate.Blockstates;
import io.github.tjhgibbs.capella.core.kit.TowerCap;
import io.github.tjhgibbs.capella.core.params.Params.Stone;
import io.github.tjhgibbs.capella.core.raster.Volume;
import io.github.tjhgibbs.capella.core.small.SmallChurch.Belfry;
import io.github.tjhgibbs.capella.core.small.SmallChurch.Kind;
import org.junit.jupiter.api.Test;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/** Chapels and parish churches: every room got to from the west door, by stair or ladder, and nothing hanging in the air. */
class SmallChurchTest {
    private static final TowerCap[] CAPS = {TowerCap.FLAT, TowerCap.SPIRE, TowerCap.DOME, TowerCap.SADDLEBACK};

    private static List<SmallChurch.Spec> spread(int more) {
        List<SmallChurch.Spec> out = new ArrayList<>();
        Random rnd = new Random(20270101);
        for (Kind kind : new Kind[]{Kind.CHAPEL, Kind.PARISH}) {
            int[][] r = SmallChurch.ranges(kind);
            for (int i = 0; i < 8 + more; i++) {
                int[] s = new int[3];
                for (int k = 0; k < 3; k++) s[k] = i < 8 ? r[k][i >> k & 1] : r[k][0] + rnd.nextInt(r[k][1] - r[k][0] + 1);
                Belfry b = kind == Kind.PARISH && i % 4 != 3 ? Belfry.TOWER : Belfry.values()[i % 3];
                out.add(new SmallChurch.Spec(kind, s[0], s[1], s[2], b, CAPS[rnd.nextInt(4)], rnd.nextBoolean(), rnd.nextInt(4) > 0,
                        Stone.values()[rnd.nextInt(Stone.values().length)], rnd.nextInt(1 << 30)));
            }
            int[] d = kind == Kind.CHAPEL ? new int[]{27, 13, 11} : new int[]{48, 15, 12};
            for (int seed = 1; seed <= 8; seed++)
                out.add(new SmallChurch.Spec(kind, d[0], d[1], d[2], kind == Kind.CHAPEL ? Belfry.BELLCOTE : Belfry.TOWER, CAPS[seed % 4], true, true, Stone.LIMESTONE, seed));
            // Every height, where a loft first finds room under the roof.
            for (int h = SmallChurch.ranges(kind)[2][0]; h <= 12; h++) for (Belfry b : Belfry.values())
                out.add(new SmallChurch.Spec(kind, kind == Kind.CHAPEL ? 35 : d[0], d[1], h, b, CAPS[h % 4], true, true, Stone.LIMESTONE, h));
        }
        return out;
    }

    private static Walker.World world(Mason m) {
        return (x, y, z) -> {
            BlockState s = m.get(x, y, z);
            return s == null ? "" : s.key();
        };
    }

    /** What {@link Walker} reaches, and whatever it reaches from the ladders it comes to. */
    static Set<Long> climb(Walker.World w, int fromX) {
        Set<Long> seen = new HashSet<>(Walker.walk(w, fromX, 0, 0, 2_000_000));
        ArrayDeque<Long> q = new ArrayDeque<>(seen);
        Set<Long> rungs = new HashSet<>();
        while (!q.isEmpty()) {
            long k = q.poll();
            int x = (int) (k >> 40) - 4096, y = (int) (k >> 20 & 0xfffff) - 512, z = (int) (k & 0xfffff) - 4096;
            for (int[] d : new int[][]{{0, 0}, {1, 0}, {-1, 0}, {0, 1}, {0, -1}}) for (int from = y - 1; from <= y + 1; from++) {
                if (!w.at(x + d[0], from, z + d[1]).contains("ladder") || !rungs.add(Walker.key(x + d[0], from, z + d[1]))) continue;
                for (int dir : new int[]{1, -1}) for (int at = from; w.at(x + d[0], at, z + d[1]).contains("ladder"); at += dir) {
                    rungs.add(Walker.key(x + d[0], at, z + d[1]));
                    for (int[] e : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) for (int up = 0; up <= 1; up++) {
                        int nx = x + d[0] + e[0], nz = z + d[1] + e[1];
                        if (seen.contains(Walker.key(nx, at + up, nz)) || Double.isNaN(Walker.stand(w, nx, at + up, nz))) continue;
                        for (long n : Walker.walk(w, nx, at + up, nz, 2_000_000)) if (seen.add(n)) q.add(n);
                    }
                }
            }
        }
        return seen;
    }

    @Test
    void everyRoomIsReachedFromTheWestDoor() {
        List<String> lost = new ArrayList<>();
        Set<String> kinds = new HashSet<>();
        for (SmallChurch.Spec spec : spread(60)) {
            SmallChurch c = SmallChurch.of(spec);
            Walker.World w = world(c.m);
            Set<Long> dug = new HashSet<>();
            for (int[] d : c.excavation) dug.add(Walker.key(d[0], d[1], d[2]));
            // The ground outside.
            Walker.World ground = (x, y, z) -> {
                String s = w.at(x, y, z);
                return s.isEmpty() && y == -1 && !dug.contains(Walker.key(x, y, z)) ? "minecraft:grass_block" : s;
            };
            Walker.World near = (x, y, z) -> x < -6 || x > 90 || Math.abs(z) > 24 ? "minecraft:stone" : ground.at(x, y, z);
            Set<Long> seen = climb(near, -3);
            assertTrue(c.places.size() >= 1);
            for (ChurchKit.Place a : c.places) {
                kinds.add(a.name());
                boolean there = false;
                for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) for (int dy = -1; dy <= 1; dy++)
                    there |= seen.contains(Walker.key(a.x() + dx, a.y() + dy, a.z() + dz));
                if (!there) lost.add(a + (Double.isNaN(Walker.stand(near, a.x(), a.y(), a.z()))
                        ? " no room: " + w.at(a.x(), a.y() - 1, a.z()) + "|" + w.at(a.x(), a.y(), a.z()) + "|" + w.at(a.x(), a.y() + 1, a.z()) : "") + " " + spec);
            }
        }
        assertTrue(lost.isEmpty(), lost.size() + " not reached:\n" + String.join("\n", lost.subList(0, Math.min(40, lost.size()))));
        assertTrue(kinds.containsAll(List.of("ringing chamber", "clock chamber", "belfry", "tower top", "loft", "vestry", "crypt", "pulpit", "chancel")), kinds.toString());
    }

    /** The bell tower on its own is climbed to its top at every size, in the finished building. */
    @Test
    void theBellTowerIsClimbedToTheTop() {
        List<String> lost = new ArrayList<>();
        for (int width : new int[]{5, 7, 9, 11, 13}) for (int height : new int[]{12, 16, 21, 22, 28, 35, 48})
            for (TowerCap cap : List.of(TowerCap.SPIRE, TowerCap.SADDLEBACK, TowerCap.FLAT)) {
                SmallChurch.Spec spec = new SmallChurch.Spec(Kind.TOWER, width, width, height, Belfry.TOWER, cap, false, false, Stone.LIMESTONE, 3);
                Volume v = SmallChurch.build(spec, 0);
                Walker.World w = (x, y, z) -> x < 0 || x >= width || Math.abs(z) > width / 2 ? "minecraft:stone"
                        : !v.contains(x, y, z) || v.isAirAt(x, y, z) ? "" : v.keyAt(x, y, z);
                int roof = Math.max(16, height), top = -1;
                // The smallest is one block across inside: a ladder from the door to the bell, and nowhere to step off it.
                if (width == 5) while (w.at(2, top + 1, 0).contains("ladder")) top++;
                else for (long k : climb(w, 1)) top = Math.max(top, (int) (k >> 20 & 0xfffff) - 512);
                if (top < (width == 5 ? SmallChurch.bellFloor(roof) + 1 : roof)) lost.add(top + " of " + roof + " " + spec);
            }
        assertTrue(lost.isEmpty(), lost.size() + ": " + String.join("\n", lost));
    }

    /** There is room to stand at every step from the lawn through the porch to the side door. */
    @Test
    void theWayInThroughThePorchIsClear() {
        int porches = 0;
        for (SmallChurch.Spec spec : spread(60)) {
            SmallChurch c = SmallChurch.of(spec);
            Walker.World w = world(c.m);
            for (ChurchKit.Place a : c.places) if (a.name().equals("porch")) {
                porches++;
                for (int y = 0; y <= 1; y++) {
                    String s = w.at(a.x(), y, a.z());
                    assertTrue(s.isEmpty() || s.contains("_door[") || y == 0 && s.contains("_stairs") && s.contains("half=bottom"), s + " in the way at " + a + " " + spec);
                }
            }
        }
        assertTrue(porches > 100);
    }

    /** Seen from the west, the two sides of the front stand out and step back alike, whichever way the church is turned. */
    @Test
    void theWestFrontIsTheSameOnBothSidesOfTheDoor() {
        List<String> bad = new ArrayList<>();
        for (SmallChurch.Spec spec : spread(40)) for (int turns = 0; turns < 4; turns++) {
            Volume v = SmallChurch.build(spec, turns);
            int half = spec.belfry() == SmallChurch.Belfry.TOWER ? 3 : Math.min(4, (spec.width() - 1) / 2 - 1);
            for (int y = 0; y < v.minY + v.sizeY; y++) for (int z = 1; z <= half; z++) {
                int a = front(v, y, z, turns), b = front(v, y, -z, turns);
                if (a != b) bad.add(y + " " + z + ": " + a + " and " + b + " turned " + turns + " " + spec);
            }
        }
        assertTrue(bad.isEmpty(), bad.size() + ":\n" + String.join("\n", bad.subList(0, Math.min(30, bad.size()))));
    }

    /** How far in from the west the first block is, as far as the inside of the wall. */
    private static int front(Volume v, int y, int z, int turns) {
        for (int x = -4; x <= 1; x++) {
            int tx = x, tz = z;
            for (int i = 0; i < turns; i++) {
                int nx = -tz;
                tz = tx;
                tx = nx;
            }
            if (v.contains(tx, y, tz) && !v.isAirAt(tx, y, tz)) return x;
        }
        return 2;
    }

    @Test
    void laddersLanternsAndBellsAreHeldAndNothingFloats() {
        List<String> bad = new ArrayList<>();
        for (SmallChurch.Spec spec : spread(30)) {
            Volume v = SmallChurch.build(spec, 0);
            int before = bad.size();
            for (int y = v.minY; y < v.minY + v.sizeY; y++) for (int z = v.minZ; z < v.minZ + v.sizeZ; z++) for (int x = v.minX; x < v.minX + v.sizeX; x++) {
                if (v.isAirAt(x, y, z) || bad.size() - before > 3) continue;
                String s = v.keyAt(x, y, z), id = s.replaceAll("\\[.*", ""), why = null;
                if (id.endsWith("lantern") && s.contains("hanging=true") || id.endsWith(":bell")) {
                    if (!holds(v, x, y + 1, z)) why = "hangs from nothing";
                } else if (id.endsWith("candle") || id.endsWith("carpet") || id.endsWith("lectern") || id.endsWith("cauldron") || id.endsWith("_door") && s.contains("half=lower")) {
                    if (!full(v, x, y - 1, z) && !v.keyAt(x, y - 1, z).contains("half=top") && !v.keyAt(x, y - 1, z).contains("_slab")) why = "stands on nothing";
                } else if (id.endsWith("ladder")) {
                    int dx = s.contains("facing=east") ? -1 : s.contains("facing=west") ? 1 : 0, dz = s.contains("facing=south") ? -1 : s.contains("facing=north") ? 1 : 0;
                    if (!full(v, x + dx, y, z + dz)) why = "fixed to nothing";
                }
                if (why != null) bad.add(id + " at " + x + " " + y + " " + z + " " + why + " " + spec);
            }
            String adrift = adrift(v);
            if (adrift != null) bad.add(adrift + " " + spec);
        }
        assertTrue(bad.isEmpty(), bad.size() + ":\n" + String.join("\n", bad.subList(0, Math.min(40, bad.size()))));
    }

    private static boolean full(Volume v, int x, int y, int z) {
        return v.contains(x, y, z) && !v.isAirAt(x, y, z) && Blockstates.isFullCube(v.at(x, y, z));
    }

    private static boolean holds(Volume v, int x, int y, int z) {
        return full(v, x, y, z) || v.contains(x, y, z) && v.keyAt(x, y, z).matches(".*(chain|_fence|_wall|type=bottom|half=bottom).*");
    }

    /** A piece of the building joined to the rest by no face, or null. */
    private static String adrift(Volume v) {
        boolean[] seen = new boolean[v.length()];
        List<int[]> groups = new ArrayList<>();
        for (int y = v.minY; y < v.minY + v.sizeY; y++) for (int z = v.minZ; z < v.minZ + v.sizeZ; z++) for (int x = v.minX; x < v.minX + v.sizeX; x++) {
            if (seen[v.index(x, y, z)] || v.keyAt(x, y, z).endsWith("air")) continue;
            ArrayDeque<int[]> q = new ArrayDeque<>(List.of(new int[]{x, y, z}));
            seen[v.index(x, y, z)] = true;
            int n = 0;
            while (!q.isEmpty()) {
                int[] c = q.poll();
                n++;
                for (int[] d : new int[][]{{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}}) {
                    int a = c[0] + d[0], b = c[1] + d[1], e = c[2] + d[2];
                    if (!v.contains(a, b, e) || seen[v.index(a, b, e)] || v.keyAt(a, b, e).endsWith("air")) continue;
                    seen[v.index(a, b, e)] = true;
                    q.add(new int[]{a, b, e});
                }
            }
            groups.add(new int[]{x, y, z, n});
        }
        groups.sort((a, b) -> b[3] - a[3]);
        if (groups.size() < 2) return null;
        int[] g = groups.get(1);
        return (groups.size() - 1) + " loose, " + g[3] + " blocks with " + v.keyAt(g[0], g[1], g[2]) + " at " + g[0] + " " + g[1] + " " + g[2];
    }
}
