package io.github.tjhgibbs.capella.core.compose;

import io.github.tjhgibbs.capella.core.params.Params.Floodlights;
import io.github.tjhgibbs.capella.core.params.Params.Roofing;
import io.github.tjhgibbs.capella.core.params.Params.Stone;
import io.github.tjhgibbs.capella.core.util.Json;

import java.util.Map;

/**
 * Something that runs between two places and works itself out from them: length, direction, slope and how deep
 * its piers go. An end is a {@link Socket} on a piece, or a point on open ground.
 */
public final class Link {
    public enum Kind {
        /** Pointed arches on piers that reach the ground. */
        ARCADE,
        /** The arcade with a roofed, open-sided passage on top. */
        GALLERY,
        /** One arch, no piers, however deep the drop. */
        FLYING,
        /** Timber deck on braced posts. */
        TRESTLE,
        /** A sagging plank bridge. */
        ROPE,
        /** A curtain wall with a wall-walk, following the land between its ends. */
        WALL,
        /** A straight flight. */
        STEPS,
        /** A paved and lit way over the ground, keeping to the land between its ends. */
        PATH;

        /** Steepest rise per block of run. */
        public double maxSlope() {
            return switch (this) {
                case STEPS -> 1.0;
                case ROPE -> 0.35;
                default -> 0.5;
            };
        }

        public int minLength() {
            return this == STEPS || this == WALL || this == PATH ? 2 : 4;
        }

        public int maxLength() {
            return switch (this) {
                case FLYING -> 96;
                case ROPE -> 80;
                case STEPS -> 128;
                default -> 240;
            };
        }

        public boolean timber() {
            return this == TRESTLE || this == ROPE;
        }

        public int defaultWidth() {
            return switch (this) {
                case GALLERY -> 7;
                case ROPE -> 3;
                default -> 5;
            };
        }
    }

    public static final class End {
        /** Piece id, or 0 for open ground. */
        public int piece;
        /** A {@link Socket#id}; the nearest match is used if the building has changed since. */
        public String socket = "";
        /** Open ground: the block stood on is one below {@code y}. */
        public int x, y, z;

        public static End socket(int piece, String socket) {
            End e = new End();
            e.piece = piece;
            e.socket = socket;
            return e;
        }

        public static End ground(int x, int y, int z) {
            End e = new End();
            e.x = x;
            e.y = y;
            e.z = z;
            return e;
        }

        private String toJson() {
            return new JsonOut().put("piece", piece).put("socket", socket).put("x", x).put("y", y).put("z", z).toString();
        }

        private static End read(Map<String, Object> o) {
            End e = new End();
            if (o == null) return e;
            e.piece = JsonOut.integer(o, "piece", 0);
            e.socket = JsonOut.string(o, "socket", "");
            e.x = JsonOut.integer(o, "x", 0);
            e.y = JsonOut.integer(o, "y", 0);
            e.z = JsonOut.integer(o, "z", 0);
            return e;
        }
    }

    public int id;
    public Kind kind = Kind.ARCADE;
    public End a = new End(), b = new End();
    public int width = 5;
    /** Walls: blocks from the land to the walk. */
    public int height = 10;
    public Stone stone = Stone.LIMESTONE;
    public boolean crenellated;
    public Roofing roofing = Roofing.MATCH;
    public Floodlights lights = Floodlights.NONE;
    public long seed = 1;

    public Link copy() {
        return fromJson(toJson());
    }

    public String toJson() {
        return new JsonOut().put("id", id).put("kind", kind.name()).raw("a", a.toJson()).raw("b", b.toJson())
                .put("width", width).put("height", height).put("stone", stone.name()).put("crenellated", crenellated)
                .put("roofing", roofing.name()).put("lights", lights.name())
                .put("seed", seed).toString();
    }

    public static Link fromJson(String json) {
        return read(Json.object(Json.parse(json)));
    }

    static Link read(Map<String, Object> o) {
        Link k = new Link();
        k.id = JsonOut.integer(o, "id", 0);
        k.kind = JsonOut.choice(o, "kind", Kind.class, Kind.ARCADE);
        k.a = End.read(Json.object(o.get("a")));
        k.b = End.read(Json.object(o.get("b")));
        k.width = Math.clamp(JsonOut.integer(o, "width", 5), 3, 13) | 1;
        k.height = Math.clamp(JsonOut.integer(o, "height", 10), 4, 40);
        k.stone = JsonOut.choice(o, "stone", Stone.class, Stone.LIMESTONE);
        k.crenellated = JsonOut.bool(o, "crenellated", false);
        k.roofing = JsonOut.choice(o, "roofing", Roofing.class, Roofing.MATCH);
        k.lights = JsonOut.choice(o, "lights", Floodlights.class, Floodlights.NONE);
        k.seed = JsonOut.integer(o, "seed", 1);
        return k;
    }
}
