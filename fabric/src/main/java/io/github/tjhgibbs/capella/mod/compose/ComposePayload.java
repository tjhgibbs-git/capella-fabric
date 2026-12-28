package io.github.tjhgibbs.capella.mod.compose;

import io.github.tjhgibbs.capella.mod.CapellaMod;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/**
 * Compose mode's one message each way, as JSON: the client asks for an edit ({@link ToServer}), the server
 * answers with the project as it now stands ({@link ToClient}). See {@link ComposeServer} for the contents.
 */
public final class ComposePayload {
    private ComposePayload() {
    }

    public record ToServer(String json) implements CustomPacketPayload {
        public static final Type<ToServer> TYPE = new Type<>(Identifier.fromNamespaceAndPath(CapellaMod.MOD_ID, "compose_op"));
        public static final StreamCodec<ByteBuf, ToServer> CODEC = StreamCodec.composite(ByteBufCodecs.stringUtf8(16_384), ToServer::json, ToServer::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record ToClient(String json) implements CustomPacketPayload {
        public static final Type<ToClient> TYPE = new Type<>(Identifier.fromNamespaceAndPath(CapellaMod.MOD_ID, "compose_state"));
        /** Under vanilla's one-megabyte limit on a custom payload. */
        static final int MAX = 1_000_000;
        public static final StreamCodec<ByteBuf, ToClient> CODEC = StreamCodec.composite(ByteBufCodecs.stringUtf8(MAX), ToClient::json, ToClient::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }
}
