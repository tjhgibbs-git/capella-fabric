package io.github.tjhgibbs.capella.core.preview;

import io.github.tjhgibbs.capella.core.BuildingGenerator;
import io.github.tjhgibbs.capella.core.params.BuildingParams;
import io.github.tjhgibbs.capella.core.params.Presets;
import io.github.tjhgibbs.capella.core.voxel.BlockVolume;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Dev tool: docks, ships and yards as they lie in the water. For each preset, one sheet (two quarters from above, a
 * low side view, a lengthwise cutaway) and one of plans, sliced at every level that has floor to stand on.
 * Usage: {@code HarbourReviewDump <outDir> <preset,preset|key=value;...> [seed] [slice level,...]}.
 */
public final class HarbourReviewDump {
    private static final String WATER = "minecraft:blue_stained_glass", DRY = "minecraft:cave_air";

    private HarbourReviewDump() {
    }

    public static void main(String[] args) throws IOException {
        Path out = Path.of(args[0]);
        Files.createDirectories(out);
        long seed = args.length > 2 ? Long.parseLong(args[2]) : 1;
        for (String which : args[1].split(",")) {
            BuildingParams p = which.contains("=") ? BuildingParams.decode(which) : Presets.get(which).params(seed);
            String name = which.contains("=") ? "custom" : which;
            BlockVolume v = BuildingGenerator.generate(p).volume();
            System.out.printf("%s: %dx%dx%d origin %d,%d,%d, %d blocks%n", name, v.width, v.height, v.length, v.originX, v.originY, v.originZ, v.blockCount());
            sheet(out.resolve(name + ".png"), name, v);
            plans(out.resolve(name + "-plans.png"), v, args.length > 3 ? args[3] : null);
        }
    }

    private static void sheet(Path file, String name, BlockVolume v) throws IOException {
        int w = 900, h = 700;
        BufferedImage out = new BufferedImage(w * 2, h * 2, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = out.createGraphics();
        BlockVolume sea = cut(v, Integer.MAX_VALUE, false, true);
        g.drawImage(render(sea, w, h, 35, 28), 0, 0, null);
        g.drawImage(render(sea, w, h, 215, 28), w, 0, null);
        g.drawImage(render(sea, w, h, 0, 6), 0, h, null);
        g.drawImage(render(cut(v, Integer.MAX_VALUE, true, false), w, h, 12, 14), w, h, null);
        label(g, name + ", from one quarter", 12, 24);
        label(g, "from the other", w + 12, 24);
        label(g, "side, from the water", 12, h + 24);
        label(g, "cut along the centreline", w + 12, h + 24);
        g.dispose();
        ImageIO.write(out, "png", file.toFile());
    }

    private static void plans(Path file, BlockVolume v, String levels) throws IOException {
        java.util.List<Integer> at = new java.util.ArrayList<>();
        if (levels != null) for (String s : levels.split(",")) at.add(Integer.parseInt(s));
        else for (int y = 1; y < v.height; y++) if (floor(v, y) >= Math.max(12, v.width * v.length / 14)) at.add(y - v.originY);
        while (at.size() > 12) for (int i = at.size() - 2; i > 0; i -= 2) at.remove(i);
        int cols = Math.min(3, Math.max(1, at.size())), rows = (at.size() + cols - 1) / cols, w = 620, h = 420;
        BufferedImage out = new BufferedImage(w * cols, h * Math.max(1, rows), BufferedImage.TYPE_INT_RGB);
        Graphics2D g = out.createGraphics();
        for (int i = 0; i < at.size(); i++) {
            // Two blocks above the floor stay, so walls and furniture can be read and roofs cannot.
            g.drawImage(render(cut(v, at.get(i) + v.originY + 1, false, false), w, h, 0, 68), i % cols * w, i / cols * h, null);
            label(g, "standing at y = " + at.get(i), i % cols * w + 10, i / cols * h + 20);
        }
        g.dispose();
        ImageIO.write(out, "png", file.toFile());
    }

    /** Places to stand at this level: a block under foot and two clear above. */
    private static int floor(BlockVolume v, int y) {
        int n = 0;
        for (int z = 0; z < v.length; z++) for (int x = 0; x < v.width; x++) {
            if (!empty(v, x, y - 1, z) && empty(v, x, y, z) && (y + 1 >= v.height || empty(v, x, y + 1, z))) n++;
        }
        return n;
    }

    private static boolean empty(BlockVolume v, int x, int y, int z) {
        return v.idAt(x, y, z) == 0 || v.get(x, y, z).equals(DRY);
    }

    /** A copy without what is above {@code top}, or without the near half, or with the sea round it. */
    private static BlockVolume cut(BlockVolume v, int top, boolean half, boolean sea) {
        int m = sea ? 5 : 0;
        BlockVolume o = new BlockVolume(v.width + 2 * m, Math.min(v.height, top == Integer.MAX_VALUE ? v.height : top + 1), v.length + 2 * m, 0, 0, 0);
        v.forEachBlock((x, y, z, s) -> {
            if (y <= top && (!half || z <= v.originZ) && !s.equals(DRY)) o.set(x + m, y, z + m, s);
        });
        int level = v.originY - 1;
        if (sea && level >= 0) for (int z = 0; z < o.length; z++) for (int x = 0; x < o.width; x++) {
            boolean in = x >= m && z >= m && x < m + v.width && z < m + v.length;
            if (!in || v.idAt(x - m, level, z - m) == 0) o.set(x, level, z, WATER);
        }
        return o;
    }

    private static BufferedImage render(BlockVolume v, int w, int h, double yaw, double pitch) {
        int[] px = PreviewRenderer.render(v, new PreviewRenderer.View(w, h, Math.toRadians(yaw), Math.toRadians(pitch), 1, 0, 0, false),
                s -> s.equals(WATER) ? 0x3F6FA8 : BlockColors.rgb(s));
        BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        for (int i = 0; i < px.length; i++) out.setRGB(i % w, i / w, px[i] >>> 24 == 0 ? 0xC9DCEB : px[i] & 0xFFFFFF);
        return out;
    }

    private static void label(Graphics2D g, String s, int x, int y) {
        g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 16));
        g.setColor(Color.DARK_GRAY);
        g.drawString(s, x, y);
    }
}
