package io.github.tjhgibbs.capella.core.ruin;

import io.github.tjhgibbs.capella.core.params.BuildingParams;
import io.github.tjhgibbs.capella.core.params.Params;
import io.github.tjhgibbs.capella.core.params.Params.BuildingType;
import io.github.tjhgibbs.capella.core.params.Params.Ruination;
import io.github.tjhgibbs.capella.core.small.ShipPlan;

/**
 * Houses and the harbour: docks, ships and dockyards. Most of these are small, so their bites are measured against the building and
 * not against a cathedral; and most stand on timber or over water, so the floor under them can fail as well.
 */
final class TownRuins {
    private TownRuins() {
    }

    static void adjust(RuinProfile r, BuildingParams p, Ruination state) {
        switch (p.get(Params.TYPE).group) {
            case HOUSES -> house(r, state);
            case SHIPS -> ship(r, ShipPlan.of(p), state, p.seed());
            case DOCKS -> dock(r, p, state);
            default -> yard(r, p, state);
        }
    }

    private static double at(Ruination s, double weathered, double breached, double ruined, double remnants) {
        return switch (s) {
            case INTACT -> 0;
            case WEATHERED -> weathered;
            case BREACHED -> breached;
            case RUINED -> ruined;
            case REMNANTS -> remnants;
        };
    }

    private static void house(RuinProfile r, Ruination state) {
        r.biteReach = at(state, 2.5, 3.5, 4.5, 5.5);
        r.bites = (int) at(state, 1, 2, 3, 4);
        r.breaches = (int) at(state, 0, 1, 1, 2);
        r.wallKeep = at(state, 0.98, 0.90, 0.60, 0.36);
        // Thatch and laths do not reach out over nothing.
        r.slack = 0;
        r.special = new Hearth(state);
    }

    private static void ship(RuinProfile r, ShipPlan s, Ruination state, double seed) {
        // The dry hold is under the water: from the waterline up she may be broken, and her castles are measured from below the deck.
        r.ground = 0;
        r.foot = Math.max(0, s.weather() - 3);
        r.deckLoss = at(state, 0, 0.08, 0.26, 0.42);
        r.roofLoss = at(state, 0.05, 0.30, 0.70, 0.95);
        r.biteReach = Math.max(2, at(state, 0.05, 0.08, 0.11, 0.13) * s.length());
        r.bites = (int) at(state, 1, 2, 4, 5);
        r.biteFloor = at(state, 0.85, 0.55, 0.25, 0.10);
        r.breaches = 0;
        r.rubble = 0;
        r.special = new Wreck(s, state, seed);
    }

    private static void dock(RuinProfile r, BuildingParams p, Ruination state) {
        int quay = p.integer(Params.QUAY_HEIGHT);
        r.ground = 0;
        r.foot = quay;
        r.breaches = 0;
        if (p.get(Params.TYPE) == BuildingType.JETTY) {
            r.rubble = 0;
            r.special = new Planks(quay, state, p.seed());
        } else r.deckLoss = at(state, 0, 0.06, 0.16, 0.28);
    }

    private static void yard(RuinProfile r, BuildingParams p, Ruination state) {
        r.ground = 0;
        r.foot = p.integer(Params.QUAY_HEIGHT);
        r.deckLoss = at(state, 0, 0.04, 0.12, 0.22);
    }
}
