package io.github.tjhgibbs.capella.core;

import io.github.tjhgibbs.capella.core.cathedral.CathedralPlan;
import io.github.tjhgibbs.capella.core.cathedral.CathedralShell;
import io.github.tjhgibbs.capella.core.cathedral.Facade;
import io.github.tjhgibbs.capella.core.cathedral.Furnishing;
import io.github.tjhgibbs.capella.core.cathedral.Levels;
import io.github.tjhgibbs.capella.core.detail.Detailer;
import io.github.tjhgibbs.capella.core.detail.Finish;
import io.github.tjhgibbs.capella.core.detail.Kits;
import io.github.tjhgibbs.capella.core.cathedral.NaveTiers;
import io.github.tjhgibbs.capella.core.cathedral.PlanLayout;
import io.github.tjhgibbs.capella.core.cathedral.PlanParams;
import io.github.tjhgibbs.capella.core.cathedral.Scene;
import io.github.tjhgibbs.capella.core.element.ElementTree;
import io.github.tjhgibbs.capella.core.field.Field;
import io.github.tjhgibbs.capella.core.kit.TowerCap;
import io.github.tjhgibbs.capella.core.layout.Portal;
import io.github.tjhgibbs.capella.core.layout.StructureLayout;
import io.github.tjhgibbs.capella.core.params.BuildingParams;
import io.github.tjhgibbs.capella.core.params.Params;
import io.github.tjhgibbs.capella.core.palette.Palettes;
import io.github.tjhgibbs.capella.core.raster.Normalize;
import io.github.tjhgibbs.capella.core.raster.Rasterizer;
import io.github.tjhgibbs.capella.core.raster.ToBlockVolume;
import io.github.tjhgibbs.capella.core.raster.Volume;
import io.github.tjhgibbs.capella.core.ruin.Ruin;
import io.github.tjhgibbs.capella.core.small.GreatTower;
import io.github.tjhgibbs.capella.core.small.Houses;
import io.github.tjhgibbs.capella.core.small.SmallChurch;

import java.util.Map;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Entry point: settings in, finished block volume out. Pure and deterministic for a given
 * params + seed + turns, and safe to call from any thread.
 *
 * <pre>
 *   BuildingParams --planOf--> PlanParams --resolveLayout--> PlanLayout
 *                  --generateShell--> ElementTree --rasterize, normalize--> BlockVolume
 * </pre>
 *
 * This is Capella's {@code generate} cut to one pristine cathedral on no ground: no footing,
 * no greenery, clutter or water. Ruin is worked on the finished blocks instead: see {@link Ruin}.
 */
public final class BuildingGenerator {
    /** The scene is this big and the church stands in the middle, so nothing is clipped. */
    private static final double SCENE = 1024;
    /** The flat datum the plan solves its floor from; only differences of height reach the output. */
    private static final double GROUND = 64;

    private BuildingGenerator() {
    }

    public static GeneratedBuilding generate(BuildingParams params) {
        return generate(params, 0);
    }

    /**
     * @param turns quarter turns clockwise (seen from above) from the nave running east;
     *              see {@link #turnsFacing}
     */
    public static GeneratedBuilding generate(BuildingParams params, int turns) {
        return generate(params, turns, null);
    }

    /** @param levels the floor level of each crossing of a grid (see {@link io.github.tjhgibbs.capella.core.small.Grid}); null when level */
    public static GeneratedBuilding generate(BuildingParams params, int turns, int[] levels) {
        if (params.get(Params.TYPE).group == Params.Group.PARTS) return generatePart(params, turns, levels);
        if (params.get(Params.TYPE).harbour()) return generateHarbour(params, turns);
        if (params.get(Params.TYPE).group == Params.Group.HOUSES) {
            long start = System.nanoTime();
            Volume volume = Houses.build(params, turns);
            Finish.decorative(volume, params);
            Ruin.apply(volume, params, turns, 0);
            Normalize.normalizeVolume(volume);
            var out = ToBlockVolume.convert(volume, 0, 0, 0);
            return new GeneratedBuilding(params.copy(), Math.floorMod(turns, 4), out, Map.of(),
                    new GeneratedBuilding.Timings(0, (System.nanoTime() - start) / 1_000_000));
        }
        if (params.get(Params.TYPE) == Params.BuildingType.FOUNTAIN) return generateFountain(params, turns);
        if (params.get(Params.TYPE).lighthouse()) return generateLighthouse(params, turns);
        if (params.get(Params.TYPE) == Params.BuildingType.COURTYARD) return generateCourtyard(params, turns);
        if (params.get(Params.TYPE).fortification()) return generateFortification(params, turns);
        if (params.get(Params.TYPE) == Params.BuildingType.GREAT_TOWER) return generateGreatTower(params, turns);
        if (params.get(Params.TYPE).detailedChurch()) return generateChurch(params, turns);
        if (!params.get(Params.TYPE).cathedralPlan()) return generateSmall(params, turns);
        long t0 = System.nanoTime();
        PlanParams plan = planOf(params);
        String palette = params.get(Params.STONE).paletteId;
        Scene scene = new Scene(params.seed(), palette, SCENE, SCENE, Field.constant(Field.TERRAIN_HEIGHT, SCENE, SCENE, GROUND),
                plan, "cathedral", null, null, Math.floorMod(turns, 4) * 90, Scene.NEUTRAL_RUINATION);
        PlanLayout layout = CathedralPlan.resolveLayout(scene);
        ElementTree elements = CathedralShell.generateShell(scene, layout, "");
        long t1 = System.nanoTime();

        Volume volume = Rasterizer.rasterize(SCENE, SCENE, scene.seed, elements, new Rasterizer.Options(Palettes.get(palette))).volume();
        Detailer.Kit kit = Kits.cathedral(params.get(Params.STONE), Palettes.get(palette));
        volume = Detailer.detail(volume, Math.floorMod(turns, 4), kit, scene.seed,
                (int) layout.levels.floorY, coursesOf(layout), Detailer.Options.GRAND);
        if (params.get(Params.FLOOR_TIERS) == Params.FloorTiers.TIERED) volume = volume.deepened(NaveTiers.DEEPEST);
        Facade.build(volume, layout, kit, params.get(Params.STONE), params.seed());
        Furnishing.furnish(volume, layout, kit, new Furnishing.Options(params.bool(Params.FURNISHINGS),
                params.bool(Params.GALLERY_STAIRS), params.bool(Params.VAULT_BOSSES),
                params.bool(Params.TOWER_ROOMS), params.get(Params.FLOOR_TIERS) == Params.FloorTiers.TIERED), params.seed());
        Finish.apply(volume, params);
        Portal door = westDoor(StructureLayout.placeLayout(CathedralPlan.structureLayoutOf(layout), layout.frame));
        Ruin.apply(volume, params, turns, (int) door.threshold);
        Normalize.normalizeVolume(volume);
        var out = ToBlockVolume.convert(volume, (int) Math.floor(door.position.x()), (int) door.threshold,
                (int) Math.floor(door.position.z()));
        long t2 = System.nanoTime();
        return new GeneratedBuilding(params.copy(), Math.floorMod(turns, 4), out, elements.countsByKind(),
                new GeneratedBuilding.Timings((t1 - t0) / 1_000_000, (t2 - t1) / 1_000_000));
    }

    /**
     * The cathedral's bands: a sill course under the aisle windows, capitals at the arcade's
     * springing, courses under the triforium and the clerestory, then one every dozen courses up
     * the towers. Courses closer than four apart give way to the lower.
     */
    private static List<Detailer.Course> coursesOf(PlanLayout layout) {
        Levels L = layout.levels;
        List<Detailer.Course> out = new ArrayList<>();
        java.util.function.BiConsumer<Double, Boolean> add = (y, capital) -> {
            int yi = (int) Math.round(y);
            for (Detailer.Course c : out) if (Math.abs(c.y() - yi) < 4) return;
            out.add(new Detailer.Course(yi, capital));
        };
        add.accept(L.aisleSillY - 1, false);
        add.accept(L.arcadeSpringY - 1, true);
        add.accept(L.triforiumDeckY - 1, false);
        add.accept(L.clerestorySillY - 1, false);
        add.accept(L.naveWallTopY - 1, false);
        // Above the roofs the towers carry their own courses, at their own stage joints.
        return out;
    }

    private static GeneratedBuilding generateFortification(BuildingParams params, int turns) {
        long start = System.nanoTime();
        Volume volume = io.github.tjhgibbs.capella.core.small.Fortification.build(params, turns);
        Finish.apply(volume, params);
        Ruin.apply(volume, params, turns, 0);
        Normalize.normalizeVolume(volume);
        var out = ToBlockVolume.convert(volume, 0, 0, 0);
        return new GeneratedBuilding(params.copy(), Math.floorMod(turns, 4), out, Map.of(),
                new GeneratedBuilding.Timings(0, (System.nanoTime() - start) / 1_000_000));
    }

    private static GeneratedBuilding generateHarbour(BuildingParams params, int turns) {
        long start = System.nanoTime();
        Volume volume = io.github.tjhgibbs.capella.core.small.Harbour.build(params, turns);
        Finish.apply(volume, params);
        Ruin.apply(volume, params, turns, params.integer(Params.QUAY_HEIGHT));
        Normalize.normalizeVolume(volume);
        var out = ToBlockVolume.convert(volume, 0, 0, 0);
        return new GeneratedBuilding(params.copy(), Math.floorMod(turns, 4), out, Map.of(),
                new GeneratedBuilding.Timings(0, (System.nanoTime() - start) / 1_000_000));
    }

    private static GeneratedBuilding generatePart(BuildingParams params, int turns, int[] levels) {
        long start = System.nanoTime();
        Volume volume = io.github.tjhgibbs.capella.core.small.Masses.build(params, turns, levels);
        Finish.apply(volume, params);
        Ruin.apply(volume, params, turns, 0);
        Normalize.normalizeVolume(volume);
        var out = ToBlockVolume.convert(volume, 0, 0, 0);
        return new GeneratedBuilding(params.copy(), Math.floorMod(turns, 4), out, Map.of(),
                new GeneratedBuilding.Timings(0, (System.nanoTime() - start) / 1_000_000));
    }

    private static GeneratedBuilding generateLighthouse(BuildingParams params, int turns) {
        long start = System.nanoTime();
        Volume volume = io.github.tjhgibbs.capella.core.small.Lighthouse.build(params, turns);
        Finish.apply(volume, params);
        Ruin.apply(volume, params, turns, 0);
        Normalize.normalizeVolume(volume);
        var out = ToBlockVolume.convert(volume, 0, 0, 0);
        return new GeneratedBuilding(params.copy(), Math.floorMod(turns, 4), out, Map.of(),
                new GeneratedBuilding.Timings(0, (System.nanoTime() - start) / 1_000_000));
    }

    private static GeneratedBuilding generateFountain(BuildingParams params, int turns) {
        long start = System.nanoTime();
        Volume volume = io.github.tjhgibbs.capella.core.small.Fountains.build(params, turns);
        Finish.apply(volume, params);
        Ruin.apply(volume, params, turns, 0);
        Normalize.normalizeVolume(volume);
        var out = ToBlockVolume.convert(volume, 0, 0, 0);
        return new GeneratedBuilding(params.copy(), Math.floorMod(turns, 4), out, Map.of(),
                new GeneratedBuilding.Timings(0, (System.nanoTime() - start) / 1_000_000));
    }

    private static GeneratedBuilding generateCourtyard(BuildingParams params, int turns) {
        long start = System.nanoTime();
        Volume volume = io.github.tjhgibbs.capella.core.small.Courtyard.build(params, turns);
        Finish.apply(volume, params);
        Ruin.apply(volume, params, turns, 0);
        Normalize.normalizeVolume(volume);
        var out = ToBlockVolume.convert(volume, 0, 0, 0);
        return new GeneratedBuilding(params.copy(), Math.floorMod(turns, 4), out, Map.of(),
                new GeneratedBuilding.Timings(0, (System.nanoTime() - start) / 1_000_000));
    }

    /** A great tower: {@link GreatTower}, block by block, then dressed. */
    private static GeneratedBuilding generateGreatTower(BuildingParams params, int turns) {
        long t0 = System.nanoTime();
        Volume volume = GreatTower.build(new GreatTower.Spec(params.integer(Params.WIDTH), params.integer(Params.HEIGHT),
                cap(params.get(Params.TOWER_CAP)), params.get(Params.STONE), params.seed(), params.bool(Params.FURNISHINGS)), turns);
        if (Finish.apply(volume, params) | Ruin.apply(volume, params, turns, 0)) Normalize.normalizeVolume(volume);
        long t1 = System.nanoTime();
        var out = ToBlockVolume.convert(volume, 0, 0, 0);
        long t2 = System.nanoTime();
        return new GeneratedBuilding(params.copy(), Math.floorMod(turns, 4), out, Map.of(),
                new GeneratedBuilding.Timings((t1 - t0) / 1_000_000, (t2 - t1) / 1_000_000));
    }

    /** The town, round and stave churches: {@link io.github.tjhgibbs.capella.core.small.ChurchKit}. */
    private static GeneratedBuilding generateChurch(BuildingParams params, int turns) {
        long start = System.nanoTime();
        Volume volume = io.github.tjhgibbs.capella.core.small.Churches.build(params, turns);
        Finish.apply(volume, params);
        Ruin.apply(volume, params, turns, 0);
        Normalize.normalizeVolume(volume);
        var out = ToBlockVolume.convert(volume, 0, 0, 0);
        return new GeneratedBuilding(params.copy(), Math.floorMod(turns, 4), out, Map.of(),
                new GeneratedBuilding.Timings(0, (System.nanoTime() - start) / 1_000_000));
    }

    /** Chapels, parish churches and towers: {@link SmallChurch}, block by block. */
    private static GeneratedBuilding generateSmall(BuildingParams params, int turns) {
        long t0 = System.nanoTime();
        SmallChurch.Kind kind = switch (params.get(Params.TYPE)) {
            case CHAPEL -> SmallChurch.Kind.CHAPEL;
            case PARISH -> SmallChurch.Kind.PARISH;
            default -> SmallChurch.Kind.TOWER;
        };
        SmallChurch.Belfry belfry = SmallChurch.Belfry.valueOf(params.get(Params.BELFRY).name());
        SmallChurch.Spec spec = new SmallChurch.Spec(kind, params.integer(Params.LENGTH), params.integer(Params.WIDTH),
                params.integer(Params.HEIGHT), belfry, cap(params.get(Params.TOWER_CAP)),
                params.get(Params.TRACERY) != Params.Tracery.LANCET, params.bool(Params.PORCH), params.get(Params.STONE), params.seed());
        Volume volume = SmallChurch.build(spec, turns);
        if (Finish.apply(volume, params) | Ruin.apply(volume, params, turns, 0)) Normalize.normalizeVolume(volume);
        long t1 = System.nanoTime();
        var out = ToBlockVolume.convert(volume, 0, 0, 0);
        long t2 = System.nanoTime();
        return new GeneratedBuilding(params.copy(), Math.floorMod(turns, 4), out, Map.of(),
                new GeneratedBuilding.Timings((t1 - t0) / 1_000_000, (t2 - t1) / 1_000_000));
    }

    /** Turns that make the nave run the way a player faces ({@code Direction.get2DDataValue()}: 0 S, 1 W, 2 N, 3 E). */
    public static int turnsFacing(int horizontalDirection) {
        return Math.floorMod(horizontalDirection + 1, 4);
    }

    private static Portal westDoor(StructureLayout placed) {
        for (Portal p : placed.portals) {
            if (p.kind == Portal.Kind.WEST_GREAT) return p;
        }
        return placed.portals.getFirst();
    }

    /** The GUI's settings as Capella's plan. */
    public static PlanParams planOf(BuildingParams p) {
        PlanParams plan = new PlanParams();
        plan.compact = p.get(Params.TYPE) == Params.BuildingType.ABBEY;
        plan.bayWidth = p.integer(Params.BAY_WIDTH);
        plan.aisles = p.integer(Params.AISLES);
        plan.naveHeight = p.integer(Params.HEIGHT);

        plan.chevet = switch (p.get(Params.CHEVET)) {
            case FLAT -> PlanParams.Chevet.FLAT;
            case APSE -> PlanParams.Chevet.APSE;
            case AMBULATORY -> PlanParams.Chevet.APSE_WITH_AMBULATORY;
        };
        plan.chapels = PlanParams.Chapels.valueOf(p.get(Params.CHAPELS).name());
        plan.crossingTower = new PlanParams.CrossingTower(p.bool(Params.CROSSING_TOWER) && !plan.transepts.isEmpty(),
                p.integer(Params.CROSSING_HEIGHT), cap(p.get(Params.CROSSING_CAP)), PlanParams.TowerAt.valueOf(p.get(Params.CROSSING_AT).name()));
        plan.westTowers = p.integer(Params.WEST_TOWERS);
        plan.westTowerHeight = p.integer(Params.WEST_TOWER_HEIGHT);
        plan.towerCap = cap(p.get(Params.TOWER_CAP));
        plan.stairTurret = p.bool(Params.STAIR_TURRET);
        plan.naveCovering = PlanParams.NaveCovering.valueOf(p.get(Params.COVERING).name());
        plan.elevationStoreys = p.integer(Params.STOREYS);
        plan.vaultType = PlanParams.VaultType.valueOf(p.get(Params.VAULT).name());
        plan.archProfile = p.num(Params.ARCH_PROFILE);
        plan.pierForm = PlanParams.PierForm.valueOf(p.get(Params.PIER_FORM).name());
        plan.traceryStyle = PlanParams.TraceryStyle.valueOf(p.get(Params.TRACERY).name());
        fitSize(plan, p);
        plan.crossingTower.present = p.bool(Params.CROSSING_TOWER) && !plan.transepts.isEmpty();
        return plan;
    }

    /**
     * Chooses the nave's width (and the aisles', in proportion) and its number of bays so the body
     * comes out as close as the plan allows to the Width and Length asked for. Each guess is a
     * plan solve, which costs well under a millisecond.
     */
    private static void fitSize(PlanParams plan, BuildingParams p) {
        int wantW = p.integer(Params.WIDTH), wantL = p.integer(Params.LENGTH);
        double best = Double.MAX_VALUE;
        int bestNave = plan.naveWidth, bestAisle = plan.aisleWidth;
        // An abbey church: a nave of twelve to twenty, aisles of six to eight (room for the gallery stair).
        int naveLo = plan.compact ? 12 : 16, naveHi = plan.compact ? 20 : 28;
        int aisleLo = plan.compact ? 6 : 8, aisleHi = plan.compact ? 8 : 14;
        // Even only: the plan is set out from a centreline on a block edge, so an odd nave would stand half a
        // block off its own transepts, apse and towers.
        for (int nave = naveLo; nave <= naveHi; nave += 2) {
            int aisle = Math.max(aisleLo, Math.min(aisleHi, (int) Math.round(nave * 0.45)));
            plan.naveWidth = nave;
            plan.aisleWidth = aisle;
            double err = Math.abs(bodySize(plan)[1] - wantW);
            if (err < best) {
                best = err;
                bestNave = nave;
                bestAisle = aisle;
            }
        }
        plan.naveWidth = bestNave;
        plan.aisleWidth = bestAisle;
        double atShare = p.num(Params.TRANSEPT_AT);
        int arms = p.integer(Params.TRANSEPT_ARMS);
        Params.Transepts count = p.get(Params.TRANSEPTS);
        best = Double.MAX_VALUE;
        int bestBays = plan.naveBays;
        for (int bays = plan.compact ? 3 : 4; bays <= (plan.compact ? 9 : 12); bays++) {
            plan.naveBays = bays;
            transepts(plan, count, atShare, arms);
            double err = Math.abs(bodySize(plan)[0] - wantL);
            if (err < best) {
                best = err;
                bestBays = bays;
            }
        }
        plan.naveBays = bestBays;
        transepts(plan, count, atShare, arms);
    }

    private static void transepts(PlanParams plan, Params.Transepts count, double atShare, int arms) {
        plan.transepts = new ArrayList<>();
        if (count == Params.Transepts.NONE) return;
        int first = 1 + (int) Math.round(atShare * plan.naveBays);
        plan.transepts.add(new PlanParams.TranseptParams(first, arms));
        // The rest share out the bays east of the first; one that would land on another is dropped.
        int more = count.ordinal() - 1, last = first;
        for (int k = 1; k <= more; k++) {
            int at = first + (int) Math.round(k * (plan.naveBays + 1 - first) / (more + 1.0));
            if (more == 1) at = (first + plan.naveBays + 1) / 2;
            if (more > 1 && at <= last + 1) continue;
            plan.transepts.add(new PlanParams.TranseptParams(at, Math.max(1, arms - 1)));
            last = at;
        }
        plan.constrainTransepts();
    }

    /** The body's outer length (west face to the far side of the east end) and width (aisle wall to aisle wall). */
    public static int[] bodySize(PlanParams plan) {
        Scene scene = new Scene(1, "limestone", SCENE, SCENE, Field.constant(Field.TERRAIN_HEIGHT, SCENE, SCENE, GROUND),
                plan, "cathedral", null, null, 0, Scene.NEUTRAL_RUINATION);
        PlanLayout l = CathedralPlan.resolveLayout(scene);
        double west = l.westX - l.wallThickness;
        double east = l.eastX + Math.max(l.chevetDepth + 1, l.wallThickness);
        return new int[]{(int) Math.round(east - west), (int) Math.round(l.south.outerZ - l.north.outerZ),
                (int) Math.round(l.levels.naveWallTopY - l.levels.floorY)};
    }

    private static TowerCap cap(Params.Cap c) {
        return TowerCap.valueOf(c.name().toUpperCase(Locale.ROOT));
    }
}
