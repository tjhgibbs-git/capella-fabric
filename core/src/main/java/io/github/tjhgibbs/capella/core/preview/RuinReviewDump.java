package io.github.tjhgibbs.capella.core.preview;

import io.github.tjhgibbs.capella.core.BuildingGenerator;
import io.github.tjhgibbs.capella.core.params.BuildingParams;
import io.github.tjhgibbs.capella.core.params.Params;
import io.github.tjhgibbs.capella.core.params.Presets;
import io.github.tjhgibbs.capella.core.voxel.BlockVolume;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Dev tool: one sheet per building, a column for each state of decay and a row for each view (see {@link ChurchReviewDump} for
 * how a view is written; the standard ones may be named). Every picture in a row is taken from the same place.
 * Usage: {@code RuinReviewDump <outDir> <preset or key=value;...,...> [seed] [width of a picture] [view ...]}.
 */
public final class RuinReviewDump {
    private RuinReviewDump() {
    }

    public static void main(String[] args) throws IOException {
        Path out = Path.of(args[0]);
        Files.createDirectories(out);
        long seed = args.length > 2 ? Long.parseLong(args[2]) : 1;
        int w = args.length > 3 ? Integer.parseInt(args[3]) : 420, h = w * 3 / 4;
        for (String name : args[1].split(",")) {
            BuildingParams p = name.contains("=") ? BuildingParams.decode(name) : Presets.get(name).params(seed);
            List<BlockVolume> states = new ArrayList<>();
            for (Params.Ruination r : Params.Ruination.values()) states.add(BuildingGenerator.generate(p.copy().set(Params.RUINATION, r)).volume());
            List<String> views = new ArrayList<>(), standard = new ArrayList<>(ChurchReviewDump.standard(states.get(0)));
            standard.add(whole(states.get(0), 1, 1));
            standard.add(whole(states.get(0), -1, -1));
            for (int i = 4; i < args.length; i++) {
                String want = args[i];
                views.add(standard.stream().filter(s -> s.startsWith(want + ":")).findFirst().orElse(want));
            }
            if (views.isEmpty()) views = List.of(standard.get(0), standard.get(1), standard.get(4));
            BufferedImage sheet = new BufferedImage(w * states.size(), h * views.size() + 18, BufferedImage.TYPE_INT_RGB);
            Graphics2D g = sheet.createGraphics();
            g.setColor(Color.WHITE);
            for (int c = 0; c < states.size(); c++) {
                ChurchReviewDump camera = new ChurchReviewDump(states.get(c));
                // A bridge is measured from its deck, and stands on ground far below that.
                if (p.get(Params.TYPE).bridge()) camera.ground = 1;
                g.drawString(Params.Ruination.values()[c] + "  " + states.get(c).blockCount() + " blocks", c * w + 6, 13);
                for (int r = 0; r < views.size(); r++) g.drawImage(camera.picture(views.get(r).substring(views.get(r).indexOf(':') + 1), w, h), c * w, 18 + r * h, null);
            }
            g.dispose();
            Path file = out.resolve(name.replaceAll("[^A-Za-z0-9]+", "-") + "-" + p.seed() + ".png");
            ImageIO.write(sheet, "png", file.toFile());
            System.out.println(file);
        }
    }

    /** From far enough off to see the top of a spire: {@code whole} from the south-west, {@code back} from the north-east. */
    private static String whole(BlockVolume v, int west, int south) {
        double cx = v.width / 2.0 - v.originX, cz = v.length / 2.0 - v.originZ, h = v.height - v.originY, r = Math.max(h * 1.25, Math.hypot(v.width, v.length)) * 1.25;
        return (west > 0 ? "whole:" : "back:") + (cx - west * r * 0.7) + "," + h * 0.75 + "," + (cz + south * r * 0.75) + ">" + cx + "," + h * 0.45 + "," + cz + "/52";
    }
}
