package com.noobplayz.automationwatchdog.client;

import com.noobplayz.automationwatchdog.selection.SelectionData;
import com.noobplayz.automationwatchdog.selection.SelectionManager;
import com.mojang.blaze3d.systems.RenderSystem;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

public final class SelectionRenderer {
    private static final double HIDE_DISTANCE = 64.0 * 64.0;  // squared

    public static void register() {
        WorldRenderEvents.AFTER_TRANSLUCENT.register(context -> {
            MinecraftClient client = MinecraftClient.getInstance();
            if (client.player == null) return;

            SelectionData data = SelectionManager.get(client.player.getUuid());
            if (data == null || !data.isComplete()) return;

            BlockPos min = data.min();
            BlockPos max = data.max();
            if (min == null || max == null) return;

            // Auto-hide when player is far from the selection
            Vec3d center = new Vec3d(
                    (min.getX() + max.getX() + 1) * 0.5,
                    (min.getY() + max.getY() + 1) * 0.5,
                    (min.getZ() + max.getZ() + 1) * 0.5);
            if (client.player.getPos().squaredDistanceTo(center) > HIDE_DISTANCE) return;

            MatrixStack matrices = context.matrixStack();
            VertexConsumerProvider consumers = context.consumers();
            if (consumers == null) return;

            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            RenderSystem.setShader(net.minecraft.client.render.GameRenderer::getPositionColorProgram);
            RenderSystem.lineWidth(3.0f);

            VertexConsumer lines = consumers.getBuffer(RenderLayer.getLines());
            WorldRenderer.drawBox(matrices, lines,
                    min.getX(),     min.getY(),     min.getZ(),
                    max.getX() + 1, max.getY() + 1, max.getZ() + 1,
                    0.33f, 1.0f, 1.0f, 1.0f);

            RenderSystem.disableBlend();
        });
    }

    private SelectionRenderer() {}
}