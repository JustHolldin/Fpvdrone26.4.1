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

    private static final int METAL = 0x8A8A92, DARK = 0x202024, RADIO_GLOW = 0x60FF50;

    static void draw(PoseStack.Pose pose, VertexConsumer out, float spin, float light, int style,
                     float throttle, int parts) {
        Brush b = new Brush(pose, out, light);
        int kind = DroneStyle.type(style);
        if (kind == DroneStyle.QUAD) quad(b, spin, style, throttle, parts);
        else plane(b, spin, style, throttle, parts, kind == DroneStyle.ROCKET);
    }

    /** Сокращение: центр, размер, цвет. */
    private record Brush(PoseStack.Pose pose, VertexConsumer out, float light) {
        void at(float x, float y, float z, float w, float h, float d, int color) {
            box(pose, out, new Matrix4f().translate(x, y, z), w, h, d, color, light);
        }

        void turned(Matrix4f m, float w, float h, float d, int color) {
            box(pose, out, m, w, h, d, color, light);
        }

        void glow(float x, float y, float z, float w, float h, float d, int color) {
            box(pose, out, new Matrix4f().translate(x, y, z), w, h, d, color, 1f);
        }
    }

    private static void quad(Brush b, float spin, int style, float throttle, int parts) {
        int frame = DroneStyle.color(style, DroneStyle.FRAME);
        int power = Parts.get(parts, Parts.POWER);
        // рама в две пластины на стойках
        b.at(0, -0.015f, 0, 0.15f, 0.015f, 0.26f, frame);
        b.at(0, 0.03f, 0, 0.12f, 0.012f, 0.22f, frame);
        for (int sx = -1; sx <= 1; sx += 2) {
            for (int sz = -1; sz <= 1; sz += 2) {
                b.at(sx * 0.05f, 0.008f, sz * 0.09f, 0.014f, 0.035f, 0.014f, METAL);
            }
        }
        // Carbon arm braces, motor mounts, and visible fasteners give the frame depth.
        for (int sx = -1; sx <= 1; sx += 2) {
            for (int sz = -1; sz <= 1; sz += 2) {
                float x = sx * 0.21f, z = sz * 0.21f;
                b.turned(new Matrix4f().translate(x * 0.57f, 0.012f, z * 0.57f)
                                .rotateY((float) Math.atan2(x, z)),
                        0.032f, 0.025f, 0.13f, 0x34363B);
                b.at(x, 0.003f, z, 0.054f, 0.014f, 0.054f, 0x45484F);
                b.at(x, 0.012f, z, 0.012f, 0.006f, 0.012f, 0xC6C8CE);
                b.at(x * 0.75f, 0.018f, z * 0.75f, 0.008f, 0.006f, 0.008f, 0xC6C8CE);
            }
        }
        // A raised stack and a faceted canopy make the center read as a real airframe.
        b.at(0, 0.052f, 0.015f, 0.085f, 0.018f, 0.10f, 0x303238);
        b.at(0, 0.064f, -0.035f, 0.07f, 0.018f, 0.07f, 0x454950);
        b.at(0, 0.075f, -0.04f, 0.052f, 0.012f, 0.05f, 0x20262D);
        b.glow(-0.027f, 0.073f, 0.018f, 0.012f, 0.008f, 0.012f, 0x40D8FF);
        b.glow(0.027f, 0.073f, 0.018f, 0.012f, 0.008f, 0.012f, 0xFF4030);
        int type = DroneStyle.get(style, DroneStyle.PROP);
        boolean fuel = power >= Parts.PETROL;
        // электромоторы растут вместе с уровнем; с двигателем на лучах редукторы
        float size = power == 0 ? 0 : fuel ? 0.05f : 0.045f + 0.015f * power;
        for (int sx = -1; sx <= 1; sx += 2) {
            for (int sz = -1; sz <= 1; sz += 2) {
                float x = sx * 0.21f, z = sz * 0.21f;
                b.turned(new Matrix4f().translate(x / 2, 0, z / 2).rotateY((float) Math.atan2(x, z)),
                        0.038f, 0.022f, 0.3f, frame);
                b.at(x, -0.045f, z, 0.022f, 0.06f, 0.022f, DARK);
                if (power == 0) continue;
                b.at(x, 0.025f, z, size, 0.05f, size, fuel ? DARK : METAL);
                if (power == 3) b.at(x, 0.025f, z, size + 0.008f, 0.012f, size + 0.008f, 0xE0A020);
                int color = DroneStyle.color(style, sz < 0 ? DroneStyle.FRONT : DroneStyle.REAR);
                int blades = type == 1 ? 3 : type == 2 ? 4 : 2;
                for (int i = 0; i < blades; i++) {
                    float angle = spin * sx * sz + (float) (Math.PI * 2 * i / blades);
                    b.turned(new Matrix4f().translate(x, 0.062f, z).rotateY(angle).translate(0.065f, 0, 0)
                            .rotateX(0.2f), 0.13f, 0.006f, 0.03f, color);
                }
                b.at(x, 0.066f, z, 0.018f, 0.014f, 0.018f, METAL);
                if (type == 3) ring(b, x, 0.062f, z, 0.15f, color);
            }
        }
        if (fuel) engine(b, 0, -0.06f, 0.05f, power, throttle, spin);
        energy(b, parts, style, 0, 0.07f, 0.02f);
        stabilizers(b, parts, style, 0.04f, 0.13f);
        nose(b, parts, style, 0.008f, -0.145f);
        camera(b, parts, 0, 0.065f, -0.12f);
        bay(b, parts, -0.07f, -0.04f);
        equipment(b, parts, 0, 0.095f, 0.025f);
        // антенна
        b.turned(new Matrix4f().translate(0, 0.09f, 0.15f).rotateX(0.6f), 0.01f, 0.12f, 0.01f, DARK);
        b.at(0, 0.14f, 0.185f, 0.025f, 0.025f, 0.025f, 0xE03030);
    }

    private static void plane(Brush b, float spin, int style, float throttle, int parts, boolean strike) {
        int body = DroneStyle.color(style, DroneStyle.FRAME);
        int wingColor = DroneStyle.color(style, DroneStyle.FRONT);
        int tail = DroneStyle.color(style, DroneStyle.REAR);
        int wings = Parts.get(parts, Parts.WINGS);
        int power = Parts.get(parts, Parts.POWER);

        // фюзеляж из трёх секций
        float fat = strike ? 0.11f : 0.09f;
        b.at(0, 0, -0.2f, fat * 0.8f, fat * 0.8f, 0.16f, body);
        b.at(0, 0, 0, fat, fat, 0.26f, body);
        b.at(0, 0, 0.2f, fat * 0.75f, fat * 0.75f, 0.16f, body);

        if (wings != 0) {
            float span = new float[]{0.84f, 1.25f, 0.56f, 0.86f}[wings - 1];
            float chord = new float[]{0.15f, 0.095f, 0.13f, 0.2f}[wings - 1];
            float thick = wings == 4 ? 0.03f : 0.014f;
            if (strike) { // треугольное крыло ступенями
                for (int i = 0; i < 6; i++) {
                    float width = span * (i + 1) / 6f;
                    b.at(0, 0, -0.12f + i * chord * 0.34f, width, thick, chord * 0.36f, wingColor);
                }
                for (int side = -1; side <= 1; side += 2) {
                    b.at(side * span / 2, 0.035f, -0.12f + chord * 1.75f, 0.012f, 0.09f, chord * 0.7f, tail);
                }
            } else {
                for (int side = -1; side <= 1; side += 2) {
                    b.at(side * span / 4, 0.03f, -0.03f, span / 2, thick, chord, wingColor);
                    b.at(side * (span / 2 - 0.03f), 0.031f, -0.03f, 0.06f, thick + 0.004f, chord + 0.004f, tail);
                    // Aileron seams and ribs are small, raised geometry rather than a flat slab.
                    b.at(side * span / 4, 0.04f, 0.005f, span / 2 - 0.06f, 0.004f, 0.008f, 0x3A414A);
                    for (int rib = 1; rib <= 3; rib++) {
                        float ribX = side * (0.035f + (span / 2 - 0.07f) * rib / 4f);
                        b.at(ribX, 0.04f, -0.03f, 0.006f, 0.004f, chord * 0.82f, 0xB6BAC1);
                    }
                    if (wings == 2) { // законцовки планера
                        b.at(side * span / 2, 0.065f, -0.03f, 0.012f, 0.075f, chord * 0.8f, tail);
                    }
                    b.glow(side * (span / 2 - 0.015f), 0.047f, -0.03f,
                            0.018f, 0.012f, 0.025f, side < 0 ? 0xE04030 : 0x40D870);
                    if (wings == 4) { // подкосы усиленного крыла
                        b.turned(new Matrix4f().translate(side * 0.17f, -0.005f, -0.03f).rotateZ(side * 0.24f),
                                0.27f, 0.014f, 0.025f, METAL);
                    }
                }
            }
        }
        if (!strike) {
            b.at(0, 0.02f, 0.29f, 0.32f, 0.012f, 0.075f, tail);
            b.at(0, 0.085f, 0.29f, 0.012f, 0.13f, 0.085f, tail);
            b.at(0, 0.047f, 0.29f, 0.23f, 0.004f, 0.012f, 0x383B40);
        }
        // Cockpit glazing and a centerline spine distinguish the fuselage from a box.
        b.at(0, fat * 0.55f, -0.18f, fat * 0.62f, 0.018f, 0.10f, 0x152B3D);
        b.at(0, fat * 0.55f + 0.01f, -0.18f, fat * 0.34f, 0.006f, 0.07f, 0x4C8EB0);
        b.at(0, fat * 0.55f, 0.04f, 0.018f, 0.012f, 0.30f, 0x484B50);
        float back = 0.29f;
        if (power > 0 && power < Parts.PETROL) { // электромотор: чем лучше, тем крупнее
            float size = 0.035f + 0.012f * power;
            b.at(0, 0, back, size, size, 0.05f, power == 3 ? 0xE0A020 : METAL);
            propeller(b, spin, back + 0.04f, 0.09f + 0.025f * power, power == 3 ? 3 : 2);
        } else if (power >= Parts.PETROL) {
            engine(b, 0, strike ? 0.075f : 0, strike ? 0.16f : back, power, throttle, spin);
            if (power != Parts.ROCKET) propeller(b, spin, back + 0.07f, 0.18f, power == Parts.RADIO ? 4 : 2);
        }
        energy(b, parts, style, 0, fat / 2 + 0.02f, -0.02f);
        stabilizers(b, parts, style, 0, 0.25f);
        nose(b, parts, style, 0, -0.29f);
        camera(b, parts, 0, -fat / 2 - 0.015f, -0.22f);
        bay(b, parts, -fat / 2 - 0.02f, 0.02f);
        equipment(b, parts, 0, fat / 2 + 0.075f, 0.04f);
    }

    private static void propeller(Brush b, float spin, float z, float radius, int blades) {
        for (int i = 0; i < blades; i++) {
            b.turned(new Matrix4f().translate(0, 0, z).rotateZ(spin + (float) (Math.PI * 2 * i / blades))
                    .translate(radius / 2, 0, 0), radius, 0.028f, 0.008f, DARK);
        }
        b.at(0, 0, z + 0.008f, 0.025f, 0.025f, 0.02f, METAL);
    }

    private static void engine(Brush b, float x, float y, float z, int power, float throttle, float spin) {
        if (power == Parts.PETROL) { // блок с ребристыми цилиндрами и выхлопом
            b.at(x, y, z, 0.07f, 0.06f, 0.1f, 0x55555C);
            for (int side = -1; side <= 1; side += 2) {
                for (int i = 0; i < 3; i++) {
                    b.at(x + side * (0.042f + i * 0.014f), y, z, 0.008f, 0.052f - i * 0.006f, 0.06f, METAL);
                }
                b.at(x + side * 0.03f, y - 0.035f, z + 0.06f, 0.018f, 0.018f, 0.07f, 0x6A4A30);
            }
        } else if (power == Parts.RADIO) { // светящееся ядро в кольцах
            b.at(x, y, z, 0.08f, 0.08f, 0.11f, 0x30343A);
            float pulse = 0.05f + 0.004f * (float) Math.sin(spin * 2);
            b.glow(x, y, z, 0.084f, pulse, 0.04f, RADIO_GLOW);
            b.glow(x, y, z, pulse, 0.084f, 0.04f, RADIO_GLOW);
            for (int i = -1; i <= 1; i += 2) b.at(x, y, z + i * 0.045f, 0.095f, 0.095f, 0.012f, 0xE0C020);
        } else { // ракетное сопло и пламя
            b.at(x, y, z, 0.06f, 0.06f, 0.1f, METAL);
            b.at(x, y, z + 0.065f, 0.08f, 0.08f, 0.03f, DARK);
            if (throttle > 0.05f) {
                float length = 0.16f + 0.05f * (float) Math.sin(spin * 7);
                b.glow(x, y, z + 0.08f + length / 2, 0.045f, 0.045f, length, 0xF08020);
                b.glow(x, y, z + 0.08f + length / 4, 0.055f, 0.022f, length / 2, 0xFFE060);
            }
        }
    }

    private static void energy(Brush b, int parts, int style, float x, float y, float z) {
        int energy = Parts.get(parts, Parts.ENERGY);
        int color = DroneStyle.color(style, DroneStyle.BATTERY_COLOR);
        switch (energy) {
            case 1 -> b.at(x, y, z, 0.075f, 0.045f, 0.13f, color);
            case 2 -> b.at(x, y + 0.008f, z, 0.095f, 0.06f, 0.16f, color);
            case 3 -> {
                b.at(x, y + 0.012f, z, 0.105f, 0.07f, 0.18f, color);
                b.glow(x, y + 0.05f, z, 0.02f, 0.008f, 0.14f, 0x40E0FF);
            }
            case 4, 5 -> { // бак со скруглением и крышкой
                int tank = energy == Parts.TANK_PETROL ? 0xC03828 : 0x505840;
                b.at(x, y + 0.01f, z, 0.09f, 0.05f, 0.17f, tank);
                b.at(x, y + 0.01f, z, 0.066f, 0.075f, 0.15f, tank);
                b.at(x, y + 0.055f, z - 0.04f, 0.028f, 0.018f, 0.028f, METAL);
                if (energy == Parts.TANK_RADIO) b.glow(x, y + 0.012f, z, 0.094f, 0.012f, 0.1f, RADIO_GLOW);
            }
            default -> { }
        }
        if (energy != 0) b.at(x, y + 0.004f, z + 0.03f, 0.112f, 0.082f, 0.018f, DARK); // ремешок
    }

    private static void stabilizers(Brush b, int parts, int style, float y, float z) {
        int level = Parts.get(parts, Parts.STAB);
        if (level == 0) return;
        int color = DroneStyle.color(style, DroneStyle.REAR);
        float height = 0.03f + 0.018f * level;
        for (int side = -1; side <= 1; side += 2) {
            b.turned(new Matrix4f().translate(side * 0.055f, y + height / 2, z).rotateZ(-side * 0.55f),
                    0.008f, height, 0.06f, color);
        }
        if (level == 3) b.glow(0, y + 0.01f, z + 0.035f, 0.02f, 0.012f, 0.012f, 0x40FF60);
    }

    private static void nose(Brush b, int parts, int style, float y, float z) {
        int body = DroneStyle.color(style, DroneStyle.FRAME);
        switch (Parts.get(parts, Parts.NOSE)) {
            case 1 -> { // обтекатель
                for (int i = 0; i < 4; i++) {
                    float size = 0.07f - i * 0.016f;
                    b.at(0, y, z - i * 0.022f, size, size, 0.024f, body);
                }
            }
            case 2 -> { // бронеплита с клепками
                b.at(0, y, z, 0.1f, 0.08f, 0.028f, 0x55555C);
                for (int side = -1; side <= 1; side += 2) b.at(side * 0.035f, y, z - 0.018f, 0.014f, 0.05f, 0.008f, METAL);
            }
            case 3 -> { // лёгкая решётка
                b.at(0, y, z, 0.065f, 0.008f, 0.04f, METAL);
                b.at(0, y, z, 0.008f, 0.065f, 0.04f, METAL);
            }
            case 4 -> { // декоративная морда
                b.at(0, y, z, 0.075f, 0.06f, 0.035f, DroneStyle.color(style, DroneStyle.FRONT));
                for (int side = -1; side <= 1; side += 2) {
                    b.glow(side * 0.02f, y + 0.012f, z - 0.02f, 0.016f, 0.016f, 0.006f, 0xFFFFFF);
                    b.glow(side * 0.02f, y + 0.012f, z - 0.024f, 0.007f, 0.007f, 0.004f, 0x101010);
                }
                b.at(0, y - 0.014f, z - 0.02f, 0.044f, 0.008f, 0.004f, DARK);
            }
            default -> { }
        }
    }

    private static void camera(Brush b, int parts, float x, float y, float z) {
        int camera = Parts.get(parts, Parts.CAMERA);
        if (camera == 0) return;
        float size = camera == 1 ? 0.045f : 0.065f;
        int lens = switch (camera) {
            case 2 -> 0x60A0FF; // HD
            case 3 -> 0x40E060; // night vision
            case 4 -> 0xFF8038; // thermal
            default -> 0x404060;
        };
        b.at(x, y, z, size, size, 0.045f, 0x55555C);
        b.at(x, y, z - 0.03f, size * 0.65f, size * 0.65f, 0.022f, DARK);
        b.glow(x, y, z - 0.043f, size * 0.3f, size * 0.3f, 0.005f, lens);
    }

    private static void bay(Brush b, int parts, float y, float z) {
        int bay = Parts.get(parts, Parts.BAY);
        if (bay == 0) return;
        float length = 0.08f + 0.04f * bay;
        b.at(0, y, z, 0.075f + 0.008f * bay, 0.022f, length, 0x50583C);
        if (bay == 3) {
            for (int i = -1; i <= 1; i += 2) b.at(0, y - 0.004f, z + i * length * 0.35f, 0.11f, 0.03f, 0.016f, METAL);
        }
    }

    /** Small visible avionics fitted by the drone table. */
    private static void equipment(Brush b, int parts, float x, float y, float z) {
        int computer = Parts.get(parts, Parts.COMPUTER);
        if (computer > 0) {
            b.at(x, y, z, 0.07f, 0.028f, 0.07f, 0x343A42);
            b.at(x, y + 0.016f, z - 0.006f, 0.045f, 0.006f, 0.04f, 0x182A35);
            b.glow(x - 0.025f, y + 0.018f, z + 0.025f, 0.009f, 0.006f, 0.009f, 0x40D8FF);
        }
        int gps = Parts.get(parts, Parts.GPS);
        if (gps > 0) {
            b.at(x + 0.055f, y + 0.01f, z, 0.035f, 0.018f, 0.04f, 0x42474D);
            b.turned(new Matrix4f().translate(x + 0.055f, y + 0.028f, z).rotateX(0.2f),
                    0.012f, 0.035f + gps * 0.006f, 0.012f, 0xC1C4C8);
            b.glow(x + 0.055f, y + 0.05f + gps * 0.003f, z, 0.014f, 0.012f, 0.014f, 0x40D870);
        }
        int radio = Parts.get(parts, Parts.RADIO_MODULE);
        int booster = Parts.get(parts, Parts.BOOSTER);
        if (radio > 0 || booster > 0 || Parts.get(parts, Parts.MESH) > 0) {
            b.at(x - 0.055f, y, z, 0.04f + radio * 0.004f, 0.024f, 0.06f, 0x393D43);
            b.at(x - 0.055f, y + 0.014f, z, 0.022f, 0.006f, 0.034f,
                    booster > 0 ? 0xD39B36 : 0x477A91);
            float antennaHeight = 0.055f + booster * 0.018f + (Parts.get(parts, Parts.MESH) > 0 ? 0.02f : 0);
            b.turned(new Matrix4f().translate(x - 0.07f, y + antennaHeight / 2, z + 0.035f).rotateX(-0.18f),
                    0.008f, antennaHeight, 0.008f, 0x202226);
            b.glow(x - 0.07f, y + antennaHeight, z + 0.035f, 0.012f, 0.012f, 0.012f,
                    Parts.get(parts, Parts.MESH) > 0 ? 0x40D870 : 0x40BCE0);
        }
    }

    private static void ring(Brush b, float x, float y, float z, float radius, int color) {
        for (int i = 0; i < 12; i++) {
            b.turned(new Matrix4f().translate(x, y, z).rotateY((float) (Math.PI * 2 * i / 12)).translate(0, 0, radius),
                    radius * 0.54f, 0.028f, 0.01f, color);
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
