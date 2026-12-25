package com.noobplayz.automationwatchdog.client;

import com.noobplayz.automationwatchdog.net.NetworkHandler;
import com.noobplayz.automationwatchdog.net.StatusResponsePayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

public class MonitorScreen extends Screen {
    private final String monitorName;

    public MonitorScreen(String monitorName) {
        super(Text.translatable("screen.automation-watchdog.monitor.title", monitorName));
        this.monitorName = monitorName;
    }

    @Override
    protected void init() {
        super.init();
        this.addDrawableChild(ButtonWidget.builder(
                Text.translatable("screen.automation-watchdog.button.back"),
                b -> {
                    ClientPlayNetworking.send(NetworkHandler.STATUS_REQUEST_ID,
                            PacketByteBufs.empty());
                    MinecraftClient.getInstance().setScreen(new DashboardScreen());
                }
        ).dimensions(this.width / 2 - 40, this.height - 30, 80, 20).build());
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        this.renderBackground(context);
        context.drawCenteredTextWithShadow(this.textRenderer, this.title,
                this.width / 2, 15, 0xFFFFFF);

        StatusResponsePayload data = ClientDataCache.get();
        StatusResponsePayload.MonitorSnapshot snap = null;
        if (data != null) {
            for (var m : data.monitors()) {
                if (m.name().equals(monitorName)) { snap = m; break; }
            }
        }

        if (snap == null) {
            context.drawCenteredTextWithShadow(this.textRenderer,
                    Text.translatable("screen.automation-watchdog.disconnected"),
                    this.width / 2, this.height / 2, 0xAAAAAA);
        } else {
            int x = 30, y = 50, lineH = 16;
            drawField(context, x, y, "screen.automation-watchdog.detail.name",
                    snap.name(), 0xFFFFFF); y += lineH;
            drawField(context, x, y, "screen.automation-watchdog.detail.type",
                    snap.type(), 0xAAAAAA); y += lineH;
            drawField(context, x, y, "screen.automation-watchdog.detail.status",
                    snap.status(), statusColor(snap.status())); y += lineH;
            drawField(context, x, y, "screen.automation-watchdog.detail.dimension",
                    snap.dimension(), 0xFFFFFF); y += lineH;
            drawField(context, x, y, "screen.automation-watchdog.detail.position",
                    snap.pos().toShortString(), 0xFFFFFF); y += lineH;
            drawField(context, x, y, "screen.automation-watchdog.detail.label",
                    snap.label().isEmpty() ? "-" : snap.label(), 0xFFFFFF); y += lineH;

            var extra = snap.extra();
            if ("farm".equals(snap.type()) && extra.contains("itemCount")) {
                drawField(context, x, y, "screen.automation-watchdog.detail.item_count",
                        String.valueOf(extra.getInt("itemCount")), 0xFFFFFF); y += lineH;
                drawField(context, x, y, "screen.automation-watchdog.detail.stalled_checks",
                        String.valueOf(extra.getInt("stalledChecks")), 0xFFFFFF); y += lineH;
            } else if ("storage".equals(snap.type()) && extra.contains("fill")) {
                drawField(context, x, y, "screen.automation-watchdog.detail.fill_percentage",
                        String.format("%.1f%%", extra.getFloat("fill") * 100f), 0xFFFFFF); y += lineH;
            } else if ("production".equals(snap.type()) && extra.contains("rate")) {
                drawField(context, x, y, "screen.automation-watchdog.detail.items_per_hour",
                        String.format("%.1f", extra.getDouble("rate")), 0xFFFFFF); y += lineH;
            } else if ("activity".equals(snap.type()) && extra.contains("hasInput")) {
                drawField(context, x, y, "screen.automation-watchdog.detail.has_input",
                        String.valueOf(extra.getBoolean("hasInput")), 0xFFFFFF); y += lineH;
                drawField(context, x, y, "screen.automation-watchdog.detail.has_fuel",
                        String.valueOf(extra.getBoolean("hasFuel")), 0xFFFFFF); y += lineH;
                drawField(context, x, y, "screen.automation-watchdog.detail.is_lit",
                        String.valueOf(extra.getBoolean("isLit")), 0xFFFFFF); y += lineH;
            }
        }

        super.render(context, mouseX, mouseY, delta);
    }

    private void drawField(DrawContext ctx, int x, int y, String key, String value, int valueColor) {
        ctx.drawTextWithShadow(this.textRenderer,
                Text.translatable(key).append(":"), x, y, 0xAAAAAA);
        ctx.drawTextWithShadow(this.textRenderer,
                Text.literal(value), x + 160, y, valueColor);
    }

    private int statusColor(String status) {
        return switch (status) {
            case "OK" -> 0xFF55FF55;
            case "WARNING" -> 0xFFFFFF55;
            case "ALERT" -> 0xFFFF5555;
            default -> 0xFFFFFFFF;
        };
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
