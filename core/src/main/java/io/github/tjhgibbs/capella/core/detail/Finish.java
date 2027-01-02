package io.github.tjhgibbs.capella.core.detail;

import io.github.tjhgibbs.capella.core.blockstate.BlockState;
import io.github.tjhgibbs.capella.core.blockstate.Blockstates;
import io.github.tjhgibbs.capella.core.geom.Dir;
import io.github.tjhgibbs.capella.core.palette.Material;
import io.github.tjhgibbs.capella.core.palette.MaterialRole;
import io.github.tjhgibbs.capella.core.palette.Palette;
import io.github.tjhgibbs.capella.core.palette.Palettes;
import io.github.tjhgibbs.capella.core.params.BuildingParams;
import io.github.tjhgibbs.capella.core.params.Params;
import io.github.tjhgibbs.capella.core.params.Params.Lighting;
import io.github.tjhgibbs.capella.core.params.Params.Windows;
import io.github.tjhgibbs.capella.core.raster.RasterPass;
import io.github.tjhgibbs.capella.core.raster.Volume;
import io.github.tjhgibbs.capella.core.small.Style;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/**
 * The last word on a finished volume's light sources ({@link Params#LIGHTING}) and, on towers and
 * garrison buildings, its window glass ({@link Params#WINDOWS}). Works on the placed blocks, so
 * every generator gets the same treatment without threading the settings through it. Run it
 * before the volume is normalised: iron bars put where full glass stood need their connections.
 */
public final class Finish {
    private Finish() {
    }

    /** Marks a palette entry whose replacement depends on where it stands (stained glass). */
    private static final int PER_VOXEL = -1;

    /** @return whether any block changed */
    public static boolean apply(Volume v, BuildingParams p) {
        // Before the lights: a hearth becomes candles, which the lighting setting then dims.
        boolean changed = decorative(v, p) | lightsAndWindows(v, p);
        if (Params.applies(Params.ROOFING, p.get(Params.TYPE))) changed |= roofs(v, p) | floodlights(v, p);
        return changed;
    }

    private static boolean floodlights(Volume v, BuildingParams p) {
        Params.Floodlights kind = p.get(Params.FLOODLIGHTS);
        // Parts set their own accents, on the collars of their shafts and turrets.
        return !(kind == Params.Floodlights.ACCENTS && p.get(Params.TYPE).group == Params.Group.PARTS) && Floodlight.apply(v, kind, !p.get(Params.TYPE).cathedralPlan());
    }

    /** For each column, the level its roof starts from; out of reach where what is on top is not part of a broad surface of roofing. */
    private static int[] fields(Volume v, byte[] kind) {
        int w = v.sizeX, l = v.sizeZ;
        int[] top = new int[w * l], out = new int[w * l];
        java.util.Arrays.fill(top, Integer.MIN_VALUE);
        java.util.Arrays.fill(out, Integer.MAX_VALUE);
        for (int z = 0; z < l; z++) for (int x = 0; x < w; x++) for (int y = v.minY + v.sizeY - 1; y >= v.minY; y--) {
            int id = v.idAt(v.minX + x, y, v.minZ + z);
            if (id == 0) continue;
            if (id < kind.length && (kind[id] == 1 || kind[id] == 3)) top[z * w + x] = y;
            break;
        }
        for (int z = 0; z < l; z++) for (int x = 0; x < w; x++) {
            int at = top[z * w + x], n = 0;
            if (at == Integer.MIN_VALUE) continue;
            for (int dz = -2; dz <= 2; dz++) for (int dx = -2; dx <= 2; dx++) {
                int nx = x + dx, nz = z + dz;
                if (nx >= 0 && nz >= 0 && nx < w && nz < l && top[nz * w + nx] != Integer.MIN_VALUE && Math.abs(top[nz * w + nx] - at) <= 7) n++;
            }
            if (n >= 14) out[z * w + x] = at - 3;
        }
        return out;
    }

    /** Lays another covering wherever the stone's own roofing is, unless its walls are built of the same thing. */
    private static boolean roofs(Volume v, BuildingParams p) {
        Style.Mix[] to = Style.roofing(p.get(Params.ROOFING));
        // Parts are roofed in it to begin with.
        if (to == null || p.get(Params.TYPE).group == Params.Group.PARTS) return false;
        Style s = Style.of(p.get(Params.STONE));
        Set<String> roof = Style.names(s.roof), ridge = Style.names(s.ridge), keep = Style.names(s.wall, s.trim, s.plinth, s.floorField, s.floorAccent);
        if (p.get(Params.TYPE).group == Params.Group.CATHEDRALS || p.get(Params.TYPE).group == Params.Group.ABBEYS) {
            Palette own = Palettes.get(p.get(Params.STONE).paletteId);
            for (Material m : own.roles.get(MaterialRole.ROOF).materials) roof.addAll(m.forms.values());
            for (MaterialRole r : new MaterialRole[]{MaterialRole.MASONRY_MAIN, MaterialRole.MASONRY_TRIM, MaterialRole.MASONRY_FINE, MaterialRole.RIB}) {
                if (own.roles.containsKey(r)) for (Material m : own.roles.get(r).materials) keep.addAll(m.forms.values());
            }
        }
        int n = v.paletteSize();
        byte[] kind = new byte[n];
        boolean any = false;
        for (int id = 1; id < n; id++) {
            String name = v.stateOfId(id).name;
            // The same block in walls and roof: told apart by whether it lies in a field of the same, under the sky.
            kind[id] = (byte) (keep.contains(name) ? roof.contains(name) ? 3 : 0 : roof.contains(name) ? 1 : ridge.contains(name) ? 2 : 0);
            any |= kind[id] != 0;
        }
        if (!any) return false;
        Map<String, Integer> ids = new HashMap<>();
        int[] sky = fields(v, kind);
        for (int y = v.minY; y < v.minY + v.sizeY; y++)
            for (int z = v.minZ; z < v.minZ + v.sizeZ; z++)
                for (int x = v.minX; x < v.minX + v.sizeX; x++) {
                    int id = v.idAt(x, y, z);
                    if (id >= n || kind[id] == 0) continue;
                    if (kind[id] == 3 && y < sky[(z - v.minZ) * v.sizeX + x - v.minX]) continue;
                    BlockState old = v.stateOfId(id);
                    String name = to[kind[id] == 2 ? 1 : 0].like(old.name, p.seed(), x, y, z);
                    v.setId(x, y, z, ids.computeIfAbsent(name + id, k -> v.intern(new BlockState(name, old.props))), v.passAt(x, y, z));
                }
        return true;
    }

    /**
     * Unless {@link Params#FUNCTIONAL_BLOCKS} is on, swaps every block a survival player could work
     * at, store in, sleep in or eat for a plain one of much the same shape and colour.
     *
     * @return whether any block changed
     */
    public static boolean decorative(Volume v, BuildingParams p) {
        if (p.bool(Params.FUNCTIONAL_BLOCKS)) return false;
        int n = v.paletteSize();
        int[] map = new int[n];
        boolean any = false;
        for (int id = 1; id < n; id++) {
            BlockState s = v.stateOfId(id), next = plain(s);
            map[id] = next == s ? id : v.intern(next);
            any |= next != s;
        }
        if (!any) return false;
        boolean changed = false;
        for (int y = v.minY; y < v.minY + v.sizeY; y++)
            for (int z = v.minZ; z < v.minZ + v.sizeZ; z++)
                for (int x = v.minX; x < v.minX + v.sizeX; x++) {
                    int id = v.idAt(x, y, z);
                    if (id >= n || map[id] == id) continue;
                    v.setId(x, y, z, map[id], v.passAt(x, y, z));
                    changed = true;
                }
        return changed;
    }

    /** The lookalike for a functional block; the same instance for anything else. */
    private static BlockState plain(BlockState s) {
        String n = s.name.substring(s.name.indexOf(':') + 1);
        if (n.endsWith("_bed")) return state(("head".equals(s.prop("part")) ? "birch" : "spruce") + "_slab", "type", "bottom");
        return switch (n) {
            case "barrel" -> {
                String f = String.valueOf(s.prop("facing"));
                yield state("stripped_spruce_log", "axis", f.equals("east") || f.equals("west") ? "x" : f.equals("north") || f.equals("south") ? "z" : "y");
            }
            case "chest", "trapped_chest", "composter", "crafting_table", "fletching_table", "smithing_table", "cartography_table",
                 "loom", "note_block", "jukebox" -> state("stripped_spruce_wood", "axis", "y");
            case "bookshelf", "chiseled_bookshelf" -> state("spruce_planks");
            case "lectern" -> state("spruce_stairs", "facing", opposite(s.prop("facing")), "half", "bottom");
            case "cauldron", "water_cauldron" -> state("smooth_stone_slab", "type", "bottom");
            case "furnace", "smoker", "blast_furnace", "stonecutter" -> state("cobblestone");
            case "anvil", "chipped_anvil", "damaged_anvil", "grindstone" -> state("polished_deepslate_wall");
            case "campfire", "soul_campfire" -> state("candle", "candles", "4", "lit", "true");
            case "brewing_stand" -> state("candle", "candles", "2", "lit", "true");
            case "hay_block" -> state("bamboo_mosaic");
            case "bell" -> state("waxed_weathered_cut_copper");
            case "lightning_rod" -> state("iron_chain", "axis", "y");
            default -> s;
        };
    }

    private static BlockState state(String name, String... props) {
        Map<String, String> m = new LinkedHashMap<>();
        for (int i = 0; i + 1 < props.length; i += 2) m.put(props[i], props[i + 1]);
        return Blockstates.makeState(name, m);
    }

    private static String opposite(String facing) {
        return facing == null ? "north" : Dir.of(facing).opposite().id();
    }

    private static boolean lightsAndWindows(Volume v, BuildingParams p) {
        Lighting lighting = p.get(Params.LIGHTING);
        Windows windows = Params.glazed(p.get(Params.TYPE)) ? p.get(Params.WINDOWS) : null;
        int n = v.paletteSize();
        int[] map = new int[n];
        boolean any = false;
        for (int id = 0; id < n; id++) {
            map[id] = id;
            if (id == 0) continue;
            BlockState s = v.stateOfId(id);
            BlockState next = light(s, lighting);
            if (windows != null && glass(s.name)) {
                if (windows == Windows.STAINED) {
                    map[id] = PER_VOXEL;
                    any = true;
                    continue;
                }
                next = window(s, windows);
            }
            if (next == s) continue;
            map[id] = next == null ? 0 : v.intern(next);
            any |= map[id] != id;
        }
        if (!any) return false;
        Style.Mix stained = windows == Windows.STAINED ? Style.of(p.get(Params.STONE)).glassRich : null;
        boolean changed = false, harbour = p.get(Params.TYPE).harbour();
        for (int y = v.minY; y < v.minY + v.sizeY; y++)
            for (int z = v.minZ; z < v.minZ + v.sizeZ; z++)
                for (int x = v.minX; x < v.minX + v.sizeX; x++) {
                    int id = v.idAt(x, y, z);
                    if (id >= n || map[id] == id) continue;
                    int to = map[id];
                    if (to == PER_VOXEL) {
                        BlockState s = v.stateOfId(id);
                        String pane = stained.block(p.seed(), x, y, z, 0);
                        // Full glass blocks take the same colour's block.
                        String name = s.name.endsWith("_pane") ? pane : pane.substring(0, pane.length() - "_pane".length());
                        to = v.intern(new BlockState(name, s.props));
                        if (to == id) continue;
                    }
                    if (to == 0 && y < 0 && harbour && !"true".equals(v.stateOfId(id).prop("waterlogged"))) {
                        // Left empty, a place below the water keeps the sea that was there: clear it as Tide does.
                        v.setId(x, y, z, v.intern(new BlockState("minecraft:cave_air", Map.of())), v.passAt(x, y, z));
                    } else v.setId(x, y, z, to, to == 0 ? RasterPass.NONE : v.passAt(x, y, z));
                    changed = true;
                }
        return changed;
    }

    private static boolean glass(String name) {
        String n = name.startsWith("minecraft:") ? name.substring(10) : name;
        return n.equals("glass") || n.equals("glass_pane") || n.endsWith("_stained_glass") || n.endsWith("_stained_glass_pane");
    }

    /** Null means air. */
    private static BlockState window(BlockState s, Windows w) {
        boolean pane = s.name.endsWith("_pane");
        return switch (w) {
            case GLASS -> new BlockState(pane ? "minecraft:glass_pane" : "minecraft:glass", s.props);
            case IRON_BARS -> new BlockState("minecraft:iron_bars", pane ? s.props : Map.of());
            case EMPTY -> null;
            case STAINED -> throw new IllegalStateException("stained glass is chosen per voxel");
        };
    }

    /** Null means air; the same instance means unchanged. */
    private static BlockState light(BlockState s, Lighting lighting) {
        if (lighting == Lighting.BRIGHT) return s;
        String n = s.name;
        boolean dim = lighting == Lighting.DIM;
        switch (n) {
            case "minecraft:lantern", "minecraft:soul_lantern":
                return dim ? new BlockState("minecraft:soul_lantern", s.props) : null;
            case "minecraft:torch", "minecraft:soul_torch":
                return dim ? new BlockState("minecraft:soul_torch", s.props) : null;
            case "minecraft:wall_torch", "minecraft:soul_wall_torch":
                return dim ? new BlockState("minecraft:soul_wall_torch", s.props) : null;
            case "minecraft:campfire", "minecraft:soul_campfire":
                return dim ? new BlockState("minecraft:soul_campfire", s.props) : with(s, "lit", "false");
            default:
                break;
        }
        if (n.endsWith("candle") && s.prop("candles") != null) {
            if (!dim) return with(s, "lit", "false");
            int count = Integer.parseInt(s.prop("candles"));
            // Half as many, rounded up: a single candle stays.
            return with(s, "candles", Integer.toString((count + 1) / 2));
        }
        return s;
    }

    private static BlockState with(BlockState s, String key, String value) {
        if (value.equals(s.prop(key))) return s;
        Map<String, String> props = new LinkedHashMap<>(s.props);
        props.put(key, value);
        return new BlockState(s.name, props);
    }
}
