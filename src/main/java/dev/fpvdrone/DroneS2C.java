package dev.fpvdrone;

import java.util.UUID;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public record DroneS2C(UUID owner, DroneState state) implements CustomPacketPayload {
    public static final Type<DroneS2C> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath("fpvdrone", "state_s2c"));
    public static final StreamCodec<RegistryFriendlyByteBuf, DroneS2C> CODEC = StreamCodec.of(
            (buf, p) -> {
                buf.writeUUID(p.owner);
                p.state.write(buf);
            },
            buf -> new DroneS2C(buf.readUUID(), DroneState.read(buf)));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
