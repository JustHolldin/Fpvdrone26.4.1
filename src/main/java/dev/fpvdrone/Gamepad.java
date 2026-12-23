package dev.fpvdrone;

import java.nio.IntBuffer;
import org.lwjgl.sdl.SDLGamepad;
import org.lwjgl.sdl.SDLInit;
import org.lwjgl.sdl.SDLStdinc;

/** Первый найденный геймпад через SDL3 (он уже есть в самой игре). Раскладка Mode 2. */
final class Gamepad {
    private static final float DEADZONE = 0.12f;

    static float throttle, yaw, pitch, roll;   // 0..1 и -1..1
    private static long handle;
    private static boolean initialized, broken;
    private static long nextSearch;
    private static final boolean[] held = new boolean[32];

    static void update() {
        throttle = yaw = pitch = roll = 0;
        if (broken) return;
        try {
            if (!initialized) {
                initialized = SDLInit.SDL_InitSubSystem(SDLInit.SDL_INIT_GAMEPAD);
                if (!initialized) {
                    broken = true;
                    return;
                }
            }
            SDLGamepad.SDL_UpdateGamepads();
            if (handle != 0 && !SDLGamepad.SDL_GamepadConnected(handle)) {
                SDLGamepad.SDL_CloseGamepad(handle);
                handle = 0;
            }
            if (handle == 0) {
                search();
                return;
            }
            // стики пружинные: газ это правый курок или левый стик вверх, в центре 0
            float trigger = Math.max(0, axis(SDLGamepad.SDL_GAMEPAD_AXIS_RIGHT_TRIGGER));
            float stick = Math.max(0, -axis(SDLGamepad.SDL_GAMEPAD_AXIS_LEFTY));
            throttle = Math.max(trigger, stick);
            // знаки как у клавиш: плюс это влево и назад
            yaw = -axis(SDLGamepad.SDL_GAMEPAD_AXIS_LEFTX);
            roll = -axis(SDLGamepad.SDL_GAMEPAD_AXIS_RIGHTX);
            pitch = axis(SDLGamepad.SDL_GAMEPAD_AXIS_RIGHTY);
        } catch (Throwable e) {
            broken = true;
            System.err.println("[fpvdrone] геймпад недоступен: " + e);
        }
    }

    /** true один раз в момент нажатия. */
    static boolean pressed(int button) {
        boolean down = handle != 0 && !broken && SDLGamepad.SDL_GetGamepadButton(handle, button);
        boolean result = down && !held[button];
        held[button] = down;
        return result;
    }

    private static void search() {
        long now = System.nanoTime();
        if (now < nextSearch) return;
        nextSearch = now + 2_000_000_000L;
        IntBuffer ids = SDLGamepad.SDL_GetGamepads();
        if (ids == null) return;
        if (ids.remaining() > 0) handle = SDLGamepad.SDL_OpenGamepad(ids.get(ids.position()));
        SDLStdinc.SDL_free(ids);
    }

    private static float axis(int axis) {
        float v = Math.max(-1, SDLGamepad.SDL_GetGamepadAxis(handle, axis) / 32767f);
        if (Math.abs(v) < DEADZONE) return 0;
        return Math.copySign((Math.abs(v) - DEADZONE) / (1 - DEADZONE), v);
    }
}
