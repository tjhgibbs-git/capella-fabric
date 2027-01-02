package io.github.tjhgibbs.capella.core.small;

/**
 * What gives the outside of a house its depth: a plinth to stand on, dressed corners and lintels, oriels, corbelled chimney
 * heads and a turret on the ridge. All of it stands outside the walls and takes nothing from the rooms.
 */
final class HouseTrim {
    private final Houses h;
    private final Mason m;
    /** Dressed stone and its stairs, and the stuff small roofs are laid in. */
    private final String dressed, step, tile;

    HouseTrim(Houses h, String dressed, String step, String tile) {
        this.h = h;
        this.m = h.m;
        this.dressed = dressed;
        this.step = step;
        this.tile = tile;
    }

    /** A sloped footing round the outer walls of a room, wherever there is open ground beside them. Not across a door. */
    void plinth(int x0, int x1, int z0, int z1) {
        plinth(x0, x1, z0, z1, (x, z) -> true);
    }

    /** The same on some sides only, as a yard is kept clear. */
    void plinth(int x0, int x1, int z0, int z1, java.util.function.BiPredicate<Integer, Integer> here) {
        for (int x = x0 - 1; x <= x1 + 1; x++) for (int z = z0 - 1; z <= z1 + 1; z++) {
            boolean end = x < x0 || x > x1, side = z < z0 || z > z1;
            // The sill of a low window gives way to it.
            boolean open = m.air(x, 0, z) || m.get(x, 0, z).name.endsWith("_trapdoor");
            if (!end && !side || !open || h.inRoom(x, 0, z) || !here.test(x, z)) continue;
            int wx = Math.max(x0, Math.min(x1, x)), wz = Math.max(z0, Math.min(z1, z));
            if (!(end && side) && (m.air(wx, 0, wz) || m.get(wx, 0, wz).name.contains("door"))) continue;
            m.stairs(x, 0, z, step, end ? Mason.dir(wx - x, 0) : Mason.dir(0, wz - z), false);
        }
    }

    /** Dressed stone up the corners of a room, where they are not inside another. */
    void quoins(int x0, int x1, int z0, int z1, int y0, int y1) {
        for (int x : new int[]{x0, x1}) for (int z : new int[]{z0, z1}) h.box(x, x, y0, y1, z, z, dressed);
    }

    /** Relays one course of the outer walls of a room, lengthwise if it is timber, but leaves openings open. */
    void course(int x0, int x1, int z0, int z1, int y, String block) {
        for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) {
            boolean end = x == x0 || x == x1;
            if (!end && z != z0 && z != z1 || m.air(x, y, z)) continue;
            if (block.contains("_log")) m.set(x, y, z, block, "axis", end ? "z" : "x");
            else m.set(x, y, z, block);
        }
    }

    /** A lintel over a window of this width. */
    void lintel(int x, int y, int z, String face, int width) {
        boolean along = Houses.dz(face) != 0;
        for (int i = -1; i <= width; i++) {
            int lx = along ? x + i : x, lz = along ? z : z + i;
            if (!m.air(lx, y, lz)) m.set(lx, y, lz, dressed);
        }
    }

    /**
     * An oriel one deep and five wide against a wall facing {@code face}: three lights between posts on an apron, under a small
     * pent roof. (x, z) is the middle of the wall, {@code y} the standing level inside. The wall is opened behind the glass.
     * It is carried on brackets, or by a bay below it.
     */
    void oriel(int x, int y, int z, String face, String post, String apron, boolean brackets) {
        int ox = Houses.dx(face), oz = Houses.dz(face), ax = Math.abs(oz), az = Math.abs(ox);
        String in = Houses.opposite(face);
        for (int a = -2; a <= 2; a++) {
            int wx = x + ax * a, wz = z + az * a, px = wx + ox, pz = wz + oz;
            boolean end = Math.abs(a) == 2;
            for (int k = -1; k <= 3; k++) {
                boolean rail = k == -1 || k == 3, glass = k == 1 || k == 2;
                if (rail) m.set(px, y + k, pz, post, post.contains("_log") ? new String[]{"axis", ax == 1 ? "x" : "z"} : new String[0]);
                else if (end) m.set(px, y + k, pz, post);
                else m.set(px, y + k, pz, glass ? "glass_pane" : apron);
                if (glass && !end) m.clear(wx, y + k, wz);
            }
            m.stairs(px, y + 4, pz, tile + "_stairs", in, false);
            if (brackets && a % 2 == 0) m.stairs(px, y - 2, pz, post.contains("_log") ? "dark_oak_stairs" : step, in, true);
        }
    }

    /** A bay on the ground five wide, standing out to {@code deep} blocks from the wall, its glass in front and at the sides. */
    void bay(int x, int z, String face, int deep, int top) {
        int ox = Houses.dx(face), oz = Houses.dz(face), ax = Math.abs(oz), az = Math.abs(ox);
        for (int a = -2; a <= 2; a++) for (int d = 0; d <= deep; d++) {
            int px = x + ax * a + ox * d, pz = z + az * a + oz * d;
            boolean end = Math.abs(a) == 2, front = d == deep, glass = d > 0 && (front != end);
            m.set(px, -1, pz, dressed);
            m.set(px, 0, pz, d > 0 && !front && !end ? Houses.FLOOR : dressed);
            for (int k = 1; k <= top; k++) {
                if (k == top && (front || end)) m.set(px, k, pz, dressed);
                else if (k == top) m.set(px, k, pz, Houses.FLOOR);
                else if (!front && !end) m.clear(px, k, pz);
                else m.set(px, k, pz, glass ? "glass_pane" : dressed);
            }
        }
    }

    /** An open turret three square astride the ridge, with a bell in it. {@code base} is the height of the ridge. */
    void turret(Houses.Roof r, int x, int z, String post) {
        int base = r.top(x, z) + 1;
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
            for (int y = r.top(x + dx, z + dz); y <= base; y++) m.set(x + dx, y, z + dz, "dark_oak_planks");
            if (dx != 0 && dz != 0) h.box(x + dx, x + dx, base + 1, base + 2, z + dz, z + dz, post);
            else if (dx != 0 || dz != 0) m.set(x + dx, base + 1, z + dz, "dark_oak_trapdoor", "facing", Mason.dir(dx, dz), "half", "bottom", "open", "true");
            m.set(x + dx, base + 3, z + dz, "dark_oak_planks");
        }
        m.set(x, base + 2, z, "bell", "attachment", "ceiling", "facing", "north");
        for (int ring = 2; ring >= 1; ring--) for (int dx = -ring; dx <= ring; dx++) for (int dz = -ring; dz <= ring; dz++) {
            if (Math.max(Math.abs(dx), Math.abs(dz)) != ring) continue;
            String in = Math.abs(dx) == ring ? Mason.dir(-dx / ring, 0) : Mason.dir(0, -dz / ring);
            m.stairs(x + dx, base + 5 - ring, z + dz, tile + "_stairs", in, false);
        }
        m.set(x, base + 4, z, "dark_oak_planks");
        m.set(x, base + 5, z, tile + "_wall");
        m.set(x, base + 6, z, "lightning_rod", "facing", "up");
    }
}
