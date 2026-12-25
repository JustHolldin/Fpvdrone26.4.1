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
        super(menu, inventory, title, 320, 292);
        titleLabelX = 0;
        titleLabelY = 0;
        inventoryLabelY = 192;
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
        g.fill(leftPos, topPos + 196, leftPos + imageWidth, topPos + imageHeight, 0xFF111416);
        // A wide, balanced workbench: component rails flank a clear 3D preview bay.
        g.fill(leftPos + 8, topPos + 8, leftPos + 312, topPos + 30, PANEL);
        g.fill(leftPos + 8, topPos + 30, leftPos + 68, topPos + 196, PANEL);
        g.fill(leftPos + 252, topPos + 30, leftPos + 312, topPos + 196, PANEL);
        g.fill(leftPos + 68, topPos + 155, leftPos + 252, topPos + 196, PANEL);
        g.fill(leftPos + 68, topPos + 30, leftPos + 252, topPos + 155, 0x501B1F22);
        border(g, 8, 8, 304, 188, EDGE);
        g.fill(leftPos + 9, topPos + 9, leftPos + 311, topPos + 22, 0xFF111416);
        g.fill(leftPos + 9, topPos + 22, leftPos + 311, topPos + 23, ORANGE);
        g.fill(leftPos + 12, topPos + 29, leftPos + 308, topPos + 30, 0xFF343A3E);
        g.fill(leftPos + 12, topPos + 155, leftPos + 308, topPos + 156, 0xFF343A3E);
        for (int x = 16; x < 308; x += 12) {
            if (x < 68 || x > 248) g.fill(leftPos + x, topPos + 31, leftPos + x + 1, topPos + 194, 0x181A2023);
        }
        g.text(Minecraft.getInstance().font, Component.translatable("screen.fpvdrone.module.header"),
                leftPos + 14, topPos + 12, 0xFFE6E8E9);
        g.text(Minecraft.getInstance().font, "FPV / MOD BAY", leftPos + 244, topPos + 12, ORANGE);

        // Preview frame and matching rail accents.
        border(g, 144, 72, 32, 32, ORANGE);
        g.fill(leftPos + 67, topPos + 43, leftPos + 68, topPos + 145, EDGE);
        g.fill(leftPos + 252, topPos + 43, leftPos + 253, topPos + 145, EDGE);

        for (Slot slot : menu.slots) {
            if (!slot.isActive()) continue;
            int x = leftPos + slot.x, y = topPos + slot.y;
            g.fill(x - 2, y - 2, x + 18, y + 18, EDGE);
            g.fill(x - 1, y - 1, x + 17, y + 17, PANEL_RAISED);
            g.fill(x, y, x + 16, y + 1, 0xFF626A70);
        }
        if (menu.isQuad()) {
            label(g, "screen.fpvdrone.module.quad_note", 76, 110, ORANGE);
        } else {
            label(g, "screen.fpvdrone.module.wing_left", 32, 68, MUTED);
            label(g, "screen.fpvdrone.module.wing_right", 276, 68, MUTED);
            label(g, "screen.fpvdrone.module.nose", 32, 110, MUTED);
        }
        label(g, "screen.fpvdrone.module.drone", 160, 64, MUTED);
        label(g, "screen.fpvdrone.module.engine", 32, 27, MUTED);
        label(g, "screen.fpvdrone.module.energy", 84, 27, MUTED);
        label(g, "screen.fpvdrone.module.stabilizer", 228, 27, MUTED);
        label(g, "screen.fpvdrone.module.bay", 276, 27, MUTED);
        label(g, "screen.fpvdrone.module.refuel", 276, 152, MUTED);
        label(g, "screen.fpvdrone.module.camera", 276, 110, MUTED);
        label(g, "screen.fpvdrone.module.computer", 32, 152, MUTED);
        label(g, "screen.fpvdrone.module.gps", 84, 152, MUTED);
        label(g, "screen.fpvdrone.module.radio", 136, 152, MUTED);
        label(g, "screen.fpvdrone.module.booster", 188, 152, MUTED);
        label(g, "screen.fpvdrone.module.mesh", 240, 152, MUTED);
        label(g, "screen.fpvdrone.module.result", 160, 146, ORANGE);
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
        var font = Minecraft.getInstance().font;
        Component text = Component.translatable(key);
        g.text(font, text, leftPos + x - font.width(text) / 2, topPos + y, color);
    }

    private void border(GuiGraphicsExtractor g, int x, int y, int width, int height, int color) {
        g.fill(leftPos + x, topPos + y, leftPos + x + width, topPos + y + 1, color);
        g.fill(leftPos + x, topPos + y + height - 1, leftPos + x + width, topPos + y + height, color);
        g.fill(leftPos + x, topPos + y, leftPos + x + 1, topPos + y + height, color);
        g.fill(leftPos + x + width - 1, topPos + y, leftPos + x + width, topPos + y + height, color);
    }
}
