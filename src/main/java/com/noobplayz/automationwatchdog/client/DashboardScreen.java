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

public class DashboardScreen extends Screen {
    private static final int ROW_HEIGHT = 20;
    private static final int ROW_X = 20;
    private static final int ROW_START_Y = 50;

    public DashboardScreen() {
        super(Text.translatable("screen.automation-watchdog.dashboard.title"));
    }

    @Override
    protected void init() {
        super.init();

        int btnY = this.height - 30;
        int btnW = 100;

        this.addDrawableChild(ButtonWidget.builder(
                Text.translatable("screen.automation-watchdog.button.refresh"),
                b -> ClientPlayNetworking.send(NetworkHandler.STATUS_REQUEST_ID,
                        PacketByteBufs.empty())
        ).dimensions(this.width / 2 - btnW - 10, btnY, btnW, 20).build());

        this.addDrawableChild(ButtonWidget.builder(
                Text.translatable("screen.automation-watchdog.button.history"),
                b -> {
                    ClientPlayNetworking.send(NetworkHandler.STATUS_REQUEST_ID,
                            PacketByteBufs.empty());
                    MinecraftClient.getInstance().setScreen(new HistoryScreen());
                }
        ).dimensions(this.width / 2, btnY, btnW, 20).build());
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        this.renderBackground(context);
        context.drawCenteredTextWithShadow(this.textRenderer, this.title,
                this.width / 2, 15, 0xFFFFFF);

        StatusResponsePayload data = ClientDataCache.get();
        if (data == null) {
            context.drawCenteredTextWithShadow(this.textRenderer,
                    Text.translatable("screen.automation-watchdog.connecting"),
                    this.width / 2, this.height / 2, 0xAAAAAA);
        } else if (data.monitors().isEmpty()) {
            context.drawCenteredTextWithShadow(this.textRenderer,
                    Text.translatable("screen.automation-watchdog.empty"),
                    this.width / 2, this.height / 2, 0xAAAAAA);
        } else {
            int rowW = this.width - 2 * ROW_X;
            int y = ROW_START_Y;
            for (StatusResponsePayload.MonitorSnapshot m : data.monitors()) {
                if (y + ROW_HEIGHT > this.height - 40) break;

                boolean hovered = mouseX >= ROW_X && mouseX < ROW_X + rowW
                        && mouseY >= y && mouseY < y + ROW_HEIGHT;
                context.fill(ROW_X, y, ROW_X + rowW, y + ROW_HEIGHT,
                        hovered ? 0x60FFFFFF : 0x30000000);

                int statusColor = switch (m.status()) {
                    case "OK" -> 0xFF55FF55;
                    case "WARNING" -> 0xFFFFFF55;
                    case "ALERT" -> 0xFFFF5555;
                    default -> 0xFFFFFFFF;
                };

                context.drawTextWithShadow(this.textRenderer, m.name(),
                        ROW_X + 6, y + 6, 0xFFFFFF);
                context.drawTextWithShadow(this.textRenderer,
                        Text.literal("[" + m.type() + "]"),
                        ROW_X + rowW / 2 - 30, y + 6, 0xAAAAAA);
                context.drawTextWithShadow(this.textRenderer,
                        Text.literal(m.status()),
                        ROW_X + rowW - 70, y + 6, statusColor);

                y += ROW_HEIGHT;
            }
        }

        super.render(context, mouseX, mouseY, delta);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        StatusResponsePayload data = ClientDataCache.get();
        if (data != null && !data.monitors().isEmpty()) {
            int rowW = this.width - 2 * ROW_X;
            int y = ROW_START_Y;
            for (StatusResponsePayload.MonitorSnapshot m : data.monitors()) {
                if (mouseX >= ROW_X && mouseX < ROW_X + rowW
                        && mouseY >= y && mouseY < y + ROW_HEIGHT) {
                    MinecraftClient.getInstance().setScreen(new MonitorScreen(m.name()));
                    return true;
                }
                y += ROW_HEIGHT;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
