package io.github.tjhgibbs.capella.core.ruin;

import io.github.tjhgibbs.capella.core.blockstate.BlockState;
import io.github.tjhgibbs.capella.core.hash.Hash;
import io.github.tjhgibbs.capella.core.palette.BlockForm;
import io.github.tjhgibbs.capella.core.palette.Material;
import io.github.tjhgibbs.capella.core.palette.Palettes;
import io.github.tjhgibbs.capella.core.params.Params;

import java.util.HashMap;
import java.util.Map;

/** The look of a break: stone beside it cracks or greens, and tops wear down to half a block. */
final class Wear {
    private static final Map<String, String> CRACKED = Map.of(
            "minecraft:stone_bricks", "minecraft:cracked_stone_bricks",
            "minecraft:deepslate_bricks", "minecraft:cracked_deepslate_bricks",
            "minecraft:deepslate_tiles", "minecraft:cracked_deepslate_tiles",
            "minecraft:polished_blackstone_bricks", "minecraft:cracked_polished_blackstone_bricks",
            "minecraft:nether_bricks", "minecraft:cracked_nether_bricks");
    private static final Map<String, String> MOSSY = Map.of(
            "minecraft:stone_bricks", "minecraft:mossy_stone_bricks",
            "minecraft:cobblestone", "minecraft:mossy_cobblestone");
    private static final Map<String, String> SLABS = slabs();

    private Wear() {
    }

    private static Map<String, String> slabs() {
        Map<String, String> out = new HashMap<>();
        for (Params.Stone s : Params.Stone.values()) {
            for (var pool : Palettes.get(s.paletteId).roles.values()) for (Material m : pool.materials) {
                String full = m.forms.get(BlockForm.BLOCK), slab = m.forms.get(BlockForm.SLAB);
                if (full != null && slab != null && slab.endsWith("_slab")) out.putIfAbsent(full, slab);
            }
        }
        for (String[] p : new String[][]{{"stone", "stone"}, {"stone_bricks", "stone_brick"}, {"cracked_stone_bricks", "stone_brick"}, {"mossy_stone_bricks", "mossy_stone_brick"},
                {"andesite", "andesite"}, {"polished_andesite", "polished_andesite"}, {"tuff_bricks", "tuff_brick"}, {"polished_tuff", "polished_tuff"}, {"tuff", "tuff"},
                {"cobblestone", "cobblestone"}, {"deepslate_tiles", "deepslate_tile"}, {"cobbled_deepslate", "cobbled_deepslate"}, {"deepslate_bricks", "deepslate_brick"},
                {"polished_deepslate", "polished_deepslate"}, {"sandstone", "sandstone"}, {"smooth_sandstone", "smooth_sandstone"}, {"mud_bricks", "mud_brick"}, {"bricks", "brick"},
                {"granite", "granite"}, {"diorite", "diorite"}, {"blackstone", "blackstone"}, {"polished_blackstone", "polished_blackstone"},
                {"polished_blackstone_bricks", "polished_blackstone_brick"}, {"calcite", "calcite"}, {"polished_calcite", "polished_calcite"},
                {"polished_calcite_bricks", "polished_calcite_brick"}, {"snow_bricks", "snow_brick"}, {"packed_ice_bricks", "packed_ice_brick"}})
            out.put("minecraft:" + p[0], "minecraft:" + p[1] + "_slab");
        return out;
    }

    /** The half block of a stone or a board, or null where the game has none. */
    static String slab(String block) {
        if (block.endsWith("_planks")) return block.replace("_planks", "_slab");
        return SLABS.get(block);
    }

    static void apply(RuinGrid g, RuinProfile r, double seed) {
        if (r.wear <= 0) return;
        for (int y = g.ground; y < g.sy; y++) for (int z = 0; z < g.sz; z++) for (int x = 0; x < g.sx; x++) {
            int i = g.at(x, y, z);
            if (!RuinGrid.solid(g.is[i]) || !RuinGrid.solid(g.was[i])) continue;
            int gone = 0;
            for (int dy = -1; dy <= 2; dy++) for (int dz = -1; dz <= 1; dz++) for (int dx = -1; dx <= 1; dx++)
                if (RuinGrid.solid(g.before(x + dx, y + dy, z + dz)) && !g.stands(x + dx, y + dy, z + dz)) gone++;
            if (gone == 0) continue;
            BlockState s = g.state(x, y, z);
            double luck = Hash.hash(seed, "ruin-wear", x, y, z), patch = Hash.noise3(seed, "ruin-patch", x, y, z, 4);
            boolean top = RuinGrid.solid(g.before(x, y + 1, z)) && g.now(x, y + 1, z) == RuinGrid.AIR;
            if (top && luck < r.wear * 0.6 && slab(s.name) != null) {
                g.put(x, y, z, new BlockState(slab(s.name), Map.of("type", "bottom", "waterlogged", "false")));
            } else if (luck < r.wear && (patch < 0.45 ? MOSSY : CRACKED).get(s.name) != null) {
                g.put(x, y, z, new BlockState((patch < 0.45 ? MOSSY : CRACKED).get(s.name)));
            }
        }
    }
}
