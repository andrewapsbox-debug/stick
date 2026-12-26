package ru.opstick;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.commands.Commands;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.enchantment.Enchantments;

public class OpStick implements ModInitializer {

    private static final String MARK = "opstick";

    @Override
    public void onInitialize() {
        CommandRegistrationCallback.EVENT.register((dispatcher, access, environment) ->
                dispatcher.register(Commands.literal("opslot")
                        .requires(source -> source.getPlayer() != null
                                && isOp(source.getServer(), source.getPlayer()))
                        .executes(ctx -> {
                            toggle(ctx.getSource().getPlayerOrException());
                            return 1;
                        })));

        // у всех, кроме операторов, палка сразу исчезает
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            for (ServerPlayer p : server.getPlayerList().getPlayers()) {
                if (!isOp(server, p)) remove(p);
            }
        });
    }

    private static boolean isOp(MinecraftServer server, ServerPlayer p) {
        return server.getPlayerList().isOp(p.nameAndId());
    }

    /** Достаёт палку из "слота" или убирает её обратно. */
    private static void toggle(ServerPlayer p) {
        if (remove(p)) {
            p.sendSystemMessage(Component.literal("Палка убрана в слот"));
            return;
        }
        ItemStack stick = create(p);
        if (p.getMainHandItem().isEmpty()) {
            p.setItemInHand(InteractionHand.MAIN_HAND, stick);
        } else if (!p.getInventory().add(stick)) {
            p.sendSystemMessage(Component.literal("Освободите место в инвентаре"));
        }
    }

    private static boolean remove(ServerPlayer p) {
        boolean found = false;
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
            if (isStick(p.getInventory().getItem(i))) {
                p.getInventory().setItem(i, ItemStack.EMPTY);
                found = true;
            }
        }
        if (isStick(p.containerMenu.getCarried())) {
            p.containerMenu.setCarried(ItemStack.EMPTY);
            found = true;
        }
        return found;
    }

    private static boolean isStick(ItemStack stack) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        return data != null && data.copyTag().getBooleanOr(MARK, false);
    }

    private static ItemStack create(ServerPlayer p) {
        ItemStack stick = new ItemStack(Items.STICK);
        var enchantments = p.level().registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
        stick.enchant(enchantments.getOrThrow(Enchantments.SHARPNESS), 100);
        stick.enchant(enchantments.getOrThrow(Enchantments.FIRE_ASPECT), 100);
        stick.enchant(enchantments.getOrThrow(Enchantments.VANISHING_CURSE), 1);

        CompoundTag tag = new CompoundTag();
        tag.putBoolean(MARK, true);
        stick.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        stick.set(DataComponents.CUSTOM_NAME, Component.literal("Палка оператора"));
        return stick;
    }
}
