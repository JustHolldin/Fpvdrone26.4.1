package dev.fpvdrone;

import java.util.Random;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Экран FPV-очков. */
final class Osd {
    private static final int WHITE = 0xFFFFFFFF, RED = 0xFFFF4040;
    private static final Random NOISE = new Random();

    static void draw(GuiGraphicsExtractor g) {
        Minecraft mc = Minecraft.getInstance();
        if (!Drone.active || mc.player == null) return;
        int w = g.guiWidth(), h = g.guiHeight(), cx = w / 2, cy = h / 2;

        double dist = Drone.pos.distanceTo(mc.player.getEyePosition());
        double range = Math.max(32, mc.options.renderDistance().get() * 16 - 16)
                * Parts.radioRangeMultiplier(Drone.parts);
        int signal = (int) Math.max(0, Math.min(100, 100 - 90 * dist / range));

        video(g, w, h, Drone.specs.camera());

        // помехи, когда сигнал слабеет
        if (signal < 40) {
            int lines = (40 - signal) / 2;
            for (int i = 0; i < lines; i++) {
                int y = NOISE.nextInt(Math.max(1, h));
                g.fill(0, y, w, y + 1 + NOISE.nextInt(2), (30 + NOISE.nextInt(60)) << 24 | 0xCCCCCC);
            }
        }

        horizon(g, mc, cx, cy, h);

        // прицел
        g.fill(cx - 8, cy, cx - 3, cy + 1, WHITE);
        g.fill(cx + 4, cy, cx + 9, cy + 1, WHITE);
        g.fill(cx, cy - 1, cx + 1, cy + 2, WHITE);

        Quaternionf q = Drone.rotation();
        Vector3f front = q.transform(new Vector3f(0, 0, -1));
        Vector3f right = q.transform(new Vector3f(1, 0, 0));
        Vector3f up = q.transform(new Vector3f(0, 1, 0));
        long pitch = Math.round(Math.toDegrees(Math.asin(Math.max(-1, Math.min(1, front.y)))));
        long roll = Math.round(Math.toDegrees(Math.atan2(-right.y, up.y)));

        long sec = (System.nanoTime() - Drone.startNanos) / 1_000_000_000L;
        int l = 8, r = w - 92, b = h - 62;

        g.text(mc.font, "SIG " + signal + "%", l, 8, signal < 25 ? RED : WHITE);
        g.text(mc.font, String.format("TIME %02d:%02d", sec / 60, sec % 60), r, 8, WHITE);
        int battery = (int) Math.ceil(Drone.charge * 100);
        g.text(mc.font, (Parts.get(Drone.parts, Parts.ENERGY) >= Parts.TANK_PETROL ? "FUEL " : "BAT ") + battery + "%", l, 20, battery <= 20 ? RED : WHITE);
        g.text(mc.font, "DIST " + Math.round(dist) + " m", r, 20, WHITE);
        if (Parts.get(Drone.parts, Parts.COMPUTER) > 0 && Parts.get(Drone.parts, Parts.GPS) > 0) {
            int gps = Parts.get(Drone.parts, Parts.GPS);
            int decimals = Math.max(0, gps - 1);
            double precision = Math.pow(10, decimals);
            String format = "XYZ %." + decimals + "f %." + decimals + "f %." + decimals + "f";
            String coords = String.format(format,
                    Math.round(Drone.pos.x * precision) / precision,
                    Math.round(Drone.pos.y * precision) / precision,
                    Math.round(Drone.pos.z * precision) / precision);
            g.text(mc.font, coords, l, 44, WHITE);
        }

        g.text(mc.font, "SPD " + Math.round(Drone.vel.length() * 3.6f) + " km/h", l, b, WHITE);
        g.text(mc.font, "THR " + Math.round(Drone.throttle * 100) + "%", l, b + 12, WHITE);
        g.text(mc.font, "ALT " + Math.round(Drone.pos.y - mc.player.getY()) + " m", r, b, WHITE);
        g.text(mc.font, "V/S " + String.format("%+.1f", Drone.vel.y), r, b + 12, WHITE);

        g.text(mc.font, "PIT " + pitch + "°  ROL " + roll + "°", cx - 45, b, WHITE);
        g.text(mc.font, "CAM " + Math.round(Drone.tilt()) + "°", cx - 18, b + 12, WHITE);

        if (Drone.tnt > 0) g.text(mc.font, "TNT " + Drone.tnt + "  [J]", l, 32, RED);

        if (Drone.crashed) g.text(mc.font, "CRASH! [B]", cx - 28, cy - 24, RED);
        else if (!Drone.launched) g.text(mc.font, "W - ЗАПУСК", cx - 28, cy - 24, WHITE);
        else if (Drone.charge <= 0) {
            g.text(mc.font, (Parts.get(Drone.parts, Parts.ENERGY) >= Parts.TANK_PETROL ? "FUEL" : "BATTERY") + " EMPTY [B]", cx - 46, cy - 24, RED);
        }
        else if (battery <= 20) g.text(mc.font, Parts.get(Drone.parts, Parts.ENERGY) >= Parts.TANK_PETROL ? "LOW FUEL" : "LOW BATTERY", cx - 32, cy - 24, RED);
        else if (signal < 25) g.text(mc.font, "LOW SIGNAL", cx - 30, cy - 24, RED);
    }

    /** Картинка зависит от камеры: 0 микро (плохой аналог), 1 аналог получше, 2 чистое HD. */
    private static void video(GuiGraphicsExtractor g, int w, int h, int camera) {
        if (camera == 2) return;
        if (camera == 1) {
            g.fill(0, 0, w, h, 0x3000FF40);
        } else if (camera == 3) {
            g.fill(0, 0, w, h, 0x303040FF);
            for (int y = 0; y < h; y += 6) g.fill(0, y, w, y + 2, 0x18FF5030);
            return;
        }
        boolean cheap = camera == 0;

        g.fill(0, 0, w, h, cheap ? 0x50708070 : 0x28808890);          // блёклые цвета
        for (int y = 0; y < h; y += cheap ? 2 : 3) {                  // строки развёртки
            g.fill(0, y, w, y + 1, cheap ? 0x50000000 : 0x30000000);
        }
        int grain = cheap ? 900 : 350;                                // зерно
        for (int i = 0; i < grain; i++) {
            int x = NOISE.nextInt(Math.max(1, w)), y = NOISE.nextInt(Math.max(1, h));
            int color = NOISE.nextBoolean() ? 0x50FFFFFF : 0x50000000;
            g.fill(x, y, x + (cheap ? 2 : 1), y + 1, color);
        }
        for (int i = 0; i < 8; i++) {                                 // тёмные края
            int size = (8 - i) * (cheap ? 5 : 3);
            int color = cheap ? 0x18000000 : 0x10000000;
            g.fill(0, 0, w, size, color);
            g.fill(0, h - size, w, h, color);
            g.fill(0, size, size, h - size, color);
            g.fill(w - size, size, w, h - size, color);
        }
        if (cheap) {                                                  // ползущая полоса
            int y = (int) ((System.nanoTime() / 12_000_000L) % (h + 40)) - 20;
            g.fill(0, y, w, y + 14, 0x18FFFFFF);
        }
    }

    /** Линия настоящего горизонта с учётом крена, тангажа и наклона камеры. */
    private static void horizon(GuiGraphicsExtractor g, Minecraft mc, int cx, int cy, int h) {
        Vector3f u = Drone.cameraRotation().conjugate().transform(new Vector3f(0, 1, 0));
        float n = u.x * u.x + u.y * u.y;
        if (n < 0.01f) return; // смотрим почти прямо вверх или вниз
        float focal = (float) (h / 2.0 / Math.tan(Math.toRadians(mc.options.fov().get()) / 2));
        float x0 = u.x * u.z * focal / n, y0 = u.y * u.z * focal / n;
        float len = (float) Math.sqrt(n);
        float dx = -u.y / len, dy = u.x / len;
        for (int t = -70; t <= 70; t += 2) {
            if (Math.abs(t) < 16) continue;
            int x = Math.round(cx + x0 + dx * t);
            int y = Math.round(cy - (y0 + dy * t));
            if (y > 0 && y < h - 1) g.fill(x, y, x + 2, y + 1, 0xC0FFFFFF);
        }
    }
}
