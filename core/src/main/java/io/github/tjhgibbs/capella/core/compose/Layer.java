package io.github.tjhgibbs.capella.core.compose;

/**
 * Who wins where two parts of a project want the same block, lowest first. Read as rules:
 * fill beats digging; masonry beats fill; a link's body yields to any building it runs into; a taller kind of
 * building keeps its rooms clear of a lower kind's walls (a tower swallows the end of a curtain wall); and a
 * doorway cut for a link beats everything.
 */
final class Layer {
    static final int CUT = 10;
    static final int FILL = 20;
    /** What stands on a yard's edge: gives way where a neighbour's wall is already there. */
    static final int PARAPET = 24;
    static final int MASONRY = 25;
    static final int LINK_AIR = 28;
    static final int LINK = 30;
    static final int STEPS_AIR = 34;
    static final int STEPS = 35;
    static final int DOORWAY = 100;
    static final int DOORSTEP = 101;

    private Layer() {
    }

    /** A piece's rooms. {@code rank}: 0 walls, 1 buildings, 2 towers. */
    static int room(int rank) {
        return 45 + rank * 10;
    }

    /** A piece's own blocks. Its rank's rooms lose to them, a higher rank's rooms do not. */
    static int body(int rank) {
        return 50 + rank * 10;
    }
}
