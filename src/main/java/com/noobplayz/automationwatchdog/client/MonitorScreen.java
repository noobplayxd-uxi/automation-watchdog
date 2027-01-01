package com.noobplayz.automationwatchdog.client;

import com.noobplayz.automationwatchdog.client.ui.WatchdogUi;
import com.noobplayz.automationwatchdog.net.NetworkHandler;
import com.noobplayz.automationwatchdog.net.StatusResponsePayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.block.Block;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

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
        if (isSelf) return ownerName.isEmpty() ? "You" : ownerName + " (you)";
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

    /** Draws a row where the value has its own color (used for red unexpected-item warnings). */
    private int drawSectionColored(DrawContext ctx, int x, int w, int y, String label,
                                    String[][] rows, int[] valueColors) {
        WatchdogUi.sectionHeader(ctx, this.textRenderer, x + 16, y, label);
        y += 14;
        int panelH = rows.length * 18 + 8;
        WatchdogUi.panel(ctx, x, y, w, panelH);
        for (int i = 0; i < rows.length; i++) {
            int rowY = y + 6 + i * 18;
            ctx.drawTextWithShadow(this.textRenderer,
                    Text.literal(rows[i][0]), x + 16, rowY, WatchdogUi.TEXT_SECONDARY);
            int color = (valueColors != null && i < valueColors.length)
                    ? valueColors[i] : WatchdogUi.TEXT_PRIMARY;
            ctx.drawTextWithShadow(this.textRenderer,
                    Text.literal(rows[i][1]), x + w / 2, rowY, color);
        }
        return y + panelH + 12;
    }

    private int drawMetricsSection(DrawContext ctx, int x, int w, int y,
                                    StatusResponsePayload.MonitorSnapshot snap) {
        var extra = snap.extra();
        List<String[]> rows = new ArrayList<>();
        List<Integer> colors = new ArrayList<>();

        switch (snap.type()) {
            case "farm" -> {
                if (extra.contains("itemCount")) {
                    rows.add(new String[]{"Item Count", String.valueOf(extra.getInt("itemCount"))});
                    colors.add(WatchdogUi.TEXT_PRIMARY);
                    rows.add(new String[]{"Stalled Checks", String.valueOf(extra.getInt("stalledChecks"))});
                    colors.add(WatchdogUi.TEXT_PRIMARY);
                }
                if (extra.getBoolean("unexpectedItems")) {
                    rows.add(new String[]{"Unexpected Items", "YES"});
                    colors.add(WatchdogUi.ALERT);
                }
            }
            case "storage" -> {
                if (extra.contains("fill")) {
                    rows.add(new String[]{"Fill",
                            String.format("%.1f%%", extra.getFloat("fill") * 100f)});
                    colors.add(WatchdogUi.TEXT_PRIMARY);
                }
                if (extra.getBoolean("unexpectedItems")) {
                    rows.add(new String[]{"Unexpected Items", "YES"});
                    colors.add(WatchdogUi.ALERT);
                }
            }
            case "production" -> {
                if (extra.contains("rate")) {
                    rows.add(new String[]{"Items / hour",
                            String.format("%.1f", extra.getDouble("rate"))});
                    colors.add(WatchdogUi.TEXT_PRIMARY);
                }
            }
            case "activity" -> {
                if (extra.contains("hasInput")) {
                    rows.add(new String[]{"Has Input", extra.getBoolean("hasInput") ? "Yes" : "No"});
                    colors.add(WatchdogUi.TEXT_PRIMARY);
                    rows.add(new String[]{"Has Fuel", extra.getBoolean("hasFuel") ? "Yes" : "No"});
                    colors.add(WatchdogUi.TEXT_PRIMARY);
                    rows.add(new String[]{"Lit", extra.getBoolean("isLit") ? "Yes" : "No"});
                    colors.add(WatchdogUi.TEXT_PRIMARY);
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

        int[] colorArr = colors.stream().mapToInt(Integer::intValue).toArray();
        return drawSectionColored(ctx, x, w, y, "Metrics",
                rows.toArray(new String[0][]), colorArr);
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

        int rowH = 20;
        int available = (this.height - FOOTER_HEIGHT - 8 - y);
        int maxRows = Math.max(0, available / rowH - 1);
        int show = Math.min(entries.size(), maxRows);
        if (show <= 0) return y;

        int panelH = show * rowH + 8;
        WatchdogUi.panel(ctx, x, y, w, panelH);

        ctx.enableScissor(x, y, x + w, y + panelH);
        for (int i = 0; i < show; i++) {
            var e = entries.get(i);
            int rowY = y + 4 + i * rowH;

            ItemStack iconStack = getItemStack(e.getKey());
            if (!iconStack.isEmpty()) {
                ctx.drawItem(iconStack, x + 16, rowY + 2);
            }

            String name = e.getKey().replace("minecraft:", "");
            ctx.drawTextWithShadow(this.textRenderer,
                    Text.literal(name), x + 38, rowY + 7, WatchdogUi.TEXT_PRIMARY);

            String countStr = String.valueOf(e.getValue());
            int countW = this.textRenderer.getWidth(countStr);
            ctx.drawTextWithShadow(this.textRenderer,
                    Text.literal(countStr),
                    x + w - 16 - countW, rowY + 7, WatchdogUi.TEXT_ACCENT);
        }
        ctx.disableScissor();

        y += panelH + 8;
        if (entries.size() > show) {
            ctx.drawTextWithShadow(this.textRenderer,
                    Text.literal("… and " + (entries.size() - show) + " more types"),
                    x + 16, y, WatchdogUi.TEXT_MUTED);
            y += 12;
        }
        return y;
    }

    private ItemStack getItemStack(String blockId) {
        Identifier id = Identifier.tryParse(blockId);
        if (id == null) return ItemStack.EMPTY;
        Block block = Registries.BLOCK.get(id);
        Item item = block.asItem();
        if (item == Items.AIR) return ItemStack.EMPTY;
        return new ItemStack(item);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}