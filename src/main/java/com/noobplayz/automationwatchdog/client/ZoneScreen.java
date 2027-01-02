package com.noobplayz.automationwatchdog.client;

import com.noobplayz.automationwatchdog.client.ui.WatchdogUi;
import com.noobplayz.automationwatchdog.core.WatchdogZone;
import com.noobplayz.automationwatchdog.net.ZoneNetworkHandler;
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
import net.minecraft.network.PacketByteBuf;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

public class ZoneScreen extends Screen {
    private static final int HEADER_H = 44;
    private static final int FOOTER_H = 32;
    private static final int MARGIN = 8;
    private static final int GHOST_SLOTS = 5;
    private static final int SLOT_SIZE = 18;
    private static final int ROW_H = 20;

    private String selectedZoneId = "";
    private BlockPos selectedContainer = null;
    private int leftScroll = 0;

    public ZoneScreen() {
        super(Text.literal("Automation Watchdog"));
    }

    @Override
    protected void init() {
        super.init();
        ClientPlayNetworking.send(ZoneNetworkHandler.REQUEST_ZONE_ID, PacketByteBufs.empty());

        // Rescan button
        int headerY = 8;
        this.addDrawableChild(ButtonWidget.builder(
                Text.literal("Re-Scan"),
                b -> {
                    WatchdogZone z = current();
                    if (z != null) {
                        PacketByteBuf buf = PacketByteBufs.create();
                        buf.writeString(z.id);
                        ClientPlayNetworking.send(ZoneNetworkHandler.RESCAN_ZONE_ID, buf);
                    }
                }
        ).dimensions(this.width - 180, headerY, 70, 20).build());

        this.addDrawableChild(ButtonWidget.builder(
                Text.literal("X"),
                b -> this.close()
        ).dimensions(this.width - 40, headerY, 20, 20).build());
    }

    private WatchdogZone current() {
        Map<String, WatchdogZone> all = ClientZoneCache.getAll();
        if (all.isEmpty()) return null;
        if (selectedZoneId.isEmpty() || !all.containsKey(selectedZoneId)) {
            selectedZoneId = all.keySet().iterator().next();
        }
        return all.get(selectedZoneId);
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        ctx.fill(0, 0, this.width, this.height, WatchdogUi.BG_SCREEN);

        WatchdogZone zone = current();

        // Header
        ctx.fill(0, 0, this.width, HEADER_H, WatchdogUi.BG_HEADER);
        ctx.fill(0, HEADER_H, this.width, HEADER_H + 1, WatchdogUi.BORDER_ACCENT);
        ctx.drawTextWithShadow(this.textRenderer, Text.literal("Automation Watchdog"),
                12, 8, WatchdogUi.TEXT_PRIMARY);

        if (zone != null) {
            String zoneLabel = "Zone: [ " + zone.name + " ]";
            int zw = this.textRenderer.getWidth(zoneLabel);
            ctx.drawTextWithShadow(this.textRenderer, Text.literal(zoneLabel),
                    this.width - 200 - zw, 14, WatchdogUi.TEXT_ACCENT);
        }

        // Body
        if (zone == null) {
            ctx.drawCenteredTextWithShadow(this.textRenderer,
                    Text.literal("No zones yet. Use /watchdog zone create <name>"),
                    this.width / 2, this.height / 2, WatchdogUi.TEXT_MUTED);
            super.render(ctx, mouseX, mouseY, delta);
            return;
        }

        int leftW = Math.min(280, (int)(this.width * 0.4));
        int rightX = MARGIN + leftW + 4;
        int rightW = this.width - rightX - MARGIN;
        int bodyTop = HEADER_H + 6;
        int bodyBot = this.height - FOOTER_H;

        // Left panel
        ctx.fill(MARGIN, bodyTop, MARGIN + leftW, bodyBot, WatchdogUi.BG_PANEL);
        ctx.drawBorder(MARGIN, bodyTop, leftW, bodyBot - bodyTop, WatchdogUi.BORDER);
        renderLeftPanel(ctx, zone, MARGIN + 8, bodyTop + 6, leftW - 16, bodyBot - bodyTop - 12, mouseX, mouseY);

        // Right panel
        ctx.fill(rightX, bodyTop, rightX + rightW, bodyBot, WatchdogUi.BG_PANEL);
        ctx.drawBorder(rightX, bodyTop, rightW, bodyBot - bodyTop, WatchdogUi.BORDER);
        renderRightPanel(ctx, zone, rightX + 10, bodyTop + 6, rightW - 20, mouseX, mouseY);

        // Footer
        ctx.fill(0, this.height - FOOTER_H, this.width, this.height, WatchdogUi.BG_HEADER);
        ctx.fill(0, this.height - FOOTER_H, this.width,
                this.height - FOOTER_H + 1, WatchdogUi.BORDER);
        ctx.drawTextWithShadow(this.textRenderer,
                Text.literal("§7F9 = open · ESC = close · /watchdog help for commands"),
                8, this.height - FOOTER_H + 10, WatchdogUi.TEXT_MUTED);

        super.render(ctx, mouseX, mouseY, delta);
    }

    private void renderLeftPanel(DrawContext ctx, WatchdogZone zone, int x, int y, int w, int h,
                                  int mouseX, int mouseY) {
        int curY = y - leftScroll;

        // CONTAINERS
        ctx.drawTextWithShadow(this.textRenderer,
                Text.literal("CONTAINERS (" + zone.containers.size() + ")"),
                x, curY, WatchdogUi.TEXT_ACCENT);
        curY += 14;

        for (int i = 0; i < zone.containers.size(); i++) {
            BlockPos cp = zone.containers.get(i);
            if (curY + ROW_H > y + h) break;

            boolean selected = cp.equals(selectedContainer);
            boolean hovered = inBounds(mouseX, mouseY, x, curY, w, ROW_H - 2);

            if (selected) ctx.fill(x - 2, curY - 1, x + w + 2, curY + ROW_H - 3, 0x40FFFFFF);
            else if (hovered) ctx.fill(x - 2, curY - 1, x + w + 2, curY + ROW_H - 3, 0x20FFFFFF);

            ctx.fill(x, curY + 4, x + 8, curY + 12,
                    selected ? WatchdogUi.BORDER_ACCENT : WatchdogUi.TEXT_MUTED);
            String label = getContainerName(zone, cp) + " " + cp.toShortString();
            ctx.drawTextWithShadow(this.textRenderer,
                    Text.literal(label), x + 14, curY + 4, WatchdogUi.TEXT_PRIMARY);
            curY += ROW_H;
        }
        curY += 6;

        // ZONE SUMMARY
        ctx.drawTextWithShadow(this.textRenderer, Text.literal("ZONE SUMMARY"),
                x, curY, WatchdogUi.TEXT_ACCENT);
        curY += 14;
        long total = zone.volume();
        int redstone = 0;
        for (Map.Entry<String, Integer> e : zone.blockSummary.entrySet()) {
            if (e.getKey().contains("redstone")) redstone += e.getValue();
        }
        curY = drawSummaryRow(ctx, x, curY, "Total Blocks", String.valueOf(total));
        curY = drawSummaryRow(ctx, x, curY, "Loaded", String.valueOf(zone.loadedBlocks));
        curY = drawSummaryRow(ctx, x, curY, "Air", String.valueOf(zone.airBlocks));
        curY = drawSummaryRow(ctx, x, curY, "Containers", String.valueOf(zone.containers.size()));
        curY = drawSummaryRow(ctx, x, curY, "Redstone", String.valueOf(redstone));
        curY += 6;

        // BLOCK BREAKDOWN
        ctx.drawTextWithShadow(this.textRenderer,
                Text.literal("BLOCK BREAKDOWN (" + zone.blockSummary.size() + ")"),
                x, curY, WatchdogUi.TEXT_ACCENT);
        curY += 14;

        List<Map.Entry<String, Integer>> sorted = new ArrayList<>(zone.blockSummary.entrySet());
        sorted.sort((a, b) -> b.getValue().compareTo(a.getValue()));

        for (Map.Entry<String, Integer> e : sorted) {
            if (curY + ROW_H > y + h) break;
            ItemStack icon = itemFromBlockId(e.getKey());
            if (!icon.isEmpty()) ctx.drawItem(icon, x, curY + 2);
            String name = e.getKey().replace("minecraft:", "");
            ctx.drawTextWithShadow(this.textRenderer,
                    Text.literal(name), x + 20, curY + 6, WatchdogUi.TEXT_PRIMARY);
            String countStr = String.valueOf(e.getValue());
            int cw = this.textRenderer.getWidth(countStr);
            ctx.drawTextWithShadow(this.textRenderer,
                    Text.literal(countStr), x + w - cw, curY + 6, WatchdogUi.TEXT_ACCENT);
            curY += ROW_H;
        }
    }

    private int drawSummaryRow(DrawContext ctx, int x, int y, String k, String v) {
        ctx.drawTextWithShadow(this.textRenderer, Text.literal(k),
                x, y, WatchdogUi.TEXT_SECONDARY);
        int vw = this.textRenderer.getWidth(v);
        ctx.drawTextWithShadow(this.textRenderer, Text.literal(v),
                x + 200 - vw, y, WatchdogUi.TEXT_PRIMARY);
        return y + 12;
    }

    private void renderRightPanel(DrawContext ctx, WatchdogZone zone, int x, int y, int w,
                                   int mouseX, int mouseY) {
        if (selectedContainer == null || !zone.containers.contains(selectedContainer)) {
            ctx.drawTextWithShadow(this.textRenderer,
                    Text.literal("SELECTED: (click a container on the left)"),
                    x, y, WatchdogUi.TEXT_MUTED);
        } else {
            ctx.drawTextWithShadow(this.textRenderer,
                    Text.literal("SELECTED: " + getContainerName(zone, selectedContainer)
                            + " @ " + selectedContainer.toShortString()),
                    x, y, WatchdogUi.TEXT_PRIMARY);
        }
        int curY = y + 18;

        // Status line
        ctx.drawTextWithShadow(this.textRenderer,
                Text.literal("Status:"), x, curY, WatchdogUi.TEXT_SECONDARY);
        WatchdogUi.statusBadge(ctx, this.textRenderer, x + 50, curY - 2, "OK");
        ctx.drawTextWithShadow(this.textRenderer,
                Text.literal("Cooldown:"), x + 110, curY, WatchdogUi.TEXT_SECONDARY);
        ctx.drawTextWithShadow(this.textRenderer,
                Text.literal(zone.cooldownSeconds + "s"), x + 170, curY, WatchdogUi.TEXT_ACCENT);
        curY += 20;

        // Separator
        ctx.fill(x, curY, x + w, curY + 1, WatchdogUi.BORDER);
        curY += 6;

        // GHOST WHITELIST
        ctx.drawTextWithShadow(this.textRenderer,
                Text.literal("ALLOWED ITEMS (Ghost Filter):"),
                x, curY, WatchdogUi.TEXT_ACCENT);
        curY += 14;

        List<String> wl = selectedContainer != null
                ? zone.chestWhitelists.getOrDefault(selectedContainer, new ArrayList<>())
                : new ArrayList<>();

        int slotY = curY;
        for (int i = 0; i < GHOST_SLOTS; i++) {
            int slotX = x + i * (SLOT_SIZE + 4);
            String itemId = i < wl.size() ? wl.get(i) : "";
            renderGhostSlot(ctx, slotX, slotY, itemId, mouseX, mouseY);
        }
        curY += SLOT_SIZE + 4;

        ctx.drawTextWithShadow(this.textRenderer,
                Text.literal("§7L-Click cursor item = add · R-Click = clear"),
                x, curY, WatchdogUi.TEXT_MUTED);
        curY += 16;

        if (wl.size() > GHOST_SLOTS) {
            ctx.drawTextWithShadow(this.textRenderer,
                    Text.literal("§7… and " + (wl.size() - GHOST_SLOTS) + " more"),
                    x, curY, WatchdogUi.TEXT_MUTED);
            curY += 12;
        }

        ctx.fill(x, curY, x + w, curY + 1, WatchdogUi.BORDER);
        curY += 6;

        // RULES
        ctx.drawTextWithShadow(this.textRenderer, Text.literal("RULES:"),
                x, curY, WatchdogUi.TEXT_ACCENT);
        curY += 14;

        curY = renderRule(ctx, zone, "wrongItemAlert", "Wrong-item alert", x, curY, mouseX, mouseY);
        curY = renderRule(ctx, zone, "entityAlert", "Entity alert", x, curY, mouseX, mouseY);
        curY = renderRule(ctx, zone, "fullAlert", ">90% full alert", x, curY, mouseX, mouseY);
        curY = renderRule(ctx, zone, "missingBlockAlert", "Missing block", x, curY, mouseX, mouseY);
    }

    private int renderRule(DrawContext ctx, WatchdogZone zone, String key, String label,
                            int x, int y, int mouseX, int mouseY) {
        boolean checked = switch (key) {
            case "wrongItemAlert" -> zone.wrongItemAlert;
            case "entityAlert" -> zone.entityAlert;
            case "fullAlert" -> zone.fullAlert;
            case "missingBlockAlert" -> zone.missingBlockAlert;
            default -> false;
        };
        boolean hovered = inBounds(mouseX, mouseY, x, y, 200, 14);
        ctx.fill(x, y, x + 12, y + 12, hovered ? 0xFF303040 : 0xFF181820);
        ctx.drawBorder(x, y, 12, 12, checked ? WatchdogUi.BORDER_ACCENT : WatchdogUi.BORDER);
        if (checked) ctx.fill(x + 3, y + 3, x + 9, y + 9, WatchdogUi.TEXT_ACCENT);
        ctx.drawTextWithShadow(this.textRenderer, Text.literal(label),
                x + 18, y + 2, WatchdogUi.TEXT_PRIMARY);
        return y + 16;
    }

    private void renderGhostSlot(DrawContext ctx, int x, int y, String itemId,
                                   int mouseX, int mouseY) {
        boolean hovered = inBounds(mouseX, mouseY, x, y, SLOT_SIZE, SLOT_SIZE);
        ctx.fill(x, y, x + SLOT_SIZE, y + SLOT_SIZE,
                hovered ? 0xFF303040 : 0xFF181820);
        ctx.drawBorder(x, y, SLOT_SIZE, SLOT_SIZE,
                hovered ? WatchdogUi.BORDER_ACCENT : WatchdogUi.BORDER);
        if (itemId != null && !itemId.isEmpty()) {
            Identifier id = Identifier.tryParse(itemId);
            if (id != null) {
                Item item = Registries.ITEM.get(id);
                if (item != Items.AIR) ctx.drawItem(new ItemStack(item), x + 1, y + 1);
            }
        }
    }

    private String getContainerName(WatchdogZone zone, BlockPos pos) {
        MinecraftClient c = MinecraftClient.getInstance();
        if (c.world == null) return "Container";
        String n = c.world.getBlockState(pos).getBlock().getName().getString();
        return n;
    }

    private ItemStack itemFromBlockId(String id) {
        Identifier ident = Identifier.tryParse(id);
        if (ident == null) return ItemStack.EMPTY;
        Block b = Registries.BLOCK.get(ident);
        Item item = b.asItem();
        if (item == Items.AIR) return ItemStack.EMPTY;
        return new ItemStack(item);
    }

    private boolean inBounds(int mx, int my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        WatchdogZone zone = current();
        if (zone == null) return super.mouseClicked(mouseX, mouseY, button);

        int leftW = Math.min(280, (int)(this.width * 0.4));
        int rightX = MARGIN + leftW + 4;
        int bodyTop = HEADER_H + 6;
        int bodyBot = this.height - FOOTER_H;

        // Left panel clicks — containers
        if (mouseX >= MARGIN && mouseX < MARGIN + leftW
                && mouseY >= bodyTop && mouseY < bodyBot) {
            int curY = bodyTop + 6 - leftScroll + 14;
            for (BlockPos cp : zone.containers) {
                if (inBounds((int)mouseX, (int)mouseY, MARGIN + 8, curY, leftW - 16, ROW_H - 2)) {
                    selectedContainer = cp;
                    return true;
                }
                curY += ROW_H;
            }
        }

        // Right panel clicks — ghost slots
        if (mouseX >= rightX && mouseX < this.width - MARGIN
                && mouseY >= bodyTop && mouseY < bodyBot && selectedContainer != null) {
            int panelX = rightX + 10;
            int curY = bodyTop + 6 + 18 + 20 + 6;
            curY += 14;  // after ALLOWED ITEMS header
            int slotY = curY;
            for (int i = 0; i < GHOST_SLOTS; i++) {
                int slotX = panelX + i * (SLOT_SIZE + 4);
                if (inBounds((int)mouseX, (int)mouseY, slotX, slotY, SLOT_SIZE, SLOT_SIZE)) {
                    handleGhostSlotClick(zone, i, button == 1);
                    return true;
                }
            }
        }

        return super.mouseClicked(mouseX, mouseY, button);
    }

    private void handleGhostSlotClick(WatchdogZone zone, int slotIndex, boolean rightClick) {
        if (selectedContainer == null) return;
        MinecraftClient c = MinecraftClient.getInstance();
        if (c.player == null) return;

        List<String> wl = zone.chestWhitelists.getOrDefault(selectedContainer, new ArrayList<>());
        String itemId = "";

        if (!rightClick) {
            ItemStack cursor = c.player.currentScreenHandler.getCursorStack();
            if (!cursor.isEmpty()) {
                itemId = Registries.ITEM.getId(cursor.getItem()).toString();
            }
        }

        PacketByteBuf buf = PacketByteBufs.create();
        buf.writeString(zone.id);
        buf.writeBlockPos(selectedContainer);
        buf.writeVarInt(slotIndex);
        buf.writeString(itemId);
        ClientPlayNetworking.send(ZoneNetworkHandler.UPDATE_WHITELIST_ID, buf);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double amount) {
        leftScroll -= (int)(amount * 20);
        if (leftScroll < 0) leftScroll = 0;
        return true;
    }

    @Override
    public boolean shouldPause() { return false; }
}