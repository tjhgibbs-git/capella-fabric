package io.github.tjhgibbs.capella.core.ruin;

import io.github.tjhgibbs.capella.core.Walker;
import io.github.tjhgibbs.capella.core.params.BuildingParams;
import io.github.tjhgibbs.capella.core.params.Params;
import io.github.tjhgibbs.capella.core.params.Params.Ruination;
import org.junit.jupiter.api.Test;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Houses, docks, ships and dockyards in ruins: what a player can still do in each. */
class TownRuinTest {
    private static final Ruination[] FALLEN = {Ruination.WEATHERED, Ruination.BREACHED, Ruination.RUINED, Ruination.REMNANTS};

    /** As {@link Walker} walks, and also jumping: up one block, and level or down across a gap. */
    private static Set<Long> hop(RuinSurvey s, int x, int y, int z, int gap) {
        Set<Long> seen = new HashSet<>();
        ArrayDeque<int[]> q = new ArrayDeque<>();
        q.add(new int[]{x, y, z});
        seen.add(Walker.key(x, y, z));
        while (!q.isEmpty()) {
            int[] c = q.poll();
            double from = Walker.stand(s::at, c[0], c[1], c[2]);
            for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) for (int far = 1; far <= gap + 1; far++) {
                int nx = c[0] + d[0] * far, nz = c[2] + d[1] * far;
                if (nx < -s.v.originX - 3 || nz < -s.v.originZ - 3 || nx > s.v.width - s.v.originX + 2 || nz > s.v.length - s.v.originZ + 2) break;
                // The way through the air: over the edge, or in the arc of a jump.
                boolean open = empty(s, nx, c[1] + 1, nz) && (far == 1 || empty(s, nx, c[1] + 2, nz) && empty(s, c[0], c[1] + 2, c[2]));
                if (!open) break;
                for (int dy = 1; dy >= -4; dy--) {
                    int ny = c[1] + dy;
                    double to = Walker.stand(s::at, nx, ny, nz);
                    if (Double.isNaN(to)) {
                        if (dy <= 0 && !empty(s, nx, ny, nz)) break;
                        continue;
                    }
                    if (to - from > (far == 1 ? 1.01 : 0.01) || to - from > 0.51 && !empty(s, c[0], c[1] + 2, c[2])) continue;
                    if (seen.add(Walker.key(nx, ny, nz))) q.add(new int[]{nx, ny, nz});
                    break;
                }
            }
            // Ladders.
            if (s.at(c[0], c[1], c[2]).contains("ladder")) for (int up = c[1]; s.at(c[0], up, c[2]).contains("ladder"); up++) for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}, {0, 0}}) for (int k = 0; k <= 1; k++)
                if (!Double.isNaN(Walker.stand(s::at, c[0] + d[0], up + k, c[2] + d[1])) && seen.add(Walker.key(c[0] + d[0], up + k, c[2] + d[1]))) q.add(new int[]{c[0] + d[0], up + k, c[2] + d[1]});
        }
        return seen;
    }

    private static boolean empty(RuinSurvey s, int x, int y, int z) {
        String b = s.at(x, y, z);
        return b.isEmpty() || b.contains("air") || b.contains(":light") || b.contains("ladder") || b.contains("carpet") || b.contains("torch") || b.contains("_door[");
    }

    /** Weathered and breached, a house can still be climbed: wherever stairs led up before, they still lead to a floor. */
    @Test
    void milderStatesKeepAWayUpstairs() {
        List<String> wrong = new ArrayList<>();
        for (String id : new String[]{"townhouse", "farmhouse", "manorhouse", "coachinginn", "fishercottage"}) for (long seed = 1; seed <= 4; seed++) {
            for (Ruination r : new Ruination[]{Ruination.INTACT, Ruination.WEATHERED, Ruination.BREACHED}) {
                RuinSurvey s = new RuinSurvey(RuinSurvey.preset(id, seed, r), 0);
                Set<Long> up = s.floors(3, s.v.height), walked = s.walk();
                up.retainAll(walked);
                if (up.size() < 10) wrong.add(id + " " + seed + " " + r + ": " + up.size() + " places upstairs");
            }
        }
        assertTrue(wrong.isEmpty(), String.join("\n", wrong));
    }

    /** However many boards are gone, a player who can jump a gap of three gets from the shore to the last bent. */
    @Test
    void aJettyCanBeCrossedInEveryState() {
        List<String> wrong = new ArrayList<>();
        for (String id : new String[]{"fishingjetty", "jetty"}) for (long seed = 1; seed <= 4; seed++) for (Ruination r : FALLEN) {
            BuildingParams p = RuinSurvey.preset(id, seed, r);
            int quay = p.integer(Params.QUAY_HEIGHT), far = 0;
            RuinSurvey s = new RuinSurvey(p, 0);
            int gap = r == Ruination.REMNANTS ? 3 : r == Ruination.RUINED ? 2 : 0;
            for (long k : hop(s, 0, quay, 0, gap)) if ((k >> 20 & 0xFFFFF) - 512 >= quay) far = Math.max(far, (int) (k >> 40) - 4096);
            if (far < p.integer(Params.LENGTH) - 3) wrong.add(id + " " + seed + " " + r + ": stopped at " + far + " of " + p.integer(Params.LENGTH));
        }
        assertTrue(wrong.isEmpty(), String.join("\n", wrong));
    }

    /** Dry holds stay dry because nothing under the water is ever touched. */
    @Test
    void nothingBelowTheWaterChanges() {
        for (String id : new String[]{"fishingboat", "cog", "caravel", "quay", "jetty", "warehouse", "boathouse"}) {
            RuinSurvey whole = new RuinSurvey(RuinSurvey.preset(id, 3, Ruination.INTACT), 0);
            for (Ruination r : FALLEN) {
                RuinSurvey s = new RuinSurvey(RuinSurvey.preset(id, 3, r), 0);
                for (int y = -whole.v.originY; y < 0; y++) for (int z = -whole.v.originZ; z < whole.v.length - whole.v.originZ; z++) for (int x = -whole.v.originX; x < whole.v.width - whole.v.originX; x++)
                    assertEquals(name(whole.at(x, y, z)), name(s.at(x, y, z)), id + " " + r + " at " + x + " " + y + " " + z);
            }
        }
    }

    private static String name(String s) {
        int b = s.indexOf('[');
        return b < 0 ? s : s.substring(0, b);
    }

    /** Breached or worse, a decked ship can be boarded from the water. */
    @Test
    void aWreckLetsASwimmerIn() {
        List<String> wrong = new ArrayList<>();
        for (String id : new String[]{"cog", "caravel"}) for (long seed = 1; seed <= 4; seed++) for (Ruination r : FALLEN) {
            if (r == Ruination.WEATHERED) continue;
            RuinSurvey s = new RuinSurvey(RuinSurvey.preset(id, seed, r), 0);
            Set<Long> hold = s.floors(-s.v.originY, -1);
            double got = RuinSurvey.share(hold, hop(s, -s.v.originX - 2, 0, -s.v.originZ - 2, 1));
            if (got == 0) wrong.add(id + " " + seed + " " + r + ": no way into the hold");
        }
        assertTrue(wrong.isEmpty(), String.join("\n", wrong));
    }
}
