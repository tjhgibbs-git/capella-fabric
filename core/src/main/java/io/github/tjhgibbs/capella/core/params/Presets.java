package io.github.tjhgibbs.capella.core.params;

import io.github.tjhgibbs.capella.core.params.Params.Belfry;
import io.github.tjhgibbs.capella.core.params.Params.BuildingType;
import io.github.tjhgibbs.capella.core.params.Params.Cap;
import io.github.tjhgibbs.capella.core.params.Params.Chapels;
import io.github.tjhgibbs.capella.core.params.Params.Chevet;
import io.github.tjhgibbs.capella.core.params.Params.Covering;
import io.github.tjhgibbs.capella.core.params.Params.PierForm;
import io.github.tjhgibbs.capella.core.params.Params.Stone;
import io.github.tjhgibbs.capella.core.params.Params.TowerAt;
import io.github.tjhgibbs.capella.core.params.Params.Tracery;
import io.github.tjhgibbs.capella.core.params.Params.Transepts;
import io.github.tjhgibbs.capella.core.params.Params.VaultType;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Named starting points, one good example per kind of church: Capella's demo list (its
 * {@code DEMOS}, cut to the single church), from small to large. Each only sets what differs from
 * the defaults.
 */
public final class Presets {
    private static final Map<String, Preset> BY_ID = new LinkedHashMap<>();

    public record Preset(String id, String name, String description, Consumer<BuildingParams> apply) {
        public BuildingParams params(long seed) {
            BuildingParams p = new BuildingParams().seed(seed);
            apply.accept(p);
            return p;
        }
    }

    // Length, width, height of the original Capella fixtures' bodies, so the cathedral presets keep their shape.
    private static final int[] ABBEY = {91, 44, 57}, CATHEDRAL = {104, 52, 63}, MINSTER = {130, 50, 63}, DARK = {99, 66, 78},
            BASILICA = {101, 54, 68}, GREAT = {133, 76, 68}, COLOSSAL = {223, 100, 78};

    static {
        // Small churches, built block by block (see SmallChurch).
        add("wayside", "Wayside chapel", "A tiny single-cell chapel with a bellcote and plain lancets.", p -> size(p, BuildingType.CHAPEL, 19, 9, 7)
                .set(Params.BELFRY, Belfry.BELLCOTE).set(Params.TRACERY, Tracery.LANCET));
        add("chapel", "Chapel", "A buttressed chapel with paired lights, a rose over the door and a bellcote.", p -> size(p, BuildingType.CHAPEL, 27, 13, 11)
                .set(Params.BELFRY, Belfry.BELLCOTE).set(Params.TRACERY, Tracery.BAR));
        add("village", "Village church", "Nave and lower chancel, a battlemented west tower and a side porch.", p -> size(p, BuildingType.PARISH, 40, 13, 10)
                .set(Params.BELFRY, Belfry.TOWER).set(Params.TOWER_CAP, Cap.FLAT).set(Params.TRACERY, Tracery.BAR));
        add("parish", "Parish church", "A broach spire on the west tower, porch, chancel and a great east window.", p -> size(p, BuildingType.PARISH, 48, 15, 12)
                .set(Params.BELFRY, Belfry.TOWER).set(Params.TOWER_CAP, Cap.SPIRE).set(Params.TRACERY, Tracery.BAR));
        add("townchurch", "Town church", "A wool town's pride: arcades and aisles under a clerestory, a tall pinnacled tower, a two-storey porch and roofs to walk.",
                p -> size(p, BuildingType.TOWN_CHURCH, 66, 29, 16).set(Params.STONE, Stone.SANDSTONE).set(Params.ROOFING, Params.Roofing.SLATE)
                        .set(Params.TOWER_CAP, Cap.FLAT).set(Params.TRACERY, Tracery.BAR));
        add("roundchurch", "Round church", "The knights' church: a round nave on stout piers under a lantern drum and cone, a gallery, a raised chancel and a crypt.",
                p -> size(p, BuildingType.ROUND_CHURCH, 46, 27, 23).set(Params.STONE, Stone.CHALK).set(Params.ROOFING, Params.Roofing.TILE));
        add("stavechurch", "Stave church", "Tarred timber in stacked, dragon-headed roofs, with a gallery round the foot and another among the staves inside.",
                p -> size(p, BuildingType.STAVE_CHURCH, 34, 23, 17).set(Params.SHIP_TIMBER, Params.ShipTimber.DARK_OAK));
        // Abbey churches: the cathedral plan on a compact section (PlanParams.compact). Galleries,
        // wall passages and flyers at a size between the parish church and the cathedral.
        add("priory", "Norman priory", "Round arches on drum piers, a gallery and a wall passage over the aisles, flyers and a battlemented crossing tower.",
                p -> size(p, BuildingType.ABBEY, 68, 34, 38)
                        .set(Params.BAY_WIDTH, 9).set(Params.AISLES, 1).set(Params.STOREYS, 3)
                        .set(Params.TRANSEPT_AT, 0.5).set(Params.TRANSEPT_ARMS, 1).set(Params.CHEVET, Chevet.FLAT).set(Params.CHAPELS, Chapels.NONE)
                        .set(Params.CROSSING_HEIGHT, 22).set(Params.CROSSING_CAP, Cap.FLAT).set(Params.WEST_TOWERS, 0)
                        .set(Params.ARCH_PROFILE, 0.3).set(Params.PIER_FORM, PierForm.CYLINDRICAL).set(Params.TRACERY, Tracery.PLATE));
        add("collegiate", "Collegiate church", "Three storeys under a ribbed vault, twin pinnacled west towers, an apse with chapels and a spire over the crossing.",
                p -> size(p, BuildingType.ABBEY, 90, 40, 44)
                        .set(Params.BAY_WIDTH, 9).set(Params.AISLES, 1).set(Params.STOREYS, 3)
                        .set(Params.TRANSEPT_AT, 0.5).set(Params.TRANSEPT_ARMS, 1).set(Params.CHEVET, Chevet.APSE).set(Params.CHAPELS, Chapels.AISLE)
                        .set(Params.CROSSING_HEIGHT, 30).set(Params.CROSSING_CAP, Cap.SPIRE)
                        .set(Params.WEST_TOWERS, 2).set(Params.WEST_TOWER_HEIGHT, 58).set(Params.TOWER_CAP, Cap.FLAT)
                        .set(Params.ARCH_PROFILE, 0.72).set(Params.TRACERY, Tracery.BAR));
        add("abbeychurch", "Abbey church", "Galleries all round, an ambulatory with radiating chapels, clustered piers, a spired west tower and a lantern over the crossing.",
                p -> size(p, BuildingType.ABBEY, 96, 42, 46)
                        .set(Params.BAY_WIDTH, 10).set(Params.AISLES, 1).set(Params.STOREYS, 3)
                        .set(Params.TRANSEPT_AT, 0.6).set(Params.TRANSEPT_ARMS, 1).set(Params.CHEVET, Chevet.AMBULATORY).set(Params.CHAPELS, Chapels.RADIATING)
                        .set(Params.CROSSING_HEIGHT, 26).set(Params.CROSSING_CAP, Cap.FLAT)
                        .set(Params.WEST_TOWERS, 1).set(Params.WEST_TOWER_HEIGHT, 66).set(Params.TOWER_CAP, Cap.SPIRE)
                        .set(Params.ARCH_PROFILE, 0.82).set(Params.PIER_FORM, PierForm.CLUSTERED).set(Params.TRACERY, Tracery.BAR));
        add("nave", "Cathedral nave", "A cathedral's body with no transepts and no towers: aisles, flyers and a straight east end.",
                p -> size(p, BuildingType.CATHEDRAL, 90, 52, 56).set(Params.TRANSEPTS, Transepts.NONE).set(Params.WEST_TOWERS, 0)
                        .set(Params.CROSSING_TOWER, false).set(Params.CHEVET, Chevet.FLAT));
        add("greathall", "Great hall", "One tall room under a steep roof, with traceried windows down both sides and a rose in each gable.",
                p -> size(p, BuildingType.GREAT_HALL, 49, 19, 18));
        add("palacehall", "Palace range", "Three floors of lit slits and tall windows under a hipped roof, turreted at the corners.",
                p -> size(p, BuildingType.GREAT_HALL, 57, 21, 33).set(Params.PART_STAGES, 3).set(Params.PART_FLOORS, true)
                        .set(Params.PART_ROOF, Params.PartRoof.HIP).set(Params.PART_WINDOWS, Params.PartWindows.SLITS).set(Params.TURRETS, Params.Turrets.CORNERS));
        add("rosefront", "Rose front", "A west front on its own: a great rose over the doors, between two turrets.",
                p -> size(p, BuildingType.ROSE_FRONT, 5, 29, 34));
        add("gatefront", "Rose gatehouse", "Two square towers with lit eyes, a rose between them and a road underneath.",
                p -> size(p, BuildingType.GATE_FRONT, 19, 43, 42).set(Params.PART_STAGES, 4));
        add("gabledkeep", "Gabled keep", "A sheer block of shafts and windows with a gable over every bay, and a second one rising through its roof.",
                p -> size(p, BuildingType.GABLED_KEEP, 41, 41, 100).set(Params.PART_STAGES, 4).set(Params.PART_ROOF, Params.PartRoof.GABLES)
                        .set(Params.PART_WINDOWS, Params.PartWindows.LANCETS));
        add("tieredspire", "Tiered spire", "Tower upon tower, each ringed with turrets under a skirt of roof, and a needle on top.",
                p -> size(p, BuildingType.TIERED_SPIRE, 29, 29, 90).set(Params.PART_TIERS, 3).set(Params.TURRETS, Params.Turrets.CORNERS));
        add("statelytower", "Stately tower", "A buttressed foot with deep windows, a gallery to walk round, a slim panelled shaft and a lit room under a steep flared roof.",
                p -> size(p, BuildingType.STATELY_TOWER, 19, 19, 66).set(Params.PART_STAGES, 5));
        add("flyingbuttresses", "Flying buttresses", "A row of pinnacled piers with arches leaning in from them. Set it against any wall that looks as if it needs holding up.",
                p -> size(p, BuildingType.BUTTRESS_ROW, 16, 25, 32));
        add("fourcross", "Four-cross minster", "Two naves and two transepts round one court, with a tower at every crossing.",
                p -> size(p, BuildingType.CROSSING_GRID, 1, 15, 18).set(Params.GRID_NAVES_ALONG, 2).set(Params.GRID_NAVES_ACROSS, 2)
                        .set(Params.PART_ROOF, Params.PartRoof.SPIRE).set(Params.GRID_TOWERS, Params.GridTowers.EQUAL));
        add("minstergrid", "Hillside minster", "Four naves across four transepts, sixteen towers rising to the middle. Draped, it climbs whatever it is set on.",
                p -> size(p, BuildingType.CROSSING_GRID, 1, 15, 18).set(Params.GRID_NAVES_ALONG, 4).set(Params.GRID_NAVES_ACROSS, 4).set(Params.GRID_TOWER, 30)
                        .set(Params.PART_ROOF, Params.PartRoof.SPIRE));
        add("cloister", "Cloister", "Four vaulted walks under one roof, arcaded round a garden court with a fountain.",
                p -> size(p, BuildingType.COURTYARD, 33, 33, 6));
        add("smallcloister", "Little cloister", "A close-set cloister round a well, for a priory or a castle ward.",
                p -> size(p, BuildingType.COURTYARD, 21, 21, 5).set(Params.GARTH, Params.Garth.WELL).set(Params.TRACERY, Tracery.LANCET));
        add("greatcloister", "Great cloister", "Broad walks and tall traceried bays round a long garth with an old tree.",
                p -> size(p, BuildingType.COURTYARD, 57, 45, 8).set(Params.GARTH, Params.Garth.TREE));
        add("octagoncourt", "Octagon court", "An eight-sided court with two floors of arcaded galleries.",
                p -> size(p, BuildingType.COURTYARD, 41, 41, 7).set(Params.COURT_SHAPE, Params.CourtShape.OCTAGON).set(Params.COURT_FLOORS, 2));
        add("hexagoncourt", "Hexagon court", "A six-sided court under one mitred roof, planted round a well.",
                p -> size(p, BuildingType.COURTYARD, 37, 41, 6).set(Params.COURT_SHAPE, Params.CourtShape.HEXAGON).set(Params.GARTH, Params.Garth.WELL));
        add("roundcourt", "Round court", "Three ring galleries stacked round a fountain, with a battlemented terrace on top.",
                p -> size(p, BuildingType.COURTYARD, 45, 45, 7).set(Params.COURT_SHAPE, Params.CourtShape.ROUND).set(Params.COURT_FLOORS, 3)
                        .set(Params.COURT_TOP, Params.CourtTop.TERRACE));
        add("abbey", "Romanesque", "Round arches, heavy cylindrical piers and a squat crossing tower.", p -> size(p, BuildingType.CATHEDRAL, ABBEY)
                .set(Params.BAY_WIDTH, 9)
                .set(Params.TRANSEPT_ARMS, 1).set(Params.CHEVET, Chevet.APSE).set(Params.CHAPELS, Chapels.NONE)
                .set(Params.CROSSING_HEIGHT, 18).set(Params.CROSSING_CAP, Cap.SADDLEBACK).set(Params.WEST_TOWERS, 2)
                .set(Params.WEST_TOWER_HEIGHT, 40).set(Params.TOWER_CAP, Cap.SADDLEBACK).set(Params.STOREYS, 3)
                .set(Params.ARCH_PROFILE, 0.0).set(Params.PIER_FORM, PierForm.CYLINDRICAL).set(Params.TRACERY, Tracery.PLATE));
        // fixtures/scenes/default.json
        add("cathedral", "Cathedral", "The classic: aisled nave, transept, apse, twin west spires and a crossing spire.", p -> size(p, BuildingType.CATHEDRAL, CATHEDRAL));
        // fixtures/scenes/double-transept.json
        add("minster", "Minster", "Two transepts, each crossing with its own tower.", p -> size(p, BuildingType.CATHEDRAL, MINSTER)
                .set(Params.BAY_WIDTH, 11).set(Params.TRANSEPTS, Transepts.TWO)
                .set(Params.TRANSEPT_AT, 0.25).set(Params.CROSSING_HEIGHT, 30).set(Params.CROSSING_AT, TowerAt.EACH)
                .set(Params.WEST_TOWER_HEIGHT, 70).set(Params.ARCH_PROFILE, 0.72));
        // fixtures/scenes/irregular-bays.json
        add("dark", "Flamboyant", "Wide, tight-bayed and flamboyant, with saddleback towers and sexpartite vaults.", p -> size(p, BuildingType.CATHEDRAL, DARK)
                .set(Params.BAY_WIDTH, 8)
                .set(Params.TRANSEPT_AT, 0.5).set(Params.TRANSEPT_ARMS, 1).set(Params.CHEVET, Chevet.FLAT).set(Params.CHAPELS, Chapels.NONE)
                .set(Params.CROSSING_TOWER, false).set(Params.WEST_TOWER_HEIGHT, 72).set(Params.TOWER_CAP, Cap.SADDLEBACK)
                .set(Params.VAULT, VaultType.SEXPARTITE).set(Params.ARCH_PROFILE, 0.55).set(Params.TRACERY, Tracery.FLAMBOYANT)
                .set(Params.STONE, Stone.DEEPSLATE));
        add("basilica", "Desert basilica", "Sandstone, domed towers, round-headed arches.", p -> size(p, BuildingType.CATHEDRAL, BASILICA)
                .set(Params.BAY_WIDTH, 11)
                .set(Params.TRANSEPT_ARMS, 2).set(Params.CHAPELS, Chapels.NONE).set(Params.CROSSING_HEIGHT, 26)
                .set(Params.CROSSING_CAP, Cap.DOME).set(Params.WEST_TOWERS, 2).set(Params.WEST_TOWER_HEIGHT, 48)
                .set(Params.TOWER_CAP, Cap.DOME).set(Params.ARCH_PROFILE, 0.15).set(Params.PIER_FORM, PierForm.CYLINDRICAL)
                .set(Params.TRACERY, Tracery.PLATE).set(Params.STONE, Stone.SANDSTONE));
        // fixtures/scenes/pristine.json
        add("great", "Great church", "Double aisles, an ambulatory with radiating chapels, and clustered piers.", p -> size(p, BuildingType.CATHEDRAL, GREAT)
                .set(Params.BAY_WIDTH, 11).set(Params.AISLES, 2)
                .set(Params.TRANSEPT_AT, 0.625).set(Params.CHEVET, Chevet.AMBULATORY)
                .set(Params.CHAPELS, Chapels.RADIATING).set(Params.CROSSING_HEIGHT, 30).set(Params.WEST_TOWER_HEIGHT, 76)
                .set(Params.ARCH_PROFILE, 0.75).set(Params.PIER_FORM, PierForm.CLUSTERED));
        // fixtures/scenes/max-plan.json
        add("colossal", "Colossal", "Every parameter at its maximum. Big: expect a few seconds to generate.", p -> size(p, BuildingType.CATHEDRAL, COLOSSAL)
                .set(Params.BAY_WIDTH, 14).set(Params.AISLES, 2)
                .set(Params.TRANSEPT_AT, 0.583).set(Params.TRANSEPT_ARMS, 4)
                .set(Params.CHEVET, Chevet.AMBULATORY).set(Params.CHAPELS, Chapels.RADIATING).set(Params.CROSSING_HEIGHT, 48)
                .set(Params.CROSSING_CAP, Cap.DOME).set(Params.WEST_TOWER_HEIGHT, 96).set(Params.TOWER_CAP, Cap.DOME)
                .set(Params.VAULT, VaultType.SEXPARTITE).set(Params.ARCH_PROFILE, 1.0).set(Params.PIER_FORM, PierForm.CLUSTERED)
                .set(Params.TRACERY, Tracery.FLAMBOYANT).set(Params.STONE, Stone.BLACKSTONE));
        // Towers on their own: the parish bell tower (SmallChurch), the great towers (GreatTower), then the
        // castle towers with fighting floors (Fortification).
        add("tower", "Bell tower", "A free-standing tower with a louvred belfry and a spire.", p -> size(p, BuildingType.TOWER, 9, 9, 28)
                .set(Params.TOWER_CAP, Cap.SPIRE));
        add("westtower", "Great west tower", "A tall English tower: angle buttresses, a deep portal, a louvred belfry and pinnacled battlements.",
                p -> size(p, BuildingType.GREAT_TOWER, 21, 21, 84).set(Params.TOWER_CAP, Cap.FLAT));
        add("spiretower", "Spire tower", "A great tower with a needle spire set inside its parapet, lucarnes at the spire's foot.",
                p -> size(p, BuildingType.GREAT_TOWER, 23, 23, 76).set(Params.TOWER_CAP, Cap.SPIRE));
        add("belfry", "Belfry", "A broad saddleback belfry tower in dark stone.",
                p -> size(p, BuildingType.GREAT_TOWER, 19, 19, 64).set(Params.TOWER_CAP, Cap.SADDLEBACK).set(Params.STONE, Stone.DEEPSLATE));
        add("squarekeep", "Square keep", "A great tower with octagonal turrets: a vaulted undercroft, a galleried hall, chapel and chambers above, and a forebuilding with a drawbridge.",
                p -> size(p, BuildingType.SQUARE_KEEP, 27, 27, 34).set(Params.FLOOR_HEIGHT, 7).set(Params.FOREBUILDING, true));
        add("roundwatchtower", "Round watchtower", "A round watchtower with a battered base, projecting stage strings and a corbelled fighting crown.",
                p -> size(p, BuildingType.ROUND_WATCHTOWER, 21, 21, 34).set(Params.FLOOR_HEIGHT, 8));
        add("gothicturret", "Gothic turret", "A Gothic turret with stepped buttresses, leaded lancets, pinnacles, dormers and a steep copper roof.",
                p -> size(p, BuildingType.GOTHIC_TURRET, 19, 19, 38).set(Params.FLOOR_HEIGHT, 9).set(Params.STONE, Stone.DEEPSLATE));
        add("suspensionbridge", "Suspension bridge", "Stone pylons, sweeping cables and suspended timber decking; sixteen headings.",
                p -> size(p, BuildingType.SUSPENSION_BRIDGE, 65, 9, 16));
        add("gothicbridge", "Gothic bridge", "Ribbed pointed arches on cutwater piers, with refuges in the parapet; sixteen headings.",
                p -> size(p, BuildingType.GOTHIC_BRIDGE, 49, 9, 14).set(Params.STONE, Stone.DEEPSLATE));
        add("fortifiedbridge", "Fortified bridge", "Lancet arches, a battlemented parapet and gate towers astride the road: a guardroom under it, two floors over it and a fighting top.",
                p -> size(p, BuildingType.GOTHIC_BRIDGE, 57, 9, 18).set(Params.BRIDGE_ARCH, Params.BridgeArch.LANCET)
                        .set(Params.BRIDGE_SPAN, 9).set(Params.BRIDGE_PARAPET, Params.BridgeParapet.BATTLEMENTED)
                        .set(Params.CUTWATERS, Params.Cutwaters.PINNACLES).set(Params.BRIDGE_BUILDINGS, Params.BridgeBuildings.GATE_TOWERS));
        add("arcadedviaduct", "Arcaded viaduct", "Three stacked Gothic arcades with gallery walks through the piers and stair turrets at both ends.",
                p -> size(p, BuildingType.GOTHIC_BRIDGE, 81, 9, 40).set(Params.BRIDGE_TIERS, 3).set(Params.BRIDGE_SPAN, 13)
                        .set(Params.BRIDGE_WALKWAYS, Params.BridgeWalkways.GALLERIES).set(Params.STONE, Stone.SANDSTONE));
        add("townbridge", "Town bridge", "A broad, low bridge of drop arches with a street of timber-framed shops on it, joined over the road.",
                p -> size(p, BuildingType.GOTHIC_BRIDGE, 65, 13, 12).set(Params.BRIDGE_ARCH, Params.BridgeArch.DROP)
                        .set(Params.BRIDGE_SPAN, 15).set(Params.BRIDGE_WALKWAYS, Params.BridgeWalkways.FOOTWAYS)
                        .set(Params.BRIDGE_PARAPET, Params.BridgeParapet.PIERCED).set(Params.BRIDGE_BUILDINGS, Params.BridgeBuildings.HOUSES));
        add("tudorfootbridge", "Tudor footbridge", "A narrow footbridge on flat four-centred arches.",
                p -> size(p, BuildingType.GOTHIC_BRIDGE, 29, 5, 8).set(Params.BRIDGE_ARCH, Params.BridgeArch.FOUR_CENTRED)
                        .set(Params.BRIDGE_SPAN, 9).set(Params.CUTWATERS, Params.Cutwaters.CAPPED));
        add("stoneviaduct", "Stone viaduct", "Round masonry arches, dressed archivolts and projecting cornices; sixteen headings.",
                p -> size(p, BuildingType.STONE_VIADUCT, 57, 9, 12));
        add("timbertrestle", "Timber trestle", "Braced timber bents on stone footings with continuous guarded decking; sixteen headings.",
                p -> size(p, BuildingType.TIMBER_TRESTLE, 41, 7, 10));
        add("sentrytower", "Sentry tower", "A compact stone tower with chamfered corners, arrow loops, a guarded fighting deck and ladder access.",
                p -> size(p, BuildingType.SENTRY_TOWER, 9, 9, 16).set(Params.ACCESS, Params.Access.LADDER));
        add("timberwatchtower", "Timber watchtower", "A compact timber-framed lookout on a stone base, with an open roofed watch gallery and ladder access.",
                p -> size(p, BuildingType.TIMBER_WATCHTOWER, 9, 9, 18).set(Params.ACCESS, Params.Access.LADDER));
        add("lighthouse", "Lighthouse", "A tapering sea light in red and white bands to climb, past a room on every floor to the watch room and the lamp, with the keeper's house at its foot.",
                p -> size(p, BuildingType.LIGHTHOUSE, 17, 17, 42).set(Params.LIGHTING, Params.Lighting.BRIGHT));
        add("timberlighthouse", "Timber lighthouse", "An eight-sided light of pale boards and dark posts on a fieldstone storey, under a copper cap, with the keeper's house at its foot.",
                p -> size(p, BuildingType.TIMBER_LIGHTHOUSE, 15, 15, 28).set(Params.LIGHTING, Params.Lighting.BRIGHT));
        add("pharos", "Pharos", "A lighthouse after the ancients: a square stage with a battlemented terrace, an eight-sided stage and a round one, in sandstone, and an open fire between columns at the top.",
                p -> size(p, BuildingType.PHAROS, 21, 21, 60).set(Params.LIGHTING, Params.Lighting.BRIGHT));
        add("barracks", "Barracks", "A buttressed stone garrison block with crow-stepped gables, dormers and chimneys: guardroom, mess and kitchen below, bunks above, stores in the roof, and a stair at both ends. Height adds storeys.",
                p -> size(p, BuildingType.BARRACKS, 29, 13, 10));
        add("stables", "Stables", "A stone and timber-framed stable range under a gambrel roof: loose boxes with their own yard doors, tack room, feed store, a hayloft and a walk on the beams over it. Height adds lofts.",
                p -> size(p, BuildingType.STABLES, 29, 13, 9));
        // Harbour. Everything here is set out from the water's surface: aim at the water to place it.
        add("fishingjetty", "Fishing jetty", "A narrow plank jetty on driven piles, with net racks and steps down to the boats.",
                p -> size(p, BuildingType.JETTY, 21, 3, 6).set(Params.CRANE, false));
        add("jetty", "Timber jetty", "A braced timber jetty opening into a T-shaped head with a crane and a store.",
                p -> size(p, BuildingType.JETTY, 41, 5, 8).set(Params.DOCK_HEAD, Params.DockHead.TEE));
        add("berthedjetty", "Berthed jetty", "A long jetty with finger piers down both sides, room for a small fleet.",
                p -> size(p, BuildingType.JETTY, 81, 7, 10).set(Params.QUAY_HEIGHT, 3).set(Params.DOCK_BERTHS, 3).set(Params.BERTH_LENGTH, 25).set(Params.DOCK_HEAD, Params.DockHead.TEE));
        add("quay", "Stone quay", "A dressed stone quay with water stairs, a treadwheel crane, sheds behind a battlemented sea wall and dry cellars under the water.",
                p -> size(p, BuildingType.QUAY, 65, 17, 8).set(Params.QUAY_HEIGHT, 3));
        add("harbourmole", "Harbour mole", "A long stone arm guarded by a light tower, over vaults that open on the water.",
                p -> size(p, BuildingType.QUAY, 105, 17, 12).set(Params.QUAY_HEIGHT, 7).set(Params.DOCK_HEAD, Params.DockHead.BEACON));
        add("grandquay", "Grand quay", "A broad quay with sheds and cranes over a smugglers' maze of vaults.",
                p -> size(p, BuildingType.QUAY, 129, 33, 14).set(Params.QUAY_HEIGHT, 7).set(Params.DOCK_HEAD, Params.DockHead.TEE));
        add("fishingboat", "Fishing boat", "An open clinker boat with one sail and a net locker.",
                p -> size(p, BuildingType.SAILBOAT, 13, 5, 13).set(Params.SAILCLOTH, Params.Sailcloth.TANNED));
        add("cog", "Cog", "A round-bellied trader: one mast, one great square sail, a castle at the stern and a hold to search.",
                p -> size(p, BuildingType.COG, 31, 11, 31).set(Params.SAILCLOTH, Params.Sailcloth.STRIPED));
        add("caravel", "Caravel", "A lean lateen-rigged explorer with a raised stern cabin and a hold below.",
                p -> size(p, BuildingType.CARAVEL, 43, 11, 35).set(Params.SHIP_TIMBER, Params.ShipTimber.SPRUCE));
        add("carrack", "Carrack", "A three-masted ship with towering castles, a great cabin, a berth deck and a hold.",
                p -> size(p, BuildingType.CARRACK, 73, 19, 60).set(Params.SAILCLOTH, Params.Sailcloth.CROSS));
        add("greatship", "Great ship", "A royal carrack big enough to be a level of its own: several decks, castles fore and aft, and tops to climb to.",
                p -> size(p, BuildingType.CARRACK, 113, 29, 92).set(Params.SHIP_TIMBER, Params.ShipTimber.DARK_OAK).set(Params.SAILCLOTH, Params.Sailcloth.STRIPED));
        add("slipway", "Building slip", "A ship in frame on an open slip, with staging to climb, a crane and workshops down the sides.",
                p -> size(p, BuildingType.SLIPWAY, 65, 31, 12));
        add("greatslip", "Great building slip", "A slip for the largest ships: a planked hull among galleries of staging.",
                p -> size(p, BuildingType.SLIPWAY, 113, 51, 20).set(Params.HULL_STAGE, Params.HullStage.PLANKED));
        add("boathall", "Boat hall", "Two gabled halls over the water, each with a pointed water gate, a wet berth and a gallery.",
                p -> size(p, BuildingType.BOATHALL, 45, 17, 14));
        add("arsenal", "Arsenal", "A row of great galley halls behind one gabled front, joined by arches and a high walk.",
                p -> size(p, BuildingType.BOATHALL, 73, 23, 22).set(Params.HALL_BAYS, 4).set(Params.QUAY_HEIGHT, 3).set(Params.STONE, Stone.SANDSTONE));
        add("boathouse", "Boathouse", "A red boarded house standing over the water: a skiff in its berth below, rooms above, and a balcony out over the sea.",
                p -> {
                    Params.changeType(p, BuildingType.BOATHOUSE);
                    p.set(Params.LIGHTING, Params.Lighting.BRIGHT);
                });
        add("warehouse", "Harbour warehouse", "Storeys of goods behind a gabled front, with a hoist, a loading door on every floor and arches to the quay.",
                p -> size(p, BuildingType.WAREHOUSE, 33, 17, 15));
        add("granary", "Great granary", "A towering harbour store: six floors of bins and gangways round a hoist well.",
                p -> size(p, BuildingType.WAREHOUSE, 57, 25, 30));
        add("townhouse", "Medieval townhouse", "A jettied timber merchant house with a street shop and private chambers upstairs.",
                p -> {
                    Params.changeType(p, BuildingType.TOWNHOUSE);
                    p.set(Params.HOUSE_ROOF, Params.HouseRoof.STEEP);
                });
        add("cottage", "Standalone cottage", "A low limewashed cottage with a hooded porch, warm hearth and screened sleeping alcove.",
                p -> {
                    Params.changeType(p, BuildingType.COTTAGE);
                    p.set(Params.HOUSE_ROOF, Params.HouseRoof.GAMBREL);
                    p.set(Params.HOUSE_LAYOUT, Params.HouseLayout.REAR_ELL);
                });
        add("farmhouse", "Farmhouse", "A broad porch fronts the family hall, with upstairs bedrooms and a lower kitchen wing opening onto the yard.",
                p -> {
                    Params.changeType(p, BuildingType.FARMHOUSE);
                    p.set(Params.HOUSE_ROOF, Params.HouseRoof.HIP);
                    p.set(Params.HOUSE_LAYOUT, Params.HouseLayout.MANOR);
                });
        add("cabin", "Woodcutter's cabin", "Notched logs on a fieldstone footing, with a sleeping loft, a wide stone hearth and a store of split wood.",
                p -> Params.changeType(p, BuildingType.CABIN));
        add("fishercottage", "Fisherman's cottage", "A tall whitewashed cottage living over its net store: a stone stair outside, sea-green slates and a hoist in the gable.",
                p -> Params.changeType(p, BuildingType.FISHER_COTTAGE));
        add("manorhouse", "Tudor manor house", "A great half-timbered house between two cross wings: hall, parlour, library and kitchens below, four chambers and a gallery above.",
                p -> {
                    Params.changeType(p, BuildingType.MANOR_HOUSE);
                    p.set(Params.HOUSE_ROOF, Params.HouseRoof.STEEP);
                });
        add("coachinginn", "Coaching inn", "A long street front with a carriageway through to a cobbled yard, galleried lodgings, a taproom and stables.",
                p -> Params.changeType(p, BuildingType.COACHING_INN));
        // Walls: modular castle walls with open ends, for joining to towers (Fortification).
        add("curtainwall", "Curtain wall", "A modular castle wall with flush ends for joining towers. Buttresses and battlements face the builder's left as it is laid; the court side is plain.",
                p -> size(p, BuildingType.CURTAIN_WALL, 40, 5, 12));
        add("highwall", "High curtain wall", "A tall, thick defensive curtain with a broad fighting platform. The battlemented outer face is on the builder's left.",
                p -> size(p, BuildingType.CURTAIN_WALL, 64, 9, 24));
        add("arcadedwall", "Arcaded wall", "A Gothic castle wall carried on pointed arches with a guarded wall walk above. The battlemented outer face is on the builder's left.",
                p -> size(p, BuildingType.ARCADED_WALL, 40, 5, 12));
        add("gatehouse", "Square gatehouse", "A curtain wall with square flanking towers, a pointed gateway and a continuous wall walk.",
                p -> size(p, BuildingType.CURTAIN_WALL, 40, 5, 12).set(Params.GATEHOUSE, true));
        add("roundgatehouse", "Round gatehouse", "Round flanking towers, a round arch and a raised portcullis integrated into a defensive wall.",
                p -> size(p, BuildingType.CURTAIN_WALL, 48, 7, 16).set(Params.GATEHOUSE, true)
                        .set(Params.GATE_TOWERS, Params.GateTower.ROUND).set(Params.GATE_ARCH, Params.GateArch.ROUND)
                        .set(Params.GATE_STYLE, Params.GateStyle.RAISED_PORTCULLIS));
        add("roofedgatehouse", "Roofed gatehouse", "A compact enclosure entrance with roofed towers, a flat lintel and a closed timber gate.",
                p -> size(p, BuildingType.PLAIN_WALL, 32, 5, 8).set(Params.GATEHOUSE, true)
                        .set(Params.GATE_TOWERS, Params.GateTower.ROOFED).set(Params.GATE_ARCH, Params.GateArch.FLAT)
                        .set(Params.GATE_STYLE, Params.GateStyle.TIMBER));
        add("plainwall", "Low enclosure wall", "A low, solid castle boundary with stone coping; enable Wall walk to add a guarded deck.",
                p -> size(p, BuildingType.PLAIN_WALL, 24, 5, 6).set(Params.WALKABLE, false));
        add("marketfountain", "Market fountain", "An eight-sided basin with lamps at its corners, round a column with four spouts and a lamp in an open tabernacle over them.",
                p -> Params.changeType(p, BuildingType.FOUNTAIN));
        add("grandfountain", "Grand fountain", "Two pale bowls under a jet, each brimming over into the next, in a lobed basin up a step from the square.",
                p -> size(p, BuildingType.FOUNTAIN, 27, 27, 14).set(Params.FOUNTAIN, Params.Fountain.TIERED).set(Params.STONE, Stone.CHALK));
        add("palacefountain", "Palace fountain", "Terraces of falling water round a jet as tall as a house, among gilded sea horses and swans: the showpiece before a palace.",
                p -> size(p, BuildingType.FOUNTAIN, 45, 45, 26).set(Params.FOUNTAIN, Params.Fountain.PALACE).set(Params.STONE, Stone.CHALK).set(Params.LIGHTING, Params.Lighting.BRIGHT));
        add("wallfountain", "Wall fountain", "A spout in a carved niche over a stone trough, to set against a wall in a street or a yard.",
                p -> size(p, BuildingType.FOUNTAIN, 9, 9, 9).set(Params.FOUNTAIN, Params.Fountain.WALL).set(Params.LIGHTING, Params.Lighting.BRIGHT));
        add("washhouse", "Wash house", "A long pool with sloping stones to scrub on, under a tiled roof on oak posts, open on every side.",
                p -> size(p, BuildingType.FOUNTAIN, 21, 21, 13).set(Params.FOUNTAIN, Params.Fountain.WASH_HOUSE).set(Params.LIGHTING, Params.Lighting.BRIGHT));
        add("villagewell", "Village well", "A stone curb and a jar on a windlass under a little shingled roof. A ladder goes down the shaft to a cool store round the water.",
                p -> size(p, BuildingType.FOUNTAIN, 9, 9, 10).set(Params.FOUNTAIN, Params.Fountain.WELL).set(Params.LIGHTING, Params.Lighting.BRIGHT));
        add("wellhouse", "Well house", "A well under a stone roof with four gables, open through an arch on each side, over a cistern with a shrine.",
                p -> size(p, BuildingType.FOUNTAIN, 13, 13, 13).set(Params.FOUNTAIN, Params.Fountain.WELL_HOUSE).set(Params.LIGHTING, Params.Lighting.BRIGHT));
    }

    private static BuildingParams size(BuildingParams p, BuildingType type, int[] lwh) {
        return size(p, type, lwh[0], lwh[1], lwh[2]);

    }

    private static BuildingParams size(BuildingParams p, BuildingType type, int length, int width, int height) {
        return p.set(Params.TYPE, type).set(Params.LENGTH, length).set(Params.WIDTH, width).set(Params.HEIGHT, height);
    }

    private Presets() {
    }

    private static void add(String id, String name, String description, Consumer<BuildingParams> apply) {
        BY_ID.put(id, new Preset(id, name, description, apply));
    }

    public static Preset get(String id) {
        Preset p = BY_ID.get(id);
        return p != null ? p : BY_ID.get("parish");
    }

    public static boolean exists(String id) {
        return BY_ID.containsKey(id);
    }

    public static List<Preset> all() {
        return Collections.unmodifiableList(new ArrayList<>(BY_ID.values()));
    }
}
