package dev.fpvdrone;

/** Модули дрона. В одном int по 3 бита на слот: 0 пусто, 1.. вариант. */
final class Parts {
    static final int POWER = 0, ENERGY = 1, WINGS = 2, STAB = 3, NOSE = 4, BAY = 5, CAMERA = 6, SLOTS = 7;

    static final String[][] IDS = {
            {"motor_small", "motor_standard", "motor_improved", "engine_petrol", "engine_radio", "engine_rocket"},
            {"battery_basic", "battery_improved", "battery_experimental", "tank_petrol", "tank_radio"},
            {"wings_standard", "wings_glider", "wings_compact", "wings_reinforced"},
            {"stabilizer_small", "stabilizer_standard", "stabilizer_improved"},
            {"nose_aero", "nose_reinforced", "nose_light", "nose_decor"},
            {"bay_small", "bay_standard", "bay_reinforced"},
            {"camera_basic", "camera_hd"}};

    static final int PETROL = 4, RADIO = 5, ROCKET = 6;           // значения слота POWER
    static final int TANK_PETROL = 4, TANK_RADIO = 5;             // значения слота ENERGY

    static int get(int parts, int slot) {
        return Math.min((parts >>> (slot * 3)) & 7, IDS[slot].length);
    }

    static int set(int parts, int slot, int value) {
        return parts & ~(7 << (slot * 3)) | value << (slot * 3);
    }

    /** Полный набор для творческого режима и предпросмотра. */
    static int standard() {
        int[] values = {2, 1, 1, 2, 1, 2, 2};
        int parts = 0;
        for (int i = 0; i < SLOTS; i++) parts = set(parts, i, values[i]);
        return parts;
    }

    /** null, если можно лететь; иначе чего не хватает. */
    static String problem(int kind, int parts) {
        int power = get(parts, POWER), energy = get(parts, ENERGY);
        if (power == 0) return "нет двигателя или мотора";
        if (energy == 0) return "нет аккумулятора или бака";
        if (power < PETROL && energy >= TANK_PETROL) return "электромотору нужен аккумулятор";
        if ((power == PETROL || power == ROCKET) && energy != TANK_PETROL) return "двигателю нужен бензобак";
        if (power == RADIO && energy != TANK_RADIO) return "нужен радиоактивный бак";
        if (kind != DroneStyle.QUAD && get(parts, WINGS) == 0) return "нет крыльев";
        if (get(parts, CAMERA) == 0) return "нет камеры";
        return null;
    }
}
