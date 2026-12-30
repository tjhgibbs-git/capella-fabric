package io.github.tjhgibbs.capella.core.ruin;

import io.github.tjhgibbs.capella.core.blockstate.BlockState;
import io.github.tjhgibbs.capella.core.raster.RasterPass;
import io.github.tjhgibbs.capella.core.raster.Volume;

import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.function.IntBinaryOperator;

/**
 * A finished building seen in its own frame, whichever way it was turned, so that the preview, the blocks that are placed and
 * the ghost in Compose all fall down in the same places. Local x runs along the building, z across it; y is the volume's own.
 * Holds what each block is, and how far it hangs from what holds it up.
 */
final class RuinGrid {
    static final byte AIR = 0, STONE = 1, TIMBER = 2, GLASS = 3, FITTING = 4, WATER = 5;
    /** Farther than anything hangs. */
    static final short FAR = Short.MAX_VALUE;
    static final int[][] SIDES = {{1, 0, 0}, {-1, 0, 0}, {0, 0, 1}, {0, 0, -1}, {0, 1, 0}, {0, -1, 0}};

    final Volume v;
    final int turns, sx, sy, sz;
    /** The first layer that may be touched, counted from the volume's bottom. */
    final int ground;
    /** What stood in each cell before, and what does now. */
    final byte[] was, is;
    /** Steps sideways or down from a grounded column to each block, as built. */
    final short[] hang;
    /** The same, when a lone post taller than {@link #POST} carries nothing by itself; {@link #FAR} for what was built on such posts. */
    final short[] braced;
    /**
     * What was built touching the rest only by its edges: the steps of a steep spire, a sweeping cable. It holds by its edges as
     * long as it did when it was built; everything else needs a whole face. Null where {@link RuinProfile#edges} is off.
     */
    private boolean[] edges;
    /** A post one or two blocks thick stands this high with nothing to steady it. */
    private static final int POST = 4;
    /** What {@link Route} asks to be left alone by everything but the fall of the walls. */
    final boolean[] kept;
    /** Per column, counted from the volume's bottom: below this it is footing, held by the ground and never touched. */
    final int[] foot;
    /** Local x and z of the first column, measured from the door along and across the building. */
    final int atX, atZ;
    /** Volume index of each local cell of one layer. */
    private final int[] plan;
    private byte[] kinds = new byte[0];

    RuinGrid(Volume v, int turns, int groundY, IntBinaryOperator feet, boolean byEdges) {
        this.v = v;
        this.turns = Math.floorMod(turns, 4);
        boolean across = this.turns % 2 == 1;
        sx = across ? v.sizeZ : v.sizeX;
        sz = across ? v.sizeX : v.sizeZ;
        sy = v.sizeY;
        ground = Math.max(0, groundY - v.minY);
        plan = new int[sx * sz];
        for (int z = 0; z < sz; z++) for (int x = 0; x < sx; x++) {
            int[] w = world(x, z);
            plan[z * sx + x] = w[1] * v.sizeX + w[0];
        }
        atX = switch (this.turns) {
            case 1 -> v.minZ;
            case 2 -> 1 - v.minX - v.sizeX;
            case 3 -> 1 - v.minZ - v.sizeZ;
            default -> v.minX;
        };
        atZ = switch (this.turns) {
            case 1 -> 1 - v.minX - v.sizeX;
            case 2 -> 1 - v.minZ - v.sizeZ;
            case 3 -> v.minX;
            default -> v.minZ;
        };
        foot = new int[sx * sz];
        for (int z = 0; z < sz; z++) for (int x = 0; x < sx; x++)
            foot[z * sx + x] = feet == null ? ground : Math.max(ground, feet.applyAsInt(x + atX, z + atZ) + 1 - v.minY);
        kept = new boolean[v.length()];
        was = new byte[v.length()];
        for (int y = 0; y < sy; y++) for (int z = 0; z < sz; z++) for (int x = 0; x < sx; x++) was[at(x, y, z)] = kind(v.states[raw(x, y, z)]);
        is = was.clone();
        if (byEdges) {
            short[] faces = hang(is, false);
            edges = new boolean[is.length];
            for (int i = 0; i < edges.length; i++) edges[i] = solid(is[i]) && faces[i] == FAR;
        }
        hang = hang(is, false);
        braced = hang(is, true);
    }

    /** Local plan position to the volume's, counted from its corner. */
    private int[] world(int x, int z) {
        return switch (turns) {
            case 1 -> new int[]{sz - 1 - z, x};
            case 2 -> new int[]{sx - 1 - x, sz - 1 - z};
            case 3 -> new int[]{z, sx - 1 - x};
            default -> new int[]{x, z};
        };
    }

    int at(int x, int y, int z) {
        return (y * sz + z) * sx + x;
    }

    int raw(int x, int y, int z) {
        return y * sx * sz + plan[z * sx + x];
    }

    boolean in(int x, int y, int z) {
        return x >= 0 && y >= 0 && z >= 0 && x < sx && y < sy && z < sz;
    }

    /** What is there now; air outside. */
    byte now(int x, int y, int z) {
        return in(x, y, z) ? is[at(x, y, z)] : AIR;
    }

    byte before(int x, int y, int z) {
        return in(x, y, z) ? was[at(x, y, z)] : AIR;
    }

    static boolean solid(byte k) {
        return k == STONE || k == TIMBER;
    }

    boolean stands(int x, int y, int z) {
        return solid(now(x, y, z));
    }

    /** Something a player can stand on, with room for the body. */
    boolean floor(int x, int y, int z) {
        return y > 0 && stands(x, y - 1, z) && !blocks(now(x, y, z)) && !blocks(now(x, y + 1, z));
    }

    static boolean blocks(byte k) {
        return k == STONE || k == TIMBER || k == GLASS;
    }

    BlockState state(int x, int y, int z) {
        return v.stateOfId(v.states[raw(x, y, z)]);
    }

    BlockState stateAt(int i) {
        return state(i % sx, i / (sx * sz), i % (sx * sz) / sx);
    }

    void clear(int x, int y, int z) {
        if (y >= foot[z * sx + x]) is[at(x, y, z)] = AIR;
    }

    void put(int x, int y, int z, BlockState s) {
        int r = raw(x, y, z);
        v.states[r] = v.intern(s);
        if (v.passes[r] == RasterPass.NONE.code()) v.passes[r] = RasterPass.DEBRIS.code();
        is[at(x, y, z)] = kind(v.states[r]);
    }

    /** Takes everything that fell out of the volume. */
    void commit() {
        for (int y = ground; y < sy; y++) for (int z = 0; z < sz; z++) for (int x = 0; x < sx; x++) {
            int i = at(x, y, z);
            if (is[i] != AIR || was[i] == AIR) continue;
            int r = raw(x, y, z);
            v.states[r] = 0;
            v.passes[r] = RasterPass.NONE.code();
        }
    }

    /**
     * How far each solid block hangs from a grounded column. Straight up is free: a column carries. A step sideways or down
     * costs one, so an arch's crown is half its span away and a pendant is further still.
     */
    short[] hang(byte[] g, boolean posts) {
        byte[] lone = posts ? lone(g) : null;
        short[] d = new short[g.length];
        Arrays.fill(d, FAR);
        ArrayDeque<Integer> q = new ArrayDeque<>();
        int layer = sx * sz;
        for (int i = 0; i < g.length; i++) {
            // The untouched base, and the feet of anything that starts higher up on nothing at all.
            if (solid(g[i]) && (i / layer < foot[i % layer] || i < layer)) {
                d[i] = 0;
                q.add(i);
            }
        }
        while (!q.isEmpty()) {
            int i = q.pollFirst(), y = i / layer, z = i % layer / sx, x = i % sx;
            for (int[] s : SIDES) {
                int nx = x + s[0], ny = y + s[1], nz = z + s[2];
                if (!in(nx, ny, nz)) continue;
                int n = at(nx, ny, nz), cost = s[1] > 0 ? 0 : 1;
                if (!solid(g[n]) || d[n] <= d[i] + cost || cost == 0 && posts && lone[n] > POST) continue;
                d[n] = (short) (d[i] + cost);
                if (cost == 0) q.addFirst(n);
                else q.addLast(n);
            }
            if (edges == null) continue;
            for (int dy = -1; dy <= 1; dy++) for (int dz = -1; dz <= 1; dz++) for (int dx = -1; dx <= 1; dx++) {
                if (Math.abs(dx) + Math.abs(dy) + Math.abs(dz) != 2 && Math.abs(dx) + Math.abs(dy) + Math.abs(dz) != 3 || !in(x + dx, y + dy, z + dz)) continue;
                int n = at(x + dx, y + dy, z + dz);
                if (!solid(g[n]) || !edges[n] && !edges[i] || d[n] <= d[i] + 1) continue;
                d[n] = (short) (d[i] + 1);
                q.addLast(n);
            }
        }
        return d;
    }

    /** How many blocks of bare post are under and in each block; 0 in anything thicker. */
    private byte[] lone(byte[] g) {
        byte[] run = new byte[g.length];
        for (int y = ground; y < sy; y++) for (int z = 0; z < sz; z++) for (int x = 0; x < sx; x++) {
            int i = at(x, y, z), n = 0;
            if (!solid(g[i])) continue;
            for (int dz = -1; dz <= 1; dz++) for (int dx = -1; dx <= 1; dx++)
                if (x + dx >= 0 && z + dz >= 0 && x + dx < sx && z + dz < sz && solid(g[i + dz * sx + dx])) n++;
            if (n <= 2) run[i] = (byte) Math.min(100, (y > 0 ? run[i - sx * sz] : 0) + 1);
        }
        return run;
    }

    private byte kind(int id) {
        if (id >= kinds.length) {
            int from = kinds.length;
            kinds = Arrays.copyOf(kinds, v.paletteSize() + 32);
            for (int i = from; i < kinds.length; i++) kinds[i] = i < v.paletteSize() ? kindOf(v.stateOfId(i)) : -1;
        }
        if (kinds[id] < 0) kinds[id] = kindOf(v.stateOfId(id));
        return kinds[id];
    }

    private static final String[] FITTINGS = {"lantern", "candle", "torch", "carpet", "_door", "trapdoor", "ladder", "_button", "chain", "_banner", "_bed", "pot",
            "campfire", "_sign", "rail", "_head", "_skull", "_rod", "cluster", "_plate", "cobweb", "vine", "lichen", "flower", "tulip", "allium", "bluet", "daisy", "fern",
            "cornflower", "short_grass", "tall_grass", "_leaves", "bell", "lever", "_bud", "azalea", "_sapling", "cake", "fire", "tripwire_hook", "_shelf"};
    private static final String[] TIMBERS = {"_planks", "_log", "_wood", "_fence", "_fence_gate", "_wool", "hay_block", "bookshelf", "barrel", "chest", "crafting_table",
            "lectern", "loom", "composter", "_table", "scaffolding", "bamboo_block", "bamboo_mosaic"};
    private static final String[] WOODS = {"oak", "spruce", "birch", "jungle", "acacia", "mangrove", "cherry", "crimson", "warped", "bamboo", "poplar"};

    static byte kindOf(BlockState s) {
        String n = s.name.substring(s.name.indexOf(':') + 1);
        if (n.endsWith("air") || n.equals("light") || n.equals("structure_void")) return AIR;
        if (n.equals("water") || n.equals("lava")) return WATER;
        if (n.contains("glass") || n.endsWith("_bars")) return GLASS;
        for (String t : FITTINGS) if (n.endsWith(t)) return FITTING;
        for (String t : TIMBERS) if (n.endsWith(t)) return TIMBER;
        for (String t : WOODS) if (n.contains(t)) return TIMBER;
        return STONE;
    }
}
