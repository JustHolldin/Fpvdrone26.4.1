package dev.fpvdrone.mixin;

import dev.fpvdrone.Drone;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Entity.class)
public abstract class EntityMixin {
    @Inject(method = "turn", at = @At("HEAD"), cancellable = true)
    private void fpvdrone$mouse(double x, double y, CallbackInfo ci) {
        if (Drone.active && (Object) this == Minecraft.getInstance().player) {
            ci.cancel();
        }
    }
}
