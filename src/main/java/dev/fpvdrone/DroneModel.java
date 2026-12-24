package dev.fpvdrone;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** Квадрокоптер и планеры из параллелепипедов. -Z перед, +Y верх. */
final class DroneModel {
    private static final int[][] FACES = {
            {0, 1, 3, 2}, {4, 6, 7, 5}, {0, 4, 5, 1}, {2, 3, 7, 6}, {0, 2, 6, 4}, {1, 5, 7, 3}};
    private static final float[] SHADE = {0.7f, 0.7f, 0.5f, 1.0f, 0.8f, 0.8f};

    static void draw(PoseStack.Pose pose, VertexConsumer out, float spin, float light, int style, float throttle) {
        int kind = DroneStyle.type(style);
        if (kind != DroneStyle.QUAD) {
            plane(pose, out, spin, light, style, kind == DroneStyle.ROCKET, throttle);
            return;
        }
        int frame = DroneStyle.color(style, DroneStyle.FRAME);
        box(pose, out, new Matrix4f(), 0.16f, 0.05f, 0.24f, frame, light);
        battery(pose, out, light, style);
        camera(pose, out, light, DroneStyle.get(style, DroneStyle.CAMERA));
        // антенна
        box(pose, out, new Matrix4f().translate(0, 0.07f, 0.14f).rotateX(0.6f), 0.012f, 0.12f, 0.012f, 0x151515, light);

        int type = DroneStyle.get(style, DroneStyle.PROP);
        for (int sx = -1; sx <= 1; sx += 2) {
            for (int sz = -1; sz <= 1; sz += 2) {
                float x = sx * 0.2f, z = sz * 0.2f;
                Matrix4f arm = new Matrix4f().translate(x / 2, 0, z / 2)
                        .rotateY((float) Math.atan2(x, z));
                box(pose, out, arm, 0.04f, 0.025f, 0.28f, frame, light);
                box(pose, out, new Matrix4f().translate(x, 0.025f, z), 0.07f, 0.06f, 0.07f, 0x8A8A92, light);
                box(pose, out, new Matrix4f().translate(x, -0.04f, z), 0.025f, 0.05f, 0.025f, 0x202024, light);

                int color = DroneStyle.color(style, sz < 0 ? DroneStyle.FRONT : DroneStyle.REAR);
                int blades = type == 1 ? 3 : type == 2 ? 4 : 2;
                for (int i = 0; i < blades; i++) {
                    float angle = spin * sx * sz + (float) (Math.PI * 2 * i / blades);
                    Matrix4f blade = new Matrix4f().translate(x, 0.065f, z).rotateY(angle).translate(0.06f, 0, 0);
                    box(pose, out, blade, 0.12f, 0.008f, 0.028f, color, light);
                }
                if (type == 3) { // кольцо защиты из 12 отрезков
                    for (int i = 0; i < 12; i++) {
                        Matrix4f ring = new Matrix4f().translate(x, 0.065f, z)
                                .rotateY((float) (Math.PI * 2 * i / 12)).translate(0, 0, 0.14f);
                        box(pose, out, ring, 0.076f, 0.03f, 0.012f, color, light);
                    }
                }
            }
        }
    }

    /** Шашки под брюхом: по одной на каждые 8 ТНТ. */
    static void tnt(PoseStack.Pose pose, VertexConsumer out, float light, int count) {
        int sticks = Math.min(4, (count + 7) / 8);
        for (int i = 0; i < sticks; i++) {
            float x = (i - (sticks - 1) / 2f) * 0.062f;
            box(pose, out, new Matrix4f().translate(x, -0.09f, 0), 0.055f, 0.055f, 0.2f, 0xD83020, light);
            box(pose, out, new Matrix4f().translate(x, -0.09f, 0), 0.058f, 0.058f, 0.06f, 0xEEEEEE, light);
        }
    }

    private static void plane(PoseStack.Pose pose, VertexConsumer out, float spin, float light,
                              int style, boolean rocket, float throttle) {
        int body = DroneStyle.color(style, DroneStyle.FRAME);
        int wing = DroneStyle.color(style, DroneStyle.FRONT);
        int tail = DroneStyle.color(style, DroneStyle.REAR);
        // фюзеляж, нос, крылья, хвост
        box(pose, out, new Matrix4f(), 0.09f, 0.09f, 0.56f, body, light);
        box(pose, out, new Matrix4f().translate(0, 0, -0.31f), 0.06f, 0.06f, 0.07f, 0x101020, light);
        box(pose, out, new Matrix4f().translate(0, 0.02f, -0.03f), 0.82f, 0.015f, 0.14f, wing, light);
        box(pose, out, new Matrix4f().translate(0, 0.02f, 0.24f), 0.32f, 0.012f, 0.08f, tail, light);
        box(pose, out, new Matrix4f().translate(0, 0.09f, 0.24f), 0.012f, 0.13f, 0.09f, tail, light);

        if (rocket) {
            box(pose, out, new Matrix4f().translate(0, 0, 0.31f), 0.07f, 0.07f, 0.06f, 0x8A8A92, light);
            if (throttle > 0.05f) { // пламя мерцает
                float length = 0.14f + 0.05f * (float) Math.sin(spin * 7);
                box(pose, out, new Matrix4f().translate(0, 0, 0.34f + length / 2), 0.05f, 0.05f, length, 0xF08020, 1f);
                box(pose, out, new Matrix4f().translate(0, 0, 0.34f + length / 4), 0.056f, 0.025f, length / 2, 0xFFE060, 1f);
            }
        } else { // толкающий винт сзади
            box(pose, out, new Matrix4f().translate(0, 0, 0.29f), 0.05f, 0.05f, 0.03f, 0x8A8A92, light);
            int blades = DroneStyle.get(style, DroneStyle.PROP) == 1 ? 3 : 2;
            for (int i = 0; i < blades; i++) {
                Matrix4f blade = new Matrix4f().translate(0, 0, 0.31f)
                        .rotateZ(spin + (float) (Math.PI * 2 * i / blades)).translate(0.07f, 0, 0);
                box(pose, out, blade, 0.14f, 0.026f, 0.008f, 0x202024, light);
            }
        }
    }

    private static void battery(PoseStack.Pose pose, VertexConsumer out, float light, int style) {
        int color = DroneStyle.color(style, DroneStyle.BATTERY_COLOR);
        switch (DroneStyle.get(style, DroneStyle.BATTERY)) {
            case 1 -> box(pose, out, new Matrix4f().translate(0, 0.07f, 0.02f), 0.13f, 0.09f, 0.21f, color, light);
            case 2 -> {
                for (int side = -1; side <= 1; side += 2) {
                    box(pose, out, new Matrix4f().translate(side * 0.038f, 0.055f, 0.02f),
                            0.062f, 0.06f, 0.18f, color, light);
                }
            }
            default -> box(pose, out, new Matrix4f().translate(0, 0.055f, 0.02f), 0.10f, 0.06f, 0.16f, color, light);
        }
        // ремешок
        box(pose, out, new Matrix4f().translate(0, 0.07f, 0.04f), 0.142f, 0.095f, 0.025f, 0x151515, light);
    }

    private static void camera(PoseStack.Pose pose, VertexConsumer out, float light, int type) {
        Matrix4f mount = new Matrix4f().translate(0, 0.04f, -0.13f).rotateX(0.35f);
        float size = type == 0 ? 0.055f : 0.08f;
        box(pose, out, mount, size, size, 0.06f, 0x55555C, light);
        box(pose, out, new Matrix4f(mount).translate(0, 0, -0.04f), size / 2, size / 2, 0.025f, 0x101020, light);
        if (type == 2) { // экшн-камера сверху
            Matrix4f action = new Matrix4f(mount).translate(0, 0.075f, 0.01f);
            box(pose, out, action, 0.11f, 0.075f, 0.055f, 0x18181C, light);
            box(pose, out, new Matrix4f(action).translate(0.025f, 0, -0.035f), 0.045f, 0.045f, 0.02f, 0x506080, light);
        }
    }

    private static void box(PoseStack.Pose pose, VertexConsumer out, Matrix4f m,
                            float w, float h, float d, int rgb, float light) {
        Vector3f[] v = new Vector3f[8];
        for (int i = 0; i < 8; i++) {
            v[i] = m.transformPosition(new Vector3f(
                    (i & 4) == 0 ? -w / 2 : w / 2,
                    (i & 2) == 0 ? -h / 2 : h / 2,
                    (i & 1) == 0 ? -d / 2 : d / 2));
        }
        for (int f = 0; f < 6; f++) {
            float k = SHADE[f] * light;
            int color = 0xFF000000
                    | (int) (((rgb >> 16) & 255) * k) << 16
                    | (int) (((rgb >> 8) & 255) * k) << 8
                    | (int) ((rgb & 255) * k);
            // обе стороны грани, чтобы отсечение не съело ни одну
            for (int i = 0; i < 4; i++) vertex(pose, out, v[FACES[f][i]], color);
            for (int i = 3; i >= 0; i--) vertex(pose, out, v[FACES[f][i]], color);
        }
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer out, Vector3f p, int color) {
        out.addVertex(pose, p.x, p.y, p.z).setColor(color);
    }
}
