package dev.fpvdrone;

import java.util.ArrayList;
import java.util.List;
import me.shedaniel.math.Point;
import me.shedaniel.math.Rectangle;
import me.shedaniel.rei.api.client.gui.Renderer;
import me.shedaniel.rei.api.client.gui.widgets.Slot;
import me.shedaniel.rei.api.client.gui.widgets.Widget;
import me.shedaniel.rei.api.client.gui.widgets.Widgets;
import me.shedaniel.rei.api.client.plugins.REIClientPlugin;
import me.shedaniel.rei.api.client.registry.category.CategoryRegistry;
import me.shedaniel.rei.api.client.registry.display.DisplayCategory;
import me.shedaniel.rei.api.client.registry.display.DisplayRegistry;
import me.shedaniel.rei.api.common.category.CategoryIdentifier;
import me.shedaniel.rei.api.common.display.basic.BasicDisplay;
import me.shedaniel.rei.api.common.display.DisplaySerializer;
import me.shedaniel.rei.api.common.entry.EntryIngredient;
import me.shedaniel.rei.api.common.entry.EntryStack;
import me.shedaniel.rei.api.common.util.EntryStacks;
import com.mojang.serialization.MapCodec;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** REI guide for the custom five-by-five drone-table hull recipes. */
public final class FpvDroneReiPlugin implements REIClientPlugin {
    private static final CategoryIdentifier<HullDisplay> HULL_CATEGORY =
            CategoryIdentifier.of("fpvdrone", "drone_table");
    private static final DisplaySerializer<HullDisplay> SERIALIZER = DisplaySerializer.of(
            MapCodec.unit(HullDisplay::empty),
            StreamCodec.unit(HullDisplay.empty()),
            false);

    @Override
    public void registerCategories(CategoryRegistry registry) {
        registry.add(new HullCategory());
        registry.addWorkstations(HULL_CATEGORY, EntryStacks.of(FpvDrone.table));
    }

    @Override
    public void registerDisplays(DisplayRegistry registry) {
        String[][] hulls = {
                {"I...I", ".I.I.", "..R..", ".I.I.", "I...I"},
                {"..I..", "..I..", "PPRPP", "..I..", ".PIP."},
                {"..I..", ".PIP.", "PPRPP", "PPIPP", "..G.."}
        };
        for (int kind = 0; kind < hulls.length; kind++) {
            List<EntryIngredient> inputs = new ArrayList<>(25);
            for (String row : hulls[kind]) {
                for (char cell : row.toCharArray()) {
                    Item item = switch (cell) {
                        case 'I' -> Items.IRON_INGOT;
                        case 'R' -> Items.REDSTONE_BLOCK;
                        case 'P' -> Items.PAPER;
                        case 'G' -> Items.GUNPOWDER;
                        default -> null;
                    };
                    inputs.add(item == null ? EntryIngredient.empty()
                            : EntryIngredient.of(EntryStacks.of(item)));
                }
            }
            registry.add(new HullDisplay(inputs, new ItemStack(FpvDrone.hull(kind))));
        }
    }

    private static final class HullDisplay extends BasicDisplay {
        private HullDisplay(List<EntryIngredient> inputs, ItemStack output) {
            super(inputs, output.isEmpty() ? List.of()
                    : List.of(EntryIngredient.of(EntryStacks.of(output))));
        }

        private static HullDisplay empty() {
            return new HullDisplay(List.of(), ItemStack.EMPTY);
        }

        @Override
        public CategoryIdentifier<?> getCategoryIdentifier() {
            return HULL_CATEGORY;
        }

        @Override
        public DisplaySerializer<?> getSerializer() {
            return SERIALIZER;
        }
    }

    private static final class HullCategory implements DisplayCategory<HullDisplay> {
        @Override
        public CategoryIdentifier<? extends HullDisplay> getCategoryIdentifier() {
            return HULL_CATEGORY;
        }

        @Override
        public Component getTitle() {
            return Component.translatable("block.fpvdrone.drone_table");
        }

        @Override
        public Renderer getIcon() {
            return EntryStacks.of(FpvDrone.table);
        }

        @Override
        public int getDisplayWidth(HullDisplay display) {
            return 136;
        }

        @Override
        public int getDisplayHeight() {
            return 110;
        }

        @Override
        public List<Widget> setupDisplay(HullDisplay display, Rectangle bounds) {
            List<Widget> widgets = new ArrayList<>();
            widgets.add(Widgets.createRecipeBase(bounds));
            for (int i = 0; i < 25; i++) {
                int x = bounds.x + 5 + (i % 5) * 18;
                int y = bounds.y + 8 + (i / 5) * 18;
                Slot slot = Widgets.createSlot(new Point(x, y));
                EntryIngredient ingredient = display.getInputEntries().get(i);
                if (!ingredient.isEmpty()) slot.entries(ingredient).markInput();
                else slot.disableBackground();
                widgets.add(slot);
            }
            Slot result = Widgets.createSlot(new Point(bounds.x + 105, bounds.y + 44));
            result.entries(display.getOutputEntries().getFirst()).markOutput();
            widgets.add(result);
            widgets.add(Widgets.createLabel(new Point(bounds.x + 102, bounds.y + 70),
                    Component.literal("5 x 5")));
            return widgets;
        }
    }
}
