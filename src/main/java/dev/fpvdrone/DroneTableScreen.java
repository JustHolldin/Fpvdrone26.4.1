package dev.fpvdrone;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;

final class DroneTableScreen extends AbstractContainerScreen<DroneTableMenu> {
    DroneTableScreen(DroneTableMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, 176, 204);
        inventoryLabelY = 111;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        super.extractBackground(g, mouseX, mouseY, delta);
        g.fill(leftPos, topPos, leftPos + imageWidth, topPos + imageHeight, 0xFFC6C6C6);
        for (Slot slot : menu.slots) {
            int x = leftPos + slot.x, y = topPos + slot.y;
            g.fill(x - 1, y - 1, x + 17, y + 17, 0xFF555555);
            g.fill(x, y, x + 16, y + 16, 0xFF8B8B8B);
        }
        g.fill(leftPos + 120, topPos + 61, leftPos + 134, topPos + 63, 0xFF555555);
    }
}
