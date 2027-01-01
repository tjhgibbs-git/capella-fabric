package io.github.tjhgibbs.capella.core.small;

import io.github.tjhgibbs.capella.core.hash.Hash;
import io.github.tjhgibbs.capella.core.params.BuildingParams;

import java.util.HashSet;
import java.util.Set;

/** What the builders of a square keep share: its plan, its stone, its faces and the cells that must stay clear to walk through. */
final class KeepKit {
    final BuildingParams p;
    final KeepPlan k;
    final Mason m;
    final Style s;
    final double seed;
    private final Set<Long> ways = new HashSet<>();

    KeepKit(BuildingParams p) {
        this.p = p;
        k = new KeepPlan(p);
        m = new Mason(p.seed());
        s = Style.of(p.get(io.github.tjhgibbs.capella.core.params.Params.STONE));
        seed = p.seed();
    }

    // ---- Stone ---------------------------------------------------------------------------------

    /** Large surfaces stay calm, with broad weathered patches, thicker toward the ground. */
    void stone(int x, int y, int z) {
        double weather = y <= 1 ? 0.5 : y <= 4 ? 0.3 : y <= 8 ? 0.12 : 0;
        m.set(x, y, z, Hash.noise3(seed, "castle-masonry", x, y, z, 5) < 0.36 + weather
                ? s.wall.block(seed, x, y, z, weather * 0.4) : s.wall.blocks().get(1));
    }

    void trim(int x, int y, int z) {
        m.set(x, y, z, s.trim.block(seed, x, y, z, 0));
    }

    void trimStair(int x, int y, int z, String facing, boolean top) {
        m.stairs(x, y, z, s.trim.stairs(seed, x, y, z, 0), facing, top);
    }

    void trimSlab(int x, int y, int z, boolean top) {
        m.slab(x, y, z, s.trim.slab(seed, x, y, z, 0), top);
    }

    /** A slender shaft. */
    void shaft(int x, int y, int z) {
        m.set(x, y, z, s.trim.hasWall() ? s.trim.wall(seed, x, y, z, 0) : s.wall.wall(seed, x, y, z, 0));
    }

    void log(int x, int y, int z, String axis) {
        m.set(x, y, z, s.timberLog, "axis", axis);
    }

    // ---- Faces ---------------------------------------------------------------------------------

    /** Faces are 0 front, 1 back, 2 north, 3 south; {@code u} runs 0 to w - 1 along them and {@code d} inward from the outer plane. */
    int[] at(int face, int u, int d) {
        return switch (face) {
            case 0 -> new int[]{d, k.z0 + u};
            case 1 -> new int[]{k.w - 1 - d, k.z0 + u};
            case 2 -> new int[]{u, k.z0 + d};
            default -> new int[]{u, k.z1 - d};
        };
    }

    /** The way a stair on a face points when its high side is toward the wall. */
    static String inward(int face) {
        return new String[]{"east", "west", "south", "north"}[face];
    }

    static String outward(int face) {
        return inward(face ^ 1);
    }

    /** Along a face, toward higher or lower {@code u}. */
    static String along(int face, int sign) {
        return face < 2 ? (sign > 0 ? "south" : "north") : sign > 0 ? "east" : "west";
    }

    void stone(int face, int u, int y, int d) {
        int[] q = at(face, u, d);
        stone(q[0], y, q[1]);
    }

    void trim(int face, int u, int y, int d) {
        int[] q = at(face, u, d);
        trim(q[0], y, q[1]);
    }

    void stair(int face, int u, int y, int d, String facing, boolean top) {
        int[] q = at(face, u, d);
        trimStair(q[0], y, q[1], facing, top);
    }

    void slab(int face, int u, int y, int d, boolean top) {
        int[] q = at(face, u, d);
        trimSlab(q[0], y, q[1], top);
    }

    void clear(int face, int u, int y, int d) {
        int[] q = at(face, u, d);
        m.clear(q[0], y, q[1]);
    }

    // ---- Turrets -------------------------------------------------------------------------------

    static boolean inOctagon(int dx, int dz, int r) {
        return Math.abs(dx) <= r && Math.abs(dz) <= r && Math.abs(dx) + Math.abs(dz) <= r * 2 - 1;
    }

    static boolean octagonEdge(int dx, int dz, int r) {
        return inOctagon(dx, dz, r) && (!inOctagon(dx + 1, dz, r) || !inOctagon(dx - 1, dz, r)
                || !inOctagon(dx, dz + 1, r) || !inOctagon(dx, dz - 1, r));
    }

    /** Stair facing from a ring cell back toward the centre of its ring. */
    static String towardCentre(int dx, int dz) {
        return Math.abs(dx) >= Math.abs(dz) ? (dx > 0 ? "west" : "east") : (dz > 0 ? "north" : "south");
    }

    // ---- Ways ----------------------------------------------------------------------------------

    private static long key(int x, int y, int z) {
        return ((long) (x + 512) << 40) | ((long) (y + 512) << 20) | (z + 512);
    }

    /** Opens a cell and keeps it so: nothing {@link #put} later stands in it. */
    void way(int x, int y, int z) {
        m.clear(x, y, z);
        keep(x, y, z);
    }

    void keep(int x, int y, int z) {
        ways.add(key(x, y, z));
    }

    boolean kept(int x, int y, int z) {
        return ways.contains(key(x, y, z));
    }

    /** Furniture: only where there is room for it, clear of every way through. */
    boolean put(int x, int y, int z, String name, String... props) {
        if (!m.air(x, y, z) || kept(x, y, z)) return false;
        if (indoors && (x < k.x0 || x > k.x1 || z < k.rz0 || z > k.rz1)) return false;
        m.set(x, y, z, name, props);
        return true;
    }

    /** Set while a room is furnished, so that nothing meant for it lands in a turret. */
    boolean indoors;

    /** The same, on something solid. */
    boolean stand(int x, int y, int z, String name, String... props) {
        return free(x, y, z) && put(x, y, z, name, props);
    }

    boolean free(int x, int y, int z) {
        return m.air(x, y, z) && !kept(x, y, z) && !m.air(x, y - 1, z) && !m.get(x, y - 1, z).name.endsWith("trapdoor");
    }

    /** A lamp hung {@code drop} blocks under whatever ceiling is over this cell, no higher than {@code limit}. */
    void lamp(int x, int floor, int z, int limit, int drop) {
        int c = floor + 2;
        while (c <= limit && m.air(x, c, z)) c++;
        if (c > limit || c - 1 - drop < floor + 2) return;
        var over = m.get(x, c, z);
        if (over.name.endsWith("trapdoor") || over.name.endsWith("_wall") || over.name.contains("lantern")) return;
        if (kept(x, c - 1 - drop, z)) return;
        for (int y = c - 1; y > c - 1 - drop; y--) m.set(x, y, z, "minecraft:iron_chain", "axis", "y");
        m.set(x, c - 1 - drop, z, "minecraft:lantern", "hanging", "true");
    }
}
