package io.github.tjhgibbs.capella.core.ruin;

import io.github.tjhgibbs.capella.core.params.BuildingParams;
import io.github.tjhgibbs.capella.core.params.Params;
import io.github.tjhgibbs.capella.core.params.Params.Ruination;

/** Towers, keeps, walls, gatehouses, garrison buildings and bridges. */
final class CastleRuins {
    private CastleRuins() {
    }

    static void adjust(RuinProfile r, BuildingParams p, Ruination state) {
        r.keepRoute = state != Ruination.REMNANTS;
        switch (p.get(Params.TYPE).group) {
            case TOWERS -> {
                r.fall = new TowerFall(state, p.seed(), Params.applies(Params.KEEPERS_HOUSE, p.get(Params.TYPE)) && p.bool(Params.KEEPERS_HOUSE));
                r.edges = true;
                // The slant has opened the floors on the struck side already: what holes they get besides are few.
                r.roofLoss = pick(state, 0.06, 0.15, 0.25, 0.60);
                r.breaches = pick(state, 0, 1, 1, 2);
                // A stair that winds round inside the wall is on every side, the struck one too: it is left hanging there.
                if (r.special == null && p.get(Params.TYPE) == Params.BuildingType.ROUND_WATCHTOWER && (state == Ruination.WEATHERED || state == Ruination.BREACHED))
                    r.special = new RuinProfile.Special() {
                        @Override
                        public void before(RuinGrid g, RuinProfile profile) {
                            Route.keep(g);
                        }
                    };
            }
            case WALLS -> {
                r.fall = new WallFall(state, p);
                r.roofLoss = pick(state, 0, 0.15, 0.35, 0.90);
                r.breaches = 0;
            }
            case BRIDGES -> {
                BridgeFall fall = new BridgeFall(p, state);
                r.fall = fall;
                r.ground = r.foot = fall.ground();
                r.feet = fall::feet;
                r.keepRoute = false;
                r.roofLoss = r.breaches = 0;
                r.rubble *= 0.5;
                // Beams under a hung deck reach round its holes to the pylons.
                if (p.get(Params.TYPE) == Params.BuildingType.SUSPENSION_BRIDGE) r.slack = 8;
                r.edges = true;
                // A plank deck on a pier looks like a bench on a floor to the pass that clears furniture.
                r.furnitureLoss = 0;
            }
            default -> {
            }
        }
    }

    private static double pick(Ruination state, double weathered, double breached, double ruined, double remnants) {
        return switch (state) {
            case INTACT -> 0;
            case WEATHERED -> weathered;
            case BREACHED -> breached;
            case RUINED -> ruined;
            case REMNANTS -> remnants;
        };
    }

    private static int pick(Ruination state, int weathered, int breached, int ruined, int remnants) {
        return (int) pick(state, (double) weathered, breached, ruined, remnants);
    }
}
