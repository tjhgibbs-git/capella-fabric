package io.github.tjhgibbs.capella.core.compose;

import java.util.Map;

/**
 * A place on a building something can connect to, in world space: the middle of an opening (or of wall that can
 * be opened) on the outer face, the level you walk at, and which way it looks out.
 *
 * @param x     centre of the opening on the face, in block coordinates (a block's own coordinate, not its edge)
 * @param y     feet level
 * @param dx    outward direction, one of the four horizontals
 * @param width clear width available
 * @param depth blocks of wall or parapet to cut to reach the floor behind; 0 for an open edge
 */
public record Socket(String id, Kind kind, int x, int y, int z, int dx, int dz, int width, int depth) {
    public enum Kind {
        /** An existing doorway. */
        DOOR,
        /** A floor behind a wall. */
        FLOOR,
        /** A deck or wall-walk under the open sky. */
        DECK
    }

    Socket at(int ox, int oy, int oz) {
        return new Socket(id, kind, x + ox, y + oy, z + oz, dx, dz, width, depth);
    }

    public String toJson() {
        return new JsonOut().put("id", id).put("kind", kind.name()).put("x", x).put("y", y).put("z", z)
                .put("dx", dx).put("dz", dz).put("width", width).put("depth", depth).toString();
    }

    public static Socket read(Map<String, Object> o) {
        return new Socket(JsonOut.string(o, "id", ""), JsonOut.choice(o, "kind", Kind.class, Kind.FLOOR),
                JsonOut.integer(o, "x", 0), JsonOut.integer(o, "y", 0), JsonOut.integer(o, "z", 0),
                JsonOut.integer(o, "dx", 0), JsonOut.integer(o, "dz", 0), JsonOut.integer(o, "width", 3), JsonOut.integer(o, "depth", 0));
    }
}
