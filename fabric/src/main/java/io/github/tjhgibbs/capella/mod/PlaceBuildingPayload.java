package io.github.tjhgibbs.capella.mod;

import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/**
 * Client -> server: "build this here, facing this way". Only the encoded params travel;
 * generation is deterministic, so the server rebuilds exactly the building the client previewed.
 * {@code facing} is the player's horizontal direction ({@code Direction.get2DDataValue()}); the
 * nave runs away from the player. {@code label} is only for the message afterwards: a preset id, a
 * name the player gave it, or empty. {@code fit} asks for foundations down to uneven ground; where
 * that is, the server finds out for itself.
 */
public record PlaceBuildingPayload(String params, BlockPos pos, int facing, String label, boolean fit) implements CustomPacketPayload {
    /** The id changes whenever the fields do (it was "place_building"), which keeps old and new versions from misreading each other. */
    public static final Type<PlaceBuildingPayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath(CapellaMod.MOD_ID, "build"));
    /** Generous but bounded: a full encoding is well under 2 KB. */
    static final int MAX_PARAMS = 8192;
    public static final int MAX_LABEL = 64;
    public static final StreamCodec<ByteBuf, PlaceBuildingPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.stringUtf8(MAX_PARAMS), PlaceBuildingPayload::params,
            BlockPos.STREAM_CODEC, PlaceBuildingPayload::pos,
            ByteBufCodecs.VAR_INT, PlaceBuildingPayload::facing,
            ByteBufCodecs.stringUtf8(MAX_LABEL), PlaceBuildingPayload::label,
            ByteBufCodecs.BOOL, PlaceBuildingPayload::fit,
            PlaceBuildingPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
