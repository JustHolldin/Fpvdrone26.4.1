package dev.fpvdrone;

import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Состояние и физика дрона. Оси корпуса: -Z вперёд, +X вправо, +Y вверх. */
public final class Drone {
    // ---- настройки ----
    static final float GRAVITY = 16f;          // блоков/с^2, больше земной: дрон ощущается тяжёлым
    static final float MAX_THRUST = 34f;       // тяговооружённость около 2:1
    static final float DRAG_QUAD = 0.025f;      // сопротивление ~ v^2
    static final float DRAG_LIN = 0.1f;
    static float cameraTilt = 25f;             // наклон камеры вверх, градусы (Z / C)
    static final int[] FPV_FOV = {100, 110, 95}; // угол обзора: микро, стандарт, экшн
    static long startNanos;
    // секунды полёта на висении: 4S, 6S большая, две банки
    static final float[] BATTERY_SECONDS = {7 * 60, 15 * 60, 11 * 60};
    static float charge = 1f;                  // 0..1
    private static int previousFov;
    static final float PITCH_RATE = 220f;      // градусы/с
    static final float ROLL_RATE = 260f;       // градусы/с
    static final float YAW_RATE = 150f;        // градусы/с
    static final float RATE_RESPONSE = 0.18f;  // инерция вращения, с
    static final float CRASH_SPEED = 14f;

    private static final float HX = 0.25f, HY = 0.12f;

    public static boolean active;
    public static boolean crashed;
    public static Vec3 pos = Vec3.ZERO;
    public static final Vector3f vel = new Vector3f();
    public static float throttle;

    private static final Quaternionf rot = new Quaternionf();
    private static float motor;
    private static long lastNanos;
    private static float pitchRate, rollRate, yawRate;
    private static CameraType previousCamera;

    public static void toggle(Minecraft mc) {
        if (active) {
            stop(mc);
        } else if (mc.player != null) {
            previousCamera = mc.options.getCameraType();
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            previousFov = mc.options.fov().get();
            mc.options.fov().set(FPV_FOV[DroneStyle.get(DroneStyle.current, DroneStyle.CAMERA)]);
            startNanos = System.nanoTime();
            active = true;
            reset(mc);
        }
    }

    public static void stop(Minecraft mc) {
        if (!active) return;
        active = false;
        mc.options.setCameraType(previousCamera);
        mc.options.fov().set(previousFov);
    }

    public static void reset(Minecraft mc) {
        float yaw = mc.player.getYRot();
        rot.identity().rotateY((float) Math.toRadians(180f - yaw));
        Vec3 eye = mc.player.getEyePosition();
        double r = Math.toRadians(yaw);
        Vec3 front = eye.add(-Math.sin(r) * 1.5, 0, Math.cos(r) * 1.5);
        pos = free(mc, front.x, front.y, front.z) ? front : eye;
        vel.zero();
        throttle = motor = 0;
        pitchRate = rollRate = yawRate = 0;
        crashed = false;
        charge = 1f;
        lastNanos = System.nanoTime();
    }

    /** Вызывается каждый кадр из камеры. */
    public static void update(Minecraft mc) {
        long now = System.nanoTime();
        float dt = Math.min((now - lastNanos) / 1e9f, 0.05f);
        lastNanos = now;
        if (mc.isPaused() || mc.player == null || mc.level == null) return;

        while (dt > 0) {
            float step = Math.min(dt, 1f / 240f);
            simulate(mc, step);
            dt -= step;
        }
        rot.normalize();
    }

    private static void simulate(Minecraft mc, float dt) {
        var o = mc.options;
        if (!crashed) {
            // acro: стрелки задают скорость вращения, угол сам не выравнивается
            float blend = Math.min(1, dt / RATE_RESPONSE);
            float pitchInput = clamp(axis(FpvDroneClient.pitchBack, FpvDroneClient.pitchForward) + Gamepad.pitch);
            float rollInput = clamp(axis(FpvDroneClient.rollLeft, FpvDroneClient.rollRight) + Gamepad.roll);
            float yawInput = axis(o.keyLeft, o.keyRight);
            pitchRate += (pitchInput * PITCH_RATE - pitchRate) * blend;
            rollRate += (rollInput * ROLL_RATE - rollRate) * blend;
            yawRate += (yawInput * YAW_RATE - yawRate) * blend;
            rot.rotateX((float) Math.toRadians(pitchRate * dt));
            rot.rotateZ((float) Math.toRadians(rollRate * dt));
            rot.rotateY((float) Math.toRadians(yawRate * dt));
        }

        throttle = o.keyUp.isDown() ? 1f : Gamepad.throttle;
        float target = throttle;
        if (crashed || charge <= 0) target = 0;

        if (!crashed) {
            // на висении (около половины газа) расход 1x, на полном 1.8x
            float load = 0.3f + 1.5f * motor;
            float capacity = BATTERY_SECONDS[DroneStyle.get(DroneStyle.current, DroneStyle.BATTERY)];
            charge = Math.max(0, charge - load * dt / capacity);
        }
        motor += (target - motor) * Math.min(1, dt / 0.12f); // инерция моторов

        Vector3f acc = rot.transform(new Vector3f(0, 1, 0)).mul(motor * MAX_THRUST);
        acc.y -= GRAVITY;
        float drag = DRAG_LIN + DRAG_QUAD * vel.length();
        acc.sub(new Vector3f(vel).mul(drag));
        vel.add(acc.mul(dt));

        move(mc, dt);
    }

    private static float axis(KeyMapping positive, KeyMapping negative) {
        return (positive.isDown() ? 1 : 0) - (negative.isDown() ? 1 : 0);
    }

    private static float clamp(float v) {
        return Math.max(-1, Math.min(1, v));
    }

    private static void move(Minecraft mc, float dt) {
        double x = pos.x, y = pos.y, z = pos.z;
        float impact = 0;
        boolean ground = false;

        if (free(mc, x + vel.x * dt, y, z)) x += vel.x * dt;
        else { impact = Math.max(impact, Math.abs(vel.x)); vel.x *= -0.25f; }

        if (free(mc, x, y + vel.y * dt, z)) y += vel.y * dt;
        else {
            impact = Math.max(impact, Math.abs(vel.y));
            ground = vel.y < 0;
            vel.y = Math.abs(vel.y) > 2 ? vel.y * -0.25f : 0;
        }

        if (free(mc, x, y, z + vel.z * dt)) z += vel.z * dt;
        else { impact = Math.max(impact, Math.abs(vel.z)); vel.z *= -0.25f; }

        if (ground) {
            float friction = Math.max(0, 1 - 8 * dt);
            vel.x *= friction;
            vel.z *= friction;
            // на земле с малым газом дрон ложится ровно
            if (motor < 0.3f && !crashed) {
                Vector3f f = rot.transform(new Vector3f(0, 0, -1));
                Quaternionf level = new Quaternionf().rotationY((float) Math.atan2(-f.x, -f.z));
                rot.slerp(level, Math.min(1, 6 * dt));
            }
        }
        if (impact > CRASH_SPEED && DroneStyle.crashes()) {
            crashed = true;
            throttle = 0;
        }

        // дальше прогруженных чанков не улететь
        double limit = Math.max(32, mc.options.renderDistance().get() * 16 - 16);
        double dx = x - mc.player.getX(), dz = z - mc.player.getZ();
        double dist = Math.sqrt(dx * dx + dz * dz);
        if (dist > limit) {
            x = mc.player.getX() + dx / dist * limit;
            z = mc.player.getZ() + dz / dist * limit;
            vel.x = vel.z = 0;
        }
        pos = new Vec3(x, y, z);
    }

    private static boolean free(Minecraft mc, double x, double y, double z) {
        return mc.level.noCollision(new AABB(x - HX, y - HY, z - HX, x + HX, y + HY, z + HX));
    }

    static DroneState snapshot() {
        return new DroneState(active, pos.x, pos.y, pos.z, rot.x, rot.y, rot.z, rot.w, throttle, DroneStyle.current);
    }

    static Quaternionf rotation() {
        return new Quaternionf(rot);
    }

    public static Quaternionf cameraRotation() {
        return new Quaternionf(rot).rotateX((float) Math.toRadians(cameraTilt));
    }
}
