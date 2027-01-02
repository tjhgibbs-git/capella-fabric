package io.github.tjhgibbs.capella.core;

import io.github.tjhgibbs.capella.core.params.BuildingParams;
import io.github.tjhgibbs.capella.core.params.Params;
import io.github.tjhgibbs.capella.core.params.Presets;
import io.github.tjhgibbs.capella.core.voxel.BlockVolume;
import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What hangs, hangs from something, at any size. And a keep saved before the forebuilding stays as it was set out. */
class HangingLampTest {
    @Test
    void lampsAndTheirChainsHangFromSomething() {
        for (String id : new String[]{"barracks", "stables", "cloister", "octagoncourt"}) {
            Random r = new Random(3);
            for (int i = 0; i < 60; i++) {
                BuildingParams p = Presets.get(id).params(r.nextInt(99));
                p.set(Params.LENGTH, p.integer(Params.LENGTH) + r.nextInt(25) - 10).set(Params.WIDTH, p.integer(Params.WIDTH) + r.nextInt(17) - 6)
                        .set(Params.HEIGHT, p.integer(Params.HEIGHT) + r.nextInt(15) - 5).set(Params.FURNISHINGS, r.nextInt(4) > 0);
                BlockVolume v = BuildingGenerator.generate(p).volume();
                for (int y = 0; y < v.height - 1; y++) for (int z = 0; z < v.length; z++) for (int x = 0; x < v.width; x++) {
                    String s = v.palette().get(v.idAt(x, y, z));
                    if (s.contains("lantern") && s.contains("hanging=true") || s.contains("chain[") && s.contains("axis=y"))
                        assertFalse(v.palette().get(v.idAt(x, y + 1, z)).endsWith("air"), p.encode() + ": " + s + " hangs from nothing at " + (x - v.originX) + "," + (y - v.originY) + "," + (z - v.originZ));
                }
            }
        }
    }

    /** The keep grew an outside stair; one saved before that is given none. */
    @Test
    void aKeepSavedBeforeForebuildingsHasNone() {
        BuildingParams old = BuildingParams.decode("seed=5;type=square_keep;length=27;width=27;height=28");
        assertFalse(old.bool(Params.FOREBUILDING));
        assertTrue(Presets.get("squarekeep").params(5).bool(Params.FOREBUILDING));
        BlockVolume v = BuildingGenerator.generate(old).volume();
        // The walls, turrets and their foot, and nothing beyond them.
        assertEquals(35, v.width, "west to east");
        assertEquals(35, v.length, "north to south");
    }
}
