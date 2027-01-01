package io.github.tjhgibbs.capella.core.small;

import io.github.tjhgibbs.capella.core.hash.Hash;
import io.github.tjhgibbs.capella.core.params.BuildingParams;
import io.github.tjhgibbs.capella.core.params.Params;
import io.github.tjhgibbs.capella.core.params.Params.BuildingType;
import io.github.tjhgibbs.capella.core.raster.Volume;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** What the castle's big towers share. West doorway at the origin; the height is that of the fighting deck,
 * and parapets, turrets and roofs rise above it.
 */
abstract class CastleTower {
    final BuildingParams p;
    final Mason m;
    final Style style;
    final int w, h, z0, z1;
    /** The middle, which runs between two cells where the tower is an even number of blocks wide. */
    final double cx, cz;
    /** Standing levels: the ground, each floor and the fighting deck. */
    final List<Integer> floors;
    /** Voxels nothing may be put in: headroom over the stairs and up the ladder. */
    final Set<Long> kept = new HashSet<>();

    CastleTower(BuildingParams source) {
        this(source, TowerInterior.floorLevels(source));
    }

    CastleTower(BuildingParams source, List<Integer> floors) {
        p = source.copy();
        Params.clampSizes(p);
        w = p.integer(Params.WIDTH);
        h = p.integer(Params.HEIGHT);
        z0 = -w / 2;
        z1 = z0 + w - 1;
        cx = (w - 1) / 2.0;
        cz = z0 + (w - 1) / 2.0;
        m = new Mason(p.seed());
        style = Style.of(p.get(Params.STONE));
        this.floors = floors;
    }

    static Volume build(BuildingParams p, int turns) {
        CastleTower t = p.get(Params.TYPE) == BuildingType.ROUND_WATCHTOWER ? new RoundTower(p) : new GothicTurret(p);
        t.raise();
        return t.m.toVolume(turns);
    }

    /** {x, z} of the ladder from the ground to the deck, and {dx, dz} to the wall or post that holds it. */
    static int[] ladder(BuildingParams source) {
        CastleTower t = source.get(Params.TYPE) == BuildingType.ROUND_WATCHTOWER ? new RoundTower(source) : new GothicTurret(source);
        return t.ladder();
    }

    abstract void raise();

    abstract int[] ladder();

    /** Whether a cell is within the walls. */
    abstract boolean room(int x, int z);

    final void stone(int x, int y, int z, boolean trim) {
        // Keep large surfaces coherent; reserve the noisier mix for broad weathered patches.
        String block = trim ? style.trim.block(p.seed(), x, y, z, 0)
                : Hash.noise3(p.seed(), "castle-masonry", x, y, z, 5) < 0.36
                ? style.wall.block(p.seed(), x, y, z, 0) : style.wall.blocks().get(1);
        m.set(x, y, z, block);
    }

    final void trimStairs(int x, int y, int z, String facing, boolean top) {
        m.stairs(x, y, z, style.trim.stairs(p.seed(), x, y, z, 0), facing, top);
    }

    final void trimSlab(int x, int y, int z, boolean top) {
        m.slab(x, y, z, style.trim.slab(p.seed(), x, y, z, 0), top);
    }

    /** {x, z} on a face (west, east, north, south), {@code u} along from its middle and {@code depth} in from it. */
    final int[] face(int face, int u, int depth) {
        return switch (face) {
            case 0 -> new int[]{depth, u};
            case 1 -> new int[]{w - 1 - depth, u};
            case 2 -> new int[]{w / 2 + u, z0 + depth};
            default -> new int[]{w / 2 + u, z1 - depth};
        };
    }

    /** The way into the building from a face. */
    static String inward(int face) {
        return new String[]{"east", "west", "south", "north"}[face];
    }

    static String outward(int face) {
        return new String[]{"west", "east", "north", "south"}[face];
    }

    /** Along a face: the way {@code u} grows or shrinks. */
    static String sideways(int face, int u) {
        return face < 2 ? u > 0 ? "south" : "north" : u > 0 ? "east" : "west";
    }

    final void faceStone(int face, int u, int y, int depth, boolean trim) {
        int[] q = face(face, u, depth);
        stone(q[0], y, q[1], trim);
    }

    final void faceClear(int face, int u, int y, int depth) {
        int[] q = face(face, u, depth);
        m.clear(q[0], y, q[1]);
    }

    final void faceStairs(int face, int u, int y, int depth, String facing, boolean top) {
        int[] q = face(face, u, depth);
        trimStairs(q[0], y, q[1], facing, top);
    }

    final List<int[]> roomCells() {
        List<int[]> out = new ArrayList<>();
        for (int x = 0; x < w; x++) for (int z = z0; z <= z1; z++) if (room(x, z)) out.add(new int[]{x, z});
        return out;
    }

    /** A pointed doorway stood forward of the wall under a coped gable, three wide through the wall. */
    final void portal(int wall) {
        for (int z = -3; z <= 3; z++) for (int y = 0; y <= 7 - Math.abs(z); y++) for (int x = -2; x < 0; x++) {
            boolean coping = y == 7 - Math.abs(z);
            if (!coping) stone(x, y, z, Math.abs(z) >= 2 || y >= 4);
            else if (z == 0) trimSlab(x, y, z, false);
            else trimStairs(x, y, z, z < 0 ? "south" : "north", false);
        }
        for (int x = -2; x < wall; x++) {
            // The outer order is a block wider and higher than the door itself.
            int half = x == -2 ? 2 : 1, spring = x == -2 ? 3 : 2;
            for (int z = -half; z <= half; z++) {
                for (int y = 0; y < spring; y++) m.clear(x, y, z);
                for (int y = spring; y <= spring + half; y++) {
                    int in = half - Math.abs(z), up = y - spring;
                    if (up < in) m.clear(x, y, z);
                    else if (up == in && z != 0) trimStairs(x, y, z, z < 0 ? "north" : "south", true);
                    else if (x >= 0) stone(x, y, z, true);
                }
            }
            if (x == -2) m.clear(x, spring + 1, 0);
            for (int z = -half - 1; z <= half + 1; z++) m.set(x, -1, z, style.trim.block(p.seed(), x, -1, z, 0));
        }
        for (int x = 0; x < wall; x++) for (int z : new int[]{-2, 2}) for (int y = 0; y <= 2; y++) stone(x, y, z, true);
    }

    /** A continuous ladder with holes through each floor and the deck. */
    final void climb() {
        int[] l = ladder();
        int top = floors.getLast();
        for (int y = 0; y < top; y++) {
            stone(l[0] + l[2], y, l[1] + l[3], false);
            m.set(l[0], y, l[1], "minecraft:ladder", "facing", Mason.dir(-l[2], -l[3]));
            kept.add(TowerRoom.voxel(l[0], y, l[1]));
        }
        for (int y = top; y < top + 2; y++) {
            m.clear(l[0], y, l[1]);
            kept.add(TowerRoom.voxel(l[0], y, l[1]));
        }
    }

    /** The ladder's foot and the cells about it, for {@link TowerRoom}'s ways. */
    final void ladderWays(List<int[]> ways) {
        if (!p.get(Params.ACCESS).ladder()) return;
        int[] l = ladder();
        ways.add(new int[]{l[0], l[1]});
        for (int a = -1; a <= 1; a++) for (int b = -1; b <= 1; b++) ways.add(new int[]{l[0] - l[2] + a, l[1] - l[3] + b});
    }

    /** What each storey is for: the guard by the door, the watch at the top, and no two alike between until all are used. */
    final TowerRoom.Use use(int storey, TowerRoom.Use... between) {
        if (storey == 0) return TowerRoom.Use.GUARD;
        if (storey == floors.size() - 2) return TowerRoom.Use.WATCH;
        int shift = (int) (Hash.hash(p.seed(), "tower-uses", w) * between.length);
        return between[(storey - 1 + shift) % between.length];
    }

    /** The beacon, in the middle of the deck, with a step all round it. Four blocks of it where the middle falls between cells and there is room. */
    final void brazier() {
        for (int x = (int) Math.floor(cx); x <= (w < 13 ? Math.floor(cx) : Math.ceil(cx)); x++) for (int z = (int) Math.floor(cz); z <= (w < 13 ? Math.floor(cz) : Math.ceil(cz)); z++) {
            if (kept.contains(TowerRoom.voxel(x, h, z)) || m.air(x, h - 1, z)) continue;
            stone(x, h, z, true);
            m.set(x, h + 1, z, "minecraft:campfire", "lit", "true", "signal_fire", "true", "facing", "west");
            for (int[] q : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                int a = x + q[0], b = z + q[1];
                if (!m.air(a, h, b) || m.air(a, h - 1, b) || kept.contains(TowerRoom.voxel(a, h, b))) continue;
                trimStairs(a, h, b, Mason.dir(-q[0], -q[1]), false);
            }
        }
    }
}
