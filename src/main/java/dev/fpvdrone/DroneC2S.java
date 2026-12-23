package dev.fpvdrone;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public record DroneC2S(DroneState state) implements CustomPacketPayload {
    public static final Type<DroneC2S> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath("fpvdrone", "state_c2s"));
    public static final StreamCodec<RegistryFriendlyByteBuf, DroneC2S> CODEC = StreamCodec.of(
            (buf, p) -> p.state.write(buf),
            buf -> new DroneC2S(DroneState.read(buf)));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
