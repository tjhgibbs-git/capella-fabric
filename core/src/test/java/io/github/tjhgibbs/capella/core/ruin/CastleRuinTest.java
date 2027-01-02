package io.github.tjhgibbs.capella.core.ruin;

import io.github.tjhgibbs.capella.core.Walker;
import io.github.tjhgibbs.capella.core.params.BuildingParams;
import io.github.tjhgibbs.capella.core.params.Params;
import io.github.tjhgibbs.capella.core.params.Params.Ruination;
import io.github.tjhgibbs.capella.core.small.Bridge;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What a ruined castle must still be good for: a bridge to cross, a wall to storm, a keep to climb. */
class CastleRuinTest {
    /** Weathered and breached bridges are walked over; a ruined one takes a running jump of three blocks and cannot be walked; piers are only piers. */
    @ParameterizedTest
    @CsvSource({"gothicbridge,0", "gothicbridge,5", "stoneviaduct,0", "stoneviaduct,9", "timbertrestle,0", "timbertrestle,1", "suspensionbridge,0", "suspensionbridge,5",
            "townbridge,0", "townbridge,3", "fortifiedbridge,0", "fortifiedbridge,2", "tudorfootbridge,0"})
    void bridgesAreCrossedUntilTheyAreOnlyPiers(String id, int heading) {
        for (long seed = 1; seed <= 3; seed++) for (Ruination r : Ruination.values()) {
            BuildingParams p = RuinSurvey.preset(id, seed, r).set(Params.BRIDGE_HEADING, heading);
            int length = p.integer(Params.LENGTH), ground = 1 - p.integer(Params.HEIGHT);
            double c = Math.cos(heading * Math.PI / 8), s = Math.sin(heading * Math.PI / 8);
            RuinSurvey v = new RuinSurvey(p, ground);
            List<int[]> start = List.<int[]>of(new int[]{(int) Math.round(c), 0, (int) Math.round(s)});
            long end = Walker.key((int) Math.round(c * (length - 2)), Bridge.lift(p, length - 2), (int) Math.round(s * (length - 2)));
            String what = id + " heading " + heading + " seed " + seed + " " + r;
            boolean walked = r.compareTo(Ruination.RUINED) < 0;
            assertEquals(walked, v.climb(start, 0).contains(end), what + " on foot");
            assertEquals(r != Ruination.REMNANTS, v.climb(start, 3).contains(end), what + " with a jump of three");
        }
    }

    /** On a slope as on the level, both banks outlast the spans between them, and nothing is left in the air. */
    @ParameterizedTest
    @CsvSource({"timbertrestle,10", "timbertrestle,-10", "suspensionbridge,10", "suspensionbridge,-20", "stoneviaduct,10", "gothicbridge,-10"})
    void slopingBridgesKeepBothBanks(String id, int slope) {
        for (long seed = 1; seed <= 3; seed++) {
            BuildingParams p = RuinSurvey.preset(id, seed, Ruination.INTACT).set(Params.BRIDGE_SLOPE, slope);
            int length = p.integer(Params.LENGTH), ground = 1 - p.integer(Params.HEIGHT) + Math.min(0, Bridge.lift(p, length - 1));
            RuinSurvey whole = new RuinSurvey(p, ground);
            for (Ruination r : Ruination.values()) {
                if (r == Ruination.INTACT) continue;
                BridgeFall fall = new BridgeFall(p, r);
                RuinSurvey v = new RuinSurvey(p.copy().set(Params.RUINATION, r), ground);
                String what = id + " slope " + slope + " seed " + seed + " " + r;
                for (int from : new int[]{0, length - 3}) {
                    int was = bank(whole, p, fall, from), is = bank(v, p, fall, from);
                    assertTrue(was > 0 && is >= was / 2, what + ": " + is + " of " + was + " blocks left of the bank at " + from);
                }
                int air = v.floating(fall::feet), before = whole.floating(fall::feet);
                assertTrue(air <= before, what + ": " + air + " blocks in the air, " + before + " as built");
            }
        }
    }

    /** Blocks between the ground and the deck in the three rows from {@code from} on. */
    private static int bank(RuinSurvey s, BuildingParams p, BridgeFall fall, int from) {
        int n = 0;
        for (int x = from; x < from + 3; x++) for (int z = -s.v.originZ; z < s.v.length - s.v.originZ; z++)
            for (int y = fall.feet(x, z) + 1; y < Bridge.lift(p, x); y++) if (!s.at(x, y, z).endsWith("air")) n++;
        return n;
    }

    /** From breached on a wall is stormed: in at one face and out at the other, and up the fallen flank to the wall walk. Its ends stand for the next length. */
    @ParameterizedTest
    @ValueSource(strings = {"curtainwall", "highwall", "arcadedwall"})
    void wallsAreStormed(String id) {
        for (long seed = 1; seed <= 3; seed++) for (Ruination r : new Ruination[]{Ruination.BREACHED, Ruination.RUINED}) {
            BuildingParams p = RuinSurvey.preset(id, seed, r);
            RuinSurvey v = new RuinSurvey(p, 0);
            int length = p.integer(Params.LENGTH), deck = p.integer(Params.HEIGHT), front = -v.v.originZ - 1, back = v.v.length - v.v.originZ;
            List<int[]> start = new ArrayList<>();
            for (int x = 0; x < length; x++) start.add(new int[]{x, 0, front});
            // Fenced in at both ends, or one could walk round.
            Set<Long> got = Climber.climb(v::at, start, 0, new int[]{0, length - 1, 0, front, back});
            String what = id + " seed " + seed + " " + r;
            boolean through = false;
            for (int x = 0; x < length; x++) through |= got.contains(Walker.key(x, 0, back));
            assertTrue(through, what + ": no way through");
            // Under an arcade there is nothing to climb by until over the crown of the arch.
            if (r == Ruination.BREACHED && !id.equals("arcadedwall")) assertTrue(RuinSurvey.top(got) >= deck, what + ": climbed to " + RuinSurvey.top(got) + " of " + deck);
            for (int x : new int[]{0, length - 1}) assertTrue(!Walker.clear(v.at(x, deck - 3, 0)), what + ": end at " + x + " is down");
        }
    }

    /** A stair is left to more than half of the height at which there is still floor. */
    @ParameterizedTest
    @ValueSource(strings = {"squarekeep", "roundwatchtower", "gothicturret"})
    void aWayUpIsLeftInABreachedTower(String id) {
        for (long seed = 1; seed <= 3; seed++) for (Ruination r : new Ruination[]{Ruination.WEATHERED, Ruination.BREACHED}) {
            RuinSurvey v = new RuinSurvey(RuinSurvey.preset(id, seed, r), 0);
            int got = RuinSurvey.top(v.climb(0)), floors = RuinSurvey.top(v.floors(1, 200));
            assertTrue(got * 2 > floors, id + " seed " + seed + " " + r + ": climbed to " + got + " of " + floors);
        }
    }
}
