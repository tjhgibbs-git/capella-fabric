package io.github.tjhgibbs.capella.core.cathedral;

import io.github.tjhgibbs.capella.core.BuildingGenerator;
import io.github.tjhgibbs.capella.core.field.Field;
import io.github.tjhgibbs.capella.core.geom.Vec3;
import io.github.tjhgibbs.capella.core.layout.Portal;
import io.github.tjhgibbs.capella.core.layout.StructureLayout;
import io.github.tjhgibbs.capella.core.params.BuildingParams;
import io.github.tjhgibbs.capella.core.params.Params;
import io.github.tjhgibbs.capella.core.params.Presets;
import io.github.tjhgibbs.capella.core.voxel.BlockVolume;
import org.junit.jupiter.api.Test;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertTrue;

/** The finished church as a player meets it: the two sides answer each other, and every level can be walked to. */
class CathedralRoutesTest {
    private static final List<String> PRESETS = List.of("priory", "collegiate", "abbeychurch", "abbey", "cathedral",
            "minster", "dark", "basilica", "great", "colossal");

    @Test
    void theFabricIsAMirrorImageAboutTheDoor() {
        List<String> failures = new ArrayList<>();
        for (String preset : PRESETS) for (int turns : new int[]{0, 3}) {
            Church c = new Church(Presets.get(preset).params(5).set(Params.FURNISHINGS, false), turns);
            int axis = (int) c.l.axisZ, wrong = 0, total = 0;
            for (int x = (int) c.l.westX - 8; x < c.l.eastX + 20; x++) for (int off = 0; off < 60; off++)
                for (int y = -4; y < 180; y++) {
                    if (c.insideCrossingTower(x, y, off)) continue;
                    boolean n = c.solid(x, y, axis - 1 - off), s = c.solid(x, y, axis + off);
                    if (n || s) total++;
                    if (n != s) wrong++;
                }
            if (wrong > total / 2000) failures.add(preset + " turned " + turns + ": " + wrong + " of " + total + " cells unanswered");
        }
        assertTrue(failures.isEmpty(), String.join("\n", failures));
    }

    @Test
    void oneRouteReachesTheRoofSpaceTheTowersAndEverySunkFloor() {
        List<String> failures = new ArrayList<>();
        for (String preset : PRESETS) for (long seed : new long[]{1, 8}) {
            Church c = new Church(Presets.get(preset).params(seed), (int) (seed % 4));
            PlanLayout l = c.l;
            int fy = (int) l.levels.floorY, axis = (int) l.axisZ, attic = (int) l.levels.atticWalkY - fy;
            BitSet seen = c.walk();
            String at = preset + ":" + seed + " ";
            int mid = (int) l.westX + 20;
            if (!c.near(seen, mid, attic, axis, 2)) failures.add(at + "roof space");
            for (CathedralShell.TowerSite s : CathedralShell.crossingTowerSites(l)) {
                int cx = (int) (s.x0() + s.x1()) / 2;
                int best = c.highest(seen, (int) s.x0() + 2, (int) s.x1() - 2, (int) s.z0() + 2, (int) s.z1() - 2);
                int want = (int) (s.topY() - fy) - (l.plan.crossingTower.cap == io.github.tjhgibbs.capella.core.kit.TowerCap.FLAT ? 0 : 8);
                if (best < want) failures.add(at + "crossing tower at " + cx + ": " + best + " of " + want);
            }
            if (l.towerSize > 0) for (String side : l.plan.westTowers == 1 ? List.of("centre") : List.of("north", "south")) {
                var span = CathedralPlan.towerSpan(l, side);
                double[] joints = CathedralShell.westTowerJoints(l, CathedralShell.westTowerTop(l));
                int best = c.highest(seen, (int) l.westX, (int) CathedralPlan.towerEastX(l) - 2, (int) span.z0() + 2, (int) span.z1() - 2);
                int want = (int) joints[joints.length - 2] + 1 - fy;
                if (best < want) failures.add(at + side + " tower: " + best + " of " + want);
            }
            int sunk = 0, stranded = 0;
            for (int x = (int) l.westX; x < l.eastX; x++) for (int z = axis - 60; z < axis + 60; z++) for (int y = -3; y < 0; y++)
                if (c.stand(x, y, z)) {
                    sunk++;
                    if (!c.near(seen, x, y, z, 0)) stranded++;
                }
            if (sunk < 60 || stranded * 20 > sunk) failures.add(at + "sunk floor: " + stranded + " of " + sunk + " cells cut off");
        }
        assertTrue(failures.isEmpty(), String.join("\n", failures));
    }

    /** Heights are over the nave floor; x and z are the plan's. */
    private static final class Church {
        final PlanLayout l;
        final BlockVolume v;
        final int dx, dz;
        final boolean[] clear, support, full;

        Church(BuildingParams p, int turns) {
            l = CathedralPlan.resolveLayout(new Scene(p.seed(), "limestone", 1024, 1024,
                    Field.constant(Field.TERRAIN_HEIGHT, 1024, 1024, 64), BuildingGenerator.planOf(p),
                    "cathedral", null, null, turns * 90, Scene.NEUTRAL_RUINATION));
            v = BuildingGenerator.generate(p, turns).volume();
            Portal door = StructureLayout.placeLayout(CathedralPlan.structureLayoutOf(l), l.frame).portals.stream()
                    .filter(q -> q.kind == Portal.Kind.WEST_GREAT).findFirst().orElseThrow();
            dx = v.originX - (int) Math.floor(door.position.x());
            dz = v.originZ - (int) Math.floor(door.position.z());
            int n = v.palette().size();
            clear = new boolean[n];
            support = new boolean[n];
            full = new boolean[n];
            for (int i = 0; i < n; i++) {
                String s = v.palette().get(i);
                full[i] = !(s.endsWith(":air") || s.endsWith("_air"));
                clear[i] = !full[i] || s.contains("_carpet") || s.contains("_torch") || s.contains(":ladder[");
                support[i] = !clear[i] && !s.contains("_wall[") && !s.contains("_fence[") && !s.contains("chain")
                        && !s.contains("lantern") && !s.contains("candle");
            }
        }

        int id(int x, int y, int z) {
            Vec3 q = l.frame.point(new Vec3(x, y, z));
            int a = (int) Math.round(q.x()) + dx, b = y + v.originY, c = (int) Math.round(q.z()) + dz;
            return a < 0 || b < 0 || c < 0 || a >= v.width || b >= v.height || c >= v.length ? 0 : v.idAt(a, b, c);
        }

        /** One stair winds up the middle tower: it cannot answer itself. */
        boolean insideCrossingTower(int x, int y, int off) {
            if (y < l.levels.atticWalkY - l.levels.floorY - 1) return false;
            if (l.plan.westTowers == 1 && x < CathedralPlan.towerEastX(l) && off < l.towerSize / 2) return true;
            for (CathedralShell.TowerSite s : CathedralShell.crossingTowerSites(l))
                if (x >= s.x0() && x < s.x1() && off < (s.z1() - s.z0()) / 2) return true;
            return false;
        }

        boolean solid(int x, int y, int z) {
            return full[id(x, y, z)];
        }

        boolean stand(int x, int y, int z) {
            return clear[id(x, y, z)] && clear[id(x, y + 1, z)] && support[id(x, y - 1, z)];
        }

        static int key(int x, int y, int z) {
            return ((y + 8) * 256 + z % 256) * 512 + x % 512;
        }

        /** Everywhere reachable from the west door by walking and climbing single steps. */
        BitSet walk() {
            BitSet seen = new BitSet();
            ArrayDeque<int[]> q = new ArrayDeque<>();
            int[] start = {(int) l.westX + 1, 0, (int) l.axisZ};
            assertTrue(stand(start[0], start[1], start[2]), "clear west door");
            q.add(start);
            seen.set(key(start[0], start[1], start[2]));
            while (!q.isEmpty()) {
                int[] c = q.remove();
                for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) for (int s = -1; s <= 1; s++) {
                    int x = c[0] + d[0], y = c[1] + s, z = c[2] + d[1];
                    if (y < -6 || !stand(x, y, z)) continue;
                    if (s > 0 && !clear[id(c[0], c[1] + 2, c[2])] || s < 0 && !clear[id(x, y + 2, z)]) continue;
                    if (x < l.westX - 20 || x > l.eastX + 40 || Math.abs(z - l.axisZ) > 90 || seen.get(key(x, y, z))) continue;
                    seen.set(key(x, y, z));
                    q.add(new int[]{x, y, z});
                }
            }
            return seen;
        }

        boolean near(BitSet seen, int x, int y, int z, int r) {
            for (int a = x - r; a <= x + r; a++) for (int b = z - r; b <= z + r; b++) if (seen.get(key(a, y, b))) return true;
            return false;
        }

        int highest(BitSet seen, int x0, int x1, int z0, int z1) {
            for (int y = 230; y >= 0; y--) for (int x = x0; x < x1; x++) for (int z = z0; z < z1; z++) if (seen.get(key(x, y, z))) return y;
            return -1;
        }
    }
}
