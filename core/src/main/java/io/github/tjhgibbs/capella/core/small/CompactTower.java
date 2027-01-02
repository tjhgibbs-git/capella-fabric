package io.github.tjhgibbs.capella.core.small;

import io.github.tjhgibbs.capella.core.params.BuildingParams;
import io.github.tjhgibbs.capella.core.params.Params;
import io.github.tjhgibbs.capella.core.raster.Volume;
import io.github.tjhgibbs.capella.core.small.TowerRoom.Use;

import java.util.ArrayList;
import java.util.List;

/**
 * The small square towers, walls one block thick so that the narrowest still has a room five blocks square. They are climbed
 * by a ladder straight up the east wall: a stair would leave no room at all.
 */
abstract class CompactTower extends CastleTower {
    CompactTower(BuildingParams p, List<Integer> floors) {
        super(p, floors);
    }

    final Volume volume(int turns) {
        raise();
        return m.toVolume(turns);
    }

    @Override
    final int[] ladder() {
        return new int[]{w - 2, 1, 1, 0};
    }

    @Override
    final boolean room(int x, int z) {
        return x > 0 && x < w - 1 && z > z0 && z < z1;
    }

    /** {x, z} on a face, {@code i} blocks along from its first corner and {@code depth} in from it. */
    final int[] at(int face, int i, int depth) {
        return face(face, face < 2 ? z0 + i : i - w / 2, depth);
    }

    /** Whether a place along a face is in its middle, which is two blocks where the face is an even number long. */
    final boolean middle(int i) {
        return i == w / 2 || i == w - 1 - w / 2;
    }

    /** Floorboards on beams that show from below. */
    final void boards(int feet) {
        for (int x = 1; x < w - 1; x++) for (int z = z0 + 1; z < z1; z++) {
            if (Math.min(x, w - 1 - x) % 3 == 2) m.set(x, feet - 1, z, style.timberLog, "axis", "z");
            else m.set(x, feet - 1, z, style.timber);
        }
    }

    /** A plank door at the origin. */
    final void door() {
        for (int y = 0; y < 2; y++) m.set(0, y, 0, style.door, "facing", "east", "half", y == 0 ? "lower" : "upper", "hinge", "left", "open", "false");
    }

    /** Leaves the head of the ladder clear, and the place one steps off on. */
    final void ladderHead(int deck) {
        for (int y = deck; y < deck + 2; y++) for (int x = w - 3; x < w - 1; x++) {
            m.clear(x, y, 1);
            kept.add(TowerRoom.voxel(x, y, 1));
        }
    }

    final void furnish(int i, Use use) {
        int feet = floors.get(i);
        List<int[]> ways = new ArrayList<>(), cells = new ArrayList<>();
        if (i == 0) for (int x = 1; x < w - 2; x++) ways.add(new int[]{x, 0});
        ladderWays(ways);
        for (int x = 1; x < w - 1; x++) for (int z = z0 + 1; z < z1; z++) {
            cells.add(new int[]{x, z});
            // Room to stand at a window.
            for (int[] q : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}})
                if (i < floors.size() - 1 && !room(x + q[0], z + q[1]) && m.air(x + q[0], feet + 1, z + q[1])) ways.add(new int[]{x, z});
        }
        if (ways.isEmpty()) ways.add(new int[]{w / 2, 0});
        new TowerRoom(m, style, cx, cz, i, feet, kept, cells, ways).furnish(use);
    }
}
