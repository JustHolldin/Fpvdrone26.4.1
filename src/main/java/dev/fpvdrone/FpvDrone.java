package dev.fpvdrone;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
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

/** Общая часть: предметы, запуск, взрыв и пересылка положения дрона. */
public final class FpvDrone implements ModInitializer {
    private static final String[] NAMES = {"fpv_drone", "motor_plane", "rocket_plane"};
    private static final DroneItem[] ITEMS = new DroneItem[NAMES.length];

    /** Дрон, который сейчас в воздухе. */
    private record Flight(ItemStack stack, boolean creative) { }

    private static final Map<UUID, Flight> FLIGHTS = new HashMap<>();

    @Override
    public void onInitialize() {
        for (int i = 0; i < NAMES.length; i++) {
            ResourceKey<Item> key = ResourceKey.create(Registries.ITEM,
                    Identifier.fromNamespaceAndPath("fpvdrone", NAMES[i]));
            ITEMS[i] = Registry.register(BuiltInRegistries.ITEM, key,
                    new DroneItem(i, new Item.Properties().setId(key).stacksTo(1)));
        }
        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.TOOLS_AND_UTILITIES).register(output -> {
            for (DroneItem item : ITEMS) output.accept(item);
        });

        PayloadTypeRegistry.serverboundPlay().register(DroneC2S.TYPE, DroneC2S.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(DroneS2C.TYPE, DroneS2C.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(Net.Launch.TYPE, Net.Launch.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(Net.Recall.TYPE, Net.Recall.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(Net.Detonate.TYPE, Net.Detonate.CODEC);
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
                (payload, context) -> giveBack(context.player()));
        ServerPlayNetworking.registerGlobalReceiver(Net.Detonate.TYPE,
                (payload, context) -> detonate(context.player(), payload));

        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> giveBack(handler.player));
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> FLIGHTS.remove(entity.getUUID()));
    }

    private static void launch(ServerPlayer player, int kind) {
        if (kind < 0 || kind >= ITEMS.length || !player.isAlive()) return;
        giveBack(player);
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
        ItemStack carried = found.copy();
        if (!creative) found.shrink(1);
        FLIGHTS.put(player.getUUID(), new Flight(carried, creative));
        ServerPlayNetworking.send(player, new Net.Launched(tnt));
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

    private static void giveBack(ServerPlayer player) {
        Flight flight = FLIGHTS.remove(player.getUUID());
        if (flight == null || flight.creative()) return;
        ItemStack stack = flight.stack();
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
}
