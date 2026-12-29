package com.noobplayz.automationwatchdog.client;

import com.noobplayz.automationwatchdog.client.ui.WatchdogUi;
import com.noobplayz.automationwatchdog.net.NetworkHandler;
import com.noobplayz.automationwatchdog.net.StatusResponsePayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

import java.util.List;

public class HistoryScreen extends Screen {
    private static final int MARGIN = 16;
    private static final int HEADER_HEIGHT = 44;
    private static final int FOOTER_HEIGHT = 32;

    public HistoryScreen() {
        super(Text.translatable("screen.automation-watchdog.history.title"));
    }

    @Override
    protected void init() {
        super.init();
        int btnY = this.height - FOOTER_HEIGHT + 6;
        this.addDrawableChild(ButtonWidget.builder(
                Text.translatable("screen.automation-watchdog.button.back"),
                b -> {
                    ClientPlayNetworking.send(NetworkHandler.STATUS_REQUEST_ID,
                            PacketByteBufs.empty());
                    MinecraftClient.getInstance().setScreen(new DashboardScreen());
                }
        ).dimensions(this.width / 2 - 40, btnY, 80, 20).build());
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        context.fill(0, 0, this.width, this.height, WatchdogUi.BG_SCREEN);

        var data = ClientDataCache.get();
        String subtitle = data == null ? "—" : data.history().size() + " samples";
        WatchdogUi.headerBar(context, this.textRenderer, this.width,
                "Production History", subtitle);

        if (data == null || data.history().isEmpty()) {
            context.drawCenteredTextWithShadow(this.textRenderer,
                    Text.translatable("screen.automation-watchdog.no_history"),
                    this.width / 2, this.height / 2, WatchdogUi.TEXT_MUTED);
        } else {
            List<StatusResponsePayload.HistorySample> samples = data.history();
            int peak = 0, total = 0;
            for (var s : samples) {
                peak = Math.max(peak, s.count());
                total += s.count();
            }
            int avg = total / samples.size();

            int panelX = MARGIN;
            int panelW = this.width - 2 * MARGIN;
            int y = HEADER_HEIGHT + 12;

            WatchdogUi.sectionHeader(context, this.textRenderer, panelX + 16, y, "Summary");
            y += 14;
            WatchdogUi.panel(context, panelX, y, panelW, 28);

            int third = panelW / 3;
            drawSummaryCell(context, panelX, y, third, "Samples", String.valueOf(samples.size()));
            drawSummaryCell(context, panelX + third, y, third, "Peak", String.valueOf(peak));
            drawSummaryCell(context, panelX + third * 2, y, third, "Average", String.valueOf(avg));
            y += 28 + 12;

            WatchdogUi.sectionHeader(context, this.textRenderer, panelX + 16, y, "Chart");
            y += 14;

            int chartPanelH = Math.max(80, this.height - FOOTER_HEIGHT - y - 12);
            WatchdogUi.panel(context, panelX, y, panelW, chartPanelH);

            int chartX = panelX + 8;
            int chartY = y + 8;
            int chartW = panelW - 16;
            int chartH = chartPanelH - 16;

            drawChart(context, chartX, chartY, chartW, chartH, samples, peak);
        }

        context.fill(0, this.height - FOOTER_HEIGHT, this.width, this.height, WatchdogUi.BG_HEADER);
        context.fill(0, this.height - FOOTER_HEIGHT, this.width,
                this.height - FOOTER_HEIGHT + 1, WatchdogUi.BORDER);

        super.render(context, mouseX, mouseY, delta);
    }

    private void drawSummaryCell(DrawContext ctx, int x, int y, int w, String label, String value) {
        ctx.drawTextWithShadow(this.textRenderer, Text.literal(label),
                x + 12, y + 4, WatchdogUi.TEXT_SECONDARY);
        ctx.drawTextWithShadow(this.textRenderer, Text.literal(value),
                x + 12, y + 14, WatchdogUi.TEXT_PRIMARY);
    }

    private void drawChart(DrawContext ctx, int x, int y, int w, int h,
                            List<StatusResponsePayload.HistorySample> samples, int peak) {
        int plotH = h - 20;
        int plotW = w - 24;

        for (int i = 0; i <= 4; i++) {
            int gy = y + (int)(plotH * (i / 4.0)) + 4;
            ctx.fill(x + 24, gy, x + 24 + plotW, gy + 1, 0x30FFFFFF);
            int val = (int)(peak * (1 - i / 4.0));
            String lbl = String.valueOf(val);
            ctx.drawTextWithShadow(this.textRenderer, Text.literal(lbl),
                    x + 20 - this.textRenderer.getWidth(lbl), gy - 4, WatchdogUi.TEXT_MUTED);
        }

        int barCount = samples.size();
        int barW = Math.max(1, plotW / barCount);
        int maxVal = Math.max(peak, 1);
        for (int i = 0; i < barCount; i++) {
            int count = samples.get(i).count();
            int barH = (int)((count / (float) maxVal) * plotH);
            int bx = x + 24 + i * barW;
            int by = y + 4 + plotH - barH;
            ctx.fill(bx, by, bx + barW - 1, y + 4 + plotH, WatchdogUi.OK);
        }

        ctx.fill(x + 24, y + 4 + plotH, x + 24 + plotW, y + 4 + plotH + 1, 0xFF444450);

        if (barCount > 0) {
            String first = formatAgo(samples.get(0).timestamp());
            String last = formatAgo(samples.get(barCount - 1).timestamp());
            ctx.drawTextWithShadow(this.textRenderer, Text.literal(first),
                    x + 24, y + h - 10, WatchdogUi.TEXT_MUTED);
            int lastW = this.textRenderer.getWidth(last);
            ctx.drawTextWithShadow(this.textRenderer, Text.literal(last),
                    x + 24 + plotW - lastW, y + h - 10, WatchdogUi.TEXT_MUTED);
        }
    }

    private String formatAgo(long timestamp) {
        long ago = System.currentTimeMillis() - timestamp;
        long seconds = ago / 1000;
        if (seconds < 60) return seconds + "s ago";
        long minutes = seconds / 60;
        if (minutes < 60) return minutes + "m ago";
        return (minutes / 60) + "h ago";
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}