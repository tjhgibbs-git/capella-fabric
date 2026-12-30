package io.github.tjhgibbs.capella.core.export;

import io.github.tjhgibbs.capella.core.nbt.Nbt;
import io.github.tjhgibbs.capella.core.preview.BlockColors;
import io.github.tjhgibbs.capella.core.preview.PreviewRenderer;
import io.github.tjhgibbs.capella.core.voxel.BlockVolume;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.util.Arrays;
import java.util.Map;

/** Orientation fixtures deliberately have different shapes and colours at top and bottom. */
class AxiomThumbnailTest {
    private static BlockVolume fixture() {
        BlockVolume v = new BlockVolume(7, 23, 5, 3, 2, 2);
        v.set(3, 0, 2, "minecraft:gold_block"); // below the origin: must remain below it
        for (int y = 2; y < 22; y++) {
            v.set(3, y, 2, "minecraft:oak_log[axis=y]");
        }
        for (int x = 0; x < 7; x++) {
            v.set(x, 22, 2, "minecraft:red_wool");
        }
        v.set(6, 22, 3, "minecraft:blue_wool"); // catches horizontal mirroring too
        return v;
    }

    @Test
    void thumbnailUsesAxiomBottomUpRowsWithoutMirroringColumns() throws Exception {
        BlockVolume v = fixture();
        int size = AxiomBlueprint.THUMBNAIL;
        var view = new PreviewRenderer.View(size, size, Math.toRadians(35), Math.toRadians(25), 1, 0, 0, false);
        int[] upright = PreviewRenderer.render(v, view, BlockColors::rgb);
        var image = ImageIO.read(new ByteArrayInputStream(AxiomBlueprint.thumbnail(v)));
        int[] standardPng = ImageIO.read(new ByteArrayInputStream(Png.encode(upright, size, size)))
                .getRGB(0, 0, size, size, null, 0, size);
        check(Arrays.equals(upright, standardPng), "ordinary PNGs must stay top-down");
        boolean asymmetric = false;
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                int expected = upright[y * size + x];
                check(expected == image.getRGB(x, size - 1 - y), "wrong Axiom row/column at " + x + "," + y);
                asymmetric |= expected != upright[(size - 1 - y) * size + x];
            }
        }
        check(asymmetric, "fixture must detect a vertical flip");
    }

    @Test
    @SuppressWarnings("unchecked")
    void savedBlueprintKeepsBlockYCoordinatesAndEmbedsCorrectThumbnail() throws Exception {
        BlockVolume v = fixture();
        var out = new ByteArrayOutputStream();
        new AxiomBlueprint().write(v, new ExportMeta("Orientation fixture", "tester", 0, "", 0), out);
        var in = new DataInputStream(new ByteArrayInputStream(out.toByteArray()));
        check(in.readInt() == AxiomBlueprint.MAGIC, "magic");
        var header = Nbt.read(new ByteArrayInputStream(in.readNBytes(in.readInt()))).value();
        check(header.get("Version").equals(2), "version");
        check(header.get("BlockCount").equals(v.blockCount()), "block count");
        check(Arrays.equals(AxiomBlueprint.thumbnail(v), in.readNBytes(in.readInt())), "embedded thumbnail");
        var data = Nbt.readGzip(new ByteArrayInputStream(in.readNBytes(in.readInt()))).value();
        check(in.read() == -1, "trailing bytes");
        int found = 0;
        for (Object value : ((Nbt.ListTag) data.get("BlockRegion")).values()) {
            var region = (Map<String, Object>) value;
            var states = (Map<String, Object>) region.get("BlockStates");
            var palette = ((Nbt.ListTag) states.get("palette")).values();
            int bits = AxiomBlueprint.bitsFor(palette.size()), perLong = 64 / bits;
            long[] packed = (long[]) states.get("data");
            for (int i = 0; i < 4096; i++) {
                int id = (int) (packed[i / perLong] >>> (i % perLong * bits) & ((1L << bits) - 1));
                if (id == 0) continue;
                int x = (int) region.get("X") * 16 + (i & 15) + v.originX;
                int y = (int) region.get("Y") * 16 + (i >> 8) + v.originY;
                int z = (int) region.get("Z") * 16 + ((i >> 4) & 15) + v.originZ;
                var expected = BlockStateString.parse(v.get(x, y, z));
                var entry = (Map<String, Object>) palette.get(id);
                check(expected.name().equals(entry.get("id")), "block moved or inverted");
                check(expected.properties().equals(entry.getOrDefault("properties", Map.of())), "properties changed");
                found++;
            }
        }
        check(found == v.blockCount(), "lost blocks");
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
