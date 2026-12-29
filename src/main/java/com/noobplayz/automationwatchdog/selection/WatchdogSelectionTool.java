package com.noobplayz.automationwatchdog.selection;

import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.world.World;

public class WatchdogSelectionTool extends Item {
    public WatchdogSelectionTool(Settings settings) {
        super(settings);
    }

    @Override
    public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand) {
        // Right-click air → hint message
        if (!world.isClient && user instanceof ServerPlayerEntity serverPlayer) {
            serverPlayer.sendMessage(Text.literal(
                    "§e[WatchDog] §rLook at a block to select a corner. " +
                    "Sneak = pos1, normal = pos2."), false);
        }
        return TypedActionResult.success(user.getStackInHand(hand));
    }
}
