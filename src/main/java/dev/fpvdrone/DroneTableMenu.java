package dev.fpvdrone;

import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** Слоты 0..24 сетка, 25 результат, дальше инвентарь игрока. */
final class DroneTableMenu extends AbstractContainerMenu {
    private static final int RESULT = 25;
    private final ContainerLevelAccess access;
    private final SimpleContainer result = new SimpleContainer(1);
    private final SimpleContainer grid = new SimpleContainer(25) {
        @Override
        public void setChanged() {
            super.setChanged();
            DroneTableMenu.this.refresh();
        }
    };
    private final boolean returnGridDirectly;

    DroneTableMenu(int id, Inventory inventory) {
        this(id, inventory, ContainerLevelAccess.NULL, ItemStack.EMPTY, false);
    }

    DroneTableMenu(int id, Inventory inventory, ContainerLevelAccess access) {
        this(id, inventory, access, ItemStack.EMPTY, false);
    }

    DroneTableMenu(int id, Inventory inventory, ContainerLevelAccess access,
                   ItemStack initialDrone, boolean returnGridDirectly) {
        super(FpvDrone.tableMenu, id);
        this.access = access;
        this.returnGridDirectly = returnGridDirectly;
        if (!initialDrone.isEmpty()) grid.setItem(0, initialDrone.copyWithCount(1));
        for (int i = 0; i < 25; i++) addSlot(new Slot(grid, i, 26 + i % 5 * 18, 18 + i / 5 * 18, Slot.Section.INPUT));
        addSlot(new Slot(result, 0, 140, 54, Slot.Section.RESULT) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return false;
            }

            @Override
            public void onTake(Player player, ItemStack taken) {
                consume(player);
                super.onTake(player, taken);
            }
        });
        addStandardInventorySlots(inventory, 8, 122);
    }

    private void refresh() {
        result.setItem(0, Assembly.of(grid).result());
    }

    private void consume(Player player) {
        Assembly assembly = Assembly.of(grid);
        for (int i = 0; i < 25; i++) {
            if (!grid.getItem(i).isEmpty()) grid.removeItem(i, 1);
        }
        for (ItemStack old : assembly.removed()) {
            if (!player.getInventory().add(old) && player.level() instanceof net.minecraft.server.level.ServerLevel level) {
                player.spawnAtLocation(level, old);
            }
        }
        refresh();
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();
        if (index == RESULT) {
            if (!moveItemStackTo(stack, RESULT + 1, slots.size(), true)) return ItemStack.EMPTY;
            slot.onTake(player, original);
            return ItemStack.EMPTY; // по одному за раз
        }
        boolean moved = index < RESULT ? moveItemStackTo(stack, RESULT + 1, slots.size(), false)
                : moveItemStackTo(stack, 0, RESULT, false);
        if (!moved) return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        return original;
    }

    @Override
    public boolean stillValid(Player player) {
        return stillValid(access, player, FpvDrone.table);
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        if (returnGridDirectly) clearContainer(player, grid);
        else access.execute((level, pos) -> clearContainer(player, grid));
    }
}
