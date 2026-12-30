package io.github.tjhgibbs.capella.core.export;

import io.github.tjhgibbs.capella.core.nbt.Nbt;
import io.github.tjhgibbs.capella.core.voxel.BlockVolume;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class StructureNbtTest {
    /** The game's own reader is tested in the GameTests; this pins the shape it needs. */
    @Test
    @SuppressWarnings("unchecked")
    void paletteEntriesUseTheKeysTheGameReads() throws Exception {
        BlockVolume v = new BlockVolume(2, 1, 1, 0, 0, 0);
        v.set(0, 0, 0, "minecraft:stone");
        v.set(1, 0, 0, "minecraft:oak_log[axis=x]");
        var out = new ByteArrayOutputStream();
        new StructureNbt().write(v, new ExportMeta("t", "tester", 4321, "", 0), out);
        var root = Nbt.readGzip(new ByteArrayInputStream(out.toByteArray())).value();
        List<Object> palette = ((Nbt.ListTag) root.get("palette")).values();
        assertEquals(List.of(Map.of("id", "minecraft:air"), Map.of("id", "minecraft:stone"),
                Map.of("id", "minecraft:oak_log", "properties", Map.of("axis", "x"))), palette);
        List<Object> blocks = ((Nbt.ListTag) root.get("blocks")).values();
        assertEquals(2, blocks.size());
        assertEquals(2, ((Map<String, Object>) blocks.get(1)).get("state"));
    }
}
