package dev.fpvdrone;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.entity.item.ItemEntity;

/** Общая часть: предметы, запуск, взрыв и пересылка положения дрона. */
public final class FpvDrone implements ModInitializer {
    private static final String[] NAMES = {"fpv_drone", "motor_plane", "rocket_plane"};
    private static final DroneItem[] ITEMS = new DroneItem[NAMES.length];
    private static final ModuleItem[][] MODULES = new ModuleItem[Parts.SLOTS][];
    static Item fuelCanister, radioCell;
    static Block table;
    static MenuType<DroneTableMenu> tableMenu;
    static MenuType<DroneModuleMenu> moduleMenu;

    static Item hull(int kind) {
        return ITEMS[kind];
    }

    static Item module(int slot, int value) {
        return MODULES[slot][value - 1];
    }

    private static ResourceKey<Item> itemKey(String name) {
        return ResourceKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath("fpvdrone", name));
    }

    private static <T extends Item> T item(String name, Function<Item.Properties, T> factory) {
        ResourceKey<Item> key = itemKey(name);
        return Registry.register(BuiltInRegistries.ITEM, key, factory.apply(new Item.Properties().setId(key)));
    }

    /** Дрон, который сейчас в воздухе. */
    private record Flight(ItemStack stack, boolean creative) { }

    private static final Map<UUID, Flight> FLIGHTS = new HashMap<>();

    @Override
    public void onInitialize() {
        for (int i = 0; i < NAMES.length; i++) {
            int kind = i;
            ITEMS[i] = item(NAMES[i], p -> new DroneItem(kind, p.stacksTo(1)));
        }
        for (int slot = 0; slot < Parts.SLOTS; slot++) {
            MODULES[slot] = new ModuleItem[Parts.IDS[slot].length];
            for (int v = 0; v < Parts.IDS[slot].length; v++) {
                int s = slot, value = v + 1;
                MODULES[slot][v] = item(Parts.IDS[slot][v], p -> new ModuleItem(s, value, p));
            }
        }
        fuelCanister = item("fuel_canister", Item::new);
        radioCell = item("radio_cell", Item::new);

        Identifier tableId = Identifier.fromNamespaceAndPath("fpvdrone", "drone_table");
        ResourceKey<Block> blockKey = ResourceKey.create(Registries.BLOCK, tableId);
        table = Registry.register(BuiltInRegistries.BLOCK, blockKey,
                new DroneTableBlock(BlockBehaviour.Properties.of().setId(blockKey).strength(2.5f)));
        Item tableItem = item("drone_table", p -> new BlockItem(table, p.useBlockDescriptionPrefix()));
        tableMenu = Registry.register(BuiltInRegistries.MENU, tableId,
                new MenuType<>(DroneTableMenu::new, FeatureFlags.VANILLA_SET));
        ResourceKey<net.minecraft.world.inventory.MenuType<?>> moduleKey =
                ResourceKey.create(Registries.MENU, Identifier.fromNamespaceAndPath("fpvdrone", "drone_modules"));
        moduleMenu = Registry.register(BuiltInRegistries.MENU, moduleKey,
                new MenuType<>(DroneModuleMenu::new, FeatureFlags.VANILLA_SET));

        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.TOOLS_AND_UTILITIES).register(output -> {
            output.accept(tableItem);
            for (DroneItem item : ITEMS) output.accept(item);
            for (ModuleItem[] slot : MODULES) {
                for (ModuleItem item : slot) output.accept(item);
            }
            output.accept(fuelCanister);
            output.accept(radioCell);
        });

        // без этого рецептов мода не видно в книге рецептов
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> handler.player.awardRecipes(
                server.getRecipeManager().getRecipes().stream()
                        .filter(r -> r.id().identifier().getNamespace().equals("fpvdrone"))
                        .toList()));

        PayloadTypeRegistry.serverboundPlay().register(DroneC2S.TYPE, DroneC2S.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(DroneS2C.TYPE, DroneS2C.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(Net.Launch.TYPE, Net.Launch.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(Net.Recall.TYPE, Net.Recall.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(Net.Detonate.TYPE, Net.Detonate.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(Net.Crash.TYPE, Net.Crash.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Net.Launched.TYPE, Net.Launched.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Net.Boom.TYPE, Net.Boom.CODEC);

        ServerPlayNetworking.registerGlobalReceiver(DroneC2S.TYPE, (payload, context) -> {
            ServerPlayer sender = context.player();
            DroneS2C out = new DroneS2C(sender.getUUID(), payload.state());
            for (ServerPlayer other : PlayerLookup.level(sender.level())) {
                if (other != sender && ServerPlayNetworking.canSend(other, DroneS2C.TYPE)) {
                    ServerPlayNetworking.send(other, out);
                }
            }
        });
        ServerPlayNetworking.registerGlobalReceiver(Net.Launch.TYPE,
                (payload, context) -> launch(context.player(), payload.kind()));
        ServerPlayNetworking.registerGlobalReceiver(Net.Recall.TYPE,
                (payload, context) -> giveBack(context.player(), payload.charge()));
        ServerPlayNetworking.registerGlobalReceiver(Net.Detonate.TYPE,
                (payload, context) -> detonate(context.player(), payload));
        ServerPlayNetworking.registerGlobalReceiver(Net.Crash.TYPE,
                (payload, context) -> crash(context.player(), payload));

        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> giveBack(handler.player, 1f));
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> FLIGHTS.remove(entity.getUUID()));
    }

    private static void launch(ServerPlayer player, int kind) {
        if (kind < 0 || kind >= ITEMS.length || !player.isAlive()) return;
        giveBack(player, 1f);
        ItemStack found = find(player, ITEMS[kind]);
        boolean creative = player.getAbilities().instabuild;
        if (found.isEmpty()) {
            if (!creative) {
                player.sendSystemMessage(Component.literal("Нужен предмет: ").append(new ItemStack(ITEMS[kind]).getHoverName()));
                return;
            }
            found = new ItemStack(ITEMS[kind]);
        }
        int tnt = DroneItem.tnt(found);
        int parts = creative && DroneItem.parts(found) == 0 ? Parts.standard() : DroneItem.parts(found);
        float charge = creative ? 1f : DroneItem.charge(found);
        String problem = Parts.problem(kind, parts);
        if (problem == null && charge <= 0) problem = "пустой аккумулятор или бак";
        if (problem != null) {
            player.sendSystemMessage(Component.literal("Дрон не взлетит: " + problem));
            return;
        }
        ItemStack carried = found.copy();
        if (!creative) found.shrink(1);
        FLIGHTS.put(player.getUUID(), new Flight(carried, creative));
        ServerPlayNetworking.send(player, new Net.Launched(tnt, parts, charge));
    }

    /** Сначала то, что в руке, потом инвентарь. */
    private static ItemStack find(ServerPlayer player, DroneItem item) {
        if (player.getMainHandItem().is(item)) return player.getMainHandItem();
        Inventory inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            if (inventory.getItem(i).is(item)) return inventory.getItem(i);
        }
        return ItemStack.EMPTY;
    }

    private static void giveBack(ServerPlayer player, float charge) {
        Flight flight = FLIGHTS.remove(player.getUUID());
        if (flight == null || flight.creative()) return;
        ItemStack stack = flight.stack();
        // клиент может только потратить заряд, но не добавить
        float left = Math.max(0, Math.min(DroneItem.charge(stack), charge));
        DroneItem.write(stack, DroneItem.parts(stack), DroneItem.tnt(stack), left);
        if (!player.getInventory().add(stack)) player.spawnAtLocation(player.level(), stack);
    }

    private static void detonate(ServerPlayer player, Net.Detonate at) {
        Flight flight = FLIGHTS.get(player.getUUID());
        if (flight == null) return;
        int tnt = DroneItem.tnt(flight.stack());
        ServerLevel level = player.level();
        // не верим клиенту на слово: только рядом с игроком и в загруженном чанке
        double limit = (level.getServer().getPlayerList().getViewDistance() + 2) * 16;
        double dx = at.x() - player.getX(), dz = at.z() - player.getZ();
        if (tnt <= 0 || !(dx * dx + dz * dz <= limit * limit) || !(Math.abs(at.y()) < 2000)
                || !level.isLoaded(BlockPos.containing(at.x(), at.y(), at.z()))) return;

        FLIGHTS.remove(player.getUUID());
        // 1 ТНТ как обычный, 32 примерно втрое мощнее по радиусу
        float power = 4f * (float) Math.cbrt(tnt);
        level.explode(null, at.x(), at.y(), at.z(), power, Level.ExplosionInteraction.TNT);
        Net.Boom boom = new Net.Boom(at.x(), at.y(), at.z(), tnt);
        for (ServerPlayer other : PlayerLookup.level(level)) {
            if (other.distanceToSqr(at.x(), at.y(), at.z()) < 256 * 256
                    && ServerPlayNetworking.canSend(other, Net.Boom.TYPE)) {
                ServerPlayNetworking.send(other, boom);
            }
        }
    }

    private static void crash(ServerPlayer player, Net.Crash at) {
        Flight flight = FLIGHTS.get(player.getUUID());
        if (flight == null) return;
        ServerLevel level = player.level();
        double limit = (level.getServer().getPlayerList().getViewDistance() + 2) * 16;
        double dx = at.x() - player.getX(), dz = at.z() - player.getZ();
        if (flight.creative()) {
            FLIGHTS.remove(player.getUUID());
            return;
        }
        if (!(dx * dx + dz * dz <= limit * limit) || !(Math.abs(at.y()) < 2000)
                || !level.isLoaded(BlockPos.containing(at.x(), at.y(), at.z()))) return;

        FLIGHTS.remove(player.getUUID());
        int parts = DroneItem.parts(flight.stack());
        for (int slot = 0; slot < Parts.SLOTS; slot++) {
            int value = Parts.get(parts, slot);
            if (value == 0 || level.getRandom().nextFloat() >= 0.25f) continue;
            ItemStack module = new ItemStack(module(slot, value));
            level.addFreshEntity(new ItemEntity(level, at.x(), at.y(), at.z(), module));
        }
    }
}
