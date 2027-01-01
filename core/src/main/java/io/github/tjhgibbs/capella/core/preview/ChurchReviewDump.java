package io.github.tjhgibbs.capella.core.preview;

import io.github.tjhgibbs.capella.core.BuildingGenerator;
import io.github.tjhgibbs.capella.core.params.BuildingParams;
import io.github.tjhgibbs.capella.core.params.Presets;
import io.github.tjhgibbs.capella.core.voxel.BlockVolume;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;

/**
 * Dev tool: photographs a building in perspective by casting rays through its blocks, with stairs, slabs, trapdoors and
 * doors in their real shapes, a sun with shadows, and glass that can be seen through. The orthographic dumps draw a stair as
 * a cube, which hides exactly what small buildings are made of.
 * Usage: {@code ChurchReviewDump <outDir> <preset or key=value;...> [seed] [shot ...]}, where a shot is
 * {@code name:x,y,z>x,y,z[/fov][/cut]}: eye, then what it looks at, measured from the west door. A cut keeps only part of the
 * building: {@code z<0}, {@code y<6} and so on, joined with {@code &}. With no shots, a standard set.
 */
public final class ChurchReviewDump {
    private static final int W = 960, H = 720;
    private static final double[] SUN = unit(-0.55, 0.72, 0.5);

    private final BlockVolume v;
    private final double[][][] shapes;
    private final int[] colours;
    private final boolean[] clear;
    private final double[] glow;
    /** Where the grass lies, counted from the volume's bottom. */
    int ground;

    ChurchReviewDump(BlockVolume v) {
        this.v = v;
        ground = v.originY;
        int n = v.palette().size();
        shapes = new double[n][][];
        colours = new int[n];
        clear = new boolean[n];
        glow = new double[n];
        for (int i = 1; i < n; i++) {
            String s = v.palette().get(i), id = s.indexOf('[') < 0 ? s : s.substring(0, s.indexOf('['));
            colours[i] = BlockColors.rgb(s);
            clear[i] = id.contains("glass") || id.endsWith(":water");
            shapes[i] = id.endsWith("air") || id.endsWith(":light") ? new double[0][] : shape(id, s);
            glow[i] = id.endsWith("lantern") || id.endsWith("torch") || s.contains("lit=true") ? 1 : 0;
        }
    }

    public static void main(String[] args) throws IOException {
        Path out = Path.of(args[0]);
        Files.createDirectories(out);
        long seed = args.length > 2 ? Long.parseLong(args[2]) : 1;
        BuildingParams p = args[1].contains("=") ? BuildingParams.decode(args[1]) : Presets.get(args[1]).params(seed);
        BlockVolume v = BuildingGenerator.generate(p).volume();
        System.out.printf("%s: %dx%dx%d, x %d..%d y %d..%d z %d..%d, %d blocks%n", args[1], v.width, v.height, v.length, -v.originX, v.width - 1 - v.originX,
                -v.originY, v.height - 1 - v.originY, -v.originZ, v.length - 1 - v.originZ, v.blockCount());
        ChurchReviewDump d = new ChurchReviewDump(v);
        List<String> shots = new ArrayList<>(List.of(args).subList(Math.min(3, args.length), args.length));
        if (shots.isEmpty()) shots = standard(v);
        for (String shot : shots) {
            int colon = shot.indexOf(':');
            d.shoot(out.resolve(shot.substring(0, colon) + ".png"), shot.substring(colon + 1));
        }
    }

    static List<String> standard(BlockVolume v) {
        double x0 = -v.originX, x1 = x0 + v.width, h = v.height - v.originY, w = v.length / 2.0, cx = (x0 + x1) / 2, r = Math.max(v.width, Math.max(h, v.length));
        String at = ">" + cx + "," + h * 0.36 + ",0/50";
        return List.of(
                "southwest:" + (x0 - r * 0.55) + "," + h * 0.45 + "," + (w + r * 0.8) + at,
                "northeast:" + (x1 + r * 0.55) + "," + h * 0.7 + "," + (-w - r * 0.8) + at,
                "ground:" + (x0 - r * 0.45) + ",2," + (w + r * 0.45) + ">" + cx + "," + h * 0.38 + ",0/62",
                "west:" + (x0 - r * 0.8) + ",2,1>" + x0 + "," + h * 0.4 + ",0/60",
                "section:" + cx + "," + h * 0.5 + "," + r * 1.25 + ">" + cx + "," + h * 0.42 + ",0/46/z<1",
                "plan:" + (cx + 0.1) + "," + r * 1.2 + ",0.1>" + cx + ",0,0/46/y<3");
    }

    // ---- shapes -------------------------------------------------------------------------------

    private static double[][] shape(String id, String s) {
        if (id.endsWith("_slab")) return s.contains("type=double") ? null : new double[][]{s.contains("type=top") ? box(0, .5, 0, 1, 1, 1) : box(0, 0, 0, 1, .5, 1)};
        if (id.endsWith("_stairs")) return stairs(s);
        if (id.endsWith("carpet")) return new double[][]{box(0, 0, 0, 1, .06, 1)};
        if (id.endsWith("candle")) return new double[][]{box(.3, 0, .3, .7, .4, .7)};
        if (id.endsWith("lantern")) return new double[][]{box(.3, .05, .3, .7, .55, .7)};
        if (id.endsWith("chain")) return new double[][]{s.contains("axis=x") ? box(0, .42, .42, 1, .58, .58) : s.contains("axis=z") ? box(.42, .42, 0, .58, .58, 1) : box(.42, 0, .42, .58, 1, .58)};
        if (id.endsWith("ladder") || id.endsWith("wall_torch") || id.endsWith("_button")) return new double[][]{against(s, id.endsWith("ladder") ? 0 : .35, id.endsWith("ladder") ? .12 : .25, false)};
        if (id.endsWith("trapdoor")) return new double[][]{s.contains("open=true") ? against(s, 0, .19, false) : s.contains("half=top") ? box(0, .81, 0, 1, 1, 1) : box(0, 0, 0, 1, .19, 1)};
        if (id.endsWith("_door")) return new double[][]{against(s, 0, .19, s.contains("open=false"))};
        return BlockShapes.boxes(s);
    }

    /** A plate on the side of the cell away from its facing, {@code thick} deep and inset by {@code in}. */
    private static double[] against(String s, double in, double thick, boolean unused) {
        double a = in, b = 1 - in;
        if (s.contains("facing=east")) return box(0, a, a, thick, b, b);
        if (s.contains("facing=west")) return box(1 - thick, a, a, 1, b, b);
        if (s.contains("facing=south")) return box(a, a, 0, b, b, thick);
        return box(a, a, 1 - thick, b, b, 1);
    }

    private static double[][] stairs(String s) {
        boolean top = s.contains("half=top");
        double y0 = top ? 0 : .5, y1 = top ? .5 : 1;
        String f = s.contains("facing=east") ? "e" : s.contains("facing=west") ? "w" : s.contains("facing=south") ? "s" : "n";
        // Which quarters (NW, NE, SE, SW) stand full height.
        int back = switch (f) {
            case "e" -> 0b0110;
            case "w" -> 0b1001;
            case "s" -> 0b1100;
            default -> 0b0011;
        };
        int left = switch (f) {
            case "e" -> 0b0011;
            case "w" -> 0b1100;
            case "s" -> 0b0110;
            default -> 0b1001;
        };
        int q = s.contains("shape=outer_left") ? back & left : s.contains("shape=outer_right") ? back & ~left
                : s.contains("shape=inner_left") ? back | left : s.contains("shape=inner_right") ? back | ~left & 15 : back;
        List<double[]> out = new ArrayList<>();
        out.add(top ? box(0, .5, 0, 1, 1, 1) : box(0, 0, 0, 1, .5, 1));
        if ((q & 1) != 0) out.add(box(0, y0, 0, .5, y1, .5));
        if ((q & 2) != 0) out.add(box(.5, y0, 0, 1, y1, .5));
        if ((q & 4) != 0) out.add(box(.5, y0, .5, 1, y1, 1));
        if ((q & 8) != 0) out.add(box(0, y0, .5, .5, y1, 1));
        return out.toArray(new double[0][]);
    }

    private static double[] box(double... b) {
        return b;
    }

    // ---- rays ---------------------------------------------------------------------------------

    private record Cut(char axis, boolean below, int at) {
        boolean keeps(int x, int y, int z) {
            int c = axis == 'x' ? x : axis == 'y' ? y : z;
            return below ? c < at : c > at;
        }
    }

    private static final class Hit {
        double t = Double.MAX_VALUE;
        int face, id, x, y, z;
        double tint = 1, r = 1, g = 1, b = 1;
    }

    private void shoot(Path file, String spec) throws IOException {
        ImageIO.write(picture(spec, W, H), "png", file.toFile());
    }

    /** One shot, without the name, at any size. */
    BufferedImage picture(String spec, int w, int h) {
        String[] parts = spec.split("/"), ends = parts[0].split(">");
        double[] eye = numbers(ends[0]), at = numbers(ends[1]);
        double fov = Math.toRadians(parts.length > 1 ? Double.parseDouble(parts[1]) : 70);
        List<Cut> cuts = new ArrayList<>();
        if (parts.length > 2) for (String c : parts[2].split("&")) cuts.add(new Cut(c.charAt(0), c.charAt(1) == '<', Integer.parseInt(c.substring(2))));
        int[] o = {v.originX, v.originY, v.originZ};
        for (int i = 0; i < 3; i++) {
            eye[i] += o[i];
            at[i] += o[i];
        }
        double[] f = unit(at[0] - eye[0], at[1] - eye[1], at[2] - eye[2]);
        double[] right = unit(-f[2], 0, f[0]), up = {right[1] * f[2] - right[2] * f[1], right[2] * f[0] - right[0] * f[2], right[0] * f[1] - right[1] * f[0]};
        double k = Math.tan(fov / 2) / (w / 2.0);
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        IntStream.range(0, h).parallel().forEach(py -> {
            for (int px = 0; px < w; px++) {
                double a = (px + 0.5 - w / 2.0) * k, b = (h / 2.0 - py - 0.5) * k;
                double[] d = unit(f[0] + right[0] * a + up[0] * b, f[1] + right[1] * a + up[1] * b, f[2] + right[2] * a + up[2] * b);
                img.setRGB(px, py, colour(eye, d, cuts));
            }
        });
        return img;
    }

    private static final double[][] N = {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};

    private int colour(double[] e, double[] d, List<Cut> cuts) {
        Hit h = cast(e, d, cuts, 400, true);
        double ground = this.ground - 0.001;
        double tg = d[1] < 0 && cuts.isEmpty() ? (ground - e[1]) / d[1] : -1;
        double[] rgb;
        if (tg > 0 && tg < h.t) {
            double[] p = {e[0] + d[0] * tg, ground + 0.002, e[2] + d[2] * tg};
            double l = (shadow(p, cuts) ? 0.52 : 1.0) * (0.96 + 0.08 * noise((int) Math.floor(p[0]), 0, (int) Math.floor(p[2])));
            rgb = new double[]{104 * l, 134 * l, 74 * l};
        } else if (h.t == Double.MAX_VALUE) {
            double s = Math.max(0, d[1]);
            rgb = new double[]{196 - 70 * s, 214 - 45 * s, 233 - 18 * s};
        } else {
            double[] p = {e[0] + d[0] * h.t, e[1] + d[1] * h.t, e[2] + d[2] * h.t}, n = N[h.face];
            double[] q = {p[0] + n[0] * 0.01, p[1] + n[1] * 0.01, p[2] + n[2] * 0.01};
            double facing = n[0] * SUN[0] + n[1] * SUN[1] + n[2] * SUN[2];
            double sky = n[1] > 0 ? 0.62 : n[1] < 0 ? 0.34 : n[0] != 0 ? 0.52 : 0.46;
            double light = sky * open(q, n, cuts) + (facing > 0 && !shadow(q, cuts) ? 0.62 * facing : 0);
            light *= 0.94 + 0.12 * noise(h.x, h.y, h.z);
            // Joints, so that single blocks can be counted.
            double u = frac(n[0] != 0 ? p[2] : p[0]), w = frac(n[1] != 0 ? p[2] : p[1]);
            if (h.t < 45 && (u < 0.03 || w < 0.03 || u > 0.97 || w > 0.97)) light *= 0.88;
            int c = colours[h.id];
            if (glow[h.id] > 0) light = 1.5;
            rgb = new double[]{(c >> 16 & 255) * light, (c >> 8 & 255) * light, (c & 255) * light};
        }
        rgb[0] *= h.r;
        rgb[1] *= h.g;
        rgb[2] *= h.b;
        int out = 0;
        for (double x : rgb) out = out << 8 | (int) Math.max(0, Math.min(255, 255 * Math.pow(x / 255, 0.85)));
        return out;
    }

    private static double frac(double x) {
        return x - Math.floor(x);
    }

    private static double noise(int x, int y, int z) {
        int n = x * 73856093 ^ y * 19349663 ^ z * 83492791;
        n = (n ^ n >>> 13) * 1274126177;
        return (n >>> 16 & 0xFFFF) / 65535.0;
    }

    private boolean shadow(double[] p, List<Cut> cuts) {
        return cast(p, SUN, cuts, 160, false).t != Double.MAX_VALUE;
    }

    /** How much of the sky or the room a face sees: a few short rays. */
    private double open(double[] p, double[] n, List<Cut> cuts) {
        double sum = 0;
        int rays = 0;
        for (int i = -1; i <= 1; i++) for (int j = -1; j <= 1; j++) {
            double[] d = n[0] != 0 ? unit(n[0], i, j) : n[1] != 0 ? unit(i, n[1], j) : unit(i, j, n[2]);
            double t = cast(p, d, cuts, 5, false).t;
            sum += t == Double.MAX_VALUE ? 1 : 0.35 + 0.65 * t / 5;
            rays++;
        }
        return 0.35 + 0.65 * sum / rays;
    }

    private Hit cast(double[] e, double[] d, List<Cut> cuts, double far, boolean eye) {
        Hit h = new Hit();
        double t0 = 0, t1 = far;
        int[] size = {v.width, v.height, v.length};
        for (int i = 0; i < 3; i++) {
            if (Math.abs(d[i]) < 1e-9) {
                if (e[i] < 0 || e[i] >= size[i]) return h;
                continue;
            }
            double a = -e[i] / d[i], b = (size[i] - e[i]) / d[i];
            t0 = Math.max(t0, Math.min(a, b));
            t1 = Math.min(t1, Math.max(a, b));
        }
        if (t0 >= t1) return h;
        int[] c = new int[3], step = new int[3];
        double[] next = new double[3], delta = new double[3];
        for (int i = 0; i < 3; i++) {
            double p = e[i] + d[i] * (t0 + 1e-7);
            c[i] = Math.max(0, Math.min(size[i] - 1, (int) Math.floor(p)));
            step[i] = d[i] > 0 ? 1 : -1;
            delta[i] = Math.abs(d[i]) < 1e-9 ? Double.MAX_VALUE : Math.abs(1 / d[i]);
            next[i] = Math.abs(d[i]) < 1e-9 ? Double.MAX_VALUE : ((d[i] > 0 ? c[i] + 1 : c[i]) - e[i]) / d[i];
        }
        while (true) {
            int id = v.idAt(c[0], c[1], c[2]);
            if (id != 0 && keeps(cuts, c)) {
                if (hit(e, d, c, id, h)) {
                    if (!clear[id]) {
                        h.id = id;
                        h.x = c[0];
                        h.y = c[1];
                        h.z = c[2];
                        return h;
                    }
                    h.t = Double.MAX_VALUE;
                    if (eye) {
                        int rgb = colours[id];
                        h.r *= 0.35 + 0.6 * (rgb >> 16 & 255) / 255;
                        h.g *= 0.35 + 0.6 * (rgb >> 8 & 255) / 255;
                        h.b *= 0.35 + 0.6 * (rgb & 255) / 255;
                    }
                }
            }
            int a = next[0] < next[1] ? next[0] < next[2] ? 0 : 2 : next[1] < next[2] ? 1 : 2;
            if (next[a] > t1) return h;
            c[a] += step[a];
            if (c[a] < 0 || c[a] >= size[a]) return h;
            next[a] += delta[a];
        }
    }

    private boolean keeps(List<Cut> cuts, int[] c) {
        for (Cut k : cuts) if (!k.keeps(c[0] - v.originX, c[1] - v.originY, c[2] - v.originZ)) return false;
        return true;
    }

    private static final double[][] CUBE = {{0, 0, 0, 1, 1, 1}};

    private boolean hit(double[] e, double[] d, int[] c, int id, Hit h) {
        boolean any = false;
        for (double[] b : shapes[id] == null ? CUBE : shapes[id]) {
            double lo = 1e-6, hi = Double.MAX_VALUE;
            int face = 0;
            for (int i = 0; i < 3; i++) {
                double a0 = c[i] + b[i], a1 = c[i] + b[i + 3];
                if (Math.abs(d[i]) < 1e-9) {
                    if (e[i] < a0 || e[i] > a1) hi = -1;
                    continue;
                }
                double t0 = ((d[i] > 0 ? a0 : a1) - e[i]) / d[i], t1 = ((d[i] > 0 ? a1 : a0) - e[i]) / d[i];
                if (t0 > lo) {
                    lo = t0;
                    face = i * 2 + (d[i] > 0 ? 1 : 0);
                }
                hi = Math.min(hi, t1);
            }
            if (lo < hi && lo < h.t) {
                h.t = lo;
                h.face = face;
                any = true;
            }
        }
        return any;
    }

    private static double[] numbers(String s) {
        String[] p = s.split(",");
        return new double[]{Double.parseDouble(p[0]), Double.parseDouble(p[1]), Double.parseDouble(p[2])};
    }

    private static double[] unit(double x, double y, double z) {
        double l = Math.sqrt(x * x + y * y + z * z);
        return new double[]{x / l, y / l, z / l};
    }
}
