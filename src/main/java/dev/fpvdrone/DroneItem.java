package dev.fpvdrone;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.level.Level;

/** Дрон как предмет. ПКМ с ТНТ в левой руке подвешивает заряд. */
public final class DroneItem extends Item {
    static final int MAX_TNT = 32;
    final int kind;

    DroneItem(int kind, Properties properties) {
        super(properties);
        this.kind = kind;
    }

    private static CompoundTag tag(ItemStack stack) {
        return stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
    }

    static int parts(ItemStack stack) {
        return tag(stack).getIntOr("parts", 0);
    }

    static float charge(ItemStack stack) {
        return Math.max(0, Math.min(1, tag(stack).getIntOr("charge", 0) / 1000f));
    }

    static int tnt(ItemStack stack) {
        return Math.max(0, Math.min(MAX_TNT, tag(stack).getIntOr("tnt", 0)));
    }

    static int capacity(int parts) {
        return new int[]{0, 8, 20, MAX_TNT}[Parts.get(parts, Parts.BAY)];
    }

    static void write(ItemStack stack, int parts, int tnt, float charge) {
        CompoundTag tag = new CompoundTag();
        tag.putInt("parts", parts);
        tag.putInt("tnt", tnt);
        tag.putInt("charge", Math.round(charge * 1000));
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));

        List<Component> lines = new ArrayList<>();
        for (int slot = 0; slot < Parts.SLOTS; slot++) {
            int value = Parts.get(parts, slot);
            if (value != 0) {
                lines.add(Component.translatable("item.fpvdrone." + Parts.IDS[slot][value - 1]));
            }
        }
        if (lines.isEmpty()) lines.add(Component.literal("Пустой корпус"));
        lines.add(Component.literal("Заряд: " + Math.round(charge * 100) + "%  ТНТ: " + tnt + "/" + capacity(parts)));
        stack.set(DataComponents.LORE, new ItemLore(lines));
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        ItemStack drone = player.getItemInHand(hand);
        ItemStack other = player.getOffhandItem();
        int current = tnt(drone);

        int limit = capacity(parts(drone));
        if (other.is(Items.TNT) && current < limit) {
            if (!level.isClientSide()) {
                // с Shift подвешиваем всё, что влезет
                int add = player.isShiftKeyDown() ? Math.min(other.getCount(), limit - current) : 1;
                write(drone, parts(drone), current + add, charge(drone));
                if (!player.getAbilities().instabuild) other.shrink(add);
            }
            return InteractionResult.SUCCESS;
        }
        if (other.isEmpty() && player.isShiftKeyDown() && current > 0) {
            if (!level.isClientSide()) {
                write(drone, parts(drone), 0, charge(drone));
                if (!player.getAbilities().instabuild) {
                    player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.TNT, current));
                }
            }
            return InteractionResult.SUCCESS;
        }
        if (player.isShiftKeyDown() && current == 0) {
            if (!level.isClientSide()) {
                ItemStack initialDrone = drone.copyWithCount(1);
                var opened = player.openMenu(new SimpleMenuProvider(
                        (id, inventory, p) -> new DroneTableMenu(
                                id, inventory, ContainerLevelAccess.NULL, initialDrone, true),
                        Component.literal("Модули дрона")));
                if (opened.isPresent()) drone.shrink(1);
            }
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.PASS;
    }
}
