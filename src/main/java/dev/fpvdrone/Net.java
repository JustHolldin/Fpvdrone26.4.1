package dev.fpvdrone;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Пакеты запуска, возврата и взрыва. */
final class Net {
    private static <T extends CustomPacketPayload> CustomPacketPayload.Type<T> type(String name) {
        return new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath("fpvdrone", name));
    }

    /** Клиент просит запустить дрон этого типа. */
    record Launch(int kind) implements CustomPacketPayload {
        static final Type<Launch> TYPE = Net.type("launch");
        static final StreamCodec<RegistryFriendlyByteBuf, Launch> CODEC = StreamCodec.of(
                (buf, p) -> buf.writeInt(p.kind), buf -> new Launch(buf.readInt()));

        @Override
        public Type<Launch> type() {
            return TYPE;
        }
    }

    /** Сервер разрешил запуск и сообщает, сколько ТНТ подвешено. */
    record Launched(int tnt, int parts, float charge) implements CustomPacketPayload {
        static final Type<Launched> TYPE = Net.type("launched");
        static final StreamCodec<RegistryFriendlyByteBuf, Launched> CODEC = StreamCodec.of(
                (buf, p) -> {
                    buf.writeInt(p.tnt);
                    buf.writeInt(p.parts);
                    buf.writeFloat(p.charge);
                },
                buf -> new Launched(buf.readInt(), buf.readInt(), buf.readFloat()));

        @Override
        public Type<Launched> type() {
            return TYPE;
        }
    }

    record Recall(float charge) implements CustomPacketPayload {
        static final Type<Recall> TYPE = Net.type("recall");
        static final StreamCodec<RegistryFriendlyByteBuf, Recall> CODEC = StreamCodec.of(
                (buf, p) -> buf.writeFloat(p.charge), buf -> new Recall(buf.readFloat()));

        @Override
        public Type<Recall> type() {
            return TYPE;
        }
    }

    record Detonate(double x, double y, double z) implements CustomPacketPayload {
        static final Type<Detonate> TYPE = Net.type("detonate");
        static final StreamCodec<RegistryFriendlyByteBuf, Detonate> CODEC = StreamCodec.of(
                (buf, p) -> {
                    buf.writeDouble(p.x);
                    buf.writeDouble(p.y);
                    buf.writeDouble(p.z);
                },
                buf -> new Detonate(buf.readDouble(), buf.readDouble(), buf.readDouble()));

        @Override
        public Type<Detonate> type() {
            return TYPE;
        }
    }

    /** A non-explosive drone was destroyed on impact; the server decides module drops. */
    record Crash(double x, double y, double z) implements CustomPacketPayload {
        static final Type<Crash> TYPE = Net.type("crash");
        static final StreamCodec<RegistryFriendlyByteBuf, Crash> CODEC = StreamCodec.of(
                (buf, p) -> {
                    buf.writeDouble(p.x);
                    buf.writeDouble(p.y);
                    buf.writeDouble(p.z);
                },
                buf -> new Crash(buf.readDouble(), buf.readDouble(), buf.readDouble()));

        @Override
        public Type<Crash> type() {
            return TYPE;
        }
    }

    /** Всем вокруг: нарисовать взрыв. */
    record Boom(double x, double y, double z, int tnt) implements CustomPacketPayload {
        static final Type<Boom> TYPE = Net.type("boom");
        static final StreamCodec<RegistryFriendlyByteBuf, Boom> CODEC = StreamCodec.of(
                (buf, p) -> {
                    buf.writeDouble(p.x);
                    buf.writeDouble(p.y);
                    buf.writeDouble(p.z);
                    buf.writeInt(p.tnt);
                },
                buf -> new Boom(buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readInt()));

        @Override
        public Type<Boom> type() {
            return TYPE;
        }
    }
}
