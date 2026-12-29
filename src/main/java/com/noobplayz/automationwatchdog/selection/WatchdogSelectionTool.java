package com.noobplayz.automationwatchdog.selection;

import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemUsageContext;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

public class WatchdogSelectionTool extends Item {
    public WatchdogSelectionTool(Settings settings) {
        super(settings);
    }

    @Override
    public ActionResult useOnBlock(ItemUsageContext context) {
        if (context.getWorld().isClient) {
            return ActionResult.SUCCESS;
        }

        PlayerEntity player = context.getPlayer();
        if (!(player instanceof ServerPlayerEntity serverPlayer)) {
            return ActionResult.PASS;
        }

        BlockPos pos = context.getBlockPos();
        ServerWorld world = (ServerWorld) context.getWorld();

        if (player.isSneaking()) {
            SelectionManager.setPos1(player.getUuid(), pos);
            serverPlayer.sendMessage(Text.literal(
                    "§e[WatchDog] §rPos1 set to §b" + pos.toShortString() + "§r"), false);
        } else {
            SelectionManager.setPos2(player.getUuid(), pos);
            serverPlayer.sendMessage(Text.literal(
                    "§e[WatchDog] §rPos2 set to §b" + pos.toShortString() + "§r"), false);
        }

        world.spawnParticles(ParticleTypes.END_ROD,
                pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5,
                15, 0.15, 0.15, 0.15, 0.02);

        SelectionData data = SelectionManager.get(player.getUuid());
        if (data.isComplete()) {
            BlockPos min = data.min(), max = data.max();
            serverPlayer.sendMessage(Text.literal(
                    "§a[WatchDog] §rSelection: §b" +
                    min.toShortString() + "§r → §b" + max.toShortString() +
                    "§r (§e" + data.volume() + "§r blocks)"), false);
            serverPlayer.sendMessage(Text.literal(
                    "§a[WatchDog] §rRegister with §e/watchdog add region <name>§r"), false);
        }

        return ActionResult.CONSUME;
    }

    @Override
    public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand) {
        if (!world.isClient && user instanceof ServerPlayerEntity serverPlayer) {
            serverPlayer.sendMessage(Text.literal(
                    "§e[WatchDog] §rLook at a block to select a corner. " +
                    "Sneak = pos1, normal = pos2."), false);
        }
        return TypedActionResult.pass(user.getStackInHand(hand));
    }
}