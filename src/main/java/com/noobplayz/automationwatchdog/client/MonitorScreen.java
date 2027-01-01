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
import net.minecraft.nbt.NbtCompound;
import net.minecraft.text.Text;

import java.util.AbstractMap;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class MonitorScreen extends Screen {
    private final String monitorName;
    private static final int MARGIN = 16;
    private static final int HEADER_HEIGHT = 44;
    private static final int FOOTER_HEIGHT = 32;

    public MonitorScreen(String monitorName) {
        super(Text.translatable("screen.automation-watchdog.monitor.title", monitorName));
        this.monitorName = monitorName;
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
        ).dimensions(this.width / 2 - 90, btnY, 80, 20).build());

        this.addDrawableChild(ButtonWidget.builder(
                Text.translatable("screen.automation-watchdog.button.history"),
                b -> MinecraftClient.getInstance().setScreen(new HistoryScreen())
        ).dimensions(this.width / 2 + 10, btnY, 80, 20).build());
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        context.fill(0, 0, this.width, this.height, WatchdogUi.BG_SCREEN);

        StatusResponsePayload data = ClientDataCache.get();
        StatusResponsePayload.MonitorSnapshot snap = null;
        if (data != null) {
            for (var m : data.monitors()) {
                if (m.name().equals(monitorName)) { snap = m; break; }
            }
        }

        String subtitle = snap == null ? "Not found" : snap.type().toUpperCase();
        WatchdogUi.headerBar(context, this.textRenderer, this.width, monitorName, subtitle);

        if (snap == null) {
            context.drawCenteredTextWithShadow(this.textRenderer,
                    Text.translatable("screen.automation-watchdog.disconnected"),
                    this.width / 2, this.height / 2, WatchdogUi.TEXT_MUTED);
        } else {
            int panelW = Math.min(this.width - 2 * MARGIN, 480);
            int panelX = (this.width - panelW) / 2;
            int y = HEADER_HEIGHT + 12;

            context.drawTextWithShadow(this.textRenderer,
                    Text.literal("Status"), panelX + 16, y + 2, WatchdogUi.TEXT_SECONDARY);
            int badgeW = this.textRenderer.getWidth(snap.status()) + 12;
            WatchdogUi.statusBadge(context, this.textRenderer,
                    panelX + panelW - badgeW - 16, y, snap.status());
            y += 24;

            String ownerDisplay = formatOwner(snap.extra());
            y = drawSection(context, panelX, panelW, y, "Location", new String[][]{
                    {"Dimension", snap.dimension()},
                    {"Position", snap.pos().toShortString()},
                    {"Label", snap.label().isEmpty() ? "—" : snap.label()},
                    {"Owner", ownerDisplay}
            });

            if ("region".equals(snap.type())) {
                y = drawRegionMetrics(context, panelX, panelW, y, snap);
            } else {
                y = drawMetricsSection(context, panelX, panelW, y, snap);
            }
        }

        context.fill(0, this.height - FOOTER_HEIGHT, this.width, this.height, WatchdogUi.BG_HEADER);
        context.fill(0, this.height - FOOTER_HEIGHT, this.width,
                this.height - FOOTER_HEIGHT + 1, WatchdogUi.BORDER);

        super.render(context, mouseX, mouseY, delta);
    }

    private String formatOwner(NbtCompound extra) {
        String ownerUuid = extra.getString("owner");
        String ownerName = extra.getString("ownerName");
        if (ownerUuid.isEmpty()) return "—";
        MinecraftClient client = MinecraftClient.getInstance();
        boolean isSelf = client.player != null
                && ownerUuid.equals(client.player.getUuidAsString());
        if (isSelf) {
            return ownerName.isEmpty() ? "You" : ownerName + " (you)";
        }
        return ownerName.isEmpty() ? "Another player" : ownerName;
    }

    private int drawSection(DrawContext ctx, int x, int w, int y, String label, String[][] rows) {
        WatchdogUi.sectionHeader(ctx, this.textRenderer, x + 16, y, label);
        y += 14;
        int panelH = rows.length * 18 + 8;
        WatchdogUi.panel(ctx, x, y, w, panelH);
        for (int i = 0; i < rows.length; i++) {
            int rowY = y + 6 + i * 18;
            ctx.drawTextWithShadow(this.textRenderer,
                    Text.literal(rows[i][0]), x + 16, rowY, WatchdogUi.TEXT_SECONDARY);
            ctx.drawTextWithShadow(this.textRenderer,
                    Text.literal(rows[i][1]), x + w / 2, rowY, WatchdogUi.TEXT_PRIMARY);
        }
        return y + panelH + 12;
    }

    private int drawMetricsSection(DrawContext ctx, int x, int w, int y,
                                    StatusResponsePayload.MonitorSnapshot snap) {
        var extra = snap.extra();
        List<String[]> rows = new ArrayList<>();
        switch (snap.type()) {
            case "farm" -> {
                if (extra.contains("itemCount")) {
                    rows.add(new String[]{"Item Count", String.valueOf(extra.getInt("itemCount"))});
                    rows.add(new String[]{"Stalled Checks", String.valueOf(extra.getInt("stalledChecks"))});
                }
            }
            case "storage" -> {
                if (extra.contains("fill")) {
                    rows.add(new String[]{"Fill",
                            String.format("%.1f%%", extra.getFloat("fill") * 100f)});
                }
            }
            case "production" -> {
                if (extra.contains("rate")) {
                    rows.add(new String[]{"Items / hour",
                            String.format("%.1f", extra.getDouble("rate"))});
                }
            }
            case "activity" -> {
                if (extra.contains("hasInput")) {
                    rows.add(new String[]{"Has Input", extra.getBoolean("hasInput") ? "Yes" : "No"});
                    rows.add(new String[]{"Has Fuel", extra.getBoolean("hasFuel") ? "Yes" : "No"});
                    rows.add(new String[]{"Lit", extra.getBoolean("isLit") ? "Yes" : "No"});
                }
            }
        }
        if (rows.isEmpty()) {
            WatchdogUi.sectionHeader(ctx, this.textRenderer, x + 16, y, "Metrics");
            y += 14;
            WatchdogUi.panel(ctx, x, y, w, 32);
            ctx.drawTextWithShadow(this.textRenderer,
                    Text.literal("No metrics available for this monitor type"),
                    x + 16, y + 12, WatchdogUi.TEXT_MUTED);
            return y + 32;
        }
        return drawSection(ctx, x, w, y, "Metrics", rows.toArray(new String[0][]));
    }

    private int drawRegionMetrics(DrawContext ctx, int x, int w, int y,
                                   StatusResponsePayload.MonitorSnapshot snap) {
        var extra = snap.extra();
        int total = extra.getInt("totalBlocks");
        String suggestion = extra.getString("suggestedType");
        long volume = extra.getLong("regionVolume");

        List<String[]> summary = new ArrayList<>();
        summary.add(new String[]{"Volume", volume + " blocks"});
        summary.add(new String[]{"Scanned", total + " blocks"});
        summary.add(new String[]{"Suggested Type", suggestion});
        y = drawSection(ctx, x, w, y, "Region", summary.toArray(new String[0][]));

        NbtCompound blockCounts = extra.getCompound("blockCounts");
        List<Map.Entry<String, Integer>> entries = new ArrayList<>();
        for (String key : blockCounts.getKeys()) {
            entries.add(new AbstractMap.SimpleEntry<>(key, blockCounts.getInt(key)));
        }
        entries.sort((a, b) -> b.getValue().compareTo(a.getValue()));

        WatchdogUi.sectionHeader(ctx, this.textRenderer, x + 16, y,
                "Block Breakdown (" + entries.size() + " types)");
        y += 14;

        int remaining = (this.height - FOOTER_HEIGHT - 12 - y) / 16;
        int show = Math.min(Math.min(entries.size(), 14), Math.max(0, remaining));
        if (show == 0) return y;
        int panelH = show * 16 + 8;
        WatchdogUi.panel(ctx, x, y, w, panelH);

        for (int i = 0; i < show; i++) {
            var e = entries.get(i);
            int rowY = y + 4 + i * 16;
            String name = e.getKey().replace("minecraft:", "");
            ctx.drawTextWithShadow(this.textRenderer,
                    Text.literal(name), x + 16, rowY, WatchdogUi.TEXT_PRIMARY);
            String countStr = String.valueOf(e.getValue());
            int countW = this.textRenderer.getWidth(countStr);
            ctx.drawTextWithShadow(this.textRenderer,
                    Text.literal(countStr),
                    x + w - 16 - countW, rowY, WatchdogUi.TEXT_ACCENT);
        }
        y += panelH + 12;
        if (entries.size() > show) {
            ctx.drawTextWithShadow(this.textRenderer,
                    Text.literal("… and " + (entries.size() - show) + " more types"),
                    x + 16, y, WatchdogUi.TEXT_MUTED);
            y += 12;
        }
        return y;
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}