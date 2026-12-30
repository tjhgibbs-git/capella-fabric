package io.github.tjhgibbs.capella.client;

import io.github.tjhgibbs.capella.core.compose.Composer;
import io.github.tjhgibbs.capella.core.compose.Door;
import io.github.tjhgibbs.capella.core.compose.Doors;
import io.github.tjhgibbs.capella.core.compose.Piece;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;

/** Answers where a doorway would go in a building as it stands in the world. Worked out off-thread and kept. */
final class DoorFitter {
    /** A doorway in the world: its middle on the outer face, at feet level. {@code spot} is null if there is no room for it. */
    record Place(int piece, Door.Spot spot, Door.Kind kind, int x, int y, int z, int dx, int dz, int height, String problem) {
    }

    private static final Map<String, CompletableFuture<DoorFitter>> CACHE = new LinkedHashMap<>(8, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, CompletableFuture<DoorFitter>> e) {
            return size() > 6;
        }
    };

    private final Composer.Shape shape;
    private final Doors doors;

    private DoorFitter(Piece p, int[] levels) {
        shape = Composer.shape(p, levels);
        doors = Doors.on(shape, p);
    }

    private static CompletableFuture<DoorFitter> ask(Piece p, int[] levels) {
        return CACHE.computeIfAbsent(p.look() + Arrays.toString(levels), k -> {
            Piece mine = p.copy();
            return CompletableFuture.supplyAsync(() -> new DoorFitter(mine, levels));
        });
    }

    /** Null while it is still being worked out. */
    static DoorFitter of(Piece p, ComposeClient.PieceInfo i) {
        CompletableFuture<DoorFitter> f = ask(p, i.levels());
        return f.isDone() && !f.isCompletedExceptionally() ? f.join() : null;
    }

    /** Waits for it: a fraction of a second, for a key press. Null if the building and its levels do not go together, as while the server is working out new ones. */
    static DoorFitter now(Piece p, ComposeClient.PieceInfo i) {
        try {
            return ask(p, i.levels()).join();
        } catch (CompletionException e) {
            return null;
        }
    }

    /** @param side the side of the block that was pointed at, one of the horizontals */
    Place at(Piece p, ComposeClient.PieceInfo i, BlockPos b, Direction side, Door.Kind kind) {
        int x = b.getX() - p.x, z = b.getZ() - p.z;
        return place(p, i, doors.fit(x, b.getY() - level(p, i, x, z), z, side.getStepX(), side.getStepZ(), kind), kind);
    }

    /** The doorway meant by pointing at the building: {@code r} is what the line of sight from {@code eye} hit. */
    Place aim(Piece p, ComposeClient.PieceInfo i, Vec3 eye, BlockHitResult r, Door.Kind kind) {
        BlockPos b = r.getBlockPos();
        Vec3 h = r.getLocation();
        Direction side = r.getDirection();
        Doors.Fit f = doors.aim(new double[]{eye.x - p.x, eye.y - i.y(), eye.z - p.z}, new double[]{h.x - p.x, h.y - i.y(), h.z - p.z},
                b.getX() - p.x, b.getY() - i.y(), b.getZ() - p.z, side.getStepX(), side.getStepZ(), kind, (x, z) -> level(p, i, x, z) - i.y());
        return place(p, i, f, kind);
    }

    private Place place(Piece p, ComposeClient.PieceInfo i, Doors.Fit f, Door.Kind kind) {
        return new Place(p.id, f.spot(), kind, p.x + f.x(), f.y() + level(p, i, f.x(), f.z()), p.z + f.z(), f.dx(), f.dz(), f.height(), f.problem());
    }

    /** Where in the world a place on the building is, given as it was built, unturned. */
    BlockPos world(Piece p, ComposeClient.PieceInfo i, Door.Spot built) {
        Door.Spot s = built.turned(p.turns);
        return new BlockPos(p.x + s.x(), s.y() + level(p, i, s.x(), s.z()), p.z + s.z());
    }

    private int level(Piece p, ComposeClient.PieceInfo i, int x, int z) {
        return i.y() + Composer.drape(i.drape(), p, shape.volume(), x, z);
    }
}
