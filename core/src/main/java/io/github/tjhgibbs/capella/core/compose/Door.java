package io.github.tjhgibbs.capella.core.compose;

import java.util.Map;

/**
 * One change to the doors of a {@link Piece}: a doorway of the building's own walled up, or moved, or a new one.
 * Places are kept as the building is drawn, not as it stands, so they turn and move with it.
 */
public final class Door {
    /** What a new doorway looks like. */
    public enum Kind {
        /** One door leaf. */
        SINGLE(1, 2),
        /** A pair of leaves under a pointed head. */
        DOUBLE(2, 3),
        /** An open pointed arch, three wide. */
        ARCH(3, 4),
        /** An open arch five wide, stepping in to three where the wall is thick enough. */
        GREAT(5, 6);

        public final int width, height;

        Kind(int width, int height) {
            this.width = width;
            this.height = height;
        }

        public boolean leaves() {
            return this == SINGLE || this == DOUBLE;
        }

        /** The kind nearest to a doorway the building came with. */
        static Kind like(int width, boolean leaf) {
            return width >= 5 ? GREAT : leaf ? width == 1 ? SINGLE : DOUBLE : width <= 1 ? SINGLE : ARCH;
        }
    }

    /**
     * The middle of a doorway on the outer face of its wall, relative to the placement point and before any turn.
     *
     * @param y  feet level, relative to the floor there
     * @param dx which way it looks out, with {@code dz}
     */
    public record Spot(int x, int y, int z, int dx, int dz) {
        public Spot turned(int turns) {
            Spot s = this;
            for (int t = Math.floorMod(turns, 4); t > 0; t--) s = new Spot(-s.z, s.y, s.x, -s.dz, s.dx);
            return s;
        }

        String toJson() {
            return "[" + x + "," + y + "," + z + "," + dx + "," + dz + "]";
        }

        static Spot read(Object o) {
            if (!(o instanceof java.util.List<?> l) || l.size() != 5) return null;
            int[] n = new int[5];
            for (int i = 0; i < 5; i++) {
                if (!(l.get(i) instanceof Number v)) return null;
                n[i] = Math.clamp(v.intValue(), i < 3 ? -1024 : -1, i < 3 ? 1024 : 1);
            }
            return Math.abs(n[3]) + Math.abs(n[4]) != 1 ? null : new Spot(n[0], n[1], n[2], n[3], n[4]);
        }
    }

    public int id;
    /** The building's own doorway this is about, which is walled up; null for an extra one. */
    public Spot was;
    /** Where there is a doorway now; null if there is none any more. */
    public Spot at;
    /** Null for one of the building's own that keeps the look it was built with. */
    public Kind kind = Kind.SINGLE;
    /** With a balcony in front of it, wherever there is a drop there. */
    public boolean balcony;

    public Door copy() {
        Door d = new Door();
        d.id = id;
        d.was = was;
        d.at = at;
        d.kind = kind;
        d.balcony = balcony;
        return d;
    }

    /** Whether this is one of the building's own, left just where and as it was built. */
    public boolean asBuilt() {
        return kind == null && was != null && was.equals(at);
    }

    public String toJson() {
        JsonOut o = new JsonOut().put("id", id);
        if (kind != null) o.put("kind", kind.name());
        if (balcony) o.put("balcony", true);
        if (was != null) o.raw("was", was.toJson());
        if (at != null) o.raw("at", at.toJson());
        return o.toString();
    }

    /** Null if it says nothing. */
    static Door read(Map<String, Object> o) {
        Door d = new Door();
        d.id = JsonOut.integer(o, "id", 0);
        d.balcony = JsonOut.bool(o, "balcony", false);
        d.was = Spot.read(o.get("was"));
        d.at = Spot.read(o.get("at"));
        d.kind = o.containsKey("kind") || d.was == null ? JsonOut.choice(o, "kind", Kind.class, Kind.SINGLE) : null;
        return d.was == null && d.at == null || d.id <= 0 || d.id > Piece.MAX_ID ? null : d;
    }
}
