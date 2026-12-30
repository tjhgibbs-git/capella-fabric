package io.github.tjhgibbs.capella.core.ruin;

import io.github.tjhgibbs.capella.core.BuildingGenerator;
import io.github.tjhgibbs.capella.core.params.BuildingParams;
import io.github.tjhgibbs.capella.core.params.Params;
import io.github.tjhgibbs.capella.core.params.Params.BuildingType;
import io.github.tjhgibbs.capella.core.params.Params.Ruination;
import io.github.tjhgibbs.capella.core.params.Presets;
import io.github.tjhgibbs.capella.core.voxel.BlockVolume;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What every ruin keeps to, whatever the building. What each kind of building must still be good for is tested by family. */
class RuinTest {
    static BuildingParams of(BuildingType type, long seed) {
        BuildingParams p = new BuildingParams().seed(seed);
        Params.changeType(p, type);
        return p;
    }

    @Test
    void everyTypeOffersRuinAndStartsIntact() {
        for (BuildingType t : BuildingType.values()) {
            assertTrue(Params.applies(Params.RUINATION, t) && Params.basic(t).contains(Params.RUINATION), t.name());
        }
        for (Presets.Preset p : Presets.all()) assertEquals(Ruination.INTACT, p.params(1).get(Params.RUINATION), p.id());
    }

    @ParameterizedTest
    @EnumSource(BuildingType.class)
    void eachStateLeavesLessAndNothingHangsInTheAir(BuildingType type) {
        for (long seed : new long[]{1, 7}) {
            BuildingParams p = of(type, seed);
            int ground = type.harbour() ? p.integer(Params.QUAY_HEIGHT) : 0;
            RuinSurvey intact = new RuinSurvey(p, ground);
            int before = intact.v.blockCount(), adrift = intact.floating();
            for (Ruination r : Ruination.values()) {
                if (r == Ruination.INTACT) continue;
                RuinSurvey s = new RuinSurvey(p.copy().set(Params.RUINATION, r), ground);
                int now = s.v.blockCount();
                assertTrue(now < before, type + " " + seed + " " + r + ": " + now + " blocks, no fewer than " + before);
                assertTrue(s.floating() <= adrift, type + " " + seed + " " + r + ": " + s.floating() + " blocks in the air, " + adrift + " as built");
                before = now;
            }
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"parish", "townchurch", "squarekeep", "cloister", "farmhouse", "curtainwall"})
    void fallsTheSameWayWhicheverWayItFaces(String id) {
        BuildingParams p = RuinSurvey.preset(id, 5, Ruination.RUINED);
        BlockVolume a = BuildingGenerator.generate(p, 0).volume(), again = BuildingGenerator.generate(p, 0).volume();
        assertEquals(a.palette(), again.palette());
        assertArrayEquals(a.data(), again.data());
        for (int turns = 1; turns < 4; turns++) {
            BlockVolume b = BuildingGenerator.generate(p, turns).volume();
            assertEquals(turns % 2 == 0 ? a.width : a.length, b.width);
            int wrong = 0;
            for (int y = 0; y < a.height; y++) for (int z = 0; z < a.length; z++) for (int x = 0; x < a.width; x++) {
                int bx = turns == 1 ? a.length - 1 - z : turns == 2 ? a.width - 1 - x : z, bz = turns == 1 ? x : turns == 2 ? a.length - 1 - z : a.width - 1 - x;
                if (a.idAt(x, y, z) == 0 != (b.idAt(bx, y, bz) == 0)) wrong++;
            }
            assertEquals(0, wrong, id + " turned " + turns);
        }
    }

    @Test
    void seedsFallDifferently() {
        int same = 0;
        for (long seed = 1; seed <= 6; seed++) {
            int a = BuildingGenerator.generate(RuinSurvey.preset("curtainwall", seed, Ruination.RUINED)).volume().blockCount();
            int b = BuildingGenerator.generate(RuinSurvey.preset("curtainwall", seed + 6, Ruination.RUINED)).volume().blockCount();
            if (a == b) same++;
        }
        assertTrue(same < 2);
    }
}
