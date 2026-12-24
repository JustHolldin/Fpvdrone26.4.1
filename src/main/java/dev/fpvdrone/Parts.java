package dev.fpvdrone;

/** Модули дрона упакованы в int; 0 означает пустой слот, 1..N — вариант. */
final class Parts {
    static final int POWER = 0, ENERGY = 1, WINGS = 2, STAB = 3, NOSE = 4, BAY = 5, CAMERA = 6,
            COMPUTER = 7, GPS = 8, RADIO_MODULE = 9, BOOSTER = 10, MESH = 11, SLOTS = 12;

    // Keep the original seven slots at three bits each for backward-compatible drone items.
    private static final int[] WIDTHS = {3, 3, 3, 3, 3, 3, 3, 2, 2, 2, 2, 1};
    private static final int[] SHIFTS = new int[SLOTS];
    static {
        for (int i = 1; i < SLOTS; i++) SHIFTS[i] = SHIFTS[i - 1] + WIDTHS[i - 1];
    }

    static final String[][] IDS = {
            {"motor_small", "motor_standard", "motor_improved", "engine_petrol", "engine_radio", "engine_rocket"},
            {"battery_basic", "battery_improved", "battery_experimental", "tank_petrol", "tank_radio"},
            {"wings_standard", "wings_glider", "wings_compact", "wings_reinforced"},
            {"stabilizer_small", "stabilizer_standard", "stabilizer_improved"},
            {"nose_aero", "nose_reinforced", "nose_light", "nose_decor"},
            {"bay_small", "bay_standard", "bay_reinforced"},
            {"camera_basic", "camera_hd", "camera_night", "camera_thermal"},
            {"mini_computer"},
            {"gps_basic", "gps_improved", "gps_experimental"},
            {"radio_basic", "radio_improved", "radio_professional"},
            {"signal_booster_small", "signal_booster_medium", "signal_booster_large"},
            {"mesh_repeater"}};

    static final int PETROL = 4, RADIO = 5, ROCKET = 6;           // значения слота POWER
    static final int TANK_PETROL = 4, TANK_RADIO = 5;             // значения слота ENERGY

    static int get(int parts, int slot) {
        return Math.min((parts >>> SHIFTS[slot]) & ((1 << WIDTHS[slot]) - 1), IDS[slot].length);
    }

    static int set(int parts, int slot, int value) {
        int mask = ((1 << WIDTHS[slot]) - 1) << SHIFTS[slot];
        return parts & ~mask | value << SHIFTS[slot];
    }

    /** Полный набор для творческого режима и предпросмотра. */
    static int standard() {
        int[] values = {2, 1, 1, 2, 1, 2, 2, 0, 0, 0, 0, 0};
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

    static float radioRangeMultiplier(int parts) {
        float radio = switch (get(parts, RADIO_MODULE)) {
            case 1 -> 1.15f;
            case 2 -> 1.35f;
            case 3 -> 1.6f;
            default -> 1f;
        };
        float booster = switch (get(parts, BOOSTER)) {
            case 1 -> 1.2f;
            case 2 -> 1.5f;
            case 3 -> 2f;
            default -> 1f;
        };
        return radio * booster * (get(parts, MESH) == 1 ? 1.75f : 1f);
    }

    static float accessoryDrain(int parts) {
        return (get(parts, COMPUTER) == 0 ? 0f : 0.012f)
                + get(parts, GPS) * 0.006f
                + get(parts, RADIO_MODULE) * 0.008f
                + get(parts, BOOSTER) * 0.012f
                + (get(parts, MESH) == 0 ? 0f : 0.025f);
    }
}
