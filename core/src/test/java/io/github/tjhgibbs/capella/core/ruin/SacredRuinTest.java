package io.github.tjhgibbs.capella.core.ruin;

import io.github.tjhgibbs.capella.core.Walker;
import io.github.tjhgibbs.capella.core.params.Params.Ruination;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertTrue;

/** What a ruined church, court or part of a great building must still be good for. */
class SacredRuinTest {
    /** Everywhere a player gets to on foot, kept to the building and a strip of ground round it. */
    private static Set<Long> walk(RuinSurvey s) {
        int x0 = -s.v.originX - 3, z0 = -s.v.originZ - 3, x1 = x0 + s.v.width + 5, z1 = z0 + s.v.length + 5;
        return Walker.walk((x, y, z) -> x < x0 || z < z0 || x > x1 || z > z1 ? "minecraft:stone" : s.at(x, y, z), x0 + 1, 0, z0 + 1, 2_000_000);
    }

    private static int above(Set<Long> places, int y) {
        int n = 0;
        for (long k : places) if ((k >> 20 & 0xFFFFF) - 512 >= y) n++;
        return n;
    }

    @ParameterizedTest
    @ValueSource(strings = {"chapel", "parish", "townchurch", "cloister", "greathall"})
    void theGroundFloorIsAlwaysOpen(String id) {
        double built = 0;
        for (long seed : new long[]{1, 4}) for (Ruination r : Ruination.values()) {
            RuinSurvey s = new RuinSurvey(RuinSurvey.preset(id, seed, r), 0);
            double share = RuinSurvey.share(s.floors(0, 1), walk(s));
            System.out.printf("%s %d %s: %.2f of the ground floor%n", id, seed, r, share);
            if (r == Ruination.INTACT) built = share;
            // Hedged beds and the like are shut from the start; ruin shuts next to nothing more.
            assertTrue(share >= 0.9 * built, id + " " + seed + " " + r + ": only " + share + " of the ground floor can be walked to");
        }
    }

    /** Buildings whose upper floors are the point of them: all but the top is still climbed when weathered, and a good part when breached. */
    @ParameterizedTest
    @ValueSource(strings = {"townchurch", "statelytower", "cathedral"})
    void upperFloorsAreStillReached(String id) {
        for (long seed : new long[]{1, 4}) {
            int whole = above(walk(new RuinSurvey(RuinSurvey.preset(id, seed, Ruination.INTACT), 0)), 5);
            for (Ruination r : new Ruination[]{Ruination.WEATHERED, Ruination.BREACHED, Ruination.RUINED}) {
                int now = above(walk(new RuinSurvey(RuinSurvey.preset(id, seed, r), 0)), 5);
                System.out.printf("%s %d %s: %d of %d upper places%n", id, seed, r, now, whole);
                double least = r == Ruination.WEATHERED ? 0.7 : r == Ruination.BREACHED ? 0.35 : 0.05;
                assertTrue(now >= least * whole, id + " " + seed + " " + r + ": " + now + " upper places reached, " + whole + " as built");
            }
        }
    }

    /** A weathered spire loses its tip; it was once sliced off level with its eaves. */
    @Test
    void aWeatheredSpireLosesOnlyItsTip() {
        for (long seed = 1; seed <= 4; seed++) {
            RuinSurvey whole = new RuinSurvey(RuinSurvey.preset("parish", seed, Ruination.INTACT), 0), old = new RuinSurvey(RuinSurvey.preset("parish", seed, Ruination.WEATHERED), 0);
            int top = top(whole), now = top(old);
            assertTrue(now < top && now > 0.7 * top, "parish " + seed + ": " + now + " high, " + top + " as built");
        }
    }

    private static int top(RuinSurvey s) {
        for (int y = s.v.height - 1; y > 0; y--) for (int z = 0; z < s.v.length; z++) for (int x = 0; x < s.v.width; x++) if (s.v.idAt(x, y, z) != 0) return y - s.v.originY;
        return 0;
    }
}
