package dev.fpvdrone;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;

/** Анимация взрыва из ванильных частиц: вспышка, огненный шар, ударная волна, столб дыма. */
final class Explosions {
    private static final Random RANDOM = new Random();
    private static final List<Blast> ACTIVE = new ArrayList<>();

    private static final class Blast {
        final double x, y, z, size;
        int age;

        Blast(Net.Boom boom) {
            x = boom.x();
            y = boom.y();
            z = boom.z();
            size = 4 * Math.cbrt(Math.max(1, boom.tnt()));   // visual radius follows the 4x stronger blast
        }
    }

    static void add(Net.Boom boom) {
        ACTIVE.add(new Blast(boom));
    }

    static void clear() {
        ACTIVE.clear();
    }

    static void tick(ClientLevel level) {
        if (level == null) return;
        ACTIVE.removeIf(blast -> {
            step(level, blast);
            return ++blast.age > 50;
        });
    }

    private static void step(ClientLevel level, Blast b) {
        double s = b.size;
        if (b.age == 0) { // вспышка, огненный шар и разлетающиеся искры
            for (int i = 0; i < 4 * s; i++) {
                spawn(level, ParticleTypes.EXPLOSION_EMITTER, b, spread(2 * s), spread(s), spread(2 * s), 0, 0, 0);
            }
            for (int i = 0; i < 150 * s; i++) {
                double[] d = direction();
                double speed = (0.1 + RANDOM.nextDouble() * 0.35) * s;
                spawn(level, ParticleTypes.FLAME, b, 0, 0, 0,
                        d[0] * speed, Math.abs(d[1]) * speed, d[2] * speed);
            }
            for (int i = 0; i < 30 * s; i++) {
                spawn(level, ParticleTypes.LAVA, b, spread(s), spread(s), spread(s), 0, 0, 0);
            }
        }
        if (b.age < 8) { // ударная волна кольцом по земле
            double radius = (b.age + 1) * 1.1 * s;
            int points = (int) (24 * s);
            for (int i = 0; i < points; i++) {
                double a = Math.PI * 2 * i / points;
                spawn(level, ParticleTypes.CLOUD, b, Math.cos(a) * radius, 0.3, Math.sin(a) * radius,
                        Math.cos(a) * 0.25, 0.01, Math.sin(a) * 0.25);
            }
        }
        if (b.age > 2) { // дымовой столб с шапкой
            double height = Math.min(b.age * 0.25, 9) * s;
            for (int i = 0; i < 3 * s; i++) {
                spawn(level, ParticleTypes.LARGE_SMOKE, b, spread(s * 0.6), RANDOM.nextDouble() * height,
                        spread(s * 0.6), 0, 0.05, 0);
                spawn(level, ParticleTypes.CAMPFIRE_COSY_SMOKE, b, spread(2.2 * s), height + spread(s),
                        spread(2.2 * s), spread(0.04), 0.03, spread(0.04));
            }
        }
    }

    private static void spawn(ClientLevel level, ParticleOptions type, Blast b,
                              double ox, double oy, double oz, double vx, double vy, double vz) {
        level.addAlwaysVisibleParticle(type, true, b.x + ox, b.y + oy, b.z + oz, vx, vy, vz);
    }

    private static double spread(double r) {
        return (RANDOM.nextDouble() * 2 - 1) * r;
    }

    private static double[] direction() {
        double x = RANDOM.nextGaussian(), y = RANDOM.nextGaussian(), z = RANDOM.nextGaussian();
        double length = Math.sqrt(x * x + y * y + z * z) + 1e-6;
        return new double[]{x / length, y / length, z / length};
    }
}
