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

import java.util.List;

public class HistoryScreen extends Screen {

    public HistoryScreen() {
        super(Text.translatable("screen.automation-watchdog.history.title"));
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

        var data = ClientDataCache.get();
        if (data == null || data.history().isEmpty()) {
            context.drawCenteredTextWithShadow(this.textRenderer,
                    Text.translatable("screen.automation-watchdog.no_history"),
                    this.width / 2, this.height / 2, 0xAAAAAA);
        } else {
            List<StatusResponsePayload.HistorySample> samples = data.history();
            int peak = 0, total = 0;
            for (var s : samples) {
                peak = Math.max(peak, s.count());
                total += s.count();
            }
            int avg = total / samples.size();

            context.drawTextWithShadow(this.textRenderer,
                    Text.translatable("screen.automation-watchdog.history.samples", samples.size()),
                    30, 50, 0xFFFFFF);
            context.drawTextWithShadow(this.textRenderer,
                    Text.translatable("screen.automation-watchdog.history.peak", peak),
                    30, 64, 0xFFFFFF);
            context.drawTextWithShadow(this.textRenderer,
                    Text.translatable("screen.automation-watchdog.history.average", avg),
                    30, 78, 0xFFFFFF);

            int chartX = 30;
            int chartY = 110;
            int chartW = this.width - 60;
            int chartH = this.height - 170;
            if (chartH < 40) chartH = 40;

            context.drawBorder(chartX - 1, chartY - 1, chartW + 2, chartH + 2, 0xFFFFFFFF);

            int barCount = samples.size();
            int barW = Math.max(1, chartW / barCount);
            int maxVal = Math.max(peak, 1);
            for (int i = 0; i < barCount; i++) {
                int count = samples.get(i).count();
                int barH = (int) ((count / (float) maxVal) * chartH);
                int bx = chartX + i * barW;
                int by = chartY + chartH - barH;
                context.fill(bx, by, bx + barW - 1, chartY + chartH, 0xFF55FF55);
            }
        }

        super.render(context, mouseX, mouseY, delta);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
