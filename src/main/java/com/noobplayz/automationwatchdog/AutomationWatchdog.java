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
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class AutomationWatchdog implements ModInitializer {
    public static final String MOD_ID = "automation-watchdog";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    public static final Item WATCHDOG_SCANNER =
            new WatchdogSelectionTool(new Item.Settings().maxCount(1));

    @Override
    public void onInitialize() {
        Registry.register(Registries.ITEM,
                new Identifier(MOD_ID, "watchdog_scanner"), WATCHDOG_SCANNER);
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.TOOLS)
                .register(entries -> entries.add(WATCHDOG_SCANNER));

        // LEFT-CLICK → pos1 (Litematica style)
        AttackBlockCallback.EVENT.register((player, world, hand, pos, direction) -> {
            ItemStack stack = player.getStackInHand(hand);
            if (!(stack.getItem() instanceof WatchdogSelectionTool)) return ActionResult.PASS;

            SelectionManager.setPos1(player.getUuid(), pos);

            if (world.isClient) return ActionResult.SUCCESS;

            if (player instanceof ServerPlayerEntity sp && world instanceof ServerWorld sw) {
                sp.sendMessage(Text.literal(
                        "§e[WatchDog] §rPos1 set to §b" + pos.toShortString()), false);
                sw.spawnParticles(ParticleTypes.END_ROD,
                        pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5,
                        15, 0.15, 0.15, 0.15, 0.02);
                broadcastSelection(sp);
            }
            return ActionResult.SUCCESS;
        });

        // RIGHT-CLICK → pos2 (Litematica style)
        UseBlockCallback.EVENT.register((player, world, hand, hitResult) -> {
            ItemStack stack = player.getStackInHand(hand);
            if (!(stack.getItem() instanceof WatchdogSelectionTool)) return ActionResult.PASS;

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
        }
    }
}