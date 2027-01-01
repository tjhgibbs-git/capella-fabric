package io.github.tjhgibbs.capella.core.ruin;

import io.github.tjhgibbs.capella.core.params.BuildingParams;
import io.github.tjhgibbs.capella.core.params.Params;
import io.github.tjhgibbs.capella.core.params.Params.Ruination;

import java.util.function.IntBinaryOperator;

/**
 * How one kind of building comes down at one state of decay. The passes are the same for every building; what differs is
 * how much each takes. Shares are 0 to 1, sizes are blocks. Start from {@link #base} and change what the building needs.
 */
public final class RuinProfile {
    /** Feet level of the ground floor. Nothing below it is ever touched: floors, crypts, holds and foundations stay. */
    public int ground = 0;
    /**
     * The level walls are measured from, and that ways in are broken at: the ground, unless the building stands on something that
     * may fail too, as a quay over vaults or a castle on a ship does.
     */
    public int foot = 0;
    /** Share of the floors at or below {@link #foot} that is gone: decks over water, paving over vaults. */
    public double deckLoss;
    /** Share of the roof that is gone, and how much of a hole carries on through each vault or floor under it. */
    public double roofLoss, punch;
    /** How much of its height a wall keeps where nothing in particular happened to it, and how far that wanders. */
    public double wallKeep = 1, wallWander;
    /** Bites: V-shaped falls from the top of a wall, starting where masses join or turn a corner. */
    public int bites;
    /** Share of the wall's height left at the bottom of a bite, and its reach along the wall. */
    public double biteFloor = 1, biteReach = 8;
    /** How much worse the weather side is than the lee. */
    public double weather;
    /** Tall fragments that outlive the rest. */
    public int survivors;
    /** Ways in, broken through the outer wall at ground level. */
    public int breaches;
    /** How many blocks further than designed something may hang off its support before it falls. */
    public int slack = 2;
    /** Share of the glass, of loose fittings (lamps, candles, carpets) and of furniture that is gone. */
    public double glassLoss, fittingLoss, furnitureLoss;
    /** Share of the open floor under a fall that has rubble on it, and the most it is heaped (half blocks). */
    public double rubble;
    public int rubbleHeight;
    /** Whether what was built touching the rest only by its edges (a steep spire, a sweeping cable) may go on holding by them. */
    public boolean edges;
    /** Whether the way up to the highest place still standing is left whole when floors and fittings go. */
    public boolean keepRoute;
    /** How this building's walls come down, where it is not by {@link Scars}' common bites. */
    Fall fall;
    /** For what stands on a slope: the highest level at a place (in the building's own frame) that still counts as footing. */
    IntBinaryOperator feet;
    /** Share of stone near a break that is cracked, mossy or worn to a slab. */
    public double wear;
    /** The state of decay itself, for passes that do something different in each. */
    public Ruination state = Ruination.INTACT;
    /**
     * Whether the building falls as one composition (see {@link Composition}), and then the share of its height a wall keeps at
     * the end that stands best and at the end that has fallen, and of a gable left at the fallen end (0 for none).
     */
    public boolean composed;
    public double keepBest = 1, keepWorst = 1, gable;
    /** Broken spans of fewer blocks than this, and bare broken shafts taller than {@link #shaft}, are cleared away; 0 leaves them. */
    public int scrap, shaft;

    /** A building's own way of coming down, in place of the common bites. */
    interface Fall {
        /** Per column: the first level, counted from the volume's bottom, from which everything above falls. May also mark {@link Scars#scar}. */
        int[] line(Scars s);

        /** Anything else that breaks off, before floors, glass and what lost its hold go. */
        default void carve(Scars s) {
        }
    }

    /** What comes down in a way of its own, or null. */
    public Special special;

    /** Passes of one family, at the three points where they can be worked in. All see the building in its own frame. */
    interface Special {
        /** Before any scar is chosen: marks cells {@link RuinGrid#apart} or {@link RuinGrid#kept}, and brings down what goes first. */
        default void before(RuinGrid g, RuinProfile r) {
        }

        /** After the scars and ways in, before anything unsupported falls. */
        default void broken(RuinGrid g, RuinProfile r, Scars scars) {
        }

        /** When all that falls has fallen: what is laid here stays. */
        default void fallen(RuinGrid g, RuinProfile r) {
        }
    }

    /** The common course of decay, before any building has its say. */
    public static RuinProfile base(Ruination state) {
        RuinProfile r = new RuinProfile();
        r.state = state;
        switch (state) {
            case INTACT -> {
            }
            case WEATHERED -> r.set(0.10, 0.35, 0.98, 0.05, 2, 0.82, 6, 0.03, 0, 0, 0.30, 0.10, 0.10, 0.01, 2, 0.35);
            case BREACHED -> r.set(0.38, 0.50, 0.92, 0.12, 4, 0.50, 9, 0.10, 1, 2, 0.60, 0.40, 0.35, 0.04, 3, 0.45);
            case RUINED -> r.set(0.80, 0.62, 0.72, 0.28, 6, 0.22, 11, 0.18, 2, 3, 0.90, 0.75, 0.80, 0.09, 5, 0.55);
            case REMNANTS -> r.set(0.98, 0.85, 0.40, 0.32, 8, 0.08, 13, 0.18, 2, 4, 1.00, 1.00, 1.00, 0.10, 5, 0.65);
        }
        return r;
    }

    private void set(double roofLoss, double punch, double wallKeep, double wallWander, int bites, double biteFloor, double biteReach,
                     double weather, int survivors, int breaches, double glassLoss, double fittingLoss, double furnitureLoss,
                     double rubble, int rubbleHeight, double wear) {
        this.roofLoss = roofLoss;
        this.punch = punch;
        this.wallKeep = wallKeep;
        this.wallWander = wallWander;
        this.bites = bites;
        this.biteFloor = biteFloor;
        this.biteReach = biteReach;
        this.weather = weather;
        this.survivors = survivors;
        this.breaches = breaches;
        this.glassLoss = glassLoss;
        this.fittingLoss = fittingLoss;
        this.furnitureLoss = furnitureLoss;
        this.rubble = rubble;
        this.rubbleHeight = rubbleHeight;
        this.wear = wear;
    }

    /** The profile for a building: the common one, adjusted by its family. */
    static RuinProfile of(BuildingParams p, int ground) {
        Ruination state = p.get(Params.RUINATION);
        RuinProfile r = base(state);
        r.ground = r.foot = ground;
        switch (p.get(Params.TYPE).group) {
            case CHURCHES, ABBEYS, CATHEDRALS, PARTS -> SacredRuins.adjust(r, p, state);
            case TOWERS, WALLS, GARRISON, BRIDGES -> CastleRuins.adjust(r, p, state);
            case HOUSES, DOCKS, SHIPS, DOCKYARDS -> TownRuins.adjust(r, p, state);
            case FOUNTAINS -> {
                // Nothing to break into, and no floors to fall.
                r.breaches = 0;
                r.punch = 0;
            }
        }
        return r;
    }
}
