package dev.fpvdrone;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import org.lwjgl.sdl.SDLGamepad;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.CameraType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.core.WritableRegistry;
import net.minecraft.resources.Identifier;

public final class FpvDroneClient implements ClientModInitializer {
    private static final KeyMapping.Category CATEGORY =
            KeyMapping.Category.register(Identifier.fromNamespaceAndPath("fpvdrone", "main"));

    private KeyMapping toggle, reset, tiltUp, tiltDown, customize;
    static KeyMapping pitchForward, pitchBack, rollLeft, rollRight;
    private Object world;
    private boolean wasSending;
    private boolean wasActive;
    private KeyMapping detonate;

    @Override
    public void onInitializeClient() {
        toggle = key("toggle", InputConstants.KEY_V);
        reset = key("reset", InputConstants.KEY_B);
        tiltUp = key("tilt_up", InputConstants.KEY_C);
        tiltDown = key("tilt_down", InputConstants.KEY_Z);
        customize = key("customize", InputConstants.KEY_N);
        DroneStyle.load();
        detonate = key("detonate", InputConstants.KEY_J);
        ClientPlayNetworking.registerGlobalReceiver(Net.Launched.TYPE,
                (payload, context) -> Drone.start(Minecraft.getInstance(),
                        payload.tnt(), payload.parts(), payload.charge()));
        MenuScreens.register((WritableRegistry<MenuScreens.ScreenConstructor<?, ?>>) BuiltInClientRegistries.MENU_SCREEN,
                FpvDrone.tableMenu, DroneTableScreen::new);
        MenuScreens.register((WritableRegistry<MenuScreens.ScreenConstructor<?, ?>>) BuiltInClientRegistries.MENU_SCREEN,
                FpvDrone.moduleMenu, DroneModuleScreen::new);
        ClientPlayNetworking.registerGlobalReceiver(Net.Boom.TYPE,
                (payload, context) -> Explosions.add(payload));
        pitchForward = key("pitch_forward", InputConstants.KEY_UP);
        pitchBack = key("pitch_back", InputConstants.KEY_DOWN);
        rollLeft = key("roll_left", InputConstants.KEY_LEFT);
        rollRight = key("roll_right", InputConstants.KEY_RIGHT);

        ClientTickEvents.START_CLIENT_TICK.register(this::tick);
        ClientTickEvents.END_CLIENT_TICK.register(this::sendState);
        ClientPlayNetworking.registerGlobalReceiver(DroneS2C.TYPE,
                (payload, context) -> RemoteDrones.accept(payload));

        HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT,
                Identifier.fromNamespaceAndPath("fpvdrone", "osd"),
                graphics -> Osd.draw(graphics));

        LevelRenderEvents.COLLECT_SUBMITS.register(context -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc.level == null) return;
            Vec3 camera = context.levelState().cameraRenderState.pos;
            PoseStack stack = context.poseStack();
            double time = System.nanoTime() / 1e9;

            for (RemoteDrones.Remote remote : RemoteDrones.ALL.values()) {
                Vec3 p = remote.pos();
                float light = 0.3f + 0.7f
                        * mc.level.getMaxLocalRawBrightness(BlockPos.containing(p.x, p.y, p.z)) / 15f;
                // пропы крутятся быстрее с газом
                float spin = (float) ((time * (15 + 60 * remote.throttle)) % (Math.PI * 2));
                int style = remote.style;
                int tnt = remote.tnt;
                int parts = remote.parts;
                stack.pushPose();
                stack.translate(p.x - camera.x, p.y - camera.y, p.z - camera.z);
                stack.rotate(remote.rot());
                context.submitNodeCollector().submitCustomGeometry(stack, RenderTypes.debugFilledBox(),
                        (pose, buffer) -> DroneModel.draw(pose, buffer, spin, light, style, remote.throttle, parts));
                if (tnt > 0) context.submitNodeCollector().submitCustomGeometry(stack, RenderTypes.debugFilledBox(),
                        (pose, buffer) -> DroneModel.tnt(pose, buffer, light, tnt));
                stack.popPose();
            }

            Vec3 preview = CustomizeScreen.preview;
            if (preview != null) {
                float spin = (float) ((time * 6) % (Math.PI * 2));
                int style = DroneStyle.current;
                int parts = CustomizeScreen.previewParts;
                stack.pushPose();
                stack.translate(preview.x - camera.x, preview.y - camera.y, preview.z - camera.z);
                stack.rotate(new Quaternionf().rotationY((float) (time % (Math.PI * 2))));
                context.submitNodeCollector().submitCustomGeometry(stack, RenderTypes.debugFilledBox(),
                        (pose, buffer) -> DroneModel.draw(pose, buffer, spin, 1f, style, 1f, parts));
                stack.popPose();
            }

            if (DroneModuleScreen.previewActive && DroneModuleScreen.previewPosition != null) {
                Vec3 p = DroneModuleScreen.previewPosition;
                stack.pushPose();
                stack.translate(p.x - camera.x, p.y - camera.y, p.z - camera.z);
                stack.rotate(new Quaternionf().rotationY(DroneModuleScreen.previewRotation()));
                stack.scale(1.35f, 1.35f, 1.35f);
                int style = DroneModuleScreen.previewStyle;
                int parts = DroneModuleScreen.previewParts;
                float spin = (float) ((time * 2.5) % (Math.PI * 2));
                context.submitNodeCollector().submitCustomGeometry(stack, RenderTypes.debugFilledBox(),
                        (pose, buffer) -> DroneModel.draw(pose, buffer, spin, 1f, style, 0f, parts));
                stack.popPose();
            }
        });
    }

    private static KeyMapping key(String name, int code) {
        return KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.fpvdrone." + name, InputConstants.Type.KEYBOARD, code, CATEGORY));
    }

    private void tick(Minecraft mc) {
        if (mc.level != world || mc.player == null || !mc.player.isAlive()) {
            Drone.stop(mc);
            world = mc.level;
            RemoteDrones.ALL.clear();
            Explosions.clear();
        }
        RemoteDrones.removeStale();
        if (!mc.isPaused()) Explosions.tick(mc.level);
        Gamepad.update();
        boolean padToggle = Gamepad.pressed(SDLGamepad.SDL_GAMEPAD_BUTTON_NORTH);
        boolean padReset = Gamepad.pressed(SDLGamepad.SDL_GAMEPAD_BUTTON_EAST);
        boolean padUp = Gamepad.pressed(SDLGamepad.SDL_GAMEPAD_BUTTON_DPAD_UP);
        boolean padDown = Gamepad.pressed(SDLGamepad.SDL_GAMEPAD_BUTTON_DPAD_DOWN);
        if (mc.gui.screen() == null) {
            if (padToggle) Drone.toggle(mc);
            if (padReset && Drone.active) Drone.reset(mc);
            if (padUp && Drone.active) Drone.cameraTilt = Math.min(60, Drone.cameraTilt + 5);
            if (padDown && Drone.active) Drone.cameraTilt = Math.max(0, Drone.cameraTilt - 5);
        }
        while (toggle.consumeClick()) Drone.toggle(mc);
        while (reset.consumeClick()) if (Drone.active) Drone.reset(mc);

        while (tiltUp.consumeClick()) Drone.cameraTilt = Math.min(60, Drone.cameraTilt + 5);
        while (tiltDown.consumeClick()) Drone.cameraTilt = Math.max(0, Drone.cameraTilt - 5);

        while (customize.consumeClick()) {
            if (!Drone.active && mc.player != null) mc.gui.setScreen(new CustomizeScreen(mc));
        }

        boolean fire = Gamepad.pressed(SDLGamepad.SDL_GAMEPAD_BUTTON_WEST);
        while (detonate.consumeClick()) fire = true;
        // подрыв: по кнопке или когда заряженный дрон разбился
        if (Drone.active && Drone.tnt > 0 && (fire || Drone.crashed)
                && ClientPlayNetworking.canSend(Net.Detonate.TYPE)) {
            ClientPlayNetworking.send(new Net.Detonate(Drone.pos.x, Drone.pos.y, Drone.pos.z));
            wasActive = false; // дрон уничтожен, возвращать нечего
            Drone.stop(mc);
        }
        if (Drone.active && Drone.crashed && Drone.tnt == 0
                && ClientPlayNetworking.canSend(Net.Crash.TYPE)) {
            ClientPlayNetworking.send(new Net.Crash(Drone.pos.x, Drone.pos.y, Drone.pos.z));
            wasActive = false; // дрон разрушен; сервер решает, какие модули уцелели
            Drone.stop(mc);
        }
        if (wasActive && !Drone.active && mc.getConnection() != null
                && ClientPlayNetworking.canSend(Net.Recall.TYPE)) {
            ClientPlayNetworking.send(new Net.Recall(Drone.charge));
        }
        wasActive = Drone.active;

        if (!Drone.active) return;
        mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        // пока летаем, игрок не бьёт, не ставит блоки и не выкидывает вещи
        for (KeyMapping k : new KeyMapping[]{mc.options.keyAttack, mc.options.keyUse,
                mc.options.keyDrop, mc.options.keyPickItem}) {
            while (k.consumeClick()) { }
            k.setDown(false);
        }
    }

    /** Шлём своё положение, только если на сервере тоже есть мод. */
    private void sendState(Minecraft mc) {
        if (mc.getConnection() == null || mc.player == null) {
            wasSending = false;
            return;
        }
        if (!Drone.active && !wasSending) return;
        if (ClientPlayNetworking.canSend(DroneC2S.TYPE)) {
            ClientPlayNetworking.send(new DroneC2S(Drone.snapshot()));
        }
        wasSending = Drone.active;
    }
}
