package dev.fpvdrone;

/** Характеристики, которые складываются из модулей. */
record Specs(float mass, float quadThrust, float planeThrust, float seconds, float lift, float drag,
             float agility, float response, float crashSpeed, int camera) {

    static Specs of(int parts) {
        int p = Parts.get(parts, Parts.POWER), e = Parts.get(parts, Parts.ENERGY), w = Parts.get(parts, Parts.WINGS);
        int s = Parts.get(parts, Parts.STAB), n = Parts.get(parts, Parts.NOSE), b = Parts.get(parts, Parts.BAY);

        int c = Parts.get(parts, Parts.COMPUTER), gps = Parts.get(parts, Parts.GPS);
        int radio = Parts.get(parts, Parts.RADIO_MODULE), booster = Parts.get(parts, Parts.BOOSTER);
        int mesh = Parts.get(parts, Parts.MESH);
        float mass = 1f + pick(p, 0, 0, .05f, .1f, .2f, .3f, .1f) + pick(e, 0, 0, .05f, .1f, .12f, .22f)
                + pick(w, 0, .05f, .05f, 0, .12f) + pick(n, 0, .02f, .1f, -.05f, .02f) + pick(b, 0, 0, .04f, .08f);
        mass += (c == 0 ? 0f : .04f) + gps * .025f + radio * .03f + booster * .04f + mesh * .06f;
        float quad = pick(p, 0, .88f, 1f, 1.2f, 1.2f, 1.3f, 1.8f);
        float plane = pick(p, 0, 7, 9, 11, 13, 15, 35);
        float seconds = pick(e, 0, 420, 660, 900, 720, 2400);
        // расход: ракета жжёт бензобак за 30 секунд
        seconds /= pick(p, 1, .8f, 1f, 1.3f, 1f, 1f, 24f);
        float lift = pick(w, 0, .35f, .42f, .27f, .35f);
        float drag = pick(w, 1, 1f, .75f, .8f, 1.1f) * pick(n, 1.1f, .8f, 1f, 1f, 1f);
        float agility = pick(w, 1, 1f, .7f, 1.35f, .9f);
        float response = pick(s, .32f, .23f, .18f, .11f);
        float crash = 14f + (n == 2 ? 6 : 0) + (w == 4 ? 4 : 0);
        int camera = switch (Parts.get(parts, Parts.CAMERA)) {
            case 2 -> 2; // HD
            case 3 -> 1; // night
            case 4 -> 3; // thermal
            default -> 0;
        };
        return new Specs(mass, quad, plane, seconds, lift, drag, agility, response, crash, camera);
    }

    /** values[0] для пустого слота, дальше по вариантам. */
    private static float pick(int index, float... values) {
        return values[index];
    }
}
