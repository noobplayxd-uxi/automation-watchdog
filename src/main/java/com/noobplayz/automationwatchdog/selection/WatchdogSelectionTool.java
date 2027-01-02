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
        if (!world.isClient && user instanceof ServerPlayerEntity sp) {
            sp.sendMessage(Text.literal(
                    "§e[WatchDog] §rScanner: Left-click = Pos1 | Right-click = Pos2"), false);
        }
        return TypedActionResult.success(user.getStackInHand(hand));

        @Override
        public 
    }
}