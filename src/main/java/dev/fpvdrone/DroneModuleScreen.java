package dev.fpvdrone;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.phys.Vec3;

final class DroneModuleScreen extends AbstractContainerScreen<DroneModuleMenu> {
    static Vec3 previewPosition;
    static int previewParts;
    static int previewStyle;
    static boolean previewActive;
    private static float previewRotation;
    private static final int PANEL = 0xFF1B1F22;
    private static final int PANEL_RAISED = 0xFF282D31;
    private static final int EDGE = 0xFF444B50;
    private static final int ORANGE = 0xFFE68A32;
    private static final int MUTED = 0xFF9BA3A8;

    DroneModuleScreen(DroneModuleMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, 270, 270);
        titleLabelX = 0;
        titleLabelY = 0;
        inventoryLabelY = 165;
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor g) {
        g.text(Minecraft.getInstance().font, playerInventoryTitle,
                leftPos + inventoryLabelX, topPos + inventoryLabelY, MUTED);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g) {
        updatePreview();
        g.fill(leftPos, topPos, leftPos + imageWidth, topPos + 8, 0xFF111416);
        g.fill(leftPos, topPos + 160, leftPos + imageWidth, topPos + imageHeight, 0xFF111416);
        // Dark industrial panel, thin separators, and restrained orange status accents.
        g.fill(leftPos + 8, topPos + 8, leftPos + 262, topPos + 29, PANEL);
        g.fill(leftPos + 8, topPos + 29, leftPos + 70, topPos + 160, PANEL);
        g.fill(leftPos + 200, topPos + 29, leftPos + 262, topPos + 160, PANEL);
        g.fill(leftPos + 70, topPos + 118, leftPos + 200, topPos + 160, PANEL);
        g.fill(leftPos + 70, topPos + 29, leftPos + 200, topPos + 118, 0x501B1F22);
        border(g, 8, 8, 254, 152, EDGE);
        g.fill(leftPos + 9, topPos + 9, leftPos + 261, topPos + 22, 0xFF111416);
        g.fill(leftPos + 9, topPos + 22, leftPos + 261, topPos + 23, ORANGE);
        g.fill(leftPos + 12, topPos + 28, leftPos + 258, topPos + 29, 0xFF343A3E);
        g.fill(leftPos + 12, topPos + 118, leftPos + 258, topPos + 119, 0xFF343A3E);
        for (int x = 16; x < 258; x += 12) {
            if (x < 70 || x > 198) g.fill(leftPos + x, topPos + 30, leftPos + x + 1, topPos + 158, 0x181A2023);
        }
        g.text(Minecraft.getInstance().font, Component.translatable("screen.fpvdrone.module.header"),
                leftPos + 14, topPos + 12, 0xFFE6E8E9);
        g.text(Minecraft.getInstance().font, "FPV / MOD BAY", leftPos + 194, topPos + 12, ORANGE);

        // Ring around the airframe socket and short circuit-like traces to the bays.
        border(g, 122, 66, 24, 24, ORANGE);
        g.fill(leftPos + 133, topPos + 62, leftPos + 135, topPos + 66, ORANGE);
        g.fill(leftPos + 133, topPos + 90, leftPos + 135, topPos + 95, ORANGE);
        g.fill(leftPos + 46, topPos + 55, leftPos + 47, topPos + 65, EDGE);
        g.fill(leftPos + 46, topPos + 94, leftPos + 47, topPos + 103, EDGE);
        g.fill(leftPos + 222, topPos + 55, leftPos + 223, topPos + 65, EDGE);
        g.fill(leftPos + 222, topPos + 94, leftPos + 223, topPos + 103, EDGE);

        for (Slot slot : menu.slots) {
            if (!slot.isActive()) continue;
            int x = leftPos + slot.x, y = topPos + slot.y;
            g.fill(x - 2, y - 2, x + 18, y + 18, EDGE);
            g.fill(x - 1, y - 1, x + 17, y + 17, PANEL_RAISED);
            g.fill(x, y, x + 16, y + 1, 0xFF626A70);
        }
        if (menu.isQuad()) {
            label(g, "screen.fpvdrone.module.quad_note", 30, 60, ORANGE);
        } else {
            label(g, "screen.fpvdrone.module.wing_left", 38, 59, MUTED);
            label(g, "screen.fpvdrone.module.wing_right", 214, 59, MUTED);
            label(g, "screen.fpvdrone.module.nose", 38, 93, MUTED);
        }
        label(g, "screen.fpvdrone.module.drone", 124, 57, MUTED);
        label(g, "screen.fpvdrone.module.engine", 38, 24, MUTED);
        label(g, "screen.fpvdrone.module.energy", 86, 24, MUTED);
        label(g, "screen.fpvdrone.module.stabilizer", 182, 24, MUTED);
        label(g, "screen.fpvdrone.module.bay", 230, 24, MUTED);
        label(g, "screen.fpvdrone.module.refuel", 230, 59, MUTED);
        label(g, "screen.fpvdrone.module.camera", 214, 93, MUTED);
        label(g, "screen.fpvdrone.module.computer", 38, 127, MUTED);
        label(g, "screen.fpvdrone.module.gps", 86, 127, MUTED);
        label(g, "screen.fpvdrone.module.radio", 134, 127, MUTED);
        label(g, "screen.fpvdrone.module.booster", 182, 127, MUTED);
        label(g, "screen.fpvdrone.module.mesh", 230, 127, MUTED);
        label(g, "screen.fpvdrone.module.result", 126, 93, ORANGE);
    }

    private void updatePreview() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) {
            previewActive = false;
            return;
        }
        previewActive = true;
        previewParts = menu.previewParts();
        previewStyle = menu.previewStyle();
        Vec3 look = mc.player.getLookAngle();
        previewPosition = mc.player.getEyePosition().add(look.scale(2.2)).add(0, 0.62, 0);
        previewRotation += 0.006f;
    }

    static float previewRotation() {
        return previewRotation;
    }

    @Override
    public void removed() {
        previewActive = false;
        previewPosition = null;
        super.removed();
    }

    private void label(GuiGraphicsExtractor g, String key, int x, int y, int color) {
        g.text(Minecraft.getInstance().font, Component.translatable(key), leftPos + x, topPos + y, color);
    }

    private void border(GuiGraphicsExtractor g, int x, int y, int width, int height, int color) {
        g.fill(leftPos + x, topPos + y, leftPos + x + width, topPos + y + 1, color);
        g.fill(leftPos + x, topPos + y + height - 1, leftPos + x + width, topPos + y + height, color);
        g.fill(leftPos + x, topPos + y, leftPos + x + 1, topPos + y + height, color);
        g.fill(leftPos + x + width - 1, topPos + y, leftPos + x + width, topPos + y + height, color);
    }
}
