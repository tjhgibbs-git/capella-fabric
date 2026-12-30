package io.github.tjhgibbs.capella.core.ground;

import io.github.tjhgibbs.capella.core.blockstate.BlockState;
import io.github.tjhgibbs.capella.core.blockstate.Blockstates;
import io.github.tjhgibbs.capella.core.params.Params.BuildingType;
import io.github.tjhgibbs.capella.core.voxel.BlockVolume;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.IntPredicate;

/**
 * Plain foundations for a building stood on uneven land: each column that rests on the ground is
 * carried down to it. No more than that; for land dug away, steps, terraces and retaining walls
 * there is Compose (see compose.PieceBuilder).
 */
public final class Foundations {
    /** Land further down than this is left alone: a building over a ravine keeps hanging rather than growing stilts. */
    public static final int MAX_DEPTH = 24;
    /** What goes under timber and earth when the building hardly has a stone of its own at the bottom. */
    static final String PLAIN = "minecraft:cobblestone";
    private static final List<String> STONES = List.of("stone", "brick", "andesite", "diorite", "granite", "tuff", "deepslate",
            "basalt", "calcite", "quartz", "terracotta", "concrete", "prismarine");
    private static final List<String> NOT_STONES = List.of("redstone", "glowstone", "lodestone", "stonecutter", "_powder", "_ore", "infested");

    /** The bottom of one column, relative to the building's origin, and what its foundation is laid in. */
    public record Footing(int x, int y, int z, String block) {
    }

    private Foundations() {
    }

    /** Not for what stands in water, and not for bridges: their land falls away on purpose. */
    public static boolean suit(BuildingType type) {
        return !type.harbour() && !type.bridge();
    }

    /** Every column of {@code v} that stands on the ground, which is one block under its origin. */
    public static List<Footing> of(BlockVolume v) {
        List<Footing> found = new ArrayList<>();
        Map<String, Integer> stones = new HashMap<>();
        for (int z = 0; z < v.length; z++) {
            for (int x = 0; x < v.width; x++) {
                int y = 0;
                while (y <= v.originY && isAir(v.get(x, y, z))) y++;
                if (y > v.originY) continue; // hangs over the ground, as eaves do
                String foot = v.get(x, y, z);
                // On the ground rather than set into it: steps and posts, but no shutters or plants.
                if (y == v.originY && !carries(foot)) continue;
                String block = isStone(foot) ? foot : null;
                if (block != null) stones.merge(block, 1, Integer::sum);
                found.add(new Footing(x - v.originX, y - v.originY, z - v.originZ, block));
            }
        }
        String main = PLAIN;
        int most = found.size() / 20; // a chimney's few bricks do not make a brick house
        for (Map.Entry<String, Integer> e : stones.entrySet()) {
            if (e.getValue() > most || e.getValue() == most && !main.equals(PLAIN) && e.getKey().compareTo(main) < 0) {
                most = e.getValue();
                main = e.getKey();
            }
        }
        String fill = main;
        found.replaceAll(f -> f.block() != null ? f : new Footing(f.x(), f.y(), f.z(), fill));
        return found;
    }

    /**
     * How many blocks a column needs under its foot at {@code y} to reach the land; 0 if it stands
     * on it already, or if there is none within {@link #MAX_DEPTH}.
     *
     * @param land whether the block at this height holds a building up
     */
    public static int depth(int y, IntPredicate land) {
        for (int d = 0; d <= MAX_DEPTH; d++) {
            if (land.test(y - 1 - d)) return d;
        }
        return 0;
    }

    private static boolean isAir(String state) {
        return Blockstates.isAir(Blockstates.parseState(state)) || state.equals(Blockstates.STRUCTURE_VOID_KEY);
    }

    private static boolean carries(String state) {
        BlockState s = Blockstates.parseState(state);
        return Blockstates.isFullCube(s) || Blockstates.isStairs(s) || Blockstates.isSlab(s) && !"top".equals(s.props.get("type"));
    }

    private static boolean isStone(String state) {
        return STONES.stream().anyMatch(state::contains) && NOT_STONES.stream().noneMatch(state::contains)
                && Blockstates.isFullCube(Blockstates.parseState(state));
    }
}
