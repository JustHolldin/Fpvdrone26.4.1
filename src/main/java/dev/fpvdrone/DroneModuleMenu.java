package dev.fpvdrone;

import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Separate, fixed-socket workbench opened directly from a drone item. */
final class DroneModuleMenu extends AbstractContainerMenu {
    static final int INPUTS = 15;
    static final int RESULT = INPUTS;
    private static final int[] PART_FOR_SOCKET = {
            -1, Parts.POWER, Parts.ENERGY, Parts.WINGS, Parts.WINGS, Parts.STAB, Parts.NOSE,
            Parts.BAY, Parts.CAMERA, Parts.COMPUTER, Parts.GPS, Parts.RADIO_MODULE, Parts.BOOSTER, Parts.MESH, -1
    };
    private static final int[][] POSITIONS = {
            {126, 70}, {38, 36}, {86, 36}, {38, 70}, {214, 70}, {182, 36}, {38, 104},
            {230, 36}, {214, 104}, {38, 138}, {86, 138}, {134, 138}, {182, 138}, {230, 138}, {230, 70}
    };

    private final SimpleContainer result = new SimpleContainer(1);
    private final SimpleContainer grid = new SimpleContainer(25) {
        @Override
        public void setChanged() {
            super.setChanged();
            DroneModuleMenu.this.refresh();
        }
    };

    DroneModuleMenu(int id, Inventory inventory) {
        this(id, inventory, ItemStack.EMPTY);
    }

    DroneModuleMenu(int id, Inventory inventory, ItemStack initialDrone) {
        super(FpvDrone.moduleMenu, id);
        if (!initialDrone.isEmpty()) {
            ItemStack base = initialDrone.copyWithCount(1);
            int installed = DroneItem.parts(base);
            DroneItem.write(base, 0, DroneItem.tnt(base), DroneItem.charge(base));
            grid.setItem(0, base);
            int[] sockets = {1, 2, 5, 6, 7, 8, 9, 10, 11, 12, 13};
            int[] partSlots = {Parts.POWER, Parts.ENERGY, Parts.STAB, Parts.NOSE, Parts.BAY,
                    Parts.CAMERA, Parts.COMPUTER, Parts.GPS, Parts.RADIO_MODULE, Parts.BOOSTER, Parts.MESH};
            for (int i = 0; i < sockets.length; i++) {
                int value = Parts.get(installed, partSlots[i]);
                if (value > 0) grid.setItem(sockets[i], new ItemStack(FpvDrone.module(partSlots[i], value)));
            }
            int wing = Parts.get(installed, Parts.WINGS);
            if (wing > 0 && !isQuad()) {
                grid.setItem(3, new ItemStack(FpvDrone.module(Parts.WINGS, wing)));
                grid.setItem(4, new ItemStack(FpvDrone.module(Parts.WINGS, wing)));
            }
        }
        for (int socket = 0; socket < INPUTS; socket++) {
            int index = socket;
            addSlot(new Slot(grid, index, POSITIONS[index][0], POSITIONS[index][1], Slot.Section.INPUT) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    if (index == 0) return stack.getItem() instanceof DroneItem;
                    if (index == 14) return stack.is(Items.REDSTONE_BLOCK)
                            || stack.is(FpvDrone.fuelCanister) || stack.is(FpvDrone.radioCell);
                    return stack.getItem() instanceof ModuleItem module
                            && module.slot == PART_FOR_SOCKET[index]
                            && (module.slot != Parts.WINGS && module.slot != Parts.NOSE || !isQuad());
                }

                @Override
                public int getMaxStackSize() {
                    return 1;
                }

                @Override
                public boolean isActive() {
                    return (index != 3 && index != 4 && index != 6) || !isQuad();
                }
            });
        }
        addSlot(new Slot(result, 0, 126, 104, Slot.Section.RESULT) {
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
        addStandardInventorySlots(inventory, 8, 180);
    }

    boolean isQuad() {
        ItemStack drone = grid.getItem(0);
        return !drone.isEmpty() && drone.getItem() instanceof DroneItem item && item.kind == DroneStyle.QUAD;
    }

    int previewParts() {
        int parts = 0;
        int[] sockets = {1, 2, 5, 6, 7, 8, 9, 10, 11, 12, 13};
        int[] partSlots = {Parts.POWER, Parts.ENERGY, Parts.STAB, Parts.NOSE, Parts.BAY,
                Parts.CAMERA, Parts.COMPUTER, Parts.GPS, Parts.RADIO_MODULE, Parts.BOOSTER, Parts.MESH};
        for (int i = 0; i < sockets.length; i++) {
            ItemStack stack = grid.getItem(sockets[i]);
            if (stack.getItem() instanceof ModuleItem module) {
                parts = Parts.set(parts, partSlots[i], module.value);
            }
        }
        ItemStack wing = grid.getItem(3);
        if (wing.getItem() instanceof ModuleItem module && !grid.getItem(4).isEmpty()) {
            parts = Parts.set(parts, Parts.WINGS, module.value);
        }
        return parts;
    }

    int previewStyle() {
        ItemStack drone = grid.getItem(0);
        int kind = drone.getItem() instanceof DroneItem item ? item.kind : DroneStyle.PLANE;
        return (DroneStyle.current & 0x1FFFFFFF) | (kind << 29);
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
            return ItemStack.EMPTY;
        }
        boolean moved = index < RESULT
                ? moveItemStackTo(stack, RESULT + 1, slots.size(), false)
                : moveItemStackTo(stack, 0, INPUTS, false);
        if (!moved) return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        return original;
    }

    @Override
    public boolean stillValid(Player player) {
        return true;
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        if (!player.level().isClientSide()) {
            Assembly pending = Assembly.of(grid);
            if (!pending.result().isEmpty()) {
                for (int i = 0; i < grid.getContainerSize(); i++) grid.removeItemNoUpdate(i);
                if (!player.getInventory().add(pending.result())) {
                    player.spawnAtLocation((net.minecraft.server.level.ServerLevel) player.level(), pending.result());
                }
                for (ItemStack old : pending.removed()) {
                    if (!player.getInventory().add(old)) {
                        player.spawnAtLocation((net.minecraft.server.level.ServerLevel) player.level(), old);
                    }
                }
            } else {
                clearContainer(player, grid);
            }
        }
    }
}
