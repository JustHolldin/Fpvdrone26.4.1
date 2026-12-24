package dev.fpvdrone;

import net.minecraft.network.FriendlyByteBuf;

/** То, что нужно другим, чтобы нарисовать дрон. */
public record DroneState(boolean active, double x, double y, double z,
                         float qx, float qy, float qz, float qw, float throttle, int style, int tnt, int parts) {
    void write(FriendlyByteBuf buf) {
        buf.writeBoolean(active);
        buf.writeDouble(x);
        buf.writeDouble(y);
        buf.writeDouble(z);
        buf.writeFloat(qx);
        buf.writeFloat(qy);
        buf.writeFloat(qz);
        buf.writeFloat(qw);
        buf.writeFloat(throttle);
        buf.writeInt(style);
        buf.writeInt(tnt);
        buf.writeInt(parts);
    }

    static DroneState read(FriendlyByteBuf buf) {
        return new DroneState(buf.readBoolean(), buf.readDouble(), buf.readDouble(), buf.readDouble(),
                buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readInt(), buf.readInt(), buf.readInt());
    }
}
