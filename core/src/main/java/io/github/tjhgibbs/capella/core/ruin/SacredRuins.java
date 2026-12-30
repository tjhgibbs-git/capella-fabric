package io.github.tjhgibbs.capella.core.ruin;

import io.github.tjhgibbs.capella.core.params.BuildingParams;
import io.github.tjhgibbs.capella.core.params.Params;
import io.github.tjhgibbs.capella.core.params.Params.Ruination;

/** Churches, abbeys, cathedrals, courts and the parts of great buildings. */
final class SacredRuins {
    private SacredRuins() {
    }

    static void adjust(RuinProfile r, BuildingParams p, Ruination state) {
        r.composed = true;
        r.survivors = 0;
        switch (state) {
            case INTACT -> {
            }
            case WEATHERED -> {
                fall(r, 1, 1, 0, 0, 0, 12);
                r.roofLoss = 0.15;
                r.punch = 0.2;
                r.biteFloor = 0.72;
            }
            case BREACHED -> fall(r, 1.05, 0.94, 0.05, 0.03, 0, 10);
            case RUINED -> {
                r.bites = 4;
                fall(r, 0.98, 0.40, 0.13, 0.10, 0.92, 40);
            }
            case REMNANTS -> {
                r.bites = 4;
                fall(r, 0.54, 0.12, 0.10, 0.07, 0.72, 40);
            }
        }
        r.shaft = 4;
    }

    private static void fall(RuinProfile r, double best, double worst, double wander, double side, double gable, int scrap) {
        r.keepBest = best;
        r.keepWorst = worst;
        r.wallWander = wander;
        r.weather = side;
        r.gable = gable;
        r.scrap = scrap;
    }
}
