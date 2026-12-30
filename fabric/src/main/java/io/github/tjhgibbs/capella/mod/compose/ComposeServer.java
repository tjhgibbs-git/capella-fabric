package io.github.tjhgibbs.capella.mod.compose;

import io.github.tjhgibbs.capella.core.compose.Composer;
import io.github.tjhgibbs.capella.core.compose.Doors;
import io.github.tjhgibbs.capella.core.compose.JsonOut;
import io.github.tjhgibbs.capella.core.compose.Link;
import io.github.tjhgibbs.capella.core.compose.Piece;
import io.github.tjhgibbs.capella.core.compose.Project;
import io.github.tjhgibbs.capella.core.compose.Socket;
import io.github.tjhgibbs.capella.core.params.BuildingParams;
import io.github.tjhgibbs.capella.core.util.Json;
import io.github.tjhgibbs.capella.mod.CapellaMod;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.LevelResource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

/**
 * Compose mode on the server, which owns every project. Clients send one edit at a time, as JSON with an
 * {@code op}; the server applies it to the project, saves, works out the new design off-thread, moves the world
 * to it, and sends everyone looking at the project its new state.
 *
 * <p>Ops: {@code open [id]}, {@code new name}, {@code rename name}, {@code close}, {@code piece} (a whole piece;
 * id 0 adds it), {@code link} likewise, {@code remove id}, {@code undo}, {@code redo}, {@code land} (read the
 * terrain again), {@code release} (forget the project, keep its blocks), {@code delete} (put the land back).
 */
public final class ComposeServer {
    private static final int MAX_PIECES = 200, MAX_LINKS = 400;
    private static final double MAX_DISTANCE = 1024;
    private static final Map<String, ComposeSite> SITES = new HashMap<>();
    /** Which project each player has open. */
    private static final Map<UUID, String> VIEWING = new HashMap<>();
    private static ExecutorService worker = null;

    private ComposeServer() {
    }

    public static void register() {
        PayloadTypeRegistry.serverboundPlay().register(ComposePayload.ToServer.TYPE, ComposePayload.ToServer.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(ComposePayload.ToClient.TYPE, ComposePayload.ToClient.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(ComposePayload.ToServer.TYPE, (payload, context) -> {
            try {
                op(context.player(), Json.object(Json.parse(payload.json())));
            } catch (RuntimeException e) {
                CapellaMod.LOG.warn("Bad compose request from {}", context.player().getScoreboardName(), e);
                say(context.player(), "error", "failed");
            }
        });
        ServerTickEvents.END_SERVER_TICK.register(ComposeServer::tick);
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> VIEWING.remove(handler.getPlayer().getUUID()));
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> stop());
    }

    private static synchronized ExecutorService worker() {
        if (worker == null) worker = Executors.newSingleThreadExecutor(r -> {
            Thread t = new Thread(r, "Capella composer");
            t.setDaemon(true);
            t.setPriority(Thread.NORM_PRIORITY - 1);
            return t;
        });
        return worker;
    }

    /** Saves everything. A project still being built is left as far as it got; opening it again finishes it. */
    private static void stop() {
        ExecutorService w = worker();
        w.shutdownNow();
        try {
            w.awaitTermination(10, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        for (ComposeSite s : SITES.values()) s.saveWorld().run();
        worker = null;
        SITES.clear();
        VIEWING.clear();
    }

    private static Path folder(MinecraftServer server) {
        return server.getWorldPath(LevelResource.ROOT).resolve("capella").resolve("compose");
    }

    private static String levelOf(ServerLevel level) {
        return level.dimension().identifier().toString();
    }

    // ---- Opening ---------------------------------------------------------------------------------

    /** Every project in this level, latest first. */
    private static List<Project> saved(ServerLevel level) {
        Path folder = folder(level.getServer());
        if (!Files.isDirectory(folder)) return List.of();
        record Found(Project p, long time) {
        }
        List<Found> out = new ArrayList<>();
        try (Stream<Path> files = Files.list(folder)) {
            for (Path f : files.filter(f -> f.toString().endsWith(".json")).toList()) {
                try {
                    Project p = Project.fromJson(Files.readString(f));
                    if (p.level.equals(levelOf(level)) && f.getFileName().toString().equals(p.id + ".json")) out.add(new Found(p, Files.getLastModifiedTime(f).toMillis()));
                } catch (IOException | RuntimeException e) {
                    CapellaMod.LOG.warn("Skipping unreadable project {}", f, e);
                }
            }
        } catch (IOException e) {
            CapellaMod.LOG.warn("Could not list projects", e);
        }
        out.sort((a, b) -> Long.compare(b.time, a.time));
        return out.stream().map(Found::p).toList();
    }

    static ComposeSite site(ServerLevel level, String id) {
        ComposeSite s = SITES.get(id);
        if (s != null) return s.level == level ? s : null;
        for (Project p : saved(level)) if (p.id.equals(id)) {
            s = new ComposeSite(level, p, folder(level.getServer()));
            SITES.put(id, s);
            return s;
        }
        return null;
    }

    static ComposeSite create(ServerLevel level, String name) {
        Project p = new Project();
        p.id = UUID.randomUUID().toString();
        p.name = clip(name, "Untitled");
        p.level = levelOf(level);
        ComposeSite s = new ComposeSite(level, p, folder(level.getServer()));
        SITES.put(p.id, s);
        s.saveProject();
        return s;
    }

    private static String clip(String name, String or) {
        String n = name.strip();
        return n.isEmpty() ? or : n.length() > 48 ? n.substring(0, 48) : n;
    }

    // ---- Edits -----------------------------------------------------------------------------------

    private static void op(ServerPlayer player, Map<String, Object> o) {
        String op = JsonOut.string(o, "op", "");
        ServerLevel level = (ServerLevel) player.level();
        if (op.equals("close")) {
            VIEWING.remove(player.getUUID());
            return;
        }
        if (!player.getAbilities().instabuild) {
            say(player, "error", "creative");
            return;
        }
        if (op.equals("open")) {
            String id = JsonOut.string(o, "id", "");
            if (id.isEmpty()) {
                List<Project> all = saved(level);
                id = VIEWING.getOrDefault(player.getUUID(), all.isEmpty() ? "" : all.get(0).id);
            }
            ComposeSite s = id.isEmpty() ? null : site(level, id);
            if (s == null) {
                VIEWING.remove(player.getUUID());
                sendNone(player);
                return;
            }
            VIEWING.put(player.getUUID(), id);
            // The land may have changed since it was last looked at.
            if (!s.composing && !s.working()) s.forgetLand();
            compose(s);
            send(s);
            return;
        }
        if (op.equals("new")) {
            ComposeSite s = create(level, JsonOut.string(o, "name", ""));
            VIEWING.put(player.getUUID(), s.project.id);
            compose(s);
            send(s);
            return;
        }
        String open = VIEWING.get(player.getUUID());
        ComposeSite s = open == null ? null : site(level, open);
        if (s == null || s.deleting) {
            sendNone(player);
            return;
        }
        String wrong = edit(s, o, player.getX(), player.getZ());
        if (wrong != null) say(player, "error", wrong);
    }

    /** Applies one edit. Returns what is wrong with it, or null. */
    static String edit(ComposeSite s, Map<String, Object> o, double px, double pz) {
        Project p = s.project;
        int select = 0;
        switch (JsonOut.string(o, "op", "")) {
            case "rename" -> {
                p.name = clip(JsonOut.string(o, "name", ""), p.name);
                s.saveProject();
                send(s);
                return null;
            }
            case "piece" -> {
                Piece q = Piece.fromJson(json(o, "piece"));
                BuildingParams.decode(q.params);
                if (Math.hypot(q.x - px, q.z - pz) > MAX_DISTANCE) return "far";
                Piece was = p.piece(q.id);
                if (q.id != 0 && was == null) return "gone";
                if (was != null && was.locked && q.locked) return "locked";
                if (q.id == 0 && p.pieces.size() >= MAX_PIECES) return "full";
                if (was != null && was.toJson().equals(q.toJson())) return null;
                s.remember();
                if (q.id == 0) select = p.add(q).id;
                else p.replace(q);
            }
            case "link" -> {
                Link k = Link.fromJson(json(o, "link"));
                if (k.id != 0 && p.link(k.id) == null) return "gone";
                if (k.id == 0 && p.links.size() >= MAX_LINKS) return "full";
                for (Link.End e : new Link.End[]{k.a, k.b}) {
                    if (e.piece != 0 && p.piece(e.piece) == null) return "gone";
                    if (e.piece == 0 && Math.hypot(e.x - px, e.z - pz) > MAX_DISTANCE) return "far";
                }
                if (k.a.piece == 0 && k.b.piece == 0 && Math.hypot(k.a.x - k.b.x, k.a.z - k.b.z) > 300) return "far";
                if (k.id != 0 && p.link(k.id).toJson().equals(k.toJson())) return null;
                s.remember();
                if (k.id == 0) select = p.add(k).id;
                else p.replace(k);
            }
            case "remove" -> {
                int id = JsonOut.integer(o, "id", 0);
                Piece was = p.piece(id);
                if (was != null && was.locked) return "locked";
                if (was == null && p.link(id) == null) return null;
                s.remember();
                p.remove(id);
            }
            case "undo" -> {
                if (!s.step(s.undo, s.redo)) return null;
            }
            case "redo" -> {
                if (!s.step(s.redo, s.undo)) return null;
            }
            case "land" -> {
                if (s.composing) return "busy";
                s.forgetLand();
            }
            case "release" -> {
                if (s.composing || s.working()) return "busy";
                s.deleteFiles();
                close(s);
                return null;
            }
            case "delete" -> {
                p.pieces.clear();
                p.links.clear();
                s.deleting = true;
            }
            default -> {
                return "failed";
            }
        }
        s.saveProject();
        s.revision++;
        compose(s);
        send(s, select);
        return null;
    }

    private static String json(Map<String, Object> o, String key) {
        return JsonOut.string(o, key, "{}");
    }

    private static void close(ComposeSite s) {
        SITES.remove(s.project.id);
        for (ServerPlayer v : viewers(s)) {
            VIEWING.remove(v.getUUID());
            sendNone(v);
        }
    }

    // ---- Working it out ----------------------------------------------------------------------------

    /** Works out the design for the project as it stands; if one is already being worked out, this one follows it. */
    static void compose(ComposeSite s) {
        if (s.composing) return;
        s.composing = true;
        int revision = s.revision;
        Project copy = s.project.copy();
        MinecraftServer server = s.level.getServer();
        worker().submit(() -> {
            Composer.Result r = null;
            Throwable error = null;
            try {
                r = s.composer.compose(copy, s.ground());
            } catch (Throwable e) {
                error = e;
            }
            Composer.Result done = r;
            Throwable failed = error;
            if (Thread.currentThread().isInterrupted()) return;
            server.execute(() -> {
                s.composing = false;
                if (SITES.get(s.project.id) != s) return;
                // New land can take minutes to generate. What was read so far is kept, so going again carries on from there.
                if (failed instanceof CompletionException && failed.getCause() instanceof TimeoutException && s.waits++ < 10) {
                    compose(s);
                    return;
                }
                s.waits = 0;
                if (failed != null) {
                    // Never drop the record of land that has not been put back.
                    s.deleting = false;
                    CapellaMod.LOG.error("Could not work out project {}", s.project.name, failed);
                    for (ServerPlayer v : viewers(s)) say(v, "error", "failed");
                } else if (s.revision == revision) s.setTarget(done);
                if (s.revision != revision) compose(s);
                else send(s);
            });
        });
    }

    private static void tick(MinecraftServer server) {
        for (ComposeSite s : List.copyOf(SITES.values())) {
            if (!s.working()) {
                // Nothing was standing, so there is nothing to put back.
                if (s.deleting && !s.composing) {
                    s.deleteFiles();
                    close(s);
                }
                continue;
            }
            boolean done = s.work();
            if (done) {
                if (s.deleting && !s.composing) {
                    s.deleteFiles();
                    close(s);
                    continue;
                }
                worker().submit(s.saveWorld());
                send(s);
            } else if (server.getTickCount() % 4 == 0) {
                for (ServerPlayer v : viewers(s)) say(v, "progress", String.valueOf(s.progress()));
            }
        }
    }

    // ---- Telling clients ---------------------------------------------------------------------------

    private static List<ServerPlayer> viewers(ComposeSite s) {
        List<ServerPlayer> out = new ArrayList<>();
        for (ServerPlayer p : s.level.getServer().getPlayerList().getPlayers()) if (s.project.id.equals(VIEWING.get(p.getUUID()))) out.add(p);
        return out;
    }

    private static void say(ServerPlayer p, String key, String value) {
        ServerPlayNetworking.send(p, new ComposePayload.ToClient(new JsonOut().put(key, value).toString()));
    }

    private static String projects(ServerLevel level) {
        StringBuilder b = new StringBuilder("[");
        for (Project p : saved(level)) b.append(b.length() > 1 ? "," : "").append(new JsonOut().put("id", p.id).put("name", p.name).put("pieces", p.pieces.size()));
        return b.append(']').toString();
    }

    private static void sendNone(ServerPlayer p) {
        ServerPlayNetworking.send(p, new ComposePayload.ToClient(new JsonOut().put("state", true).raw("projects", projects((ServerLevel) p.level())).toString()));
    }

    static void send(ComposeSite s) {
        send(s, 0);
    }

    /** @param select a newly added piece or link, for whoever added it to select */
    private static void send(ComposeSite s, int select) {
        List<ServerPlayer> to = viewers(s);
        if (to.isEmpty()) return;
        StringBuilder pieces = new StringBuilder("["), links = new StringBuilder("[");
        if (s.result != null) {
            for (Composer.PieceInfo i : s.result.pieces().values()) {
                StringBuilder sockets = new StringBuilder("["), notes = new StringBuilder("["), doors = new StringBuilder("[");
                for (Socket k : i.sockets()) sockets.append(sockets.length() > 1 ? "," : "").append(k.toJson());
                for (String n : i.notes()) notes.append(notes.length() > 1 ? "," : "").append(JsonOut.quote(n));
                for (Doors.Mark m : i.doors()) doors.append(doors.length() > 1 ? "," : "").append(m.toJson());
                pieces.append(pieces.length() > 1 ? "," : "").append(new JsonOut().put("id", i.id()).put("y", i.y())
                        .raw("min", java.util.Arrays.toString(i.min())).raw("max", java.util.Arrays.toString(i.max()))
                        .raw("sockets", sockets + "]").raw("notes", notes + "]").raw("doors", doors + "]")
                        .raw("levels", java.util.Arrays.toString(i.levels())).raw("drape", java.util.Arrays.toString(i.drape())));
            }
            for (Composer.LinkInfo i : s.result.links().values()) {
                links.append(links.length() > 1 ? "," : "").append(new JsonOut().put("id", i.id()).put("problem", i.problem())
                        .put("length", i.length()).put("rise", i.rise()).raw("a", java.util.Arrays.toString(i.a())).raw("b", java.util.Arrays.toString(i.b())));
            }
        }
        String json = new JsonOut().put("state", true).raw("project", s.project.toJson()).put("busy", s.composing || s.working())
                .put("canUndo", !s.undo.isEmpty()).put("canRedo", !s.redo.isEmpty()).put("select", select)
                .raw("pieces", pieces + "]").raw("links", links + "]").raw("projects", projects(s.level)).toString();
        if (json.length() > ComposePayload.ToClient.MAX) {
            CapellaMod.LOG.error("Project {} is too large to send ({} characters)", s.project.name, json.length());
            return;
        }
        for (ServerPlayer p : to) ServerPlayNetworking.send(p, new ComposePayload.ToClient(json));
    }
}
