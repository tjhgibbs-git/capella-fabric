package io.github.tjhgibbs.capella.core.small;

import io.github.tjhgibbs.capella.core.params.Params;

/**
 * What a ship is built of. The planking is one wood, relieved by strakes of its own stripped log; the wales, posts and
 * keel are a second, set well apart from it so that the lines of the hull can be read from a distance; the decks are
 * lighter than either, as scrubbed decks are.
 */
final class ShipTimbers {
    /** Planking wood, structure, decks, trim, the boarding of the castles, and carving. */
    private final String hull, frame, deck, trim, boards, accent;
    /** Below the water, where she is payed with tar. */
    final String bottom;
    /** Masts and yards. */
    final String spar;

    private ShipTimbers(String hull, String frame, String deck, String trim, String boards, String accent, String bottom, String spar) {
        this.hull = hull;
        this.frame = frame;
        this.deck = deck;
        this.trim = trim;
        this.boards = boards;
        this.accent = accent;
        this.bottom = mc(bottom);
        this.spar = mc(spar);
    }

    static ShipTimbers of(Params.ShipTimber t) {
        return switch (t) {
            case OAK -> new ShipTimbers("oak", "dark_oak", "birch", "spruce", "oak", "birch", "spruce_planks", "stripped_spruce_log");
            case SPRUCE -> new ShipTimbers("spruce", "dark_oak", "oak", "oak", "spruce", "birch", "dark_oak_planks", "stripped_oak_log");
            // Black as pitch needs the relief the other way about: paler rails on dark sides, and painted castles.
            case DARK_OAK -> new ShipTimbers("dark_oak", "spruce", "oak", "spruce", "mangrove", "birch", "dark_oak_log", "stripped_spruce_log");
            case PALE_OAK -> new ShipTimbers("pale_oak", "dark_oak", "birch", "spruce", "pale_oak", "mangrove", "spruce_planks", "stripped_spruce_log");
        };
    }

    private static String mc(String id) {
        return "minecraft:" + id;
    }

    String planks() {
        return mc(hull + "_planks");
    }

    String strake() {
        return mc("stripped_" + hull + "_log");
    }

    String boards() {
        return mc(boards + "_planks");
    }

    String hullStairs() {
        return mc(hull + "_stairs");
    }

    String hullSlab() {
        return mc(hull + "_slab");
    }

    String wale() {
        return mc("stripped_" + frame + "_log");
    }

    String framePlanks() {
        return mc(frame + "_planks");
    }

    String frameStairs() {
        return mc(frame + "_stairs");
    }

    String frameSlab() {
        return mc(frame + "_slab");
    }

    String frameFence() {
        return mc(frame + "_fence");
    }

    String deck() {
        return mc(deck + "_planks");
    }

    String deckStairs() {
        return mc(deck + "_stairs");
    }

    String deckSlab() {
        return mc(deck + "_slab");
    }

    String trimPlanks() {
        return mc(trim + "_planks");
    }

    String trimStairs() {
        return mc(trim + "_stairs");
    }

    String trimSlab() {
        return mc(trim + "_slab");
    }

    String trimFence() {
        return mc(trim + "_fence");
    }

    String accentPlanks() {
        return mc(accent + "_planks");
    }

    String accentStairs() {
        return mc(accent + "_stairs");
    }

    String accentSlab() {
        return mc(accent + "_slab");
    }

    String accentFence() {
        return mc(accent + "_fence");
    }

    String trapdoor() {
        return mc(frame + "_trapdoor");
    }

    String door() {
        return mc(trim + "_door");
    }
}
