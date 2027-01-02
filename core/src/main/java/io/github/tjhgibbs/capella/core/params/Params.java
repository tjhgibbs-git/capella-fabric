package io.github.tjhgibbs.capella.core.params;

import io.github.tjhgibbs.capella.core.params.Param.Category;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Every building setting, in GUI order. Presets override the defaults. Each maps onto one field
 * of the ported {@code PlanParams} (see {@code CathedralGenerator.planOf}); the defaults are
 * Capella's {@code DEFAULT_PLAN}, less the crypt.
 */
public final class Params {
    private static final Map<String, Param<?>> BY_KEY = new LinkedHashMap<>();

    // ---- Size ----------------------------------------------------------------------------------
    public static final Param.Choice<BuildingType> TYPE = reg(new Param.Choice<>("type", "Building", Category.SIZE, BuildingType.class, BuildingType.CATHEDRAL));
    /** Blocks, west face to east face. The legal range depends on the type: see {@link #range}. */
    public static final Param.Int LENGTH = reg(new Param.Int("length", "Length", Category.SIZE, 5, 240, 104));
    /** Blocks: the nave's outer width (a tower's side). */
    public static final Param.Int WIDTH = reg(new Param.Int("width", "Width", Category.SIZE, 3, 100, 52));
    /** Blocks: the nave's eaves above the floor (a tower's height). */
    public static final Param.Int HEIGHT = reg(new Param.Int("height", "Height", Category.SIZE, 5, 160, 63));

    public enum HouseRoof { GABLE, STEEP, HIP, GAMBREL }
    public enum HouseLayout { ORIGINAL, REAR_ELL, MANOR }
    public static final Param.Choice<HouseRoof> HOUSE_ROOF = reg(new Param.Choice<>("house_roof", "Main roof", Category.STYLE, HouseRoof.class, HouseRoof.GABLE));
    public static final Param.Choice<HouseLayout> HOUSE_LAYOUT = reg(new Param.Choice<>("house_layout", "House plan", Category.PLAN, HouseLayout.class, HouseLayout.ORIGINAL));
    public enum HouseCladding { PALE_OAK, BRICK, SPRUCE, BIRCH }
    /** Farmhouse walls. */
    public static final Param.Choice<HouseCladding> HOUSE_CLADDING = reg(new Param.Choice<>("house_cladding", "Walls", Category.STYLE, HouseCladding.class, HouseCladding.PALE_OAK));
    /** Farmhouse storeys, the ground floor included. */
    public static final Param.Int HOUSE_STOREYS = reg(new Param.Int("house_storeys", "Storeys", Category.SIZE, 2, 4, 2));

    public enum Garth { WELL, FOUNTAIN, TREE, LAWN }
    public enum CourtShape { SQUARE, OCTAGON, HEXAGON, ROUND }
    public enum CourtTop { ROOF, TERRACE }
    /** A courtyard's plan, inside its length and width. */
    public static final Param.Choice<CourtShape> COURT_SHAPE = reg(new Param.Choice<>("court_shape", "Shape", Category.PLAN, CourtShape.class, CourtShape.SQUARE));
    /** Floors of walks, one over another. */
    public static final Param.Int COURT_FLOORS = reg(new Param.Int("court_floors", "Floors", Category.ELEVATION, 1, 4, 1));
    /** A pitched roof, or a terrace to walk on. */
    public static final Param.Choice<CourtTop> COURT_TOP = reg(new Param.Choice<>("court_top", "Top", Category.ELEVATION, CourtTop.class, CourtTop.ROOF));
    /** What stands in the middle of a courtyard. */
    public static final Param.Choice<Garth> GARTH = reg(new Param.Choice<>("garth", "Centrepiece", Category.PLAN, Garth.class, Garth.FOUNTAIN));

    public enum PartRoof {
        HIP, GABLE,
        /** A gable over every bay, on all four sides. */
        GABLES,
        SPIRE, FLAT
    }
    public enum PartWindows {
        TRACERY, LANCETS, SLITS,
        /** Mostly blank wall: framed lit pairs low down, single tall slits above, a lit eye under the eaves. */
        SPARSE,
        BLIND
    }
    public enum Buttresses {
        NONE,
        /** Flying from the two long flanks, clear of the ends. */
        FLANKS,
        /** From all four sides. */
        ALL
    }
    public enum Turrets {
        NONE,
        /** Corbelled out near the top. */
        CORNERS,
        /** Up from the ground. */
        FULL
    }
    public enum GridTowers { EQUAL, RISING, FALLING, LOW }
    public static final Param.Choice<PartRoof> PART_ROOF = reg(new Param.Choice<>("part_roof", "Roof", Category.ELEVATION, PartRoof.class, PartRoof.GABLE));
    public static final Param.Choice<PartWindows> PART_WINDOWS = reg(new Param.Choice<>("part_windows", "Windows", Category.STYLE, PartWindows.class, PartWindows.TRACERY));
    /** Window storeys in a part's walls. */
    public static final Param.Int PART_STAGES = reg(new Param.Int("part_stages", "Stages", Category.ELEVATION, 1, 8, 1));
    /** Blocks set one on another, each narrower. */
    public static final Param.Int PART_TIERS = reg(new Param.Int("part_tiers", "Tiers", Category.ELEVATION, 1, 4, 2));
    public static final Param.Bool PART_FLOORS = reg(new Param.Bool("part_floors", "Floors at each stage", Category.INTERIOR, false));
    public static final Param.Choice<Buttresses> BUTTRESSES = reg(new Param.Choice<>("flyers", "Flying buttresses", Category.TOWERS, Buttresses.class, Buttresses.NONE));
    public static final Param.Choice<Turrets> TURRETS = reg(new Param.Choice<>("turrets", "Corner turrets", Category.TOWERS, Turrets.class, Turrets.NONE));
    public static final Param.Bool ROSE = reg(new Param.Bool("rose", "Rose windows", Category.STYLE, true));
    /** Crossings from west to east: how many transepts there are. */
    public static final Param.Int GRID_NAVES_ALONG = reg(new Param.Int("grid_along", "Transepts", Category.PLAN, 1, 6, 3));
    /** Crossings from north to south: how many naves there are. */
    public static final Param.Int GRID_NAVES_ACROSS = reg(new Param.Int("grid_across", "Naves", Category.PLAN, 1, 6, 3));
    public static final Param.Int GRID_SPAN = reg(new Param.Int("grid_span", "Crossing to crossing", Category.PLAN, 28, 64, 40));
    public static final Param.Int GRID_TOWER = reg(new Param.Int("grid_tower", "Tower height", Category.TOWERS, 0, 80, 20));
    public static final Param.Choice<GridTowers> GRID_TOWERS = reg(new Param.Choice<>("grid_towers", "Towers", Category.TOWERS, GridTowers.class, GridTowers.RISING));

    /** What roofs are covered with: the stone's own covering, or one of these whatever the stone. */
    public enum Roofing { MATCH, SLATE, RED, TILE, COPPER, TEAL }
    /** Light on the outside walls after dark. */
    public enum Floodlights {
        NONE,
        /** Lanterns stood on ledges. */
        LANTERNS,
        /** Light with no lamp to be seen. */
        HIDDEN,
        /** Hidden light only under caps and collars, leaving the walls dark. */
        ACCENTS
    }
    public static final Param.Choice<Roofing> ROOFING = reg(new Param.Choice<>("roofing", "Roofs", Category.MATERIALS, Roofing.class, Roofing.MATCH));
    public static final Param.Choice<Floodlights> FLOODLIGHTS = reg(new Param.Choice<>("floodlights", "Outside lights", Category.MATERIALS, Floodlights.class, Floodlights.NONE));

    // ---- Harbour: docks, ships and dockyards (see small.Harbour) ------------------------------
    /** What the seaward end of a dock opens out into. */
    public enum DockHead { PLAIN, TEE, ELL,
        /** A light tower to climb. */
        BEACON }
    public enum Sails { SET, FURLED, NONE }
    public enum Sailcloth { PLAIN, STRIPED, CROSS, TANNED }
    public enum ShipTimber { OAK, SPRUCE, DARK_OAK, PALE_OAK }
    /** Which side a ship lies alongside, and so where her gangplank goes out. */
    public enum Mooring { NONE, PORT, STARBOARD }
    /** How far the ship on the stocks has got. */
    public enum HullStage { EMPTY, KEEL, FRAMES, PLANKED }
    /** Blocks from the water to the working level, shared by docks, yards and gangplanks so that they meet. */
    public static final Param.Int QUAY_HEIGHT = reg(new Param.Int("quay_height", "Quay height", Category.ELEVATION, 1, 9, 2));
    public static final Param.Choice<DockHead> DOCK_HEAD = reg(new Param.Choice<>("dock_head", "Seaward end", Category.PLAN, DockHead.class, DockHead.PLAIN));
    /** Finger piers along each side. */
    public static final Param.Int DOCK_BERTHS = reg(new Param.Int("dock_berths", "Finger piers", Category.PLAN, 0, 6, 0));
    public static final Param.Int BERTH_LENGTH = reg(new Param.Int("berth_length", "Finger length", Category.PLAN, 7, 45, 17));
    public static final Param.Bool DOCK_SHEDS = reg(new Param.Bool("dock_sheds", "Sheds", Category.PLAN, true));
    public static final Param.Bool DOCK_VAULTS = reg(new Param.Bool("dock_vaults", "Vaults below", Category.INTERIOR, true));
    public static final Param.Bool CRANE = reg(new Param.Bool("crane", "Crane", Category.PLAN, true));
    public static final Param.Choice<Sails> SAILS = reg(new Param.Choice<>("sails", "Sails", Category.STYLE, Sails.class, Sails.SET));
    public static final Param.Choice<Sailcloth> SAILCLOTH = reg(new Param.Choice<>("sailcloth", "Sailcloth", Category.STYLE, Sailcloth.class, Sailcloth.PLAIN));
    public static final Param.Choice<ShipTimber> SHIP_TIMBER = reg(new Param.Choice<>("ship_timber", "Timber", Category.MATERIALS, ShipTimber.class, ShipTimber.OAK));
    public static final Param.Choice<Mooring> MOORING = reg(new Param.Choice<>("mooring", "Gangplank", Category.PLAN, Mooring.class, Mooring.NONE));
    public static final Param.Choice<HullStage> HULL_STAGE = reg(new Param.Choice<>("hull_stage", "Ship on the stocks", Category.PLAN, HullStage.class, HullStage.FRAMES));
    /** Halls side by side, each with its own water gate. */
    public static final Param.Int HALL_BAYS = reg(new Param.Int("hall_bays", "Halls", Category.PLAN, 1, 6, 2));

    /** Signed percentage grade along the bridge, quantised to walkable half-block terraces. */
    public static final Param.Int BRIDGE_SLOPE = reg(new Param.Int("bridge_slope", "Slope (%)", Category.PLAN, -25, 25, 0));
    /** Relative heading in 22.5 degree steps; placement quarter-turns are added to it. */
    public static final Param.Int BRIDGE_HEADING = reg(new Param.Int("bridge_heading", "Heading (x 22.5°)", Category.PLAN, 0, 15, 0));
    /** Gothic bridge: stacked arcades. Each tier below the deck can carry a gallery walkway. */
    public static final Param.Int BRIDGE_TIERS = reg(new Param.Int("bridge_tiers", "Arcade tiers", Category.ELEVATION, 1, 3, 1));
    /** Gothic bridge: blocks per tier above the lowest; the lowest arcade takes the remaining height. */
    public static final Param.Int BRIDGE_TIER_HEIGHT = reg(new Param.Int("bridge_tier_height", "Upper tier height", Category.ELEVATION, 7, 24, 12));
    /** Gothic bridge: the target clear span of the lowest arches; upper tiers may subdivide it. */
    public static final Param.Int BRIDGE_SPAN = reg(new Param.Int("bridge_span", "Arch span", Category.ELEVATION, 5, 25, 11));
    public static final Param.Choice<BridgeArch> BRIDGE_ARCH = reg(new Param.Choice<>("bridge_arch", "Arch form", Category.STYLE, BridgeArch.class, BridgeArch.EQUILATERAL));
    public static final Param.Choice<BridgeWalkways> BRIDGE_WALKWAYS = reg(new Param.Choice<>("bridge_walkways", "Walkways", Category.PLAN, BridgeWalkways.class, BridgeWalkways.DECK));
    public static final Param.Choice<BridgeParapet> BRIDGE_PARAPET = reg(new Param.Choice<>("bridge_parapet", "Parapet", Category.STYLE, BridgeParapet.class, BridgeParapet.SOLID));
    public static final Param.Choice<Cutwaters> CUTWATERS = reg(new Param.Choice<>("cutwaters", "Cutwaters", Category.STYLE, Cutwaters.class, Cutwaters.REFUGES));
    /** Gothic bridge: what stands on the deck, over piers made broad enough to carry it. */
    public static final Param.Choice<BridgeBuildings> BRIDGE_BUILDINGS = reg(new Param.Choice<>("bridge_buildings", "On the bridge", Category.TOWERS, BridgeBuildings.class, BridgeBuildings.NONE));

    public static final Param.Int FLOOR_HEIGHT = reg(new Param.Int("floor_height", "Floor spacing", Category.INTERIOR, 5, 12, 7));
    public static final Param.Bool VARY_FLOORS = reg(new Param.Bool("vary_floor_heights", "Vary floor heights", Category.INTERIOR, true));
    public static final Param.Bool WALKABLE = reg(new Param.Bool("walkable", "Wall walk", Category.PLAN, true));
    /** How a castle tower's floors are reached: the stair promenade, a ladder shaft, both, or neither. */
    public static final Param.Choice<Access> ACCESS = reg(new Param.Choice<>("access", "Access", Category.INTERIOR, Access.class, Access.STAIRS));
    /** The timber rail beside tower stair flights and round a barracks stairwell. */
    public static final Param.Bool HANDRAILS = reg(new Param.Bool("handrails", "Stair handrails", Category.INTERIOR, false));

    /** Square keep: the guarded outside stair to the hall, the tops of the corner turrets, and timber galleries hung outside the parapet. */
    public static final Param.Bool FOREBUILDING = reg(new Param.Bool("forebuilding", "Forebuilding", Category.PLAN, false));
    public static final Param.Choice<TurretTops> TURRET_TOPS = reg(new Param.Choice<>("turret_tops", "Turret tops", Category.TOWERS, TurretTops.class, TurretTops.BATTLEMENTS));
    public static final Param.Bool HOARDING = reg(new Param.Bool("hoarding", "Timber hoarding", Category.TOWERS, false));

    public static final Param.Bool GATEHOUSE = reg(new Param.Bool("gatehouse", "Gatehouse", Category.PLAN, false));
    public static final Param.Num GATE_POSITION = reg(new Param.Num("gate_position", "Gatehouse position", Category.PLAN, 0.0, 1.0, 0.01, 0.5));
    public static final Param.Choice<GateTower> GATE_TOWERS = reg(new Param.Choice<>("gate_towers", "Gate towers", Category.TOWERS, GateTower.class, GateTower.SQUARE));
    public static final Param.Choice<GateArch> GATE_ARCH = reg(new Param.Choice<>("gate_arch", "Gate arch", Category.PLAN, GateArch.class, GateArch.POINTED));
    public static final Param.Choice<GateStyle> GATE_STYLE = reg(new Param.Choice<>("gate_style", "Gate", Category.PLAN, GateStyle.class, GateStyle.OPEN));

    // ---- Plan ----------------------------------------------------------------------------------
    public static final Param.Choice<Belfry> BELFRY = reg(new Param.Choice<>("belfry", "Bell", Category.PLAN, Belfry.class, Belfry.BELLCOTE));
    public static final Param.Bool PORCH = reg(new Param.Bool("porch", "Porch", Category.PLAN, true));
    public static final Param.Int BAY_WIDTH = reg(new Param.Int("bay_width", "Bay width", Category.PLAN, 8, 14, 10));
    public static final Param.Int AISLES = reg(new Param.Int("aisles", "Aisles", Category.PLAN, 0, 2, 1));
    public static final Param.Choice<Transepts> TRANSEPTS = reg(new Param.Choice<>("transepts", "Transepts", Category.PLAN, Transepts.class, Transepts.ONE));
    /** Where the (first) crossing stands: the share of the nave bays west of it. */
    public static final Param.Num TRANSEPT_AT = reg(new Param.Num("transept_at", "Crossing position", Category.PLAN, 0.0, 1.0, 0.01, 0.58));
    public static final Param.Int TRANSEPT_ARMS = reg(new Param.Int("transept_arms", "Transept arms (bays)", Category.PLAN, 1, 4, 2));
    public static final Param.Choice<Chevet> CHEVET = reg(new Param.Choice<>("chevet", "East end", Category.PLAN, Chevet.class, Chevet.APSE));
    public static final Param.Choice<Chapels> CHAPELS = reg(new Param.Choice<>("chapels", "Chapels", Category.PLAN, Chapels.class, Chapels.AISLE));

    // ---- Elevation -----------------------------------------------------------------------------
    public static final Param.Int STOREYS = reg(new Param.Int("storeys", "Nave storeys", Category.ELEVATION, 2, 3, 3));
    public static final Param.Choice<Covering> COVERING = reg(new Param.Choice<>("covering", "Nave ceiling", Category.ELEVATION, Covering.class, Covering.VAULT));
    public static final Param.Choice<VaultType> VAULT = reg(new Param.Choice<>("vault", "Vault", Category.ELEVATION, VaultType.class, VaultType.QUADRIPARTITE));

    // ---- Towers --------------------------------------------------------------------------------
    public static final Param.Int WEST_TOWERS = reg(new Param.Int("west_towers", "West towers", Category.TOWERS, 0, 2, 2));
    public static final Param.Int WEST_TOWER_HEIGHT = reg(new Param.Int("west_tower_height", "West tower height", Category.TOWERS, 12, 200, 66));
    public static final Param.Choice<Cap> TOWER_CAP = reg(new Param.Choice<>("tower_cap", "West tower top", Category.TOWERS, Cap.class, Cap.SPIRE));
    public static final Param.Bool CROSSING_TOWER = reg(new Param.Bool("crossing_tower", "Crossing tower", Category.TOWERS, true));
    public static final Param.Int CROSSING_HEIGHT = reg(new Param.Int("crossing_height", "Crossing tower height", Category.TOWERS, 12, 120, 28));
    public static final Param.Choice<Cap> CROSSING_CAP = reg(new Param.Choice<>("crossing_cap", "Crossing tower top", Category.TOWERS, Cap.class, Cap.SPIRE));
    /** The stair turret beside the west front: off keeps the front symmetrical. */
    public static final Param.Bool STAIR_TURRET = reg(new Param.Bool("stair_turret", "Stair turret", Category.TOWERS, false));
    public static final Param.Choice<TowerAt> CROSSING_AT = reg(new Param.Choice<>("crossing_at", "Crossing towers", Category.TOWERS, TowerAt.class, TowerAt.PRINCIPAL));


    // ---- Style ---------------------------------------------------------------------------------
    /** 0 = round (romanesque), 1 = steeply pointed. */
    public static final Param.Num ARCH_PROFILE = reg(new Param.Num("arch_profile", "Arches: round to pointed", Category.STYLE, 0.0, 1.0, 0.01, 0.7));
    public static final Param.Choice<PierForm> PIER_FORM = reg(new Param.Choice<>("pier_form", "Piers", Category.STYLE, PierForm.class, PierForm.COMPOUND));
    public static final Param.Choice<Tracery> TRACERY = reg(new Param.Choice<>("tracery", "Window tracery", Category.STYLE, Tracery.class, Tracery.BAR));
    /** What fills the windows of towers and garrison buildings (see {@code detail.Finish}). */
    public static final Param.Choice<Windows> WINDOWS = reg(new Param.Choice<>("windows", "Windows", Category.STYLE, Windows.class, Windows.GLASS));

    // ---- Interior ------------------------------------------------------------------------------
    /** Pews, pulpit, font, choir screen and stalls, altar, chandeliers, the patterned floor. */
    public static final Param.Bool FURNISHINGS = reg(new Param.Bool("furnishings", "Furnishings", Category.INTERIOR, true));
    /** A spiral stair at the west end of each outer aisle, up to the gallery over it. */
    public static final Param.Bool GALLERY_STAIRS = reg(new Param.Bool("gallery_stairs", "Gallery stairs", Category.INTERIOR, true));
    /** Carved bosses where the high vault's ribs cross. */
    public static final Param.Bool VAULT_BOSSES = reg(new Param.Bool("vault_bosses", "Vault bosses", Category.INTERIOR, true));
    /** Floors, stairs and a roof-space walk through a cathedral's towers. Off leaves the shafts empty. */
    public static final Param.Bool TOWER_ROOMS = reg(new Param.Bool("tower_rooms", "Tower rooms", Category.INTERIOR, true));
    /** A nave and transepts at one height, or sunk bays either side of a level way. */
    public static final Param.Choice<FloorTiers> FLOOR_TIERS = reg(new Param.Choice<>("floor_tiers", "Floor", Category.INTERIOR, FloorTiers.class, FloorTiers.TIERED));
    /**
     * Whether furnishings may be blocks a survival player can use: workstations, storage, beds,
     * hay, books. Off, each is replaced by a lookalike with no use (see detail.Finish).
     */
    public static final Param.Bool FUNCTIONAL_BLOCKS = reg(new Param.Bool("functional_blocks", "Usable blocks", Category.INTERIOR, false));
    /** Every building's light sources: none, as placed (bright), or soul flames and fewer candles (dim). */
    public static final Param.Choice<Lighting> LIGHTING = reg(new Param.Choice<>("lighting", "Lighting", Category.INTERIOR, Lighting.class, Lighting.DIM));

    // ---- Materials -----------------------------------------------------------------------------
    public static final Param.Choice<Stone> STONE = reg(new Param.Choice<>("stone", "Stone", Category.MATERIALS, Stone.class, Stone.LIMESTONE));
    /** How far a building has fallen down: see ruin.Ruin. The seed decides where. */
    public static final Param.Choice<Ruination> RUINATION = reg(new Param.Choice<>("ruination", "Ruination", Category.MATERIALS, Ruination.class, Ruination.INTACT));

    /** What a lighthouse is painted, so that sailors can tell it by day. */
    public enum LighthousePaint { RED_BANDS, BLACK_BANDS, SPIRAL, WHITE, STONE }
    public static final Param.Choice<LighthousePaint> LIGHTHOUSE_PAINT = reg(new Param.Choice<>("lighthouse_paint", "Daymark", Category.STYLE, LighthousePaint.class, LighthousePaint.RED_BANDS));
    /** How a fountain is built: see small.Fountains. */
    public enum Fountain {
        MARKET, TIERED,
        /** Wells: a curb over a shaft, under a shingled roof on two posts or an arcaded stone house. */
        WELL, WELL_HOUSE,
        /** The showpiece before a palace: see small.PalaceFountain. */
        PALACE,
        /** For streets and yards: a spout in a wall over a trough, and a roofed pool to do the washing in. */
        WALL, WASH_HOUSE;

        public boolean well() {
            return this == WELL || this == WELL_HOUSE;
        }
    }
    public static final Param.Choice<Fountain> FOUNTAIN = reg(new Param.Choice<>("fountain", "Fountain", Category.PLAN, Fountain.class, Fountain.MARKET));
    public static final Param.Bool KEEPERS_HOUSE = reg(new Param.Bool("keepers_house", "Keeper's house", Category.PLAN, true));

    private Params() {
    }

    private static <P extends Param<?>> P reg(P p) {
        if (BY_KEY.put(p.key(), p) != null) {
            throw new IllegalStateException("duplicate param " + p.key());
        }
        return p;
    }

    public static Param<?> byKey(String key) {
        return BY_KEY.get(key);
    }

    public static List<Param<?>> all() {
        return Collections.unmodifiableList(List.copyOf(BY_KEY.values()));
    }

    public static List<Param<?>> in(Category c) {
        return BY_KEY.values().stream().filter(p -> p.category() == c).toList();
    }

    // ---- Which settings apply, and their ranges, by building type ------------------------------

    /** The size sliders' range for a type: {min, max}. */
    public static int[] range(Param.Int p, BuildingType type) {
        if (p != LENGTH && p != WIDTH && p != HEIGHT) return new int[]{p.min(), p.max()};
        int i = p == LENGTH ? 0 : p == WIDTH ? 1 : 2;
        return switch (type) {
            case JETTY -> new int[][]{{9, 129}, {3, 13}, {3, 32}}[i];
            case QUAY -> new int[][]{{17, 161}, {9, 41}, {3, 32}}[i];
            case SAILBOAT -> new int[][]{{9, 19}, {3, 7}, {8, 24}}[i];
            case COG -> new int[][]{{19, 49}, {7, 15}, {18, 48}}[i];
            case CARAVEL -> new int[][]{{27, 65}, {7, 17}, {22, 60}}[i];
            case CARRACK -> new int[][]{{45, 121}, {13, 31}, {36, 100}}[i];
            case SLIPWAY -> new int[][]{{33, 129}, {17, 61}, {8, 24}}[i];
            case BOATHALL -> new int[][]{{25, 97}, {11, 31}, {8, 30}}[i];
            case WAREHOUSE -> new int[][]{{17, 73}, {11, 33}, {5, 35}}[i];
            case BOATHOUSE -> new int[][]{{15, 31}, {11, 17}, {9, 9}}[i];
            case TOWNHOUSE, COTTAGE, FARMHOUSE, CABIN, FISHER_COTTAGE, MANOR_HOUSE, COACHING_INN -> new int[]{defaultSize(type)[i], defaultSize(type)[i]};
            case LIGHTHOUSE -> new int[][]{{11, 25}, {11, 25}, {18, 80}}[i];
            case FOUNTAIN -> new int[][]{{7, 49}, {7, 49}, {7, 30}}[i];
            case TIMBER_LIGHTHOUSE -> new int[][]{{11, 21}, {11, 21}, {18, 48}}[i];
            case PHAROS -> new int[][]{{11, 33}, {11, 33}, {24, 96}}[i];
            case GOTHIC_BRIDGE -> new int[][]{{17, 129}, {5, 17}, {5, 48}}[i];
            case SUSPENSION_BRIDGE, STONE_VIADUCT, TIMBER_TRESTLE -> new int[][]{{17, 129}, {5, 17}, {5, 32}}[i];
            case CHAPEL -> new int[][]{{13, 45}, {9, 19}, {5, 14}}[i];
            case PARISH -> new int[][]{{28, 80}, {11, 25}, {6, 16}}[i];
            case TOWN_CHURCH -> new int[][]{{48, 90}, {23, 37}, {14, 22}}[i];
            case ROUND_CHURCH -> new int[][]{{34, 60}, {21, 35}, {20, 30}}[i];
            case STAVE_CHURCH -> new int[][]{{27, 45}, {17, 27}, {15, 23}}[i];
            case TOWER -> new int[][]{{5, 13}, {5, 13}, {16, 48}}[i];
            case ABBEY -> new int[][]{{44, 110}, {34, 48}, {30, 60}}[i];
            case COURTYARD -> new int[][]{{17, 81}, {17, 81}, {5, 12}}[i];
            case GREAT_HALL -> new int[][]{{15, 121}, {11, 41}, {8, 80}}[i];
            case ROSE_FRONT -> new int[][]{{5, 5}, {17, 61}, {16, 80}}[i];
            case GATE_FRONT -> new int[][]{{13, 41}, {29, 81}, {24, 90}}[i];
            case GABLED_KEEP -> new int[][]{{21, 81}, {21, 81}, {30, 180}}[i];
            case TIERED_SPIRE -> new int[][]{{15, 61}, {15, 61}, {30, 180}}[i];
            case STATELY_TOWER -> new int[][]{{15, 35}, {15, 35}, {40, 160}}[i];
            case BUTTRESS_ROW -> new int[][]{{8, 25}, {3, 81}, {12, 90}}[i];
            case CROSSING_GRID -> new int[][]{{1, 1}, {11, 25}, {12, 40}}[i];
            case CATHEDRAL -> new int[][]{{70, 240}, {40, 100}, {24, 80}}[i];
            case SENTRY_TOWER, TIMBER_WATCHTOWER -> new int[][]{{7, 13}, {7, 13}, {8, 32}}[i];
            case BARRACKS, STABLES -> new int[][]{{15, 65}, {9, 21}, {5, 24}}[i];
            case SQUARE_KEEP, ROUND_WATCHTOWER, GOTHIC_TURRET -> new int[][]{{13, 35}, {13, 35}, {12, 96}}[i];
            case CURTAIN_WALL, ARCADED_WALL, PLAIN_WALL -> new int[][]{{9, 160}, {5, 11}, {5, 40}}[i];
            case GREAT_TOWER -> new int[][]{{13, 31}, {13, 31}, {40, 160}}[i];
        };
    }

    /** A sensible starting size for a type: length, width, height. */
    public static int[] defaultSize(BuildingType type) {
        return switch (type) {
            case SUSPENSION_BRIDGE, GOTHIC_BRIDGE, STONE_VIADUCT, TIMBER_TRESTLE -> new int[]{49, 9, 12};
            case JETTY -> new int[]{41, 5, 8};
            case QUAY -> new int[]{65, 17, 8};
            case SAILBOAT -> new int[]{13, 5, 13};
            case COG -> new int[]{31, 11, 31};
            case CARAVEL -> new int[]{43, 11, 35};
            case CARRACK -> new int[]{73, 19, 60};
            case SLIPWAY -> new int[]{65, 31, 12};
            case BOATHALL -> new int[]{45, 17, 14};
            case WAREHOUSE -> new int[]{33, 17, 15};
            case BOATHOUSE -> new int[]{19, 13, 9};
            case TOWNHOUSE -> new int[]{14, 9, 10};
            case COTTAGE -> new int[]{11, 9, 5};
            case FARMHOUSE -> new int[]{11, 17, 9};
            case CABIN -> new int[]{9, 15, 5};
            case FISHER_COTTAGE -> new int[]{11, 9, 8};
            case MANOR_HOUSE -> new int[]{17, 33, 10};
            case COACHING_INN -> new int[]{23, 27, 10};
            case LIGHTHOUSE -> new int[]{17, 17, 42};
            case FOUNTAIN -> new int[]{13, 13, 11};
            case TIMBER_LIGHTHOUSE -> new int[]{15, 15, 28};
            case PHAROS -> new int[]{21, 21, 60};
            case CHAPEL -> new int[]{25, 11, 9};
            case PARISH -> new int[]{46, 15, 12};
            case TOWN_CHURCH -> new int[]{66, 29, 16};
            case ROUND_CHURCH -> new int[]{46, 27, 23};
            case STAVE_CHURCH -> new int[]{34, 23, 17};
            case TOWER -> new int[]{9, 9, 30};
            case ABBEY -> new int[]{90, 40, 44};
            case COURTYARD -> new int[]{33, 33, 6};
            case GREAT_HALL -> new int[]{49, 19, 18};
            case ROSE_FRONT -> new int[]{5, 29, 34};
            case GATE_FRONT -> new int[]{19, 43, 42};
            case GABLED_KEEP -> new int[]{41, 41, 100};
            case TIERED_SPIRE -> new int[]{29, 29, 90};
            case STATELY_TOWER -> new int[]{19, 19, 66};
            case BUTTRESS_ROW -> new int[]{12, 25, 32};
            case CROSSING_GRID -> new int[]{1, 15, 18};
            case CATHEDRAL -> new int[]{104, 52, 63};
            case GREAT_TOWER -> new int[]{21, 21, 84};
            case SENTRY_TOWER -> new int[]{9, 9, 16};
            case TIMBER_WATCHTOWER -> new int[]{9, 9, 18};
            case BARRACKS -> new int[]{29, 13, 10};
            case STABLES -> new int[]{29, 13, 9};
            case SQUARE_KEEP -> new int[]{23, 23, 32};
            case ROUND_WATCHTOWER -> new int[]{17, 17, 36};
            case GOTHIC_TURRET -> new int[]{17, 17, 44};
            case CURTAIN_WALL, ARCADED_WALL, PLAIN_WALL -> new int[]{40, 5, 12};
        };
    }

    /** Whether a setting means anything for this type (the GUI hides the rest). */
    public static boolean applies(Param<?> p, BuildingType type) {
        if (p == RUINATION) return true;
        if (p == FUNCTIONAL_BLOCKS) return usable(type);
        if (type.harbour()) return harbour(p, type);
        if (type == BuildingType.FOUNTAIN) return p == TYPE || p == FOUNTAIN || p == WIDTH || p == HEIGHT || p == STONE || p == LIGHTING;
        if (type.lighthouse()) return p == TYPE || p == WIDTH || p == HEIGHT || p == LIGHTHOUSE_PAINT && type == BuildingType.LIGHTHOUSE || p == KEEPERS_HOUSE && type != BuildingType.PHAROS || p == FURNISHINGS || p == LIGHTING;
        if (p == LIGHTHOUSE_PAINT || p == KEEPERS_HOUSE || p == FOUNTAIN) return false;
        if (p == SHIP_TIMBER && type == BuildingType.STAVE_CHURCH) return true;
        if (harbourOnly(p)) return false;
        if (p == ROOFING || p == FLOODLIGHTS) return type.group != Group.HOUSES && !type.bridge();
        if (type.group == Group.PARTS) {
            if (p == TYPE || p == HEIGHT || p == WIDTH || p == STONE || p == LIGHTING || p == PART_WINDOWS) return p != PART_WINDOWS && p != LIGHTING || type != BuildingType.STATELY_TOWER && type != BuildingType.BUTTRESS_ROW || p == LIGHTING && type == BuildingType.STATELY_TOWER;
            boolean grid = type == BuildingType.CROSSING_GRID;
            if (p == LENGTH) return !grid && type != BuildingType.TIERED_SPIRE && type != BuildingType.STATELY_TOWER && type != BuildingType.ROSE_FRONT;
            if (p == FURNISHINGS) return type == BuildingType.GREAT_HALL || roomy(type);
            if (p == PART_FLOORS) return type == BuildingType.GREAT_HALL;
            if (p == PART_STAGES) return type == BuildingType.GREAT_HALL || type == BuildingType.GABLED_KEEP || type == BuildingType.GATE_FRONT || type == BuildingType.STATELY_TOWER;
            if (p == PART_TIERS) return type == BuildingType.GABLED_KEEP || type == BuildingType.TIERED_SPIRE;
            if (p == PART_ROOF) return type == BuildingType.GREAT_HALL || type == BuildingType.GABLED_KEEP || grid;
            if (p == BUTTRESSES) return type == BuildingType.GREAT_HALL || type == BuildingType.GABLED_KEEP;
            if (p == TURRETS) return type != BuildingType.BUTTRESS_ROW && type != BuildingType.ROSE_FRONT && type != BuildingType.GATE_FRONT;
            if (p == ROSE) return type == BuildingType.GREAT_HALL || type == BuildingType.GABLED_KEEP || grid;
            return grid && gridOnly(p);
        }
        if (partOnly(p)) return false;
        if (type.group == Group.HOUSES) return p == TYPE || p == FURNISHINGS || p == HOUSE_ROOF
                || p == HOUSE_LAYOUT && (type == BuildingType.TOWNHOUSE || type == BuildingType.COTTAGE || type == BuildingType.FARMHOUSE)
                || type == BuildingType.FARMHOUSE && (p == HOUSE_CLADDING || p == HOUSE_STOREYS);
        if (type == BuildingType.COURTYARD) return p == TYPE || p == LENGTH || p == WIDTH || p == HEIGHT || p == GARTH
                || p == COURT_SHAPE || p == COURT_FLOORS || p == COURT_TOP
                || p == TRACERY || p == FURNISHINGS || p == LIGHTING || p == STONE;
        if (p == GARTH || p == COURT_SHAPE || p == COURT_FLOORS || p == COURT_TOP) return false;
        if (p == HOUSE_ROOF || p == HOUSE_LAYOUT || p == HOUSE_CLADDING || p == HOUSE_STOREYS) return false;
        boolean small = !type.cathedralPlan();
        if (p == TYPE || p == WIDTH || p == HEIGHT || p == STONE || p == LIGHTING) return true;
        if (gothicBridgeOnly(p)) return type == BuildingType.GOTHIC_BRIDGE;
        if (type.bridge()) return p == LENGTH || p == BRIDGE_HEADING || p == BRIDGE_SLOPE || p == FURNISHINGS && type == BuildingType.GOTHIC_BRIDGE;
        if (p == BRIDGE_HEADING || p == BRIDGE_SLOPE) return false;
        if (p == WINDOWS) return glazed(type);
        if (p == FOREBUILDING || p == TURRET_TOPS || p == HOARDING) return type == BuildingType.SQUARE_KEEP;
        if (type.outbuilding()) return p == LENGTH || p == FURNISHINGS || p == HANDRAILS && type == BuildingType.BARRACKS;
        if (type.compactTower()) return p == ACCESS || p == FURNISHINGS;
        if (type.fortification()) return type.wall() ? p == LENGTH || p == FURNISHINGS || p == WALKABLE || p == GATEHOUSE || p == GATE_POSITION || p == GATE_TOWERS || p == GATE_ARCH || p == GATE_STYLE : p == ACCESS || p == HANDRAILS || p == FLOOR_HEIGHT || p == VARY_FLOORS || p == FURNISHINGS;
        if (p == GATEHOUSE || p == GATE_POSITION || p == GATE_TOWERS || p == GATE_ARCH || p == GATE_STYLE) return false;
        if (p == WALKABLE || p == ACCESS || p == HANDRAILS || p == FLOOR_HEIGHT || p == VARY_FLOORS) return false;
        if (type == BuildingType.GREAT_TOWER) return p == TOWER_CAP || p == FURNISHINGS;
        if (p == LENGTH) return type != BuildingType.TOWER;
        if (p == BELFRY) return type == BuildingType.CHAPEL || type == BuildingType.PARISH;
        if (type.detailedChurch()) return p == FURNISHINGS || type == BuildingType.TOWN_CHURCH && (p == PORCH || p == TOWER_CAP || p == TRACERY);
        if (p == PORCH) return type == BuildingType.PARISH || type == BuildingType.CHAPEL;
        if (p == TOWER_CAP) return type != BuildingType.CHAPEL;
        if (p == TRACERY) return type != BuildingType.TOWER;
        return !small;
    }

    private static boolean harbourOnly(Param<?> p) {
        return p == QUAY_HEIGHT || p == DOCK_HEAD || p == DOCK_BERTHS || p == BERTH_LENGTH || p == DOCK_SHEDS || p == DOCK_VAULTS || p == CRANE
                || p == SAILS || p == SAILCLOTH || p == SHIP_TIMBER || p == MOORING || p == HULL_STAGE || p == HALL_BAYS;
    }

    private static boolean harbour(Param<?> p, BuildingType type) {
        // A house with a house's roof, whose storeys do not stretch.
        if (type == BuildingType.BOATHOUSE) return p == TYPE || p == LENGTH || p == WIDTH || p == LIGHTING || p == QUAY_HEIGHT || p == HOUSE_ROOF || p == FURNISHINGS;
        if (p == TYPE || p == LENGTH || p == WIDTH || p == HEIGHT || p == LIGHTING) return true;
        return switch (type.group) {
            case SHIPS -> p == SAILS || p == SAILCLOTH || p == SHIP_TIMBER || type != BuildingType.SAILBOAT
                    && (p == MOORING || p == QUAY_HEIGHT || p == FURNISHINGS || p == WINDOWS);
            case DOCKS -> p == STONE || p == QUAY_HEIGHT || p == DOCK_HEAD || p == CRANE || p == DOCK_SHEDS || p == FURNISHINGS
                    || type == BuildingType.JETTY && (p == DOCK_BERTHS || p == BERTH_LENGTH) || type == BuildingType.QUAY && p == DOCK_VAULTS;
            default -> p == STONE || p == QUAY_HEIGHT || p == FURNISHINGS || p == CRANE || p == WINDOWS || p == ROOFING || p == FLOODLIGHTS
                    || type != BuildingType.WAREHOUSE && (p == HULL_STAGE || p == SHIP_TIMBER) || type == BuildingType.BOATHALL && p == HALL_BAYS;
        };
    }

    private static boolean gridOnly(Param<?> p) {
        return p == GRID_NAVES_ALONG || p == GRID_NAVES_ACROSS || p == GRID_SPAN || p == GRID_TOWER || p == GRID_TOWERS;
    }

    private static boolean partOnly(Param<?> p) {
        return gridOnly(p) || p == PART_ROOF || p == PART_WINDOWS || p == PART_STAGES || p == PART_TIERS || p == PART_FLOORS || p == TURRETS || p == BUTTRESSES || p == ROSE;
    }

    /** Whether a type is furnished with anything {@link #FUNCTIONAL_BLOCKS} would change. */
    private static boolean usable(BuildingType type) {
        return (!type.bridge() || type == BuildingType.GOTHIC_BRIDGE) && type != BuildingType.SAILBOAT
                && (type.group != Group.PARTS || roomy(type)) && type != BuildingType.FOUNTAIN;
    }

    /** The parts that are laid out as somewhere to live. */
    private static boolean roomy(BuildingType type) {
        return type == BuildingType.GABLED_KEEP || type == BuildingType.TIERED_SPIRE || type == BuildingType.STATELY_TOWER;
    }

    private static boolean gothicBridgeOnly(Param<?> p) {
        return p == BRIDGE_TIERS || p == BRIDGE_TIER_HEIGHT || p == BRIDGE_SPAN || p == BRIDGE_ARCH || p == BRIDGE_WALKWAYS || p == BRIDGE_PARAPET || p == CUTWATERS || p == BRIDGE_BUILDINGS;
    }

    /**
     * The towers and garrison buildings that have glass for {@link #WINDOWS} to change. Churches
     * keep their own glass; walls, round watchtowers and the compact towers have none
     * (their loops are open).
     */
    public static boolean glazed(BuildingType type) {
        return switch (type) {
            case TOWER, GREAT_TOWER, SQUARE_KEEP, GOTHIC_TURRET, BARRACKS, STABLES -> true;
            case COG, CARAVEL, CARRACK, SLIPWAY, BOATHALL, WAREHOUSE -> true;
            default -> false;
        };
    }

    /**
     * The values of a choice that make a difference for this type. A small church draws plain
     * lancets or traceried lights, and caps its tower with a spire, a saddleback or a parapet.
     */
    @SuppressWarnings("unchecked")
    public static <E extends Enum<E>> E[] choices(Param.Choice<E> c, BuildingType type) {
        // A compact tower has no room for a stair spiral: a ladder or nothing.
        if (c == (Param.Choice<?>) ACCESS && type.compactTower()) return (E[]) new Access[]{Access.LADDER, Access.NONE};
        if (!type.cathedralPlan()) {
            if (c == (Param.Choice<?>) TRACERY) return (E[]) new Tracery[]{Tracery.LANCET, Tracery.BAR};
            if (c == (Param.Choice<?>) TOWER_CAP) return (E[]) new Cap[]{Cap.SPIRE, Cap.SADDLEBACK, Cap.FLAT};
        }
        return c.values();
    }

    /** The handful of settings the GUI shows before "All settings", by type. */
    public static List<Param<?>> basic(BuildingType type) {
        List<Param<?>> out = new java.util.ArrayList<>(ownBasics(type));
        out.add(RUINATION);
        return List.copyOf(out);
    }

    private static List<Param<?>> ownBasics(BuildingType type) {
        return switch (type) {
            case JETTY -> List.of(TYPE, LENGTH, WIDTH, HEIGHT, QUAY_HEIGHT, DOCK_HEAD, DOCK_BERTHS, BERTH_LENGTH, DOCK_SHEDS, CRANE, STONE);
            case QUAY -> List.of(TYPE, LENGTH, WIDTH, HEIGHT, QUAY_HEIGHT, DOCK_HEAD, DOCK_VAULTS, DOCK_SHEDS, CRANE, STONE);
            case SAILBOAT -> List.of(TYPE, LENGTH, WIDTH, HEIGHT, SAILS, SAILCLOTH, SHIP_TIMBER);
            case COG, CARAVEL, CARRACK -> List.of(TYPE, LENGTH, WIDTH, HEIGHT, SAILS, SAILCLOTH, SHIP_TIMBER, MOORING, QUAY_HEIGHT, FURNISHINGS);
            case SLIPWAY -> List.of(TYPE, LENGTH, WIDTH, HEIGHT, QUAY_HEIGHT, HULL_STAGE, CRANE, FURNISHINGS, STONE);
            case BOATHALL -> List.of(TYPE, HALL_BAYS, LENGTH, WIDTH, HEIGHT, QUAY_HEIGHT, HULL_STAGE, CRANE, STONE);
            case WAREHOUSE -> List.of(TYPE, LENGTH, WIDTH, HEIGHT, QUAY_HEIGHT, CRANE, FURNISHINGS, STONE);
            case BOATHOUSE -> List.of(TYPE, LENGTH, WIDTH, QUAY_HEIGHT, HOUSE_ROOF, LIGHTING, FURNISHINGS);
            case TOWNHOUSE, COTTAGE -> List.of(TYPE, HOUSE_LAYOUT, HOUSE_ROOF, FURNISHINGS, FUNCTIONAL_BLOCKS);
            case CABIN, FISHER_COTTAGE, MANOR_HOUSE, COACHING_INN -> List.of(TYPE, HOUSE_ROOF, FURNISHINGS, FUNCTIONAL_BLOCKS);
            case TIMBER_LIGHTHOUSE -> List.of(TYPE, WIDTH, HEIGHT, KEEPERS_HOUSE, LIGHTING, FURNISHINGS);
            case PHAROS -> List.of(TYPE, WIDTH, HEIGHT, LIGHTING, FURNISHINGS);
            case LIGHTHOUSE -> List.of(TYPE, WIDTH, HEIGHT, LIGHTHOUSE_PAINT, KEEPERS_HOUSE, LIGHTING, FURNISHINGS);
            case FOUNTAIN -> List.of(TYPE, FOUNTAIN, WIDTH, HEIGHT, STONE, LIGHTING);
            case FARMHOUSE -> List.of(TYPE, HOUSE_STOREYS, HOUSE_LAYOUT, HOUSE_ROOF, HOUSE_CLADDING, FURNISHINGS, FUNCTIONAL_BLOCKS);
            case GOTHIC_BRIDGE -> List.of(TYPE, LENGTH, WIDTH, HEIGHT, BRIDGE_TIERS, BRIDGE_TIER_HEIGHT, BRIDGE_ARCH, BRIDGE_WALKWAYS, BRIDGE_BUILDINGS, BRIDGE_HEADING, BRIDGE_SLOPE, STONE);
            case SUSPENSION_BRIDGE, STONE_VIADUCT, TIMBER_TRESTLE -> List.of(TYPE, LENGTH, WIDTH, HEIGHT, BRIDGE_HEADING, BRIDGE_SLOPE, STONE);
            case CHAPEL -> List.of(TYPE, LENGTH, WIDTH, HEIGHT, BELFRY, PORCH, TRACERY, STONE);
            case PARISH -> List.of(TYPE, LENGTH, WIDTH, HEIGHT, BELFRY, TOWER_CAP, PORCH, STONE);
            case TOWN_CHURCH -> List.of(TYPE, LENGTH, WIDTH, HEIGHT, TOWER_CAP, PORCH, STONE);
            case ROUND_CHURCH -> List.of(TYPE, LENGTH, WIDTH, HEIGHT, FURNISHINGS, STONE);
            case STAVE_CHURCH -> List.of(TYPE, LENGTH, WIDTH, HEIGHT, SHIP_TIMBER, FURNISHINGS, STONE);
            case TOWER -> List.of(TYPE, WIDTH, HEIGHT, TOWER_CAP, STONE);
            case ABBEY -> List.of(TYPE, LENGTH, WIDTH, HEIGHT, CHEVET, WEST_TOWERS, FLOOR_TIERS, STONE);
            case GREAT_HALL -> List.of(TYPE, LENGTH, WIDTH, HEIGHT, PART_STAGES, PART_FLOORS, PART_ROOF, PART_WINDOWS, ROSE, BUTTRESSES, TURRETS, STONE);
            case ROSE_FRONT -> List.of(TYPE, WIDTH, HEIGHT, PART_WINDOWS, STONE);
            case GATE_FRONT -> List.of(TYPE, LENGTH, WIDTH, HEIGHT, PART_STAGES, STONE);
            case GABLED_KEEP -> List.of(TYPE, LENGTH, WIDTH, HEIGHT, PART_STAGES, PART_TIERS, PART_ROOF, PART_WINDOWS, ROSE, BUTTRESSES, TURRETS, FURNISHINGS, FUNCTIONAL_BLOCKS, STONE);
            case BUTTRESS_ROW -> List.of(TYPE, LENGTH, WIDTH, HEIGHT, STONE);
            case STATELY_TOWER -> List.of(TYPE, WIDTH, HEIGHT, PART_STAGES, TURRETS, FURNISHINGS, FUNCTIONAL_BLOCKS, STONE);
            case TIERED_SPIRE -> List.of(TYPE, WIDTH, HEIGHT, PART_TIERS, PART_WINDOWS, TURRETS, FURNISHINGS, FUNCTIONAL_BLOCKS, STONE);
            case CROSSING_GRID -> List.of(TYPE, GRID_NAVES_ACROSS, GRID_NAVES_ALONG, GRID_SPAN, WIDTH, HEIGHT, GRID_TOWERS, GRID_TOWER, PART_ROOF, PART_WINDOWS, ROSE, TURRETS, STONE);
            case COURTYARD -> List.of(TYPE, COURT_SHAPE, LENGTH, WIDTH, HEIGHT, COURT_FLOORS, COURT_TOP, GARTH, FURNISHINGS, FUNCTIONAL_BLOCKS, STONE);
            case CATHEDRAL -> List.of(TYPE, LENGTH, WIDTH, HEIGHT, AISLES, TRANSEPTS, WEST_TOWERS, FLOOR_TIERS, STONE);
            case GREAT_TOWER -> List.of(TYPE, WIDTH, HEIGHT, TOWER_CAP, FURNISHINGS, FUNCTIONAL_BLOCKS, STONE);
            case SENTRY_TOWER, TIMBER_WATCHTOWER -> List.of(TYPE, WIDTH, HEIGHT, ACCESS, STONE);
            case BARRACKS, STABLES -> List.of(TYPE, LENGTH, WIDTH, HEIGHT, FURNISHINGS, FUNCTIONAL_BLOCKS, STONE);
            case SQUARE_KEEP -> List.of(TYPE, WIDTH, HEIGHT, FLOOR_HEIGHT, VARY_FLOORS, ACCESS, FOREBUILDING, TURRET_TOPS, HOARDING, STONE);
            case ROUND_WATCHTOWER, GOTHIC_TURRET -> List.of(TYPE, WIDTH, HEIGHT, FLOOR_HEIGHT, VARY_FLOORS, ACCESS, STONE);
            case CURTAIN_WALL, ARCADED_WALL, PLAIN_WALL -> List.of(TYPE, LENGTH, WIDTH, HEIGHT, WALKABLE, GATEHOUSE, GATE_POSITION, GATE_TOWERS, GATE_ARCH, GATE_STYLE, FURNISHINGS, STONE);
        };
    }

    /** Switches type, starting the sizes from that type's defaults. */
    public static void changeType(BuildingParams bp, BuildingType type) {
        // Leaving a compact tower, whose only access is a ladder, goes back to the stair default.
        if (bp.get(TYPE).compactTower() && !type.compactTower() && bp.get(ACCESS) == Access.LADDER) bp.set(ACCESS, ACCESS.defaultValue());
        int[] d = defaultSize(type);
        bp.set(TYPE, type).set(LENGTH, d[0]).set(WIDTH, d[1]).set(HEIGHT, d[2]);
        if (type.fortification() && !type.wall()) bp.set(FLOOR_HEIGHT, switch (type) {
            case SQUARE_KEEP -> 7;
            case ROUND_WATCHTOWER -> 8;
            default -> 9;
        });
        // Stave churches are tarred.
        if (type == BuildingType.STAVE_CHURCH) bp.set(SHIP_TIMBER, ShipTimber.DARK_OAK);
        snapChoices(bp);
    }

    /** Moves any choice the type does not offer onto the first one it does. */
    public static void snapChoices(BuildingParams bp) {
        snap(bp, TRACERY);
        snap(bp, TOWER_CAP);
        snap(bp, ACCESS);
    }

    private static <E extends Enum<E>> void snap(BuildingParams bp, Param.Choice<E> c) {
        E[] allowed = choices(c, bp.get(TYPE));
        if (!java.util.Arrays.asList(allowed).contains(bp.get(c))) {
            bp.set(c, c == (Param.Choice<?>) TRACERY ? allowed[allowed.length - 1] : allowed[0]);
        }
    }

    /** Puts the size settings back inside the type's range. */
    public static void clampSizes(BuildingParams bp) {
        for (Param.Int p : List.of(LENGTH, WIDTH, HEIGHT)) {
            int[] r = range(p, bp);
            bp.set(p, Math.max(r[0], Math.min(r[1], bp.integer(p))));
        }
    }

    /** The range of a size for this very building: the type's, or less of it where its other choices leave less. */
    public static int[] range(Param.Int p, BuildingParams bp) {
        int[] r = range(p, bp.get(TYPE));
        if (bp.get(TYPE) != BuildingType.FOUNTAIN || p != WIDTH && p != HEIGHT) return r;
        boolean wide = p == WIDTH;
        return switch (bp.get(FOUNTAIN)) {
            case MARKET -> wide ? new int[]{9, 33} : new int[]{9, 24};
            // Bowls that brim over need a basin wide enough to catch them.
            case TIERED -> wide ? new int[]{15, 33} : new int[]{9, 24};
            // A well is no wider than its roof can span, and as high as that roof needs.
            case WELL -> wide ? new int[]{9, 15} : new int[]{9, 14};
            case WELL_HOUSE -> wide ? new int[]{11, 15} : new int[]{13, 18};
            case WALL -> wide ? new int[]{7, 13} : new int[]{7, 12};
            case WASH_HOUSE -> wide ? new int[]{15, 33} : new int[]{12, 16};
            case PALACE -> wide ? new int[]{37, 49} : new int[]{16, 30};
        };
    }

    // ---- Enumerations --------------------------------------------------------------------------

    /** In the GUI's order (the Building button cycles through them so), grouped as the preset list is. */
    public enum BuildingType {
        CHAPEL(Group.CHURCHES), PARISH(Group.CHURCHES),
        /** An aisled town church, a round church and a timber stave church (see small.ChurchKit). */
        TOWN_CHURCH(Group.CHURCHES), ROUND_CHURCH(Group.CHURCHES), STAVE_CHURCH(Group.CHURCHES),
        /** An abbey or collegiate church: the cathedral plan on a compact section, between the parish church and the cathedral. */
        ABBEY(Group.ABBEYS),
        /** Arcaded walks round an open court: cloisters, and courts of other shapes and more floors (see Courtyard). */
        COURTYARD(Group.ABBEYS),
        CATHEDRAL(Group.CATHEDRALS),
        /** A free-standing bell tower, parish-scale. */
        TOWER(Group.TOWERS),
        /** A free-standing tower at cathedral scale. */
        GREAT_TOWER(Group.TOWERS),
        /** Castle towers with traversable floors (see Fortification). */
        SQUARE_KEEP(Group.TOWERS), ROUND_WATCHTOWER(Group.TOWERS), GOTHIC_TURRET(Group.TOWERS),
        /** Modular castle walls with open ends for joining towers (see Fortification). */
        CURTAIN_WALL(Group.WALLS), ARCADED_WALL(Group.WALLS), PLAIN_WALL(Group.WALLS),
        SENTRY_TOWER(Group.TOWERS), TIMBER_WATCHTOWER(Group.TOWERS),
        /** A tapering sea light to climb, with its keeper's house (see small.Lighthouse). */
        LIGHTHOUSE(Group.TOWERS),
        /** The same to climb: eight-sided and boarded, or a pharos of three stages with an open fire. */
        TIMBER_LIGHTHOUSE(Group.TOWERS), PHAROS(Group.TOWERS),
        BARRACKS(Group.GARRISON), STABLES(Group.GARRISON),
        SUSPENSION_BRIDGE(Group.BRIDGES), GOTHIC_BRIDGE(Group.BRIDGES),
        STONE_VIADUCT(Group.BRIDGES), TIMBER_TRESTLE(Group.BRIDGES),
        /** Parts of great buildings, to stand alone or be joined up (see Masses). */
        GREAT_HALL(Group.PARTS), ROSE_FRONT(Group.PARTS), GATE_FRONT(Group.PARTS), GABLED_KEEP(Group.PARTS), TIERED_SPIRE(Group.PARTS), STATELY_TOWER(Group.PARTS), BUTTRESS_ROW(Group.PARTS), CROSSING_GRID(Group.PARTS),
        /** A timber jetty on piles, and a stone quay or mole. */
        JETTY(Group.DOCKS), QUAY(Group.DOCKS),
        SAILBOAT(Group.SHIPS), COG(Group.SHIPS), CARAVEL(Group.SHIPS), CARRACK(Group.SHIPS),
        /** An open building slip, roofed galley halls with water gates, and a hoist-fronted store. */
        SLIPWAY(Group.DOCKYARDS), BOATHALL(Group.DOCKYARDS), WAREHOUSE(Group.DOCKYARDS),
        /** A house over a wet berth (see small.Boathouse). */
        BOATHOUSE(Group.DOCKYARDS),
        TOWNHOUSE(Group.HOUSES), COTTAGE(Group.HOUSES), FARMHOUSE(Group.HOUSES),
        /** Two more small houses and two great ones (see small.SmallHouses, small.GreatHouses). */
        CABIN(Group.HOUSES), FISHER_COTTAGE(Group.HOUSES), MANOR_HOUSE(Group.HOUSES), COACHING_INN(Group.HOUSES),
        /** For the middle of a square (see small.Fountains). */
        FOUNTAIN(Group.FOUNTAINS);

        public boolean lighthouse() {
            return this == LIGHTHOUSE || this == TIMBER_LIGHTHOUSE || this == PHAROS;
        }

        /** Set out from the water's surface, not from a floor: see small.Harbour. */
        public boolean harbour() {
            return group == Group.DOCKS || group == Group.SHIPS || group == Group.DOCKYARDS;
        }

        public boolean bridge() {
            return this == SUSPENSION_BRIDGE || this == GOTHIC_BRIDGE || this == STONE_VIADUCT || this == TIMBER_TRESTLE;
        }

        public boolean wall() {
            return this == CURTAIN_WALL || this == ARCADED_WALL || this == PLAIN_WALL;
        }

        public boolean fortification() {
            return bridge() || wall() || compactTower() || outbuilding() || this == SQUARE_KEEP || this == ROUND_WATCHTOWER || this == GOTHIC_TURRET;
        }

        public boolean compactTower() {
            return this == SENTRY_TOWER || this == TIMBER_WATCHTOWER;
        }

        public boolean outbuilding() {
            return this == BARRACKS || this == STABLES;
        }

        public final Group group;

        BuildingType(Group group) {
            this.group = group;
        }

        /** Drawn in full by small.ChurchKit rather than by SmallChurch and the detailer. */
        public boolean detailedChurch() {
            return this == TOWN_CHURCH || this == ROUND_CHURCH || this == STAVE_CHURCH;
        }

        /** Built by the cathedral generator (aisles, storeys, transepts, flyers). */
        public boolean cathedralPlan() {
            return this == CATHEDRAL || this == ABBEY;
        }
    }

    public enum FloorTiers {
        /** Sunk bays, a raised crossing, level ways between. */
        TIERED,
        LEVEL
    }

    /** How a castle tower's floors are reached. */
    public enum Access {
        STAIRS, LADDER, BOTH, NONE;

        public boolean stairs() {
            return this == STAIRS || this == BOTH;
        }

        public boolean ladder() {
            return this == LADDER || this == BOTH;
        }

        /** Settings saved when this was an on/off switch: on meant both. */
        static String upgrade(String raw) {
            String s = raw.trim();
            return s.equalsIgnoreCase("true") ? "both" : s.equalsIgnoreCase("false") ? "none" : raw;
        }
    }

    /** What fills tower and garrison windows. */
    public enum Windows {
        /** Clear glass panes. */
        GLASS,
        /** A clustered, noise-laid mix of the stone's rich stained-glass colours. */
        STAINED,
        IRON_BARS,
        /** Open: air. */
        EMPTY
    }

    public enum Lighting {
        NONE, BRIGHT,
        /** Soul lanterns, soul fire and fewer candles per cluster. */
        DIM
    }

    /** States of decay, in the order the button goes through them. */
    public enum Ruination {
        INTACT,
        /** Slipped roofs, broken panes, a crown or two of masonry gone. Every route still works. */
        WEATHERED,
        /** Holes in the roof and floors, corners down, ways in through the walls. */
        BREACHED,
        /** Open to the sky: broken walls, a few floors and tall fragments. */
        RUINED,
        /** Stumps of wall, a pinnacle or two, and the plan on the ground. */
        REMNANTS
    }

    /** Older encodings of a setting, read as today's. */
    static String upgrade(Param<?> p, String raw) {
        return p == ACCESS ? Access.upgrade(raw) : raw;
    }

    /** The preset list's collections, in order. */
    public enum TurretTops { BATTLEMENTS, POINTED }
    public enum GateTower { SQUARE, ROUND, ROOFED }
    public enum GateArch { FLAT, ROUND, POINTED }
    /** Static generated gates: OPEN/RAISED leave the passage clear; CLOSED/TIMBER obstruct it. */
    public enum GateStyle { OPEN, RAISED_PORTCULLIS, CLOSED_PORTCULLIS, TIMBER }

    /** Gothic bridge arch shapes, by how the arcs are struck (see small.GothicBridge). */
    public enum BridgeArch { EQUILATERAL, LANCET, DROP, FOUR_CENTRED }
    /** DECK: one roadway. FOOTWAYS: kerbed pavements each side. GALLERIES: a walk on every lower tier, reached by stair turrets. */
    public enum BridgeWalkways { DECK, FOOTWAYS, GALLERIES, ALL;
        public boolean footways() { return this == FOOTWAYS || this == ALL; }
        public boolean galleries() { return this == GALLERIES || this == ALL; }
    }
    public enum BridgeParapet { SOLID, PIERCED, BATTLEMENTED }
    /** What the pier cutwaters become at the walk above them. */
    public enum Cutwaters { CAPPED, REFUGES, PINNACLES }
    /** GATE_TOWERS: towers astride the road, as at Cahors. HOUSES: shops in facing pairs, joined over the street, as on old London Bridge. */
    public enum BridgeBuildings { NONE, GATE_TOWERS, HOUSES }

    public enum Group {
        CHURCHES, ABBEYS, CATHEDRALS,
        /** Offered in compose mode; the generator's list leaves them out. */
        PARTS,
        TOWERS, WALLS, GARRISON, BRIDGES, DOCKS, SHIPS, DOCKYARDS, HOUSES, FOUNTAINS
    }

    public enum Belfry {
        NONE, BELLCOTE, TOWER
    }

    public enum Transepts {
        NONE, ONE, TWO, THREE, FOUR
    }

    public enum Chevet {
        /** A straight east wall. */
        FLAT,
        /** A semicircular apse. */
        APSE,
        /** An apse with a walkway (ambulatory) round it. */
        AMBULATORY
    }

    public enum Chapels {
        NONE, AISLE, RADIATING
    }

    public enum Covering {
        /** Stone vault over the nave. */
        VAULT,
        /** Open timber roof. */
        TIMBER
    }

    public enum VaultType {
        QUADRIPARTITE, SEXPARTITE
    }

    public enum Cap {
        SPIRE, SADDLEBACK, DOME, FLAT
    }

    public enum TowerAt {
        /** One tower, over the main crossing. */
        PRINCIPAL,
        /** A tower over every crossing. */
        EACH
    }

    public enum PierForm {
        CYLINDRICAL, COMPOUND, CLUSTERED
    }

    public enum Tracery {
        LANCET, PLATE, BAR, FLAMBOYANT
    }

    /** Capella's palettes, by id. FROST (26.4 calcite and ice) is opt-in only: no default or preset uses it. */
    public enum Stone {
        LIMESTONE("limestone"), DEEPSLATE("deepslate"), SANDSTONE("sandstone"), BLACKSTONE("blackstone-basalt"), FROST("frost"),
        /** Pale walls without the ice, under slate. */
        CHALK("chalk");

        public final String paletteId;

        Stone(String paletteId) {
            this.paletteId = paletteId;
        }
    }
}
