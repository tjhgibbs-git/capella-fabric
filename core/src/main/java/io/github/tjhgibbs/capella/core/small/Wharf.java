package io.github.tjhgibbs.capella.core.small;

import io.github.tjhgibbs.capella.core.hash.Hash;
import io.github.tjhgibbs.capella.core.params.BuildingParams;
import io.github.tjhgibbs.capella.core.params.Params;

import java.util.HashSet;
import java.util.Set;

/**
 * What a timber jetty and a stone quay have in common: a deck that is a set of cells, on which things claim their
 * ground so that two never stand in one place, and which is walked at y = {@link #q}.
 */
abstract class Wharf {
    final BuildingParams p;
    final Mason m;
    final Style s;
    final double seed;
    /** Width, depth below the water and standing level of the deck; the landward end is at x = 0. */
    final int w, d, q, z0, z1;
    final boolean furnish, sheds, crane;
    final Params.DockHead head;
    final String bark;
    /** The wall stone and the setts without their odd blocks, which read as patches on faces and decks as broad as these. */
    final Style.Mix wall, setts;
    final Wares wares;
    private final Set<Long> deck = new HashSet<>(), taken = new HashSet<>();

    Wharf(BuildingParams clamped) {
        p = clamped;
        seed = p.seed();
        m = new Mason(seed);
        s = Style.of(p.get(Params.STONE));
        w = p.integer(Params.WIDTH);
        d = p.integer(Params.HEIGHT);
        q = p.integer(Params.QUAY_HEIGHT);
        z0 = -w / 2;
        z1 = z0 + w - 1;
        furnish = p.bool(Params.FURNISHINGS);
        sheds = p.bool(Params.DOCK_SHEDS);
        crane = p.bool(Params.CRANE);
        head = p.get(Params.DOCK_HEAD);
        bark = HarbourKit.bark(s);
        wall = s.wall.without("stone", "andesite", "mossy_stone_bricks", "mud_bricks", "chiseled_sandstone", "diorite", "packed_ice_bricks", "cobbled_deepslate");
        setts = s.plinth.without("cobblestone");
        wares = new Wares(this);
    }

    record Rect(int x0, int x1, int z0, int z1) {
        boolean has(int x, int z) {
            return x >= x0 && x <= x1 && z >= z0 && z <= z1;
        }
    }

    private static long key(int x, int z) {
        return (long) (x + 4096) << 20 | z + 4096;
    }

    final void lay(Rect r) {
        for (int x = r.x0; x <= r.x1; x++) for (int z = r.z0; z <= r.z1; z++) deck.add(key(x, z));
    }

    final boolean deck(int x, int z) {
        return deck.contains(key(x, z));
    }

    /** Whether nothing yet stands on any of these cells and all of them are deck. */
    final boolean free(int xa, int xb, int za, int zb) {
        for (int x = xa; x <= xb; x++) for (int z = za; z <= zb; z++) if (!deck(x, z) || taken(x, z)) return false;
        return true;
    }

    final boolean taken(int x, int z) {
        return taken.contains(key(x, z));
    }

    final void take(int xa, int xb, int za, int zb) {
        for (int x = xa; x <= xb; x++) for (int z = za; z <= zb; z++) taken.add(key(x, z));
    }

    final double chance(String key, int x, int z) {
        return Hash.hash(seed, key, x, 0, z);
    }

    final void log(int x, int y, int z, String axis) {
        // Squared on all sides: a stripped log would show sawn ends at every corner.
        m.set(x, y, z, s.timberLog.replace("_log", "_wood"), "axis", axis);
    }

    /** A timber with the bark on, dark against the planks: edge beams and rails. */
    final void dark(int x, int y, int z, String axis) {
        m.set(x, y, z, bark.replace("_log", "_wood"), "axis", axis);
    }

    final void pile(int x, int from, int to, int z) {
        for (int y = from; y <= to; y++) m.set(x, y, z, bark, "axis", "y");
    }

    /** Masonry, darker towards the water that wets it. */
    final void stone(int x, int y, int z) {
        m.set(x, y, z, (y < 1 ? setts : wall).block(seed, x, y, z, 0));
    }

    final void trim(int x, int y, int z) {
        m.set(x, y, z, s.trim.block(seed, x, y, z, 0));
    }

    final void trimStairs(int x, int y, int z, String facing, boolean top) {
        m.stairs(x, y, z, s.trim.stairs(seed, x, y, z, 0), facing, top);
    }

    final void trimSlab(int x, int y, int z, boolean top) {
        m.slab(x, y, z, s.trim.slab(seed, x, y, z, 0), top);
    }
}
