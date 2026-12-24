package dev.fpvdrone;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import net.fabricmc.loader.api.FabricLoader;

/** Внешний вид: 7 настроек по 4 бита в одном int (так же уходит по сети). */
public final class DroneStyle {
    static final String[] COLOR_NAMES = {"Чёрный", "Белый", "Красный", "Оранжевый", "Жёлтый",
            "Зелёный", "Голубой", "Синий", "Розовый", "Фиолетовый"};
    static final int[] COLORS = {0x2B2B2F, 0xEEEEEE, 0xE03030, 0xF08020, 0xE0C020,
            0x40B040, 0x30B0E0, 0x3050D0, 0xF060A0, 0x8040C0};
    static final String[] PROPS = {"2 лопасти", "3 лопасти", "4 лопасти", "С защитой"};
    static final String[] CAMERAS = {"Микро", "Стандарт", "Экшн"};
    static final String[] BATTERIES = {"4S", "6S большая", "Две банки"};

    static final int FRAME = 0, FRONT = 1, REAR = 2, PROP = 3, CAMERA = 4, BATTERY = 5, BATTERY_COLOR = 6;
    static final String[] TITLES = {"Рама", "Передние пропы", "Задние пропы", "Пропеллеры",
            "Камера", "Батарея", "Цвет батареи"};

    static int current = pack(0, 2, 6, 0, 1, 0, 4);

    private static int pack(int... values) {
        int result = 0;
        for (int i = 0; i < values.length; i++) result |= values[i] << (i * 4);
        return result;
    }

    static String[] names(int part) {
        return switch (part) {
            case PROP -> PROPS;
            case CAMERA -> CAMERAS;
            case BATTERY -> BATTERIES;
            default -> COLOR_NAMES;
        };
    }

    static int get(int style, int part) {
        return Math.floorMod((style >>> (part * 4)) & 15, names(part).length);
    }

    static int color(int style, int part) {
        return COLORS[get(style, part)];
    }

    static void next(int part) {
        int value = (get(current, part) + 1) % names(part).length;
        current = current & ~(15 << (part * 4)) | value << (part * 4);
    }

    // старший свободный бит: дрон не разбивается (столкновения остаются)
    private static final int NO_CRASH = 1 << 28;

    static boolean crashes() {
        return (current & NO_CRASH) == 0;
    }

    static void toggleCrashes() {
        current ^= NO_CRASH;
    }

    static final int QUAD = 0, PLANE = 1, ROCKET = 2;
    static final String[] TYPES = {"FPV квадрик", "Планер моторный", "Планер ракетный"};

    static int type(int style) {
        return ((style >>> 29) & 3) % TYPES.length;
    }

    static void nextType() {
        int value = (type(current) + 1) % TYPES.length;
        current = current & ~(3 << 29) | value << 29;
    }

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("fpvdrone.txt");
    }

    static void load() {
        try {
            if (Files.exists(file())) current = Integer.parseInt(Files.readString(file()).trim());
        } catch (IOException | NumberFormatException e) {
            System.err.println("[fpvdrone] не удалось прочитать настройки: " + e);
        }
    }

    static void save() {
        try {
            Files.writeString(file(), Integer.toString(current));
        } catch (IOException e) {
            System.err.println("[fpvdrone] не удалось сохранить настройки: " + e);
        }
    }
}
