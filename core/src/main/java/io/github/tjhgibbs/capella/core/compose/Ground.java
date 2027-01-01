package io.github.tjhgibbs.capella.core.compose;

import java.util.HashMap;
import java.util.Map;

/**
 * The land as it was before the project touched it, over a rectangle of columns: the top solid natural block,
 * how far plants reach above it, and what it is made of. Columns outside the rectangle answer as its nearest edge.
 */
public final class Ground {
    public interface Source {
        /** Natural ground over [x0, x1] x [z0, z1]. May block; called off the game's threads. */
        Ground sample(int x0, int z0, int x1, int z1);
    }

    /** Kinds of tree block recorded in {@link #trees}. */
    public static final byte LOG = 1, LEAVES = 2;

    public final int x0, z0, w, l;
    /** What {@link #water} says of a dry column. */
    public static final int DRY = Integer.MIN_VALUE;
    private final int[] y, top, water, bed;
    private final String[] surface, soil, rock;
    /** Tree blocks standing in the rectangle, by {@link #cell}. */
    public final Map<Long, Byte> trees = new HashMap<>();

    public Ground(int x0, int z0, int x1, int z1) {
        this.x0 = x0;
        this.z0 = z0;
        w = x1 - x0 + 1;
        l = z1 - z0 + 1;
        y = new int[w * l];
        top = new int[w * l];
        water = new int[w * l];
        bed = new int[w * l];
        java.util.Arrays.fill(water, DRY);
        surface = new String[w * l];
        soil = new String[w * l];
        rock = new String[w * l];
    }

    /** Flat or shaped test land. */
    public static Source of(java.util.function.IntBinaryOperator height) {
        return (x0, z0, x1, z1) -> {
            Ground g = new Ground(x0, z0, x1, z1);
            for (int z = z0; z <= z1; z++) for (int x = x0; x <= x1; x++) {
                int h = height.applyAsInt(x, z);
                g.set(x, z, h, h, "minecraft:grass_block", "minecraft:dirt", "minecraft:stone");
            }
            return g;
        };
    }

    public static long cell(int x, int y, int z) {
        return ((long) (x & 0x3FFFFFF) << 38) | ((long) (z & 0x3FFFFFF) << 12) | (y & 0xFFF);
    }

    private int i(int x, int z) {
        int ix = Math.clamp(x - x0, 0, w - 1), iz = Math.clamp(z - z0, 0, l - 1);
        return iz * w + ix;
    }

    public void set(int x, int z, int ground, int plantTop, String surface, String soil, String rock) {
        int i = i(x, z);
        y[i] = ground;
        top[i] = Math.max(ground, plantTop);
        this.surface[i] = surface;
        this.soil[i] = firm(soil);
        this.rock[i] = firm(rock);
    }

    /** Says that still water stands over this column's ground, up to and including {@code level}. */
    public void flood(int x, int z, int level) {
        flood(x, z, level, y(x, z));
    }

    /** The same where the water lies under the ground given, as under ice or a pier: {@code bed} is the ground below it. */
    public void flood(int x, int z, int level, int bed) {
        water[i(x, z)] = level;
        this.bed[i(x, z)] = bed;
    }

    /** Copies a sampled strip into this one. */
    public void copy(Ground part) {
        for (int z = part.z0; z < part.z0 + part.l; z++) for (int x = part.x0; x < part.x0 + part.w; x++) {
            int from = part.i(x, z);
            set(x, z, part.y[from], part.top[from], part.surface[from], part.soil[from], part.rock[from]);
            flood(x, z, part.water[from], part.bed[from]);
        }
        trees.putAll(part.trees);
    }

    /** Fill never uses a block that falls. */
    private static String firm(String s) {
        return switch (s) {
            case "minecraft:sand" -> "minecraft:sandstone";
            case "minecraft:red_sand" -> "minecraft:red_sandstone";
            case "minecraft:gravel" -> "minecraft:stone";
            default -> s;
        };
    }

    public boolean covers(int ax, int az, int bx, int bz) {
        return ax >= x0 && az >= z0 && bx < x0 + w && bz < z0 + l;
    }

    /** Top solid natural block. */
    public int y(int x, int z) {
        return y[i(x, z)];
    }

    /** Highest plant (or the ground itself). */
    public int top(int x, int z) {
        return top[i(x, z)];
    }

    /** The ground under this column's water, if it has any, and otherwise the ground. */
    public int bed(int x, int z) {
        int i = i(x, z);
        return water[i] == DRY ? y[i] : bed[i];
    }

    /** The highest block of still water over the bed, or {@link #DRY}. */
    public int water(int x, int z) {
        return water[i(x, z)];
    }

    public String surface(int x, int z) {
        return surface[i(x, z)];
    }

    public String soil(int x, int z) {
        return soil[i(x, z)];
    }

    public String rock(int x, int z) {
        return rock[i(x, z)];
    }
}
