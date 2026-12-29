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

public class DashboardScreen extends Screen {
    private static final int CARD_HEIGHT = 44;
    private static final int CARD_GAP = 6;
    private static final int MARGIN = 16;
    private static final int HEADER_HEIGHT = 44;
    private static final int FOOTER_HEIGHT = 32;

    private int scrollOffset = 0;

    public DashboardScreen() {
        super(Text.translatable("screen.automation-watchdog.dashboard.title"));
    }

    @Override
    protected void init() {
        super.init();
        int btnW = 90;
        int btnY = this.height - FOOTER_HEIGHT + 6;

        this.addDrawableChild(ButtonWidget.builder(
                Text.translatable("screen.automation-watchdog.button.refresh"),
                b -> ClientPlayNetworking.send(NetworkHandler.STATUS_REQUEST_ID,
                        PacketByteBufs.empty())
        ).dimensions(this.width / 2 - btnW * 3 / 2 - 16, btnY, btnW, 20).build());

        this.addDrawableChild(ButtonWidget.builder(
                Text.translatable("screen.automation-watchdog.button.history"),
                b -> {
                    ClientPlayNetworking.send(NetworkHandler.STATUS_REQUEST_ID,
                            PacketByteBufs.empty());
                    MinecraftClient.getInstance().setScreen(new HistoryScreen());
                }
        ).dimensions(this.width / 2 - btnW / 2, btnY, btnW, 20).build());

        this.addDrawableChild(ButtonWidget.builder(
                Text.translatable("screen.automation-watchdog.button.settings"),
                b -> MinecraftClient.getInstance().setScreen(new SettingsScreen())
        ).dimensions(this.width / 2 + btnW / 2 + 16, btnY, btnW, 20).build());
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        context.fill(0, 0, this.width, this.height, WatchdogUi.BG_SCREEN);

        StatusResponsePayload data = ClientDataCache.get();
        String subtitle = data == null
                ? Text.translatable("screen.automation-watchdog.connecting").getString()
                : data.monitors().size() + " monitor"
                        + (data.monitors().size() == 1 ? "" : "s") + " registered";
        WatchdogUi.headerBar(context, this.textRenderer, this.width,
                "Automation WatchDog", subtitle);

        int bodyTop = HEADER_HEIGHT + 8;
        int bodyBottom = this.height - FOOTER_HEIGHT - 8;

        if (data == null) {
            drawCentered(context, "screen.automation-watchdog.connecting");
        } else if (data.monitors().isEmpty()) {
            drawCentered(context, "screen.automation-watchdog.empty");
        } else {
            renderList(context, data, mouseX, mouseY, bodyTop, bodyBottom);
        }

        context.fill(0, this.height - FOOTER_HEIGHT, this.width, this.height, WatchdogUi.BG_HEADER);
        context.fill(0, this.height - FOOTER_HEIGHT, this.width,
                this.height - FOOTER_HEIGHT + 1, WatchdogUi.BORDER);

        super.render(context, mouseX, mouseY, delta);
    }

    private void drawCentered(DrawContext ctx, String key) {
        Text msg = Text.translatable(key);
        int tw = this.textRenderer.getWidth(msg);
        ctx.drawTextWithShadow(this.textRenderer, msg,
                (this.width - tw) / 2, this.height / 2, WatchdogUi.TEXT_SECONDARY);
    }

    private void renderList(DrawContext ctx, StatusResponsePayload data,
                             int mouseX, int mouseY, int top, int bottom) {
        int totalHeight = data.monitors().size() * (CARD_HEIGHT + CARD_GAP);
        int visibleHeight = bottom - top;
        int maxScroll = Math.max(0, totalHeight - visibleHeight);
        if (scrollOffset > maxScroll) scrollOffset = maxScroll;
        if (scrollOffset < 0) scrollOffset = 0;

        ctx.enableScissor(MARGIN, top, this.width - MARGIN, bottom);

        int y = top - scrollOffset;
        for (StatusResponsePayload.MonitorSnapshot m : data.monitors()) {
            if (y + CARD_HEIGHT >= top && y <= bottom) {
                boolean hovered = mouseX >= MARGIN && mouseX < this.width - MARGIN
                        && mouseY >= y && mouseY < y + CARD_HEIGHT
                        && mouseY >= top && mouseY < bottom;

                WatchdogUi.card(ctx, MARGIN, y, this.width - 2 * MARGIN, CARD_HEIGHT, hovered);

                WatchdogUi.statusDot(ctx, MARGIN + 10, y + 12,
                        WatchdogUi.statusColor(m.status()));

                ctx.drawTextWithShadow(this.textRenderer,
                        Text.literal(m.name()), MARGIN + 28, y + 6, WatchdogUi.TEXT_PRIMARY);

                String typeStr = m.type().toUpperCase();
                int typeW = this.textRenderer.getWidth(typeStr) + 10;
                int typeX = MARGIN + 28;
                int typeY = y + 22;
                ctx.fill(typeX, typeY, typeX + typeW, typeY + 12, 0x40000000);
                ctx.drawBorder(typeX, typeY, typeW, 12, 0xFF444450);
                ctx.drawTextWithShadow(this.textRenderer, Text.literal(typeStr),
                        typeX + 5, typeY + 2, WatchdogUi.TEXT_SECONDARY);

                String loc = m.dimension().replace("minecraft:", "")
                        + " · " + m.pos().toShortString();
                ctx.drawTextWithShadow(this.textRenderer, Text.literal(loc),
                        typeX + typeW + 10, y + 24, WatchdogUi.TEXT_MUTED);

                String status = m.status();
                int badgeW = this.textRenderer.getWidth(status) + 12;
                WatchdogUi.statusBadge(ctx, this.textRenderer,
                        this.width - MARGIN - badgeW - 10, y + 15, status);
            }
            y += CARD_HEIGHT + CARD_GAP;
        }

        ctx.disableScissor();

        if (maxScroll > 0) {
            int trackX = this.width - MARGIN + 2;
            int thumbH = Math.max(20, (int)(visibleHeight * (visibleHeight / (double) totalHeight)));
            int thumbY = top + (int)((visibleHeight - thumbH) * (scrollOffset / (double) maxScroll));
            ctx.fill(trackX, top, trackX + 4, bottom, 0x40000000);
            ctx.fill(trackX, thumbY, trackX + 4, thumbY + thumbH, WatchdogUi.TEXT_ACCENT);
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        StatusResponsePayload data = ClientDataCache.get();
        if (data != null && !data.monitors().isEmpty()) {
            int top = HEADER_HEIGHT + 8;
            int bottom = this.height - FOOTER_HEIGHT - 8;
            if (mouseY >= top && mouseY < bottom) {
                int y = top - scrollOffset;
                for (StatusResponsePayload.MonitorSnapshot m : data.monitors()) {
                    if (mouseX >= MARGIN && mouseX < this.width - MARGIN
                            && mouseY >= y && mouseY < y + CARD_HEIGHT) {
                        MinecraftClient.getInstance().setScreen(new MonitorScreen(m.name()));
                        return true;
                    }
                    y += CARD_HEIGHT + CARD_GAP;
                }
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY,
                                  double horizontalAmount, double verticalAmount) {
        scrollOffset -= (int)(verticalAmount * 20);
        return true;
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}