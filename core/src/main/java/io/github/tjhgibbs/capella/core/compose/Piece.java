package io.github.tjhgibbs.capella.core.compose;

import io.github.tjhgibbs.capella.core.params.BuildingParams;
import io.github.tjhgibbs.capella.core.params.Params;

import java.util.Map;

/**
 * One building in a project: which building, where it stands, and how it meets the ground. {@link #params} is a
 * {@link BuildingParams} encoding, so a piece is exactly what the generator screen makes. Treated as a value:
 * {@link #copy} before changing one that is already in a project.
 */
public final class Piece {
    public enum Fit {
        /** Leave the land alone: today's stand-alone placement. */
        FLOAT,
        /** Level a yard round the building: cut above it, fill and hold it up below. */
        TERRACE,
        /** Carry the walls down to the land; dig only where the hill is in the way. */
        FOUNDATION,
        /** Step along the slope. Walls, and buildings laid out as a grid of crossings. */
        DRAPE
    }

    /** How a terrace ends. */
    public enum Edge {
        /** An earth bank where the drop is small, a retaining wall where it is not. */
        AUTO, BANK, WALL
    }

    /** The face of masonry left showing below the floor. */
    public enum Base {
        PLAIN, BUTTRESSED, ARCADED
    }

    public int id;
    /** The player's own name for it, or empty for the preset's. */
    public String name = "";
    public String preset = "";
    public String params = "";
    public int x, y, z;
    /** Quarter turns clockwise, as {@code BuildingGenerator.generate} takes them. */
    public int turns;
    /** Follow the ground when moved; {@link #lift} is then added to the level found. */
    public boolean autoY = true;
    public int lift;
    public Fit fit = Fit.TERRACE;
    public int margin = 3;
    public Edge edge = Edge.AUTO;
    public Base base = Base.ARCADED;
    /** Steps from ground doors down (or up) to the land. */
    public boolean steps = true;
    /** Finished with: refuses edits until unlocked, so work done on it by hand is safe. */
    public boolean locked;

    public Piece copy() {
        return fromJson(toJson());
    }

    public BuildingParams building() {
        return BuildingParams.decode(params);
    }

    public Params.BuildingType type() {
        return building().get(Params.TYPE);
    }

    /** Whether {@link Fit#DRAPE} means anything for a type. */
    public static boolean drapes(Params.BuildingType t) {
        return isWall(t) || t == Params.BuildingType.CROSSING_GRID;
    }

    static boolean isWall(Params.BuildingType t) {
        return t.group == Params.Group.WALLS;
    }

    /** 0 walls and bridges, 1 buildings, 2 towers: see {@link Layer}. */
    static int rank(Params.BuildingType t) {
        return switch (t.group) {
            case WALLS, BRIDGES, DOCKS -> 0;
            case TOWERS -> 2;
            default -> 1;
        };
    }

    /** A new piece with the ground settings that suit the kind of building. */
    public static Piece of(String preset, BuildingParams params) {
        Piece p = new Piece();
        p.preset = preset;
        p.params = params.encode();
        p.groundDefaults();
        return p;
    }

    public void groundDefaults() {
        Params.BuildingType t = type();
        switch (t.group) {
            case TOWERS -> {
                fit = Fit.FOUNDATION;
                base = Base.BUTTRESSED;
                margin = 1;
            }
            case WALLS -> {
                fit = Fit.DRAPE;
                base = Base.PLAIN;
                margin = 1;
            }
            case BRIDGES -> fit = Fit.FLOAT;
            // The level comes from the water they were put on, not from the sea bed under it.
            case DOCKS, SHIPS, DOCKYARDS -> {
                fit = Fit.FLOAT;
                autoY = false;
                steps = false;
                margin = 0;
            }
            case HOUSES -> {
                margin = 2;
                base = Base.PLAIN;
            }
            case CATHEDRALS, ABBEYS -> margin = 5;
            case PARTS -> {
                margin = 4;
                if (t == Params.BuildingType.CROSSING_GRID) {
                    fit = Fit.DRAPE;
                    base = Base.BUTTRESSED;
                }
            }
            default -> margin = 3;
        }
    }

    public String toJson() {
        return new JsonOut().put("id", id).put("name", name).put("preset", preset).put("params", params)
                .put("x", x).put("y", y).put("z", z).put("turns", turns).put("autoY", autoY).put("lift", lift)
                .put("fit", fit.name()).put("margin", margin).put("edge", edge.name()).put("base", base.name())
                .put("steps", steps).put("locked", locked).toString();
    }

    public static Piece fromJson(String json) {
        return read(io.github.tjhgibbs.capella.core.util.Json.object(io.github.tjhgibbs.capella.core.util.Json.parse(json)));
    }

    static Piece read(Map<String, Object> o) {
        Piece p = new Piece();
        p.id = JsonOut.integer(o, "id", 0);
        p.name = JsonOut.string(o, "name", "");
        p.preset = JsonOut.string(o, "preset", "");
        p.params = JsonOut.string(o, "params", "");
        p.x = JsonOut.integer(o, "x", 0);
        p.y = JsonOut.integer(o, "y", 0);
        p.z = JsonOut.integer(o, "z", 0);
        p.turns = Math.floorMod(JsonOut.integer(o, "turns", 0), 4);
        p.autoY = JsonOut.bool(o, "autoY", true);
        p.lift = Math.clamp(JsonOut.integer(o, "lift", 0), -64, 128);
        p.fit = JsonOut.choice(o, "fit", Fit.class, Fit.TERRACE);
        p.margin = Math.clamp(JsonOut.integer(o, "margin", 3), 0, 16);
        p.edge = JsonOut.choice(o, "edge", Edge.class, Edge.AUTO);
        p.base = JsonOut.choice(o, "base", Base.class, Base.ARCADED);
        p.steps = JsonOut.bool(o, "steps", true);
        p.locked = JsonOut.bool(o, "locked", false);
        return p;
    }
}
