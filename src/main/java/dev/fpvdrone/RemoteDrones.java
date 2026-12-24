package dev.fpvdrone;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/** Чужие дроны: пакеты приходят 20 раз в секунду, между ними сглаживаем. */
final class RemoteDrones {
    static final class Remote {
        Vec3 from, to;
        final Quaternionf fromRot = new Quaternionf(), toRot = new Quaternionf();
        float throttle;
        int style;
        int tnt;
        int parts;
        long received;

        float alpha() {
            return Math.min(1f, (System.nanoTime() - received) / 50_000_000f);
        }

        Vec3 pos() {
            return from.lerp(to, alpha());
        }

        Quaternionf rot() {
            return new Quaternionf(fromRot).slerp(toRot, alpha());
        }
    }

    static final Map<UUID, Remote> ALL = new HashMap<>();

    static void accept(DroneS2C packet) {
        DroneState s = packet.state();
        if (!s.active()) {
            ALL.remove(packet.owner());
            return;
        }
        Remote r = ALL.get(packet.owner());
        Vec3 pos = new Vec3(s.x(), s.y(), s.z());
        Quaternionf rot = new Quaternionf(s.qx(), s.qy(), s.qz(), s.qw());
        if (r == null) {
            r = new Remote();
            r.from = pos;
            r.fromRot.set(rot);
            ALL.put(packet.owner(), r);
        } else {
            r.from = r.pos();
            r.fromRot.set(r.rot());
        }
        r.to = pos;
        r.toRot.set(rot);
        r.throttle = s.throttle();
        r.style = s.style();
        r.tnt = s.tnt();
        r.parts = s.parts();
        r.received = System.nanoTime();
    }

    static void removeStale() {
        long now = System.nanoTime();
        ALL.values().removeIf(r -> now - r.received > 1_000_000_000L);
    }
}
