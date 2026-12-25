package dev.fpvdrone;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Что получится из сетки 5x5: пустой корпус, установка модулей или заправка. */
record Assembly(ItemStack result, List<ItemStack> removed) {
    static final Assembly NOTHING = new Assembly(ItemStack.EMPTY, List.of());

    private static final String[][] HULLS = {
            {"I...I", ".I.I.", "..R..", ".I.I.", "I...I"},
            {"..I..", "..I..", "PPRPP", "..I..", ".PIP."},
            {"..I..", ".PIP.", "PPRPP", "PPIPP", "..G.."}};

    static Assembly of(Container grid) {
        ItemStack drone = ItemStack.EMPTY;
        List<ItemStack> others = new ArrayList<>();
        for (int i = 0; i < 25; i++) {
            ItemStack stack = grid.getItem(i);
            if (stack.isEmpty()) continue;
            if (stack.getItem() instanceof DroneItem) {
                if (!drone.isEmpty()) return NOTHING;
                drone = stack;
            } else {
                others.add(stack);
            }
        }
        if (drone.isEmpty()) return hull(grid);
        if (others.isEmpty()) return NOTHING;

        int kind = ((DroneItem) drone.getItem()).kind;
        int parts = DroneItem.parts(drone);
        float charge = DroneItem.charge(drone);
        List<ItemStack> removed = new ArrayList<>();
        boolean[] used = new boolean[Parts.SLOTS];
        int wingCount = 0, wingValue = 0;
        for (ItemStack stack : others) {
            Item item = stack.getItem();
            if (item instanceof ModuleItem module) {
                if (module.slot == Parts.WINGS) {
                    if (kind == DroneStyle.QUAD || wingCount == 2
                            || wingCount > 0 && wingValue != module.value) return NOTHING;
                    wingValue = module.value;
                    wingCount++;
                    if (wingCount == 2) {
                        int old = Parts.get(parts, Parts.WINGS);
                        if (old != 0) {
                            removed.add(new ItemStack(FpvDrone.module(Parts.WINGS, old)));
                            removed.add(new ItemStack(FpvDrone.module(Parts.WINGS, old)));
                        }
                        parts = Parts.set(parts, Parts.WINGS, wingValue);
                    }
                    continue;
                }
                if (used[module.slot] || kind == DroneStyle.QUAD && module.slot == Parts.NOSE) return NOTHING;
                used[module.slot] = true;
                int old = Parts.get(parts, module.slot);
                if (old != 0) removed.add(new ItemStack(FpvDrone.module(module.slot, old)));
                parts = Parts.set(parts, module.slot, module.value);
                if (module.slot == Parts.ENERGY) charge = 0; // новый аккумулятор или бак пуст
                continue;
            }
            int energy = Parts.get(parts, Parts.ENERGY);
            boolean fits = item == Items.REDSTONE_BLOCK && energy >= 1 && energy <= 3
                    || item == FpvDrone.fuelCanister && energy == Parts.TANK_PETROL
                    || item == FpvDrone.radioCell && energy == Parts.TANK_RADIO;
            if (!fits || charge >= 1) return NOTHING;
            charge = 1;
        }
        if (wingCount == 1) return NOTHING;
        ItemStack result = drone.copyWithCount(1);
        if (DroneItem.tnt(result) > DroneItem.capacity(parts)) return NOTHING; // ТНТ не должен пропадать
        DroneItem.write(result, parts, DroneItem.tnt(result), charge);
        return new Assembly(result, removed);
    }

    private static Assembly hull(Container grid) {
        for (int kind = 0; kind < HULLS.length; kind++) {
            boolean match = true;
            for (int i = 0; i < 25 && match; i++) {
                ItemStack stack = grid.getItem(i);
                char c = HULLS[kind][i / 5].charAt(i % 5);
                match = c == '.' ? stack.isEmpty() : stack.is(switch (c) {
                    case 'I' -> Items.IRON_INGOT;
                    case 'R' -> Items.REDSTONE_BLOCK;
                    case 'P' -> Items.PAPER;
                    default -> Items.GUNPOWDER;
                });
            }
            if (match) {
                ItemStack result = new ItemStack(FpvDrone.hull(kind));
                DroneItem.write(result, 0, 0, 0);
                return new Assembly(result, List.of());
            }
        }
        return NOTHING;
    }
}
