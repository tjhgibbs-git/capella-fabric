package io.github.tjhgibbs.capella.core.cathedral;

import io.github.tjhgibbs.capella.core.kit.WallStair;
import io.github.tjhgibbs.capella.core.detail.Detailer;
import io.github.tjhgibbs.capella.core.geom.Dir;
import io.github.tjhgibbs.capella.core.hash.Hash;
import io.github.tjhgibbs.capella.core.kit.Band;
import io.github.tjhgibbs.capella.core.kit.TowerCap;
import io.github.tjhgibbs.capella.core.raster.Volume;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * The upper parts of a cathedral as somewhere to go: floors and wall stairs in every tower, a
 * bridge between the west towers at gallery level, doors onto the aisle leads, a boardwalk through
 * the roof space and galleries round the crossing tower. One route runs through all of it: aisle,
 * gallery, west tower, roof space, crossing tower.
 *
 * <p>The west towers and the stairs that stand in for them are built once and reflected. Floors
 * alternate between whole ones and galleries round an open middle, so no tower is a stack of
 * identical plates.
 */
final class CathedralRooms {
    private final PlanBrush b;
    private final PlanLayout l;
    private final Detailer.Kit k;
    private final long seed;
    private final boolean furnished;
    private final int axis, gallery, leads, attic;

    private CathedralRooms(PlanBrush b, long seed, boolean furnished) {
        this.b = b;
        this.l = b.layout;
        this.k = b.kit;
        this.seed = seed;
        this.furnished = furnished;
        this.axis = (int) l.axisZ;
        this.gallery = (int) (l.plan.aisles > 0 ? l.levels.triforiumDeckY : l.levels.floorY);
        this.leads = (int) l.levels.aisleWallTopY;
        this.attic = (int) l.levels.atticWalkY;
    }

    static void build(Volume v, PlanLayout layout, Detailer.Kit kit, long seed, boolean furnished) {
        PlanBrush b = new PlanBrush(v, layout, kit);
        CathedralRooms r = new CathedralRooms(b, seed, furnished);
        if (layout.levels.highVault) r.boardwalk();
        if (layout.towerSize > 0 && layout.plan.westTowers > 1) {
            r.westTower(b);
            r.westTower(b.mirrored());
            r.westBridge();
        } else {
            if (layout.towerSize > 0) r.centralTower();
            if (!layout.plan.stairTurret && layout.plan.aisles > 0) {
                r.stairTurret(b);
                r.stairTurret(b.mirrored());
            }
        }
        for (CathedralShell.TowerSite site : CathedralShell.crossingTowerSites(layout)) r.crossingTower(site);
    }

    // ---- the west towers -----------------------------------------------------------------------

    /** The north tower's rooms, from the gallery (the floor, with no aisles) to the bells. */
    private void westTower(PlanBrush b) {
        int t = (int) l.wallThickness;
        Band span = CathedralPlan.towerSpan(l, "north");
        int x0 = (int) l.westX, x1 = (int) CathedralPlan.towerEastX(l) - t;
        int z0 = (int) span.z0() + t, z1 = (int) span.z1() - t;
        double top = CathedralShell.westTowerTop(l);
        double[] joints = CathedralShell.westTowerJoints(l, top);
        List<Integer> fixed = new ArrayList<>(List.of(gallery));
        if (l.plan.aisles > 0) fixed.add(leads);
        if (l.levels.highVault) fixed.add(attic);
        int belfry = (int) joints[joints.length - 2] + 1;
        if (belfry - fixed.getLast() >= 5) fixed.add(belfry);
        boolean flat = l.plan.towerCap == TowerCap.FLAT;
        if (flat) fixed.add((int) top + 1);
        climbTower(b, x0, z0, x1, z1, storeys(fixed), belfry, flat ? (int) top + 1 : (int) top, 0, "west-tower");

        int door = x1 - 5;
        if (l.plan.aisles == 0) {
            // No aisle to come in by: a door through the nave wall.
            b.clear(door, gallery, z1, door + 2, gallery + 3, (int) l.naveZ0);
        } else {
            // Out onto the aisle leads and the feet of the flyers.
            int dz = (z0 + z1) / 2 - 1;
            b.clear(x1, leads, dz, x1 + t + 1, leads + 3, dz + 2);
            b.fill(x1, leads - 1, dz, x1 + t + 1, leads, dz + 2, k.courseBlock());
        }
        if (l.levels.highVault) atticDoor(b, door, z1);
    }

    /** A doorway through the nave wall head, and boards from it to the walk down the middle. */
    private void atticDoor(PlanBrush b, int x, int z1) {
        for (int z = z1; z < axis - 2; z++) for (int dx = 0; dx < 2; dx++) {
            b.put(x + dx, attic - 1, z, z < (int) l.naveZ0 + 1 ? k.courseBlock() : PlanBrush.TIMBER);
            for (int y = attic; y < attic + 3; y++) b.clear(x + dx, y, z);
        }
    }

    /** Fills in floors about eight apart between the ones the building fixes. */
    private static List<Integer> storeys(List<Integer> fixed) {
        List<Integer> out = new ArrayList<>();
        for (int i = 0; i + 1 < fixed.size(); i++) {
            int from = fixed.get(i), rise = fixed.get(i + 1) - from;
            int parts = Math.max(1, (int) Math.round(rise / 8.0));
            for (int n = 0; n < parts; n++) out.add(from + rise * n / parts);
        }
        out.add(fixed.getLast());
        return out;
    }

    /** Floors, one wall stair through them all, and what stands on each. {@code levels} are standing heights. */
    private void climbTower(PlanBrush b, int x0, int z0, int x1, int z1, List<Integer> levels, int belfry, int top, int startSide, String id) {
        int nx = x1 - x0, nz = z1 - z0;
        int width = Math.min(nx, nz) >= 9 ? 2 : 1;
        if (!WallStair.fits(nx, nz, width)) return;
        // Bare walls first: carving meant for the outside also marks the inside of a thin wall.
        b.clear(x0, levels.getFirst(), z0, x1, Math.min(top, levels.getLast() + 6), z1);
        for (int n = 1; n < levels.size(); n++) deck(b, x0, z0, x1, z1, levels.get(n), width, gallery(levels, n, belfry, nx, nz, width));
        WallStair stair = new WallStair(b, x0, z0, x1, z1, width, startSide);
        for (int n = 0; n + 1 < levels.size(); n++) {
            int y = levels.get(n + 1);
            boolean timber = n % 2 == 1;
            Set<Long> open = stair.climb(levels.get(n), y, timber ? PlanBrush.TIMBER_STAIRS : k.courseStairs(), timber ? PlanBrush.TIMBER : k.courseBlock());
            if (y <= top) stair.guard(open, y, k.shaftWall());
            stair.rest(2);
        }
        for (int n = 1; n < levels.size(); n++) {
            int y = levels.get(n);
            if (y >= top) continue;
            boolean hollow = gallery(levels, n, belfry, nx, nz, width);
            int in = width + 1;
            if (furnished) {
                if (y == belfry) bell(b, (x0 + x1) / 2, y, (z0 + z1) / 2, x0 + width, x1 - width);
                else if (!hollow) room(b, x0 + in, z0 + in, x1 - in, z1 - in, y, Hash.hashInt(0, 2, seed, id, n));
            }
            int ceiling = n + 1 < levels.size() ? levels.get(n + 1) - 1 : y + 6;
            b.lantern(x0 + in, Math.min(y + 4, ceiling - 1), z0 + in, 6);
            b.lantern(x1 - 1 - in, Math.min(y + 4, ceiling - 1), z1 - 1 - in, 6);
        }
    }

    /** Whether storey {@code n} is a gallery round an open middle. */
    private static boolean gallery(List<Integer> levels, int n, int belfry, int nx, int nz, int width) {
        return n % 2 == 0 && levels.get(n) != belfry && n < levels.size() - 1 && Math.min(nx, nz) - 2 * (width + 2) >= 3;
    }

    private void deck(PlanBrush b, int x0, int z0, int x1, int z1, int y, int width, boolean hollow) {
        int in = width + 2;
        for (int x = x0; x < x1; x++) for (int z = z0; z < z1; z++) {
            int edge = Math.min(Math.min(x - x0, x1 - 1 - x), Math.min(z - z0, z1 - 1 - z));
            if (hollow && edge >= in) continue;
            b.put(x, y - 1, z, hollow ? PlanBrush.TIMBER : k.courseBlock());
            if (hollow && edge == in - 1) {
                b.put(x, y, z, k.shaftWall());
                b.put(x, y - 2, z, PlanBrush.BEAM, "axis", x - x0 == in - 1 || x1 - 1 - x == in - 1 ? "z" : "x");
            } else if (!hollow && Math.floorMod(x - x0, 4) == 2) b.put(x, y - 2, z, PlanBrush.BEAM, "axis", "z");
        }
    }

    /** What stands on a whole floor: cover to move round, never anything with a use. */
    private void room(PlanBrush b, int x0, int z0, int x1, int z1, int y, int kind) {
        if (x1 - x0 < 3 || z1 - z0 < 3) return;
        int mx = (x0 + x1) / 2, mz = (z0 + z1) / 2;
        switch (kind) {
            case 0 -> {
                // A stone chest on a step, with a light on it.
                for (int x = mx - 1; x <= mx; x++) for (int z = mz - 1; z <= mz; z++) b.putIfAir(x, y, z, k.quoin());
                b.putIfAir(mx, y + 1, mz, "minecraft:candle", "candles", "3", "lit", "true");
            }
            case 1 -> {
                // Timber stacked for the roof.
                for (int x = x0; x < x1; x++) {
                    b.putIfAir(x, y, mz - 1, PlanBrush.BEAM, "axis", "x");
                    b.putIfAir(x, y, mz, PlanBrush.BEAM, "axis", "x");
                    if (x > x0) b.putIfAir(x, y + 1, mz, PlanBrush.BEAM, "axis", "x");
                }
            }
            default -> {
                // A partition with a way through the middle: two rooms instead of one.
                for (int z = z0; z < z1; z++) for (int q = 0; q < 4; q++) {
                    if (z >= mz - 1 && z <= mz && q < 3) continue;
                    b.putIfAir(mx, y + q, z, q == 3 ? k.quoin() : k.courseBlock());
                }
            }
        }
    }

    /** A great bell in its frame: a copper casting, not the block that rings. */
    private void bell(PlanBrush b, int cx, int y, int cz, int x0, int x1) {
        if (x1 - x0 < 5) return;
        int beam = y + 6;
        for (int x = x0; x < x1; x++) b.put(x, beam, cz, PlanBrush.BEAM, "axis", "x");
        for (int x : new int[]{x0, x1 - 1}) for (int q = y; q < beam; q++) b.putIfAir(x, q, cz, PlanBrush.BEAM, "axis", "y");
        String copper = "minecraft:waxed_weathered_cut_copper";
        b.put(cx, beam - 1, cz, PlanBrush.CHAIN, "axis", "y");
        b.put(cx, beam - 2, cz, copper);
        b.put(cx, beam - 3, cz, copper);
        for (Dir d : new Dir[]{Dir.NORTH, Dir.SOUTH, Dir.EAST, Dir.WEST}) {
            int x = cx + (d == Dir.EAST ? 1 : d == Dir.WEST ? -1 : 0), z = cz + (d == Dir.SOUTH ? 1 : d == Dir.NORTH ? -1 : 0);
            b.stairs(x, beam - 3, z, copper + "_stairs", d.opposite().id(), false);
        }
    }

    /**
     * The bridge between the two towers at gallery level, across the west end of the nave: stone,
     * on a shallow arch, walled both sides.
     */
    private void westBridge() {
        if (l.plan.aisles == 0) return;
        int x1 = (int) CathedralPlan.towerEastX(l), x0 = x1 - 5;
        int z0 = (int) l.naveZ0 - (int) l.arcadeDepth, z1 = (int) l.naveZ1 + (int) l.arcadeDepth;
        int half = (int) (l.naveZ1 - l.naveZ0) / 2;
        for (int z = z0; z < z1; z++) {
            // 0 at the crown, growing towards the walls: a segmental haunch four deep at the springing.
            double off = Math.min(1, Math.abs(z + 0.5 - axis) / half);
            int drop = (int) Math.round(4 * (1 - Math.sqrt(1 - off * off * 0.96)));
            boolean open = z >= l.naveZ0 && z < l.naveZ1;
            for (int x = x0; x < x1; x++) {
                boolean rail = x == x0 || x == x1 - 1;
                for (int y = gallery - 2 - (open ? drop : 0); y < gallery; y++) if (open || y == gallery - 1) b.put(x, y, z, rail ? k.quoin() : k.courseBlock());
                if (rail) {
                    if (open) b.put(x, gallery, z, Math.floorMod(z < axis ? z - (int) l.naveZ0 : (int) l.naveZ1 - 1 - z, 4) == 0 ? k.quoin() : k.shaftWall());
                } else for (int y = gallery; y < gallery + 3; y++) b.clear(x, y, z);
            }
        }
    }

    // ---- plans without a pair of towers -----------------------------------------------------------

    /** One tower astride the nave: rooms from the roof space up. */
    private void centralTower() {
        int t = (int) l.wallThickness;
        Band span = CathedralPlan.towerSpan(l, "centre");
        int x0 = (int) l.westX, x1 = (int) CathedralPlan.towerEastX(l) - t;
        double top = CathedralShell.westTowerTop(l);
        double[] joints = CathedralShell.westTowerJoints(l, top);
        int belfry = (int) joints[joints.length - 2] + 1;
        boolean flat = l.plan.towerCap == TowerCap.FLAT;
        List<Integer> fixed = new ArrayList<>(List.of(attic));
        if (belfry - attic >= 5) fixed.add(belfry);
        if (flat) fixed.add((int) top + 1);
        int z0 = (int) span.z0() + t, z1 = (int) span.z1() - t;
        climbTower(b, x0, z0, x1, z1, storeys(fixed), belfry, flat ? (int) top + 1 : (int) top, 0, "west-tower");
        // The boardwalk's way in, under the closed face over the nave roof.
        b.clear(x1, attic, axis - 2, x1 + t + 1, attic + 3, axis + 2);
        b.fill(x0, attic - 1, z0, x1, attic, z1, PlanBrush.TIMBER);
        b.fill(x1, attic - 1, axis - 2, x1 + t + 1, attic, axis + 2, k.courseBlock());
    }

    /**
     * A stair turret on each side, standing on the gallery against the nave wall and rising
     * through the leads to the roof space: what a church with no west towers climbs by.
     */
    private void stairTurret(PlanBrush b) {
        if (!l.levels.highVault) return;
        int n = l.plan.aisleWidth >= 8 ? 4 : 3;
        int z1 = (int) (l.naveZ0 - l.arcadeDepth), z0 = z1 - n;
        int x0 = turretX(), x1 = x0 + n;
        int head = attic + 4;
        String wall = k.courseBlock();
        for (int x = x0 - 1; x <= x1; x++) for (int z = z0 - 1; z < z1; z++) {
            boolean shell = x == x0 - 1 || x == x1 || z == z0 - 1;
            boolean corner = (x == x0 - 1 || x == x1) && z == z0 - 1;
            for (int y = gallery; y < head; y++) {
                if (shell) b.put(x, y, z, corner ? k.quoin() : wall);
                else b.clear(x, y, z);
            }
            b.put(x, head, z, k.quoin());
        }
        // A pyramid of steps to finish it.
        for (int ring = 0; ring <= n / 2; ring++) for (int x = x0 - 1 + ring; x <= x1 - ring; x++) for (int z = z0 - 1 + ring; z < z1; z++) {
            boolean w = x == x0 - 1 + ring, e = x == x1 - ring, nn = z == z0 - 1 + ring;
            if (w || e || nn) b.stairs(x, head + 1 + ring, z, k.courseStairs(), nn ? "south" : w ? "east" : "west", false);
            else b.put(x, head + 1 + ring, z, wall);
        }
        // The solid newel the treads wind round.
        b.fill(x0 + 1, gallery, z0 + 1, x1 - 1, attic, z1 - 1, k.quoin());
        // Start from whichever corner brings the last tread out in front of the door into the roof.
        int start = Math.floorMod(2 - (attic - gallery - 1) / (n - 2), 4);
        Set<Long> open = new WallStair(b, x0, z0, x1, z1, 1, start).climb(gallery, attic, k.courseStairs(), wall);
        // In from the gallery, along the aisle, onto the corner the first flight climbs from.
        int doorX = start == 0 || start == 3 ? x0 - 1 : x1, doorZ = start < 2 ? z0 : z1 - 1;
        b.clear(doorX, gallery, doorZ, doorX + 1, gallery + 3, doorZ + 1);
        // Pier shafts and capitals crowd a narrow gallery: leave a way round to the door.
        int out = doorX < x0 ? doorX - 1 : doorX + 1;
        b.clear(out, gallery, z0 - 2, out + 1, gallery + 3, doorZ + 1);
        // Lamps hang where the winding stair passes over a corner.
        for (int y = gallery + 3; y < attic; y += 4) if (b.air(x0, y, z0) && b.solid(x0, y + 1, z0) && b.air(x0, y - 2, z0)) b.put(x0, y, z0, PlanBrush.LANTERN, "hanging", "true");
        // Slits, one a turn, up the face over the leads.
        for (int y = leads + 4; y < head - 3; y += 8) b.clear(x0 + 1, y, z0 - 1, x0 + 2, y + 2, z0);
        for (int x = x0; x < x1; x++) for (int z = z0; z < z1; z++)
            if (!open.contains(WallStair.column(x, z))) b.putIfAir(x, attic - 1, z, wall);
        b.clear(x0, attic, z0, x1, attic + 3, z1);
        atticDoor(b, x0 + 1, z1);
    }

    private int turretX() {
        List<Bay> nave = l.bays.stream().filter(q -> q.kind == Bay.Kind.NAVE && !q.raised).toList();
        // The last bay: the gallery stair and the wall-passage stair have the first two.
        Bay q = nave.isEmpty() ? l.bays.getFirst() : nave.getLast();
        return (int) q.x0 + 3;
    }

    // ---- the roof space --------------------------------------------------------------------------

    /** Boards along the spine of the vault from the west wall to the crossing and on to the east end. */
    private void boardwalk() {
        int from = (int) l.westX, to = (int) l.eastX;
        for (int x = from; x < to; x++) {
            boolean sleeper = Math.floorMod(x - from, 5) == 2;
            for (int z = axis - 2; z < axis + 2; z++) {
                b.put(x, attic - 1, z, sleeper ? PlanBrush.BEAM : PlanBrush.TIMBER, sleeper ? new String[]{"axis", "z"} : new String[0]);
                for (int y = attic; y < attic + 3; y++) b.clear(x, y, z);
            }
            if (!sleeper) continue;
            // A bearer from wall to wall under the boards, and a post each side of the way.
            for (int z = (int) l.naveZ0; z < (int) l.naveZ1; z++) b.putIfAir(x, attic - 2, z, PlanBrush.BEAM, "axis", "z");
            for (int z : new int[]{axis - 3, axis + 2}) if (b.air(x, attic - 1, z)) b.put(x, attic - 1, z, PlanBrush.BEAM, "axis", "z");
            if (Math.floorMod(x - from, 15) == 7) for (int z : new int[]{axis - 3, axis + 2}) b.lantern(x, attic + 4, z, 14);
        }
    }

    // ---- the crossing tower ------------------------------------------------------------------------

    /** Galleries round the inside of the crossing tower, every other one with a bridge across. */
    private void crossingTower(CathedralShell.TowerSite site) {
        if (!l.levels.highVault) return;
        int t = (int) l.wallThickness;
        int x0 = (int) site.x0() + t, x1 = (int) site.x1() - t, z0 = (int) site.z0() + t, z1 = (int) site.z1() - t;
        boolean flat = l.plan.crossingTower.cap == TowerCap.FLAT;
        int last = flat ? (int) site.topY() + 1 : (int) site.topY() - 7;
        if (last - attic < 5) return;
        List<Integer> levels = storeys(List.of(attic, last));
        int width = 2, ledge = width + 3;
        b.clear(x0, attic, z0, x1, flat ? (int) site.topY() : (int) site.topY() - 1, z1);
        for (int n = 0; n < levels.size(); n++) {
            int y = levels.get(n);
            if (flat && n == levels.size() - 1) continue;
            for (int x = x0; x < x1; x++) for (int z = z0; z < z1; z++) {
                int edge = Math.min(Math.min(x - x0, x1 - 1 - x), Math.min(z - z0, z1 - 1 - z));
                int ax = Math.abs(2 * x + 1 - x0 - x1) / 2, az = Math.abs(2 * z + 1 - z0 - z1) / 2;
                boolean bridge = n % 2 == 0 ? az < 2 : ax < 2;
                boolean rail = n % 2 == 0 ? az == 2 : ax == 2;
                if (edge < ledge || bridge || rail) {
                    boolean beam = edge == ledge - 1 || edge >= ledge && rail;
                    b.put(x, y - 1, z, edge >= ledge || n % 2 == 1 ? PlanBrush.TIMBER : k.courseBlock());
                    if (beam) {
                        boolean alongZ = edge >= ledge ? n % 2 == 1 : x - x0 == ledge - 1 || x1 - 1 - x == ledge - 1;
                        b.putIfAir(x, y - 2, z, PlanBrush.BEAM, "axis", alongZ ? "z" : "x");
                        if (!(edge == ledge - 1 && bridge)) b.put(x, y, z, k.shaftWall());
                    }
                }
            }
            // The posts that carry the next gallery stand at the corners of this one's opening.
            int head = n + 1 < levels.size() ? levels.get(n + 1) - 2 : -1;
            for (int x : new int[]{x0 + ledge - 1, x1 - ledge}) for (int z : new int[]{z0 + ledge - 1, z1 - ledge})
                for (int q = y; q < head; q++) b.put(x, q, z, PlanBrush.BEAM, "axis", "y");
        }
        WallStair stair = new WallStair(b, x0, z0, x1, z1, width, 0);
        for (int n = 0; n + 1 < levels.size(); n++) {
            Set<Long> open = stair.climb(levels.get(n), levels.get(n + 1), k.courseStairs(), k.courseBlock());
            stair.guard(open, levels.get(n + 1), k.shaftWall());
            stair.rest(4);
        }
        for (int n = 0; n + 1 < levels.size(); n++) {
            int y = Math.min(levels.get(n) + 4, levels.get(n + 1) - 3);
            for (int x : new int[]{x0 + ledge - 2, x1 - ledge + 1}) for (int z : new int[]{z0 + ledge - 2, z1 - ledge + 1}) b.lantern(x, y, z, 6);
        }
    }
}
