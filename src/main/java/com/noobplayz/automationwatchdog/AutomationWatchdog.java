package com.noobplayz.automationwatchdog;

import com.noobplayz.automationwatchdog.command.WatchdogCommand;
import com.noobplayz.automationwatchdog.core.WatchdogManager;
import com.noobplayz.automationwatchdog.net.NetworkHandler;
import com.noobplayz.automationwatchdog.selection.SelectionData;
import com.noobplayz.automationwatchdog.selection.SelectionManager;
import com.noobplayz.automationwatchdog.selection.WatchdogSelectionTool;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.block.ShulkerBoxBlock;
import net.minecraft.item.AxeItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroups;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.chunk.ChunkStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;

public class AutomationWatchdog implements ModInitializer {
    public static final String MOD_ID = "automation-watchdog";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    public static final Item WATCHDOG_SCANNER =
            new WatchdogSelectionTool(new Item.Settings().maxCount(1));

    private static boolean isAxeTool(ItemStack stack) {
        return stack.getItem() instanceof AxeItem;
    }

    private static boolean isSelectionTool(ItemStack stack) {
        return stack.getItem() instanceof WatchdogSelectionTool || isAxeTool(stack);
    }

    @Override
    public void onInitialize() {
        Registry.register(Registries.ITEM,
                new Identifier(MOD_ID, "watchdog_scanner"), WATCHDOG_SCANNER);
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.TOOLS)
                .register(entries -> entries.add(WATCHDOG_SCANNER));

        // LEFT-CLICK → pos1
        AttackBlockCallback.EVENT.register((player, world, hand, pos, direction) -> {
            ItemStack stack = player.getStackInHand(hand);
            if (!isSelectionTool(stack)) return ActionResult.PASS;

            if (isAxeTool(stack) && !player.isSneaking()) {
                if (!world.isClient && player instanceof ServerPlayerEntity sp) {
                    sp.sendMessage(Text.literal(
                            "§7[WatchDog] Sneak + left-click to set §bPos1"), true);
                }
                return ActionResult.PASS;
            }

            SelectionManager.setPos1(player.getUuid(), pos);

            if (world.isClient) return ActionResult.SUCCESS;

            if (player instanceof ServerPlayerEntity sp && world instanceof ServerWorld sw) {
                sp.sendMessage(Text.literal(
                        "§e[WatchDog] §rPos1 set to §b" + pos.toShortString()), false);
                sw.spawnParticles(ParticleTypes.END_ROD,
                        pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5,
                        15, 0.15, 0.15, 0.15, 0.02);
                broadcastSelection(sp);
                autoScanForContainers(sp, sw);
            }
            return ActionResult.SUCCESS;
        });

        // RIGHT-CLICK → pos2
        UseBlockCallback.EVENT.register((player, world, hand, hitResult) -> {
            ItemStack stack = player.getStackInHand(hand);
            if (!isSelectionTool(stack)) return ActionResult.PASS;

            if (isAxeTool(stack) && !player.isSneaking()) {
                if (!world.isClient && player instanceof ServerPlayerEntity sp) {
                    sp.sendMessage(Text.literal(
                            "§7[WatchDog] Sneak + right-click to set §bPos2"), true);
                }
                return ActionResult.PASS;
            }

            BlockPos pos = hitResult.getBlockPos();
            SelectionManager.setPos2(player.getUuid(), pos);

            if (world.isClient) return ActionResult.SUCCESS;

            if (player instanceof ServerPlayerEntity sp && world instanceof ServerWorld sw) {
                sp.sendMessage(Text.literal(
                        "§e[WatchDog] §rPos2 set to §b" + pos.toShortString()), false);
                sw.spawnParticles(ParticleTypes.END_ROD,
                        pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5,
                        15, 0.15, 0.15, 0.15, 0.02);
                broadcastSelection(sp);
                autoScanForContainers(sp, sw);
            }
            return ActionResult.SUCCESS;
        });

        NetworkHandler.registerCommon();
        WatchdogManager.initialize();
        WatchdogCommand.register();
        LOGGER.info("Automation WatchDog initialized");
    }

    private static void broadcastSelection(ServerPlayerEntity sp) {
        SelectionData data = SelectionManager.get(sp.getUuid());
        if (data.isComplete()) {
            BlockPos min = data.min(), max = data.max();
            sp.sendMessage(Text.literal(
                    "§a[WatchDog] §rSelection: §b" + min.toShortString() +
                    "§r → §b" + max.toShortString() +
                    "§r (§e" + data.volume() + "§r blocks)"), false);
            sp.sendMessage(Text.literal(
                    "§a[WatchDog] §rRegister with §e/watchdog add region <name>"), false);
        }
    }

    /** Auto-scans the selection for containers when both corners are set. */
    private static void autoScanForContainers(ServerPlayerEntity sp, ServerWorld sw) {
        SelectionData data = SelectionManager.get(sp.getUuid());
        if (!data.isComplete()) return;

        BlockPos min = data.min(), max = data.max();
        List<BlockPos> containers = new ArrayList<>();
        for (int x = min.getX(); x <= max.getX(); x++) {
            for (int z = min.getZ(); z <= max.getZ(); z++) {
                if (sw.getChunk(x >> 4, z >> 4, ChunkStatus.FULL, false) == null) continue;
                for (int y = min.getY(); y <= max.getY(); y++) {
                    BlockPos pos = new BlockPos(x, y, z);
                    Block b = sw.getBlockState(pos).getBlock();
                    if (b == Blocks.CHEST || b == Blocks.TRAPPED_CHEST
                            || b == Blocks.BARREL || b == Blocks.HOPPER
                            || b instanceof ShulkerBoxBlock) {
                        containers.add(pos);
                    }
                }
            }
        }
        if (containers.isEmpty()) return;

        sp.sendMessage(Text.literal(
                "§a[WatchDog] §rFound §e" + containers.size() +
                "§r container(s) in selection:"), false);
        int shown = Math.min(containers.size(), 5);
        for (int i = 0; i < shown; i++) {
            BlockPos p = containers.get(i);
            sp.sendMessage(Text.literal("§7 - §b" + p.toShortString()), false);
        }
        if (containers.size() > shown) {
            sp.sendMessage(Text.literal(
                    "§7 … and " + (containers.size() - shown) + " more"), false);
        }
        sp.sendMessage(Text.literal(
                "§7Run §e/watchdog scan <region> register§r after adding region"), false);
    }
}