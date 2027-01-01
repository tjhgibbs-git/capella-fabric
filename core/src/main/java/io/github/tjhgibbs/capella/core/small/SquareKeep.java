package io.github.tjhgibbs.capella.core.small;

import io.github.tjhgibbs.capella.core.hash.Hash;
import io.github.tjhgibbs.capella.core.params.BuildingParams;
import io.github.tjhgibbs.capella.core.params.Params;
import io.github.tjhgibbs.capella.core.params.Params.BuildingType;
import io.github.tjhgibbs.capella.core.raster.Volume;

/** The square keep. West doorway at the origin;
 * the height is that of the fighting deck, and parapets, turrets and roofs rise above it.
 */
final class SquareKeep {
    private final BuildingParams p;
    private final Mason m;
    private final Style style;
    private final BuildingType type;
    private final int w, h;
    private java.util.List<Integer> floors;

    private SquareKeep(BuildingParams source) {
        p = source.copy();
        Params.clampSizes(p);
        type = p.get(Params.TYPE);
        w = p.integer(Params.WIDTH);
        h = p.integer(Params.HEIGHT);
        m = new Mason(p.seed());
        style = Style.of(p.get(Params.STONE));
    }

    static Volume build(BuildingParams p, int turns) {
        SquareKeep t = new SquareKeep(p);
        t.tower();
        return t.m.toVolume(turns);
    }

    private void stone(int x, int y, int z, boolean trim) {
        // Keep large surfaces coherent; reserve the noisier mix for broad weathered patches.
        // The keep's lowest courses weather: more of the mix, pushed toward its dark end.
        boolean keep = type == BuildingType.SQUARE_KEEP;
        double weather = keep ? (y <= 1 ? 0.5 : y <= 4 ? 0.3 : y <= 8 ? 0.12 : 0) : 0;
        String block = trim ? style.trim.block(p.seed(), x, y, z, 0)
                : Hash.noise3(p.seed(), "castle-masonry", x, y, z, 5) < 0.36 + weather
                ? style.wall.block(p.seed(), x, y, z, weather * 0.4) : style.wall.blocks().get(1);
        m.set(x, y, z, block);
    }

    private boolean inside(int x, int z, int inset) {
        if (x < inset || x >= w - inset || z < -w / 2 + inset || z >= -w / 2 + w - inset) return false;
        if (type != BuildingType.ROUND_WATCHTOWER) return true;
        double radius = w / 2.0 - inset;
        double dx = x - (w - 1) / 2.0, dz = z - (-w / 2 + (w - 1) / 2.0);
        return dx * dx + dz * dz <= radius * radius;
    }

    private void tower() {
        floors = KeepInterior.floorLevels(p);
        int z0 = -w / 2, z1 = z0 + w - 1;
        for (int y = -1; y < h; y++) {
            for (int x = 0; x < w; x++) for (int z = z0; z <= z1; z++) {
                if (!inside(x, z, 0)) continue;
                boolean shell = !inside(x, z, 3);
                boolean floor = y == -1 || y == h - 1;
                if (shell || floor) {
                    if (shell || y == -1 || y == h - 1) stone(x, y, z, false);
                    else m.set(x, y, z, style.timber);
                }
            }
        }
        towerMasonry();
        facadeDetails();
        if (type == BuildingType.SQUARE_KEEP) {
            keepTurrets();
            keepBatter();
            keepRoof();
        }
        if (type == BuildingType.ROUND_WATCHTOWER) roundCrown();
        if (type == BuildingType.GOTHIC_TURRET) gothicRoof();
        towerWindows();
        portal();
        KeepInterior.build(m, style, p);
        if (p.get(Params.ACCESS).ladder()) {
            // A continuous ladder shaft, including holes through each floor and the roof deck.
            // Use z=2 to keep its backing clear of both the portal and the arrow loops.
            for (int y = 0; y < h; y++) {
                stone(2, y, 2, false);
                m.set(3, y, 2, "minecraft:ladder", "facing", "east");
            }
            m.clear(3, h, 2);
            m.clear(3, h + 1, 2);
        }
    }

    /** Projecting plinths, set-off buttresses, string courses, and a machicolated cornice. */
    private void towerMasonry() {
        int z0 = -w / 2, z1 = z0 + w - 1;
        boolean keep = type == BuildingType.SQUARE_KEEP;
        for (int y = -1; y <= h + 1; y++) {
            // The keep takes its base from the batter and only a couple of strings: a slab at
            // every floor striped the faces flat. Other towers keep their storey bands.
            boolean band = keep ? keepBand(y) : y == 2 || y == h - 3 || y > 4 && floors.contains(y + 1);
            int spread = keep ? (band ? 1 : 0) : y < 0 ? 2 : y < 2 || band ? 1 : 0;
            if (spread > 0) {
                for (int x = -spread; x < w + spread; x++) for (int z = z0 - spread; z <= z1 + spread; z++) {
                    if (!inside(x, z, -spread) || inside(x, z, 0)) continue;
                    if (band) m.slab(x, y, z, style.trim.slab(p.seed(), x, y, z, 0), true);
                    else stone(x, y, z, y == -1);
                }
            }
            if (type == BuildingType.GOTHIC_TURRET && y < h) {
                int depth = y < h / 3 ? 3 : y < 2 * h / 3 ? 2 : 1;
                for (int face = 0; face < 4; face++) for (int u : new int[]{-w / 2 + 2, w / 2 - 2})
                    for (int side = -1; side <= 1; side++) for (int d = -depth; d <= 0; d++)
                        faceStone(face, u + side, y, d, side != 0 || y % 7 == 5);
            }
        }
        // A supported, overhanging fighting platform with individual corbels under it.
        for (int x = -1; x <= w; x++) for (int z = z0 - 1; z <= z1 + 1; z++) {
            if (!inside(x, z, -1) || inside(x, z, 1)) continue;
            stone(x, h - 1, z, true);
            if (!inside(x, z, 0) && Math.floorMod(x + z, 3) == 0) {
                String face = x < 0 ? "east" : x >= w ? "west" : z < z0 ? "south" : "north";
                if (keep) {
                    // Two-course corbels with open gaps between: the parapet reads as machicolated.
                    stone(x, h - 2, z, true);
                    m.stairs(x, h - 3, z, style.trim.stairs(p.seed(), x, h - 3, z, 0), face, true);
                } else m.stairs(x, h - 2, z, style.trim.stairs(p.seed(), x, h - 2, z, 0), face, true);
            }
            if (!inside(x, z, 0)) {
                stone(x, h, z, false);
                if (type == BuildingType.GOTHIC_TURRET) {
                    // The pavilion roof's eaves bear on this course: a solid wall-head, not
                    // battlements, or the crenels read as holes under the roof.
                    stone(x, h + 1, z, false);
                    stone(x, h + 2, z, true);
                } else if (keep ? keepMerlon(x, z) : Math.floorMod(x + z, 4) < 2) {
                    stone(x, h + 1, z, false);
                    m.slab(x, h + 2, z, style.trim.slab(p.seed(), x, h + 2, z, 0), false);
                }
            }
        }
        if (keep) keepPilasters();
    }

    /** Merlons counted out from the middle of each face, so every face mirrors about its centre. */
    private boolean keepMerlon(int x, int z) {
        int z0 = -w / 2;
        boolean xFace = x < 0 || x >= w;
        int along = xFace ? z - z0 : x;
        int fromCentre = Math.abs(2 * along - (w - 1)) / 2;
        return Math.floorMod(fromCentre, 4) < 2;
    }

    /** String courses on the keep: the hall floor and, on tall keeps, the top storey. */
    private boolean keepBand(int y) {
        if (floors.size() < 3) return false;
        if (y == floors.get(1) - 1) return true;
        return floors.size() >= 5 && y == floors.get(floors.size() - 2) - 1;
    }

    /** Pilaster buttress columns at mid-face, in the quiet field between the paired windows. */
    private int[] keepPilaster() {
        int parity = w % 2 == 0 ? 1 : 0;
        return new int[]{-1 - parity, 1};
    }

    /**
     * Norman flat buttresses: a strip one block proud up the middle of every face, from the
     * batter into the parapet, splitting each face into two bays. Dressed quoins every other
     * pair of courses on its arrises; the parapet corbels die into its head.
     */
    private void keepPilasters() {
        if (w < 19) return;
        int[] span = keepPilaster();
        for (int face = 0; face < 4; face++) for (int u = span[0]; u <= span[1]; u++) {
            boolean arris = u == span[0] || u == span[1];
            for (int y = 2; y <= h - 2; y++) faceStone(face, u, y, -1, y == h - 2 || arris && Math.floorMod(y, 4) < 2);
        }
    }

    /** Restrained quoin chains leave clear wall fields around the keep windows. */
    private void facadeDetails() {
        if (type == BuildingType.ROUND_WATCHTOWER) return;
        for (int face = 0; face < 4; face++) {
            // Staggered dressed stones at the corners tie the elevation to its buttresses.
            for (int y = 3; y < h - 3; y += 3)
                for (int side : new int[]{-1, 1})
                    for (int u = 0; u < 2; u++) faceStone(face, side * (w / 2 - 1 - u), y, 0, true);
        }
        if (type == BuildingType.SQUARE_KEEP && floors.get(1) >= 7) {
            // A steep, shallow entrance gable frames the portal rather than competing with turrets.
            for (int z = -4; z <= 4; z++) {
                int y = Math.min(9, floors.get(1)) - Math.abs(z);
                for (int fill = 0; fill <= y; fill++) stone(-1, fill, z, Math.abs(z) == 4);
                stone(-2, y, z, true);
                m.stairs(-2, y + 1, z, style.trim.stairs(p.seed(), -2, y, z, 0), z < 0 ? "south" : "north", false);
            }
        }
    }

    private int[] facePoint(int face, int u, int y, int depth) {
        return switch (face) {
            case 0 -> new int[]{depth, y, u};
            case 1 -> new int[]{w - 1 - depth, y, u};
            case 2 -> new int[]{w / 2 + u, y, -w / 2 + depth};
            default -> new int[]{w / 2 + u, y, -w / 2 + w - 1 - depth};
        };
    }

    private void faceStone(int face, int u, int y, int depth, boolean trim) {
        int[] q = facePoint(face, u, y, depth);
        stone(q[0], q[1], q[2], trim);
    }

    private void faceClear(int face, int u, int y, int depth) {
        int[] q = facePoint(face, u, y, depth);
        m.clear(q[0], q[1], q[2]);
    }

    private void faceSlab(int face, int u, int y, int depth) {
        int[] q = facePoint(face, u, y, depth);
        m.slab(q[0], y, q[2], style.trim.slab(p.seed(), q[0], y, q[2], 0), true);
    }

    private void towerWindows() {
        if (type == BuildingType.SQUARE_KEEP) { keepWindows(); return; }
        boolean gothic = type == BuildingType.GOTHIC_TURRET;
        var levels = floors;
        for (int face = 0; face < 4; face++) for (int level = 0; level < levels.size() - 1; level++) {
            int y = levels.get(level) + 1;
            int clear = levels.get(level + 1) - levels.get(level);
            int[] offsets = type == BuildingType.SQUARE_KEEP ? new int[]{-w / 4, w / 4} : new int[]{0};
            for (int offset : offsets) {
                int rise = Math.min(gothic ? 4 : 3, clear - 2);
                int radius = gothic ? 1 : 0;
                for (int u = -radius; u <= radius; u++) for (int dy = 0; dy < rise - Math.abs(u); dy++) {
                    for (int d = -1; d < 3; d++) faceClear(face, offset + u, y + dy, d);
                    int[] glass = facePoint(face, offset + u, y + dy, 1);
                    if (gothic) m.set(glass[0], glass[1], glass[2], "minecraft:cyan_stained_glass");
                }
                for (int dy = 0; dy < rise - 1; dy++) for (int side : new int[]{-radius - 1, radius + 1})
                    faceStone(face, offset + side, y + dy, -1, true);
                for (int u = -radius - 1; u <= radius + 1; u++) {
                    faceSlab(face, offset + u, y - 1, -1);
                    int hood = y + rise - Math.min(radius + 1, Math.abs(u));
                    faceStone(face, offset + u, hood, -1, true);
                    faceSlab(face, offset + u, hood + 1, -1);
                }
                if (gothic) for (int dy = 0; dy < 2; dy++) faceStone(face, offset, y + dy, 0, true);
            }
        }
    }

    /** Narrow defensive loops below, paired domestic lights above in the larger keeps.
     * Jambs are bonded into the face. Only the sill and hood project; the opening widens
     * through the wall towards the room, rather than remaining a dark square-cut tunnel.
     */
    private void keepWindows() {
        int parity = w % 2 == 0 ? 1 : 0;
        boolean paired = w >= 25;
        int offset = Math.max(3, w / 2 - (w >= 21 ? 3 : 2) - 5);
        int[] centres = w >= 19 ? new int[]{-offset - parity, offset} : new int[]{-parity};
        for (int face = 0; face < 4; face++) for (int level = 0; level < floors.size() - 1; level++) {
            if (face == 0 && level == 0) continue; // The entrance owns the ground-floor west bay.
            int base = floors.get(level), gap = floors.get(level + 1) - base;
            int y = base + 2, rise = Math.min(3, gap - 3);
            int radius = paired && level > 0 ? 1 : 0;
            for (int centre : centres) {
                // Cut projecting stage/crown bands too when a short upper storey meets them.
                if (level > 0) for (int u = -radius; u <= radius; u++) for (int dy = 0; dy < rise; dy++)
                    faceClear(face, centre + u, y + dy, -1);
                for (int d = 0; d < 3; d++) {
                    int reveal = radius + (d > 0 ? 1 : 0);
                    for (int u = -reveal; u <= reveal; u++) {
                        // Continuous dressed sill and lintel support every layer of the opening.
                        faceStone(face, centre + u, y - 1, d, true);
                        faceStone(face, centre + u, y + rise, d, true);
                        for (int dy = 0; dy < rise; dy++) faceClear(face, centre + u, y + dy, d);
                    }
                    for (int side : new int[]{-reveal - 1, reveal + 1})
                        for (int dy = 0; dy < rise; dy++) faceStone(face, centre + side, y + dy, d, true);
                }
                // Slender stone mullion sits in the outer plane; the inner embrasure stays open.
                if (radius > 0) for (int dy = 0; dy < rise; dy++) {
                    int[] q = facePoint(face, centre, y + dy, 0);
                    m.set(q[0], q[1], q[2], style.trim.wall(p.seed(), q[0], q[1], q[2], 0));
                }
                // Nothing projects: sills stacked up the face read as a grid of ledges. Ground
                // loops are barred so the keep cannot be seen straight through.
                if (level == 0) for (int dy = 0; dy < rise; dy++) {
                    int[] q = facePoint(face, centre, y + dy, 0);
                    m.set(q[0], q[1], q[2], "minecraft:iron_bars");
                }
            }
        }
    }

    private void portal() {
        for (int z = -3; z <= 3; z++) {
            int top = 6 - Math.abs(z);
            for (int y = 0; y <= top; y++) {
                if (Math.abs(z) == 3 || y == top) {
                    for (int x = -2; x <= 0; x++) stone(x, y, z, true);
                } else for (int x = -2; x < 3; x++) m.clear(x, y, z);
            }
        }
    }

    /** The keep's turret decks stand this far above the main fighting deck. */
    public static final int KEEP_TURRET_RISE = 5;

    private static boolean inOctagon(int dx, int dz, int r) {
        return Math.abs(dx) <= r && Math.abs(dz) <= r && Math.abs(dx) + Math.abs(dz) <= r * 2 - 1;
    }

    private static boolean octagonEdge(int dx, int dz, int r) {
        return inOctagon(dx, dz, r) && (!inOctagon(dx + 1, dz, r) || !inOctagon(dx - 1, dz, r)
                || !inOctagon(dx, dz + 1, r) || !inOctagon(dx, dz - 1, r));
    }

    /** Stair facing from a ring cell back toward the centre of its ring. */
    private static String towardCentre(int dx, int dz) {
        return Math.abs(dx) >= Math.abs(dz) ? (dx > 0 ? "west" : "east") : (dz > 0 ? "north" : "south");
    }

    /**
     * Four octagonal drums rise well clear of the parapet (as at Hedingham and Rochester) and
     * corbel out a block into their own crowns, crenellated all the way round. All four are
     * alike, so the keep's top mirrors on every face.
     */
    private void keepTurrets() {
        int radius = w >= 21 ? 3 : 2, crown = radius + 1, deck = h + KEEP_TURRET_RISE;
        for (int cx : new int[]{1, w - 2}) for (int cz : new int[]{-w / 2 + 1, -w / 2 + w - 2}) {
            for (int y = -1; y < deck; y++) for (int dx = -radius; dx <= radius; dx++) for (int dz = -radius; dz <= radius; dz++) {
                if (!inOctagon(dx, dz, radius)) continue;
                boolean edge = octagonEdge(dx, dz, radius);
                if (edge || y < 2) stone(cx + dx, y, cz + dz, y < 2 || keepBand(y));
                // The shaft above the main deck stays open to the turret's own deck.
                else if (y >= h + 2) m.clear(cx + dx, y, cz + dz);
            }
            for (int dx = -crown; dx <= crown; dx++) for (int dz = -crown; dz <= crown; dz++) {
                if (!inOctagon(dx, dz, crown)) continue;
                int x = cx + dx, z = cz + dz;
                boolean edge = octagonEdge(dx, dz, crown);
                if (!inOctagon(dx, dz, radius))
                    m.stairs(x, deck - 1, z, style.trim.stairs(p.seed(), x, deck - 1, z, 0), towardCentre(dx, dz), true);
                stone(x, deck, z, true);
                if (!edge) continue;
                stone(x, deck + 1, z, false);
                if (crownMerlon(dx, dz, crown)) {
                    stone(x, deck + 2, z, false);
                    m.slab(x, deck + 3, z, style.trim.slab(p.seed(), x, deck + 3, z, 0), false);
                }
            }
            // Slits on the two outward drum faces, with deep reveals.
            for (int y = 4; y < deck - 3; y += 7) for (int dy = 0; dy < 2; dy++) {
                m.clear(cx < w / 2 ? cx - radius : cx + radius, y + dy, cz);
                m.clear(cx, y + dy, cz < 0 ? cz - radius : cz + radius);
            }
        }
    }

    /**
     * Merlons round an octagonal crown: every edge cell lies on a side ({@code |dx|} or
     * {@code |dz|} equal to the radius). Counting along each side from its corner, merlon and
     * crenel alternate, so the corners are solid and the ring mirrors across both axes.
     */
    private static boolean crownMerlon(int dx, int dz, int crown) {
        int along = Math.abs(dx) == crown ? Math.abs(dz) : Math.abs(dx);
        return Math.floorMod(crown - 1 - along, 2) == 0;
    }

    /**
     * A plinth one block out from everything standing on the ground (wall, turrets, pilasters,
     * the entrance gable), weathered with stairs, in the darker plinth stone. The approach to
     * the door is left level.
     */
    private void keepBatter() {
        int z0 = -w / 2, pad = 9;
        int x0 = -pad, x1 = w + pad, zl = z0 - pad, zh = z0 + w + pad;
        java.util.Set<Long> mask = new java.util.HashSet<>();
        for (int x = x0; x <= x1; x++) for (int z = zl; z <= zh; z++)
            if (!m.air(x, 0, z) || !m.air(x, 3, z)) mask.add(((long) x << 32) ^ (z & 0xffffffffL));
        java.util.function.BiPredicate<Integer, Integer> in = (x, z) -> mask.contains(((long) x << 32) ^ (z & 0xffffffffL));
        int[][] dirs = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        for (int x = x0; x <= x1; x++) for (int z = zl; z <= zh; z++) {
            if (in.test(x, z)) continue;
            int d = 0;
            for (int r = 1; r <= 1 && d == 0; r++)
                for (int dx = -r; dx <= r && d == 0; dx++) for (int dz = -r; dz <= r; dz++)
                    if (in.test(x + dx, z + dz)) { d = r; break; }
            if (d == 0) continue;
            String facing = null;
            for (int[] q : dirs) if (in.test(x + q[0] * d, z + q[1] * d)) { facing = Mason.dir(q[0], q[1]); break; }
            if (facing == null) for (int[] q : dirs)
                for (int s = -d; s <= d && facing == null; s++)
                    if (in.test(x + q[0] * d + q[1] * s, z + q[1] * d + q[0] * s)) facing = Mason.dir(q[0], q[1]);
            if (facing == null) facing = "north";
            // One slim set-off: a two-course plinth a block out, weathered with a stair.
            m.set(x, -1, z, style.plinth.block(p.seed(), x, -1, z, 0.1));
            m.set(x, 0, z, style.plinth.block(p.seed(), x, 0, z, 0.1));
            m.stairs(x, 1, z, style.plinth.stairs(p.seed(), x, 1, z, 0.1), facing, false);
        }
        for (int x = -pad; x <= -2; x++) for (int z = -2; z <= 2; z++) for (int y = 0; y <= 2; y++) m.clear(x, y, z);
    }

    /**
     * A pyramidal roof over the middle of the deck, on posts, its eaves a course above the
     * merlons: the keep gets a roofline over its battlements while the walk round the parapet,
     * the ladder exit and the central fighting space stay open beneath it.
     */
    private void keepRoof() {
        if (w < 19) return;
        int walk = w >= 25 ? 4 : 3, z0 = -w / 2;
        int lx = 3 + walk, hx = w - 4 - walk, lz = z0 + 3 + walk, hz = z0 + w - 4 - walk;
        int eave = h + 3;
        for (int x : new int[]{lx, hx}) for (int z : new int[]{lz, hz})
            for (int y = h; y < eave; y++) m.set(x, y, z, style.timberLog, "axis", "y");
        for (int k = 0; ; k++) {
            int ax = lx + k, bx = hx - k, az = lz + k, bz = hz - k, y = eave + k;
            if (ax > bx || az > bz) break;
            boolean last = bx - ax <= 1 || bz - az <= 1;
            for (int x = ax; x <= bx; x++) for (int z = az; z <= bz; z++) {
                boolean ring = x == ax || x == bx || z == az || z == bz;
                if (!ring) continue;
                if (last) {
                    m.slab(x, y, z, style.ridge.slab(p.seed(), x, y, z, 0), false);
                    continue;
                }
                String facing = x == ax ? "east" : x == bx ? "west" : z == az ? "south" : "north";
                m.stairs(x, y, z, style.roof.stairs(p.seed(), x, y, z, 0), facing, false);
            }
            if (last) {
                // Only an odd keep has a middle block to carry a finial; an even one ends in
                // its level cap, so the apex is never off-centre.
                if (ax == bx && az == bz) {
                    m.set(ax, y, az, style.ridge.block(p.seed(), ax, y, az, 0));
                    m.set(ax, y + 1, az, style.trim.wall(p.seed(), ax, y + 1, az, 0));
                    m.set(ax, y + 2, az, "minecraft:lightning_rod");
                }
                break;
            }
        }
    }

    private void roundCrown() {
        int z0 = -w / 2, z1 = z0 + w - 1;
        for (int x = -2; x <= w + 1; x++) for (int z = z0 - 2; z <= z1 + 2; z++) {
            if (!inside(x, z, -2)) continue;
            boolean edge = !inside(x, z, -1);
            stone(x, h - 1, z, true);
            if (!inside(x, z, 0)) {
                stone(x, h - 2, z, true);
                if (Math.floorMod(x + z, 3) == 0) stone(x, h - 3, z, true);
            }
            m.clear(x, h, z); m.clear(x, h + 1, z); m.clear(x, h + 2, z);
            if (edge) {
                stone(x, h, z, false);
                // Merlons by angle: a whole number of periods per quarter (about three blocks
                // each), a merlon centred on every axis, so all four quarters mirror.
                double angle = Math.atan2(z - (z0 + (w - 1) / 2.0), x - (w - 1) / 2.0);
                int periods = 4 * Math.max(2, (int) Math.round(Math.PI * (w + 4) / 12.0));
                double t = angle * periods / (2 * Math.PI);
                if (Math.abs(t - Math.rint(t)) < 0.3) {
                    stone(x, h + 1, z, false);
                    m.slab(x, h + 2, z, style.trim.slab(p.seed(), x, h, z, 0), false);
                }
            }
        }
    }

    private void gothicRoof() {
        int z0 = -w / 2, z1 = z0 + w - 1;
        // A tall concave pavilion: flared eaves, steep lower slopes and a needle finial.
        for (int y = h + 3; y <= h + 4 + w; y++) {
            int inset = (y - h - 4) / 2;
            int lo = y == h + 3 ? -2 : Math.max(0, inset), hi = w - 1 - lo;
            if (lo > hi) break;
            for (int x = lo; x <= hi; x++) for (int z = z0 + lo; z <= z1 - lo; z++) {
                String block = style.roof.block(p.seed(), x, y, z, 0);
                boolean edge = x <= lo + 1 || x >= hi - 1 || z <= z0 + lo + 1 || z >= z1 - lo - 1;
                if (!edge) continue;
                m.set(x, y, z, block);
                if (y > h + 3 && (y - h - 4) % 2 == 1 && (x == lo || x == hi || z == z0 + lo || z == z1 - lo)) {
                    String facing = x == lo ? "east" : x == hi ? "west" : z == z0 + lo ? "south" : "north";
                    m.stairs(x, y, z, style.roof.stairs(p.seed(), x, y, z, 0), facing, false);
                }
            }
        }
        int tip = h + w + 4;
        for (int y = tip; y < tip + 4; y++) m.set(w / 2, y, 0, style.trim.wall(p.seed(), w / 2, y, 0, 0));
        // Turret pinnacles continue the buttress axes beside the eaves.
        for (int cx : new int[]{0, w - 1}) for (int cz : new int[]{z0, z1}) {
            for (int y = h - 2; y < h + 6; y++) for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++)
                stone(cx + dx, y, cz + dz, y % 3 == 0);
            for (int y = h + 6; y <= h + 10; y++) {
                stone(cx, y, cz, true);
                if (y == h + 6) for (int d : new int[]{-1, 1}) { stone(cx + d, y, cz, true); stone(cx, y, cz + d, true); }
            }
            m.set(cx, h + 11, cz, style.trim.wall(p.seed(), cx, h, cz, 0));
        }
        gothicDormers();
        for (int x : new int[]{2, w - 3}) for (int z : new int[]{z0 + 2, z1 - 2})
            for (int y = h; y < h + 3; y++) m.set(x, y, z, style.timberLog, "axis", "y");
    }

    /** Depth of the outer roof shell from the face plane at height {@code y} (see gothicRoof). */
    private int roofDepth(int y) {
        return Math.max(0, (y - h - 4) / 2);
    }

    private void faceStairs(int face, int u, int y, int depth, Style.Mix mix, int towardsU, boolean top) {
        int[] q = facePoint(face, u, y, depth);
        String facing = face < 2 ? (towardsU > 0 ? "south" : "north") : (towardsU > 0 ? "east" : "west");
        m.stairs(q[0], y, q[2], mix.stairs(p.seed(), q[0], y, q[2], 0), facing, top);
    }

    /** Copper-clad dormers with a dressed stone front. The front carries a pointed two-light
     * window (haunch stairs, a slender wall-block mullion, panes recessed one block), a 1:1
     * coped gable and a finial. Behind it a small copper gable roof and cheeks run back into
     * the main roof, and the opening is cut through both roof shells into the hollow attic. */
    private void gothicDormers() {
        int mid = w % 2 == 0 ? -1 : 0;
        int sill = h + 4, head = h + 8, apex = h + 10;
        // Broad roofs take a pair per face so the dormers stay in scale with the slope.
        int[] centres = w >= 27 ? new int[]{mid - w / 4, mid + w / 4} : new int[]{mid};
        for (int c : centres) for (int face = 0; face < 4; face++) {
            for (int u = -2; u <= 2; u++) faceStone(face, c + u, sill, 0, true);
            // Opening, cheeks and the void behind it, cut through both roof shells.
            for (int y = sill + 1; y < apex; y++) {
                int span = y <= head ? 1 : 0;
                for (int u = -span; u <= span; u++)
                    for (int d = y <= head ? 0 : 1; d <= roofDepth(y) + 1; d++) faceClear(face, c + u, y, d);
                if (y > head) continue;
                for (int u = -1; u <= 1; u++) {
                    int[] q = facePoint(face, c + u, y, 1);
                    m.set(q[0], y, q[2], "minecraft:cyan_stained_glass_pane");
                }
                if (y == head) continue;
                for (int side : new int[]{-2, 2}) {
                    faceStone(face, c + side, y, 0, true);
                    for (int d = 1; d < Math.max(2, roofDepth(y)); d++) {
                        int[] q = facePoint(face, c + side, y, d);
                        m.set(q[0], y, q[2], style.roof.block(p.seed(), q[0], y, q[2], 0));
                    }
                }
                int[] q = facePoint(face, c, y, 0);
                m.set(q[0], y, q[2], style.trim.wall(p.seed(), q[0], y, q[2], 0));
            }
            // Pointed head: haunches spring from the jambs, leaving a glazed point at the centre.
            faceStairs(face, c - 1, head, 0, style.trim, -1, true);
            faceStairs(face, c + 1, head, 0, style.trim, 1, true);
            faceStone(face, c, head + 1, 0, true);
            // Coped gable in front, copper gable roof behind, both at 1:1 to a slab ridge.
            for (int k = 0; k < 2; k++) for (int side : new int[]{-1, 1}) {
                int u = side * (2 - k), y = head + k;
                for (int d = 0; d < Math.max(2, roofDepth(y)); d++)
                    faceStairs(face, c + u, y, d, d == 0 ? style.trim : style.roof, -side, false);
            }
            faceStone(face, c, apex, 0, true);
            int[] fin = facePoint(face, c, apex + 1, 0);
            m.set(fin[0], apex + 1, fin[2], style.trim.wall(p.seed(), fin[0], apex, fin[2], 0));
            for (int d = 1; d < Math.max(2, roofDepth(apex)); d++) {
                int[] q = facePoint(face, c, apex, d);
                m.slab(q[0], apex, q[2], style.roof.slab(p.seed(), q[0], apex, q[2], 0), false);
            }
        }
    }
}
