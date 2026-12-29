package com.noobplayz.automationwatchdog.client;

import com.noobplayz.automationwatchdog.selection.SelectionData;
import com.noobplayz.automationwatchdog.selection.SelectionManager;
import com.noobplayz.automationwatchdog.selection.WatchdogSelectionTool;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;

public final class SelectionRenderer {
    public static void register() {
        WorldRenderEvents.AFTER_TRANSLUCENT.register(context -> {
            MinecraftClient client = MinecraftClient.getInstance();
            if (client.player == null) return;

            ItemStack main = client.player.getMainHandStack();
            ItemStack off = client.player.getOffHandStack();
            if (!(main.getItem() instanceof WatchdogSelectionTool)
                    && !(off.getItem() instanceof WatchdogSelectionTool)) {
                return;
            }

            SelectionData data = SelectionManager.get(client.player.getUuid());
            if (data == null || !data.isComplete()) return;

            BlockPos min = data.min(), max = data.max();

            MatrixStack matrices = context.matrixStack();
            VertexConsumerProvider consumers = context.consumers();
            if (consumers == null) return;

            VertexConsumer lines = consumers.getBuffer(RenderLayer.getLines());
            WorldRenderer.drawBox(matrices, lines,
                    min.getX(), min.getY(), min.getZ(),
                    max.getX() + 1, max.getY() + 1, max.getZ() + 1,
                    0.33f, 1.0f, 1.0f, 1.0f);  // cyan
        });
    }

    private SelectionRenderer() {}
}