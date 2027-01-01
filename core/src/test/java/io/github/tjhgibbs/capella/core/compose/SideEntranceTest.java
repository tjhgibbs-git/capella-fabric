package io.github.tjhgibbs.capella.core.compose;

import io.github.tjhgibbs.capella.core.params.BuildingParams;
import io.github.tjhgibbs.capella.core.params.Params;
import io.github.tjhgibbs.capella.core.params.Presets;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** A chapel or village church can do without its side door and porch. */
class SideEntranceTest {
    @Test
    void withoutItTheSidesArePlain() {
        for (String id : new String[]{"wayside", "chapel", "village", "parish"}) for (int seed = 1; seed <= 8; seed++) {
            BuildingParams params = Presets.get(id).params(seed);
            assertTrue(Params.applies(Params.PORCH, params.get(Params.TYPE)) && Params.basic(params.get(Params.TYPE)).contains(Params.PORCH), id);
            Piece p = Piece.of(id, params);
            Composer.Shape with = Composer.shape(p);
            Doors.Mark side = with.doors().stream().filter(m -> m.dz() != 0).findFirst().orElseThrow(), west = with.doors().stream().filter(m -> m.dx() == -1).findFirst().orElseThrow();
            // Its door walled up in Compose before the porch was taken away: that must not fall on another door.
            Door gone = new Door();
            gone.was = side.was();
            p.add(gone);
            p.params = params.set(Params.PORCH, false).encode();
            Composer.Shape without = Composer.shape(p);
            assertEquals(List.of(west.was()), without.doors().stream().map(Doors.Mark::was).toList(), id + " " + seed);
            assertTrue(without.doors().stream().noneMatch(Doors.Mark::gone), id + " " + seed);
            assertTrue(without.sockets().stream().noneMatch(s -> s.kind() == Socket.Kind.DOOR && s.dz() != 0), id + " " + seed);
            assertTrue(without.volume().length < with.volume().length, id + " " + seed + " still has something standing out");
        }
    }
}
