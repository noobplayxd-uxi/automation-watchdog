package com.noobplayz.automationwatchdog.client;

import com.noobplayz.automationwatchdog.client.ui.WatchdogUi;
import com.noobplayz.automationwatchdog.data.ConfigManager;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

public class SettingsScreen extends Screen {
    private static final int MARGIN = 16;
    private static final int HEADER_HEIGHT = 44;
    private static final int FOOTER_HEIGHT = 32;

    public SettingsScreen() {
        super(Text.translatable("screen.automation-watchdog.settings.title"));
    }

    @Override
    protected void init() {
        super.init();
        // Reload from disk so we show current values (works in singleplayer)
        ConfigManager.load();

        int btnY = this.height - FOOTER_HEIGHT + 6;
        this.addDrawableChild(ButtonWidget.builder(
                Text.translatable("screen.automation-watchdog.button.back"),
                b -> MinecraftClient.getInstance().setScreen(new DashboardScreen())
        ).dimensions(this.width / 2 - 40, btnY, 80, 20).build());
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        context.fill(0, 0, this.width, this.height, WatchdogUi.BG_SCREEN);

        WatchdogUi.headerBar(context, this.textRenderer, this.width,
                "Settings", "Read-only — edit config file to change");

        int panelW = Math.min(this.width - 2 * MARGIN, 460);
        int panelX = (this.width - panelW) / 2;
        int y = HEADER_HEIGHT + 12;

        WatchdogUi.sectionHeader(context, this.textRenderer, panelX + 16, y,
                "Current Configuration");
        y += 14;

        var cfg = ConfigManager.getConfig();
        String[][] rows = {
                {"Check Interval", cfg.checkIntervalTicks + " ticks"},
                {"Farm Idle Warning", cfg.farmIdleWarnChecks + " checks"},
                {"Farm Idle Alert", cfg.farmIdleAlertChecks + " checks"},
                {"Storage Warn %", cfg.storageWarnPercent + "%"},
                {"Storage Alert %", cfg.storageFullPercent + "%"},
                {"Registered Targets", String.valueOf(cfg.targets.size())}
        };

        int panelH = rows.length * 18 + 12;
        WatchdogUi.panel(context, panelX, y, panelW, panelH);

        for (int i = 0; i < rows.length; i++) {
            int rowY = y + 6 + i * 18;
            context.drawTextWithShadow(this.textRenderer, Text.literal(rows[i][0]),
                    panelX + 16, rowY, WatchdogUi.TEXT_SECONDARY);
            context.drawTextWithShadow(this.textRenderer, Text.literal(rows[i][1]),
                    panelX + panelW / 2, rowY, WatchdogUi.TEXT_PRIMARY);
        }
        y += panelH + 12;

        WatchdogUi.panel(context, panelX, y, panelW, 48);
        context.drawTextWithShadow(this.textRenderer,
                Text.translatable("screen.automation-watchdog.settings.hint"),
                panelX + 16, y + 8, WatchdogUi.TEXT_SECONDARY);
        context.drawTextWithShadow(this.textRenderer,
                Text.literal("config/automation-watchdog.json"),
                panelX + 16, y + 24, WatchdogUi.TEXT_ACCENT);

        context.fill(0, this.height - FOOTER_HEIGHT, this.width, this.height, WatchdogUi.BG_HEADER);
        context.fill(0, this.height - FOOTER_HEIGHT, this.width,
                this.height - FOOTER_HEIGHT + 1, WatchdogUi.BORDER);

        super.render(context, mouseX, mouseY, delta);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}