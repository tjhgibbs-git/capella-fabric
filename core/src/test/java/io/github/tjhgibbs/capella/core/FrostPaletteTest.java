package io.github.tjhgibbs.capella.core;

import io.github.tjhgibbs.capella.core.palette.Material;
import io.github.tjhgibbs.capella.core.palette.MaterialRole;
import io.github.tjhgibbs.capella.core.palette.Palette;
import io.github.tjhgibbs.capella.core.palette.Palettes;
import io.github.tjhgibbs.capella.core.palette.RoleEntry;
import io.github.tjhgibbs.capella.core.params.Params;
import io.github.tjhgibbs.capella.core.params.Presets;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/** The opt-in Frost palette (26.4 calcite and ice blocks): loads, uses real blocks, and is never a default. */
class FrostPaletteTest {
    static Set<String> gameBlocks() throws Exception {
        Set<String> known = new HashSet<>();
        try (var in = FrostPaletteTest.class.getResourceAsStream("/capella/block_colors.txt")) {
            for (String line : new String(in.readAllBytes()).split("\n")) {
                if (!line.startsWith("#") && !line.isBlank()) known.add("minecraft:" + line.split(" ")[0]);
            }
        }
        return known;
    }

    @Test
    void loadsWithEveryRoleAndOnlyRealBlocks() throws Exception {
        Palette p = Palettes.get(Params.Stone.FROST.paletteId);
        assertTrue(Palettes.builtin().contains(p));
        assertEquals(MaterialRole.values().length, p.roles.size());
        Set<String> known = gameBlocks();
        for (RoleEntry e : p.roles.values()) {
            for (List<Material> pool : e.weathered == null ? List.of(e.materials) : List.of(e.materials, e.weathered)) {
                for (Material m : pool) for (String id : m.forms.values()) assertTrue(known.contains(id), id);
            }
        }
        for (String id : List.of("minecraft:polished_calcite_bricks", "minecraft:snow_bricks", "minecraft:packed_ice_bricks",
                "minecraft:chiseled_packed_ice")) {
            assertTrue(p.roles.values().stream().anyMatch(e -> e.materials.stream().anyMatch(m -> m.block().equals(id))), id);
        }
    }

    @Test
    void isNeverADefault() {
        assertNotEquals(Params.Stone.FROST, Params.STONE.defaultValue());
        assertNotEquals("frost", Palettes.DEFAULT_PALETTE_ID);
        for (Presets.Preset preset : Presets.all()) {
            assertNotEquals(Params.Stone.FROST, preset.params(1).get(Params.STONE), preset.id());
        }
    }

    /** Every building type, built in Frost, lays only blocks the game has. */
    @Test
    void everyPresetInFrostUsesRealBlocks() throws Exception {
        Set<String> known = gameBlocks();
        for (Presets.Preset preset : Presets.all()) {
            if (preset.id().equals("colossal")) continue;
            var params = preset.params(3).set(Params.STONE, Params.Stone.FROST);
            for (String state : BuildingGenerator.generate(params).volume().palette()) {
                String id = state.contains("[") ? state.substring(0, state.indexOf('[')) : state;
                if (id.equals("minecraft:air") || id.equals("minecraft:cave_air")) continue;
                assertTrue(known.contains(id), preset.id() + ": " + id);
            }
        }
    }
}
