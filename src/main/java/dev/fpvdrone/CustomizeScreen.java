package dev.fpvdrone;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;

/** Кнопки слева, живой дрон по центру экрана (рисуется в мире перед игроком). */
final class CustomizeScreen extends Screen {
    static Vec3 preview;
    private final int previousBlur;

    CustomizeScreen(Minecraft mc) {
        super(Component.literal("Настройка дрона"));
        preview = mc.player.getEyePosition().add(mc.player.getLookAngle().scale(1.2));
        previousBlur = mc.options.menuBackgroundBlurriness().get();
        mc.options.menuBackgroundBlurriness().set(0); // иначе дрон будет размыт
    }

    @Override
    protected void init() {
        int y = Math.max(4, height / 2 - 104);
        for (int i = 0; i < DroneStyle.TITLES.length; i++) {
            int part = i;
            addRenderableWidget(Button.builder(label(part), button -> {
                DroneStyle.next(part);
                button.setMessage(label(part));
            }).bounds(8, y + i * 23, 150, 20).build());
        }
        addRenderableWidget(Button.builder(crashLabel(), button -> {
            DroneStyle.toggleCrashes();
            button.setMessage(crashLabel());
        }).bounds(8, y + DroneStyle.TITLES.length * 23, 150, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Готово"), button -> onClose())
                .bounds(8, y + (DroneStyle.TITLES.length + 1) * 23 + 4, 150, 20).build());
    }

    private static Component crashLabel() {
        return Component.literal("Разбивание: " + (DroneStyle.crashes() ? "вкл" : "выкл"));
    }

    private static Component label(int part) {
        return Component.literal(DroneStyle.TITLES[part] + ": "
                + DroneStyle.names(part)[DroneStyle.get(DroneStyle.current, part)]);
    }

    @Override
    public void removed() {
        preview = null;
        Minecraft.getInstance().options.menuBackgroundBlurriness().set(previousBlur);
        DroneStyle.save();
    }
}
