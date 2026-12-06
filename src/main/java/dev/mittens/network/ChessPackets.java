package dev.mittens.network;

import dev.mittens.Mittens;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;

import java.util.UUID;

public final class ChessPackets {
    private ChessPackets() {}

    public static void register() {
        PayloadTypeRegistry.playC2S().register(Action.ID, Action.CODEC);
        PayloadTypeRegistry.playS2C().register(State.ID, State.CODEC);
    }

    public record Action(UUID session, int revision, String action) implements CustomPayload {
        public static final Id<Action> ID = new Id<>(Mittens.id("chess_action"));
        public static final PacketCodec<RegistryByteBuf, Action> CODEC = PacketCodec.of(Action::write, Action::read);

        private void write(RegistryByteBuf buf) {
            buf.writeUuid(session);
            buf.writeVarInt(revision);
            buf.writeString(action, 16);
        }

        private static Action read(RegistryByteBuf buf) {
            return new Action(buf.readUuid(), buf.readVarInt(), buf.readString(16));
        }

        @Override
        public Id<Action> getId() {
            return ID;
        }
    }

    public record State(UUID session, int revision, String fen, String lastMove, String legal,
                        String history, String status, boolean check, boolean claimable,
                        boolean finished, boolean finale, boolean open) implements CustomPayload {
        public static final Id<State> ID = new Id<>(Mittens.id("chess_state"));
        public static final PacketCodec<RegistryByteBuf, State> CODEC = PacketCodec.of(State::write, State::read);

        private void write(RegistryByteBuf buf) {
            buf.writeUuid(session);
            buf.writeVarInt(revision);
            buf.writeString(fen, 120);
            buf.writeString(lastMove, 5);
            buf.writeString(legal, 2048);
            buf.writeString(history, 512);
            buf.writeString(status, 96);
            buf.writeBoolean(check);
            buf.writeBoolean(claimable);
            buf.writeBoolean(finished);
            buf.writeBoolean(finale);
            buf.writeBoolean(open);
        }

        private static State read(RegistryByteBuf buf) {
            return new State(buf.readUuid(), buf.readVarInt(), buf.readString(120), buf.readString(5),
                    buf.readString(2048), buf.readString(512), buf.readString(96), buf.readBoolean(),
                    buf.readBoolean(), buf.readBoolean(), buf.readBoolean(), buf.readBoolean());
        }

        @Override
        public Id<State> getId() {
            return ID;
        }
    }
}
