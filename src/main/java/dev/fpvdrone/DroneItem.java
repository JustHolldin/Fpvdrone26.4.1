package dev.fpvdrone;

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
import net.minecraft.world.level.Level;

/** Дрон как предмет. ПКМ с ТНТ в левой руке подвешивает заряд. */
public final class DroneItem extends Item {
    static final int MAX_TNT = 32;
    final int kind;

    DroneItem(int kind, Properties properties) {
        super(properties);
        this.kind = kind;
    }

    static int tnt(ItemStack stack) {
        CustomData data = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
        return Math.max(0, Math.min(MAX_TNT, data.copyTag().getIntOr("tnt", 0)));
    }

    static void setTnt(ItemStack stack, int count) {
        CompoundTag tag = new CompoundTag();
        tag.putInt("tnt", count);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        stack.set(DataComponents.LORE, new ItemLore(List.of(Component.literal("ТНТ: " + count + "/" + MAX_TNT))));
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        ItemStack drone = player.getItemInHand(hand);
        ItemStack other = player.getOffhandItem();
        int current = tnt(drone);

        if (other.is(Items.TNT) && current < MAX_TNT) {
            if (!level.isClientSide()) {
                // с Shift подвешиваем всё, что влезет
                int add = player.isShiftKeyDown() ? Math.min(other.getCount(), MAX_TNT - current) : 1;
                setTnt(drone, current + add);
                if (!player.getAbilities().instabuild) other.shrink(add);
            }
            return InteractionResult.SUCCESS;
        }
        if (other.isEmpty() && player.isShiftKeyDown() && current > 0) {
            if (!level.isClientSide()) {
                setTnt(drone, 0);
                if (!player.getAbilities().instabuild) {
                    player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.TNT, current));
                }
            }
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.PASS;
    }
}
