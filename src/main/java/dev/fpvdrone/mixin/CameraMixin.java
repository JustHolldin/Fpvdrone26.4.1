package dev.fpvdrone.mixin;

import dev.fpvdrone.Drone;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Camera.class)
public abstract class CameraMixin {
    @Shadow protected abstract void setPosition(double x, double y, double z);
    @Shadow protected abstract void setRotation(float yRot, float xRot);
    @Shadow public abstract Quaternionf rotation();

    @Inject(method = "alignWithEntity", at = @At("TAIL"))
    private void fpvdrone$apply(float partialTick, CallbackInfo ci) {
        if (!Drone.active) return;
        Drone.update(Minecraft.getInstance());

        Quaternionf q = Drone.cameraRotation();
        Vector3f f = q.transform(new Vector3f(0, 0, -1));
        float yaw = (float) Math.toDegrees(Math.atan2(-f.x, f.z));
        float pitch = (float) Math.toDegrees(-Math.asin(Math.max(-1, Math.min(1, f.y))));

        setPosition(Drone.pos.x, Drone.pos.y, Drone.pos.z);
        setRotation(yaw, pitch);
        rotation().set(q); // крен: у setRotation его нет
    }
}
