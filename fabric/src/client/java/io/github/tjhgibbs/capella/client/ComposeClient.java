package io.github.tjhgibbs.capella.client;

import io.github.tjhgibbs.capella.core.compose.Doors;
import io.github.tjhgibbs.capella.core.compose.JsonOut;
import io.github.tjhgibbs.capella.core.compose.Link;
import io.github.tjhgibbs.capella.core.compose.Piece;
import io.github.tjhgibbs.capella.core.compose.Project;
import io.github.tjhgibbs.capella.core.compose.Socket;
import io.github.tjhgibbs.capella.core.util.Json;
import io.github.tjhgibbs.capella.mod.compose.ComposePayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelExtractionEvents;
import net.minecraft.client.Minecraft;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** What this client knows of the project it has open, as the server last told it. The server owns it; edits go up as requests. */
final class ComposeClient {
    /** What the server worked out for a piece: where it stands, where it can be joined, and its doors; see {@code Composer.PieceInfo}. */
    record PieceInfo(int y, int[] min, int[] max, List<Socket> sockets, List<String> notes, List<Doors.Mark> doors, int[] levels, int[] drape) {
    }

    record LinkInfo(String problem, int length, int rise, double[] a, double[] b) {
    }

    record Listing(String id, String name, int pieces) {
    }

    static Project project;
    static final Map<Integer, PieceInfo> pieces = new LinkedHashMap<>();
    static final Map<Integer, LinkInfo> links = new LinkedHashMap<>();
    static List<Listing> projects = List.of();
    static boolean busy, canUndo, canRedo;
    static double progress;
    /** Whether the server has answered since the editor opened. */
    static boolean ready;

    private ComposeClient() {
    }

    static void register() {
        ClientPlayNetworking.registerGlobalReceiver(ComposePayload.ToClient.TYPE, (payload, context) -> receive(Json.object(Json.parse(payload.json()))));
        ClientPlayConnectionEvents.DISCONNECT.register((handler, mc) -> reset());
        LevelExtractionEvents.END_EXTRACTION.register(context -> {
            if (Minecraft.getInstance().gui.screen() instanceof ComposeScreen s) s.drawWorld();
        });
    }

    static boolean available() {
        return ClientPlayNetworking.canSend(ComposePayload.ToServer.TYPE);
    }

    static void reset() {
        project = null;
        pieces.clear();
        links.clear();
        projects = List.of();
        busy = canUndo = canRedo = ready = false;
    }

    private static void receive(Map<String, Object> o) {
        ComposeScreen screen = Minecraft.getInstance().gui.screen() instanceof ComposeScreen s ? s : null;
        if (o.get("error") instanceof String e) {
            if (screen != null) screen.problem(e);
            return;
        }
        if (o.get("progress") instanceof String p) {
            progress = Double.parseDouble(p);
            busy = true;
            return;
        }
        ready = true;
        List<Listing> all = new ArrayList<>();
        for (Object p : list(o, "projects")) {
            Map<String, Object> m = Json.object(p);
            all.add(new Listing(JsonOut.string(m, "id", ""), JsonOut.string(m, "name", ""), JsonOut.integer(m, "pieces", 0)));
        }
        projects = all;
        if (o.get("project") == null) {
            project = null;
            pieces.clear();
            links.clear();
            busy = canUndo = canRedo = false;
        } else {
            project = Project.read(Json.object(o.get("project")));
            busy = JsonOut.bool(o, "busy", false);
            if (!busy) progress = 0;
            canUndo = JsonOut.bool(o, "canUndo", false);
            canRedo = JsonOut.bool(o, "canRedo", false);
            pieces.clear();
            for (Object p : list(o, "pieces")) {
                Map<String, Object> m = Json.object(p);
                List<Socket> sockets = new ArrayList<>();
                for (Object s : list(m, "sockets")) sockets.add(Socket.read(Json.object(s)));
                List<Doors.Mark> doors = new ArrayList<>();
                for (Object d : list(m, "doors")) doors.add(Doors.Mark.read(Json.object(d)));
                pieces.put(JsonOut.integer(m, "id", 0), new PieceInfo(JsonOut.integer(m, "y", 0), ints(m, "min"), ints(m, "max"), sockets,
                        list(m, "notes").stream().map(String::valueOf).toList(), doors, all(m, "levels"), all(m, "drape")));
            }
            links.clear();
            for (Object p : list(o, "links")) {
                Map<String, Object> m = Json.object(p);
                links.put(JsonOut.integer(m, "id", 0), new LinkInfo(JsonOut.string(m, "problem", ""), JsonOut.integer(m, "length", 0),
                        JsonOut.integer(m, "rise", 0), doubles(m, "a"), doubles(m, "b")));
            }
        }
        if (screen != null) screen.updated(JsonOut.integer(o, "select", 0));
        else if (Minecraft.getInstance().gui.screen() instanceof ComposeProjectsScreen s) s.updated();
    }

    private static List<?> list(Map<String, Object> o, String k) {
        return o.get(k) instanceof List<?> l ? l : List.of();
    }

    private static double[] doubles(Map<String, Object> o, String k) {
        List<?> l = list(o, k);
        double[] out = new double[3];
        for (int i = 0; i < Math.min(3, l.size()); i++) out[i] = ((Number) l.get(i)).doubleValue();
        return out;
    }

    private static int[] ints(Map<String, Object> o, String k) {
        double[] d = doubles(o, k);
        return new int[]{(int) d[0], (int) d[1], (int) d[2]};
    }

    private static int[] all(Map<String, Object> o, String k) {
        return list(o, k).stream().mapToInt(n -> ((Number) n).intValue()).toArray();
    }

    static void send(JsonOut op) {
        if (available()) ClientPlayNetworking.send(new ComposePayload.ToServer(op.toString()));
    }

    static void op(String op) {
        send(new JsonOut().put("op", op));
    }

    static void put(Piece p) {
        send(new JsonOut().put("op", "piece").put("piece", p.toJson()));
    }

    static void put(Link k) {
        send(new JsonOut().put("op", "link").put("link", k.toJson()));
    }

    static void remove(int id) {
        send(new JsonOut().put("op", "remove").put("id", id));
    }
}
