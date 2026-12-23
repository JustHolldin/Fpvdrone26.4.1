package dev.fpvdrone;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerPlayer;

/** Общая часть: сервер (или хост LAN) пересылает положение дрона остальным. */
public final class FpvDrone implements ModInitializer {
    @Override
    public void onInitialize() {
        PayloadTypeRegistry.serverboundPlay().register(DroneC2S.TYPE, DroneC2S.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(DroneS2C.TYPE, DroneS2C.CODEC);

        ServerPlayNetworking.registerGlobalReceiver(DroneC2S.TYPE, (payload, context) -> {
            ServerPlayer sender = context.player();
            DroneS2C out = new DroneS2C(sender.getUUID(), payload.state());
            for (ServerPlayer other : PlayerLookup.level(sender.level())) {
                if (other != sender && ServerPlayNetworking.canSend(other, DroneS2C.TYPE)) {
                    ServerPlayNetworking.send(other, out);
                }
            }
        });
    }
}
