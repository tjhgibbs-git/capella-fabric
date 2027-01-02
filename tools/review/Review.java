import io.github.tjhgibbs.capella.core.BuildingGenerator;
import io.github.tjhgibbs.capella.core.params.BuildingParams;
import io.github.tjhgibbs.capella.core.params.Params;
import io.github.tjhgibbs.capella.core.params.Presets;
import io.github.tjhgibbs.capella.core.voxel.BlockVolume;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

/**
 * Looks at finished blocks for what goes wrong in small buildings, and works out where a camera should stand in them.
 * Run through run.sh.
 *
 *   audit {preset[,preset]|group|all} [seeds] [Param=value,...]   one line of findings per building
 *   plan  {preset|encoded} seed [Param=value,...]                 JSON for ingame.py: size, params and cameras
 *   function FILE {preset|encoded} seed [Param=value,...]         the building as an .mcfunction, and its plan as for plan
 *   hash  {preset|all} [seeds]                                    block hash per building, to prove what did not change
 *
 * Coordinates are relative to the building's origin, for a player facing south (turns = 1).
 */
public class Review {
    static final int[][] SIDES = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
    static BlockVolume v;
    static String[] pal;
    static boolean[] air, full, pass, ladder;
    static int[] light;

    public static void main(String[] a) throws Exception {
        switch (a[0]) {
            case "audit" -> {
                System.out.printf("%-18s %4s %-11s %7s | %s%n", "building", "seed", "size", "blocks", "findings");
                for (String id : ids(a[1])) for (String s : (a.length > 2 ? a[2] : "1").split(",")) audit(id, params(id, Long.parseLong(s), a, 3));
            }
            case "plan" -> plan(a[1], params(a[1], Long.parseLong(a[2]), a, 3));
            case "function" -> function(Path.of(a[1]), params(a[2], Long.parseLong(a[3]), a, 4));
            case "hash" -> {
                for (String id : ids(a[1])) for (String s : (a.length > 2 ? a[2] : "1").split(",")) {
                    load(params(id, Long.parseLong(s), a, 3));
                    long h = 7;
                    for (int i : v.data()) h = h * 1000003 + pal[i].hashCode();
                    System.out.println(id + " " + s + " " + Long.toHexString(h));
                }
            }
            default -> throw new IllegalArgumentException(a[0]);
        }
    }

    static List<String> ids(String which) {
        List<String> out = new ArrayList<>();
        for (String w : which.split(",")) {
            if (Presets.exists(w)) { out.add(w); continue; }
            boolean any = false;
            for (var p : Presets.all()) {
                Params.Group g = p.params(1).get(Params.TYPE).group;
                if (w.equals("all") ? g != Params.Group.CATHEDRALS : g.name().equalsIgnoreCase(w)) { out.add(p.id()); any = true; }
            }
            if (!any) throw new IllegalArgumentException("no such preset or group: " + w);
        }
        return out;
    }

    /** Overrides use the encoded keys, e.g. width=13,stone=sandstone. */
    static BuildingParams params(String id, long seed, String[] a, int from) {
        BuildingParams p = id.contains("=") ? BuildingParams.decode(id) : Presets.get(id).params(seed);
        if (a.length <= from || a[from].isBlank()) return p;
        StringBuilder s = new StringBuilder();
        Map<String, String> over = new LinkedHashMap<>();
        for (String kv : a[from].split(",")) over.put(kv.substring(0, kv.indexOf('=')), kv);
        String enc = p.encode(), sep = enc.contains(";") ? ";" : enc.contains("&") ? "&" : ",";
        for (String kv : enc.split(sep)) {
            String k = kv.contains("=") ? kv.substring(0, kv.indexOf('=')) : kv;
            s.append(s.isEmpty() ? "" : sep).append(over.containsKey(k) ? over.remove(k) : kv);
        }
        for (String kv : over.values()) s.append(sep).append(kv);
        return BuildingParams.decode(s.toString());
    }

    static void load(BuildingParams p) {
        v = BuildingGenerator.generate(p, 1).volume();
        int n = v.palette().size();
        pal = v.palette().toArray(new String[0]);
        air = new boolean[n]; full = new boolean[n]; pass = new boolean[n]; ladder = new boolean[n]; light = new int[n];
        for (int i = 0; i < n; i++) {
            String s = pal[i], b = s.replaceFirst("\\[.*", "").replace("minecraft:", "");
            air[i] = b.endsWith("air") || b.equals("structure_void") || b.equals("light");
            ladder[i] = b.equals("ladder") || b.equals("vine") || b.equals("scaffolding");
            pass[i] = air[i] || ladder[i] || b.endsWith("carpet") || b.endsWith("torch") || b.endsWith("_door") || b.endsWith("button") || b.endsWith("banner")
                    || b.endsWith("fence_gate") || b.endsWith("trapdoor") && s.contains("open=true") || b.endsWith("sign") || b.endsWith("pressure_plate") || b.endsWith("rail");
            full[i] = !pass[i] && !b.matches(".*(_slab|_stairs|_wall|_fence|pane|bars|chain|lantern|candle|water|trapdoor|rod|head|skull|pot|potted.*|bell|campfire|lectern|anvil|amethyst.*|fern|bluet|tulip|lever|hopper|cauldron|cobweb)")
                    || b.endsWith("_slab") && s.contains("type=double");
            if (b.contains("lantern") && !b.contains("jack")) light[i] = b.startsWith("soul") ? 10 : 15;
            else if (b.contains("torch")) light[i] = b.startsWith("soul") ? 10 : 14;
            else if (b.endsWith("candle") && s.contains("lit=true")) light[i] = 3 * Integer.parseInt(s.replaceAll(".*candles=(\\d).*", "$1"));
            else if (b.contains("campfire") && !s.contains("lit=false")) light[i] = b.startsWith("soul") ? 10 : 15;
            else if (b.matches("glowstone|sea_lantern|shroomlight|.*froglight|jack_o_lantern|lava|fire|end_rod|redstone_lamp.*")) light[i] = 15;
        }
    }

    static int id(int x, int y, int z) {
        return x < 0 || y < 0 || z < 0 || x >= v.width || y >= v.height || z >= v.length ? 0 : v.idAt(x, y, z);
    }

    /** Height of the surface to stand on in this cell (0, .5, or -1). */
    static boolean stand(int x, int y, int z) {
        int b = id(x, y - 1, z), c = id(x, y, z), up = id(x, y + 1, z);
        boolean half = pal[c].contains("_slab[") && pal[c].contains("type=bottom");
        if (half) return pass[up] && pass[id(x, y + 2, z)];
        if (!pass[c] || !pass[up]) return false;
        if (y == v.originY && air[b] && air[c]) return true; // the ground outside
        if (ladder[c]) return true;
        return !pass[b] && !pal[b].replaceFirst("\\[.*", "").matches(".*(_wall|_fence|lantern|chain|candle|pane|bars|water|rod)")
                && !(pal[b].contains("_slab[") && pal[b].contains("type=bottom"));
    }

    static long key(int x, int y, int z) { return ((long) (x + 99) << 40) | ((long) (y + 99) << 20) | (z + 99); }

    /** On foot, jumping one block, and by ladder, from the ground outside. */
    static Set<Long> reach() {
        Set<Long> seen = new HashSet<>();
        ArrayDeque<int[]> q = new ArrayDeque<>();
        int g = v.originY;
        for (int x = -2; x < v.width + 2; x++) for (int z = -2; z < v.length + 2; z++)
            if ((x < 0 || z < 0 || x >= v.width || z >= v.length)) { q.add(new int[]{x, g, z}); seen.add(key(x, g, z)); }
        q.add(new int[]{v.originX, g, v.originZ});
        while (!q.isEmpty()) {
            int[] c = q.poll();
            for (int[] d : SIDES) for (int dy = 1; dy >= -3; dy--) {
                int x = c[0] + d[0], y = c[1] + dy, z = c[2] + d[1];
                if (x < -2 || z < -2 || x >= v.width + 2 || z >= v.length + 2 || y < 0 || !stand(x, y, z)) continue;
                if (dy == 1 && !pass[id(c[0], c[1] + 2, c[2])]) continue;
                boolean open = true;
                for (int k = y; k <= c[1] + 1 && dy < 0; k++) open &= pass[id(x, k, z)] || k == y;
                if (open && seen.add(key(x, y, z))) q.add(new int[]{x, y, z});
            }
            for (int dy : new int[]{1, -1}) {
                int y = c[1] + dy;
                if (y < 0 || !(ladder[id(c[0], c[1], c[2])] || ladder[id(c[0], y, c[2])])) continue;
                if (pass[id(c[0], y, c[2])] && pass[id(c[0], y + 1, c[2])] && seen.add(key(c[0], y, c[2]))) q.add(new int[]{c[0], y, c[2]});
            }
        }
        return seen;
    }

    static boolean roofed(int x, int y, int z) {
        for (int k = y + 2; k < v.height; k++) if (!pass[id(x, k, z)]) return true;
        return false;
    }

    /** Light from the blocks' own lamps and the day sky. */
    static int[] lit(boolean sky) {
        int[] l = new int[v.width * v.height * v.length];
        ArrayDeque<int[]> q = new ArrayDeque<>();
        for (int x = 0; x < v.width; x++) for (int z = 0; z < v.length; z++) {
            boolean open = true;
            for (int y = v.height - 1; y >= 0; y--) {
                int i = v.idAt(x, y, z);
                if (full[i]) open = false;
                int s = Math.max(light[i], sky && open ? 15 : 0);
                if (s > 0) { l[v.index(x, y, z)] = s; q.add(new int[]{x, y, z}); }
            }
        }
        while (!q.isEmpty()) {
            int[] c = q.poll();
            int s = l[v.index(c[0], c[1], c[2])] - 1;
            if (s <= 0) continue;
            for (int[] d : new int[][]{{1, 0, 0}, {-1, 0, 0}, {0, 0, 1}, {0, 0, -1}, {0, 1, 0}, {0, -1, 0}}) {
                int x = c[0] + d[0], y = c[1] + d[1], z = c[2] + d[2];
                if (x < 0 || y < 0 || z < 0 || x >= v.width || y >= v.height || z >= v.length || full[v.idAt(x, y, z)]) continue;
                int i = v.index(x, y, z);
                if (l[i] < s) { l[i] = s; q.add(new int[]{x, y, z}); }
            }
        }
        return l;
    }

    record Room(int y, List<int[]> cells, boolean roofed, boolean reached) {}

    /** Flat floors of fourteen cells or more: a pair of window recesses is less: level, joined sideways. */
    static List<Room> rooms(Set<Long> reach) {
        List<Room> out = new ArrayList<>();
        Set<Long> done = new HashSet<>();
        for (int y = 0; y < v.height; y++) for (int z = 0; z < v.length; z++) for (int x = 0; x < v.width; x++) {
            if (!floor(x, y, z) || !done.add(key(x, y, z))) continue;
            boolean under = roofed(x, y, z);
            List<int[]> cells = new ArrayList<>();
            ArrayDeque<int[]> q = new ArrayDeque<>(List.of(new int[]{x, y, z}));
            int got = 0;
            while (!q.isEmpty()) {
                int[] c = q.poll();
                cells.add(c);
                if (reach.contains(key(c[0], y, c[2]))) got++;
                for (int[] d : SIDES) {
                    int nx = c[0] + d[0], nz = c[2] + d[1];
                    if (nx < 0 || nz < 0 || nx >= v.width || nz >= v.length || !floor(nx, y, nz) || roofed(nx, y, nz) != under) continue;
                    if (done.add(key(nx, y, nz))) q.add(new int[]{nx, y, nz});
                }
            }
            if (cells.size() >= 14) out.add(new Room(y, cells, under, got * 3 >= cells.size()));
        }
        return out;
    }

    static boolean floor(int x, int y, int z) {
        return stand(x, y, z) && !air[id(x, y - 1, z)] && !pal[id(x, y - 1, z)].contains("_stairs");
    }

    static String at(int x, int y, int z) { return (x - v.originX) + "," + (y - v.originY) + "," + (z - v.originZ); }

    static String few(List<String> l) { return l.size() + " at " + String.join(" ", l.subList(0, Math.min(3, l.size()))); }

    static void audit(String name, BuildingParams p) {
        load(p);
        List<String> f = new ArrayList<>();
        boolean afloat = p.get(Params.TYPE).harbour() || p.get(Params.TYPE).bridge();
        // Pieces that touch nothing else, by face or edge (a roof's courses meet at their edges).
        int[] part = new int[v.width * v.height * v.length];
        List<int[]> parts = new ArrayList<>();
        for (int y = 0; y < v.height; y++) for (int z = 0; z < v.length; z++) for (int x = 0; x < v.width; x++) {
            if (air[v.idAt(x, y, z)] || part[v.index(x, y, z)] != 0) continue;
            int n = parts.size() + 1, count = 0, low = y;
            ArrayDeque<int[]> q = new ArrayDeque<>(List.of(new int[]{x, y, z}));
            part[v.index(x, y, z)] = n;
            while (!q.isEmpty()) {
                int[] c = q.poll();
                count++;
                low = Math.min(low, c[1]);
                for (int dx = -1; dx <= 1; dx++) for (int dy = -1; dy <= 1; dy++) for (int dz = -1; dz <= 1; dz++) {
                    if (Math.abs(dx) + Math.abs(dy) + Math.abs(dz) > 2) continue;
                    int i = c[0] + dx, j = c[1] + dy, k = c[2] + dz;
                    if (i < 0 || j < 0 || k < 0 || i >= v.width || j >= v.height || k >= v.length || air[v.idAt(i, j, k)] || part[v.index(i, j, k)] != 0) continue;
                    part[v.index(i, j, k)] = n;
                    q.add(new int[]{i, j, k});
                }
            }
            parts.add(new int[]{count, low, x, y, z});
        }
        List<String> loose = new ArrayList<>();
        int biggest = parts.stream().mapToInt(q -> q[0]).max().orElse(0);
        for (int[] q : parts) if (q[0] != biggest && q[1] > v.originY) loose.add(at(q[2], q[3], q[4]) + "(" + q[0] + " " + short_(q[2], q[3], q[4]) + ")");
        if (!loose.isEmpty()) f.add("FLOATING " + few(loose));
        // Things that would drop or look wrong without something to hold them.
        List<String> hung = new ArrayList<>(), half = new ArrayList<>();
        v.forEachBlock((x, y, z, s) -> {
            if (s.contains("lantern[") && s.contains("hanging=true") && pass[id(x, y + 1, z)]) hung.add(at(x, y, z));
            if (s.contains("lantern[") && s.contains("hanging=false") && y > 0 && pass[id(x, y - 1, z)]) hung.add(at(x, y, z));
            if (s.matches(".*:(soul_)?torch") && pass[id(x, y - 1, z)]) hung.add(at(x, y, z));
            if (s.contains("ladder[") || s.contains("wall_torch[")) {
                int[] d = switch (s.replaceAll(".*facing=(\\w+).*", "$1")) { case "east" -> SIDES[1]; case "west" -> SIDES[0]; case "south" -> SIDES[3]; default -> SIDES[2]; };
                if (!full[id(x + d[0], y, z + d[1])] && !pal[id(x + d[0], y, z + d[1])].contains("_stairs")) hung.add(at(x, y, z) + "(" + short_(x, y, z) + ")");
            }
            if (s.contains("_door[") && s.contains("half=lower") && !pal[id(x, y + 1, z)].contains("half=upper")) half.add(at(x, y, z));
            if (s.contains("_door[") && s.contains("half=lower") && pass[id(x, y - 1, z)] && y > 0) half.add(at(x, y, z));
        });
        if (!hung.isEmpty()) f.add("UNHELD " + few(hung));
        if (!half.isEmpty()) f.add("DOOR " + few(half));
        Set<Long> reach = reach();
        List<Room> rooms = rooms(reach);
        List<String> shut = new ArrayList<>(), dark = new ArrayList<>();
        int[] lit = lit(true), lamps = lit(false);
        int in = 0, black = 0, spawn = 0;
        for (Room r : rooms) {
            int[] c = r.cells.get(r.cells.size() / 2);
            if (!r.reached && !afloat) shut.add((r.roofed ? "room " : "roof/deck ") + at(c[0], c[1], c[2]) + "(" + r.cells.size() + ")");
            if (!r.roofed || !r.reached) continue;
            int b = 0;
            for (int[] k : r.cells) { in++; if (lit[v.index(k[0], k[1], k[2])] == 0) { b++; black++; } if (lamps[v.index(k[0], k[1], k[2])] == 0) spawn++; }
            if (b * 2 > r.cells.size()) dark.add(at(c[0], c[1], c[2]) + "(" + r.cells.size() + ")");
        }
        if (!shut.isEmpty()) f.add("UNREACHED " + few(shut));
        if (!dark.isEmpty()) f.add("PITCH-DARK " + few(dark));
        // Single blocks missing from a surface: a hole open to the sky in a roof, or a hole in a floor.
        List<String> holes = new ArrayList<>();
        for (int x = 1; x < v.width - 1; x++) for (int z = 1; z < v.length - 1; z++) for (int y = 1; y < v.height; y++) {
            if (!air[v.idAt(x, y, z)]) continue;
            int n = 0;
            for (int[] d : SIDES) if (full[v.idAt(x + d[0], y, z + d[1])]) n++;
            if (n == 4 && pass[id(x, y + 1, z)] && pass[id(x, y - 1, z)] && !ladder[id(x, y - 1, z)] && !ladder[id(x, y + 1, z)]) {
                boolean shaft = true;
                for (int[] d : SIDES) shaft &= full[id(x + d[0], y + 1, z + d[1])] || full[id(x + d[0], y - 1, z + d[1])];
                if (!shaft) holes.add(at(x, y, z));
            }
        }
        if (!holes.isEmpty()) f.add("HOLE " + few(holes));
        // Steps and slabs hanging on by a corner or standing by themselves.
        List<String> stubs = new ArrayList<>();
        v.forEachBlock((x, y, z, s) -> {
            if (!s.contains("_stairs[") && !s.contains("_slab[")) return;
            int n = 0;
            for (int[] d : SIDES) if (!air[id(x + d[0], y, z + d[1])]) n++;
            if (n == 0 && air[id(x, y + 1, z)] && air[id(x, y - 1, z)]) stubs.add(at(x, y, z));
        });
        if (!stubs.isEmpty()) f.add("STUB " + few(stubs));
        long in2 = rooms.stream().filter(r -> r.roofed).count(), got = rooms.stream().filter(r -> r.roofed && r.reached).count();
        System.out.printf("%-18s %4d %-11s %7d | rooms %d/%d reached, %d%% unlit by day, %d%% by lamps%s%n", name, (long) p.seed(), v.width + "x" + v.height + "x" + v.length,
                v.blockCount(), got, in2, in == 0 ? 0 : 100 * black / in, in == 0 ? 0 : 100 * spawn / in, f.isEmpty() ? "" : " | " + String.join(" | ", f));
    }

    static String short_(int x, int y, int z) { return pal[id(x, y, z)].replaceFirst("\\[.*", "").replace("minecraft:", ""); }

    /** How far one sees from an eye, looking along a yaw, over a cone; and how much of it is near wall. */
    static double view(double ex, double ey, double ez, double yaw) {
        double sum = 0;
        int n = 0;
        for (int i = -3; i <= 3; i++) for (int j = -1; j <= 2; j++) {
            double a = Math.toRadians(yaw + i * 14), t = Math.toRadians(j * 14 + 4);
            double dx = -Math.sin(a) * Math.cos(t), dz = Math.cos(a) * Math.cos(t), dy = -Math.sin(t);
            double r = 0.3;
            for (; r < 22; r += 0.3) {
                int q = id((int) Math.floor(ex + dx * r), (int) Math.floor(ey + dy * r), (int) Math.floor(ez + dz * r));
                if (!pass[q] && !pal[q].contains("chain") && !pal[q].contains("candle")) break;
                if (ex + dx * r < 0 || ez + dz * r < 0 || ex + dx * r > v.width || ez + dz * r > v.length) { r = 6; break; }
            }
            sum += Math.sqrt(r) - (r < 1.5 ? 2 : 0);
            n++;
        }
        return sum / n;
    }

    /** Runs of one block as fills, set without neighbour updates, so the client need not have this build of the mod. */
    static void function(Path file, BuildingParams p) throws Exception {
        load(p);
        boolean[] done = new boolean[v.width * v.height * v.length];
        StringBuilder out = new StringBuilder();
        for (int y = 0; y < v.height; y++) for (int z = 0; z < v.length; z++) for (int x = 0; x < v.width; x++) {
            int i = v.idAt(x, y, z);
            if (i == 0 || done[v.index(x, y, z)] || pal[i].contains("structure_void")) continue;
            int[] e = {0, 0, 0};
            for (int k = 0; k < 3; k++) {
                int[] n = new int[3];
                while (true) {
                    n[k]++;
                    int nx = x + n[0], ny = y + n[1], nz = z + n[2];
                    if (nx >= v.width || ny >= v.height || nz >= v.length || v.idAt(nx, ny, nz) != i || done[v.index(nx, ny, nz)]) break;
                }
                if (n[k] - 1 > e[0] + e[1] + e[2]) { e = new int[3]; e[k] = n[k] - 1; }
            }
            for (int ny = y; ny <= y + e[1]; ny++) for (int nz = z; nz <= z + e[2]; nz++) for (int nx = x; nx <= x + e[0]; nx++) done[v.index(nx, ny, nz)] = true;
            String from = "~" + (x - v.originX) + " ~" + (y - v.originY) + " ~" + (z - v.originZ);
            out.append(e[0] + e[1] + e[2] == 0 ? "setblock " + from : "fill " + from + " ~" + (x + e[0] - v.originX) + " ~" + (y + e[1] - v.originY) + " ~" + (z + e[2] - v.originZ))
                    .append(' ').append(pal[i]).append(" strict\n");
        }
        Files.createDirectories(file.toAbsolutePath().getParent());
        Files.writeString(file, out);
        plan("custom", p);
    }

    static void plan(String name, BuildingParams p) {
        if (v == null) load(p);
        int[] b = {9999, 9999, 9999, -1, -1, -1};
        v.forEachBlock((x, y, z, s) -> {
            if (air[id(x, y, z)]) return;
            b[0] = Math.min(b[0], x); b[1] = Math.min(b[1], y); b[2] = Math.min(b[2], z);
            b[3] = Math.max(b[3], x); b[4] = Math.max(b[4], y); b[5] = Math.max(b[5], z);
        });
        StringBuilder s = new StringBuilder("{\"name\":\"" + name + "\",\"params\":\"" + p.encode() + "\",\"harbour\":" + p.get(Params.TYPE).harbour()
                + ",\"bridge\":" + p.get(Params.TYPE).bridge() + ",\"blocks\":" + v.blockCount() + ",\"bbox\":[");
        int[] o = {v.originX, v.originY, v.originZ};
        for (int i = 0; i < 6; i++) s.append(i > 0 ? "," : "").append(b[i] - o[i % 3]);
        s.append("],\"rooms\":[");
        List<Room> rooms = new ArrayList<>(rooms(reach()));
        rooms.removeIf(r -> r.cells.size() < 14 || r.cells.stream().noneMatch(c -> inside(c)));
        rooms.sort(Comparator.comparingInt((Room r) -> -r.cells.size()));
        boolean first = true;
        for (Room r : rooms.subList(0, Math.min(40, rooms.size()))) {
            double best = -99;
            double[] cam = null;
            int step = Math.max(1, r.cells.size() / 60);
            for (int i = 0; i < r.cells.size(); i += step) {
                int[] c = r.cells.get(i);
                for (int yaw = 0; yaw < 360; yaw += 30) {
                    double q = view(c[0] + .5, c[1] + 1.62, c[2] + .5, yaw);
                    if (q > best) { best = q; cam = new double[]{c[0] + .5 - o[0], c[1] - o[1], c[2] + .5 - o[2], yaw}; }
                }
            }
            s.append(first ? "" : ",").append("{\"y\":").append(r.y - o[1]).append(",\"cells\":").append(r.cells.size()).append(",\"roofed\":").append(r.roofed)
                    .append(",\"reached\":").append(r.reached).append(",\"cam\":").append(Arrays.toString(cam)).append("}");
            first = false;
        }
        System.out.println(s.append("]}"));
    }

    /** Not the bare ground round about. */
    static boolean inside(int[] c) { return !air[id(c[0], c[1] - 1, c[2])]; }
}
