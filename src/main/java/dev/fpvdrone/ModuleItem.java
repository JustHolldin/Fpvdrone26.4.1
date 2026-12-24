package dev.fpvdrone;

import net.minecraft.world.item.Item;

final class ModuleItem extends Item {
    final int slot, value;

    ModuleItem(int slot, int value, Properties properties) {
        super(properties);
        this.slot = slot;
        this.value = value;
    }
}
