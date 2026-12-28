package io.github.tjhgibbs.capella.core.compose;

import io.github.tjhgibbs.capella.core.util.Json;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** A named set of pieces and the links between them. The whole of what is saved; everything else is worked out from it. */
public final class Project {
    public String id = "";
    public String name = "";
    /** The level it is in, e.g. {@code minecraft:overworld}. */
    public String level = "";
    public int nextId = 1;
    public final List<Piece> pieces = new ArrayList<>();
    public final List<Link> links = new ArrayList<>();

    public Piece piece(int id) {
        for (Piece p : pieces) if (p.id == id) return p;
        return null;
    }

    public Link link(int id) {
        for (Link k : links) if (k.id == id) return k;
        return null;
    }

    public Piece add(Piece p) {
        p.id = nextId++;
        pieces.add(p);
        return p;
    }

    public Link add(Link k) {
        k.id = nextId++;
        links.add(k);
        return k;
    }

    /** Puts {@code p} in place of the piece with its id. */
    public boolean replace(Piece p) {
        for (int i = 0; i < pieces.size(); i++) if (pieces.get(i).id == p.id) {
            pieces.set(i, p);
            return true;
        }
        return false;
    }

    public boolean replace(Link k) {
        for (int i = 0; i < links.size(); i++) if (links.get(i).id == k.id) {
            links.set(i, k);
            return true;
        }
        return false;
    }

    /** Removes a piece and every link that ends on it, or one link. */
    public boolean remove(int id) {
        boolean piece = pieces.removeIf(p -> p.id == id);
        if (piece) links.removeIf(k -> k.a.piece == id || k.b.piece == id);
        return piece | links.removeIf(k -> k.id == id);
    }

    public Project copy() {
        return fromJson(toJson());
    }

    public String toJson() {
        StringBuilder ps = new StringBuilder("["), ks = new StringBuilder("[");
        for (Piece p : pieces) ps.append(ps.length() > 1 ? "," : "").append(p.toJson());
        for (Link k : links) ks.append(ks.length() > 1 ? "," : "").append(k.toJson());
        return new JsonOut().put("format", 1).put("id", id).put("name", name).put("level", level).put("nextId", nextId)
                .raw("pieces", ps.append(']').toString()).raw("links", ks.append(']').toString()).toString();
    }

    public static Project fromJson(String json) {
        return read(Json.object(Json.parse(json)));
    }

    public static Project read(Map<String, Object> o) {
        Project out = new Project();
        out.id = JsonOut.string(o, "id", "");
        out.name = JsonOut.string(o, "name", "");
        out.level = JsonOut.string(o, "level", "");
        out.nextId = JsonOut.integer(o, "nextId", 1);
        if (o.get("pieces") instanceof List<?> l) for (Object p : l) out.pieces.add(Piece.read(Json.object(p)));
        if (o.get("links") instanceof List<?> l) for (Object k : l) out.links.add(Link.read(Json.object(k)));
        return out;
    }
}
