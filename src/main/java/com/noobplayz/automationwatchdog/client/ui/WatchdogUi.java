package com.noobplayz.automationwatchdog.client.ui;

import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;

public final class WatchdogUi {
    // Backgrounds
    public static final int BG_SCREEN     = 0xFF101015;
    public static final int BG_HEADER     = 0xFF0A0A10;
    public static final int BG_PANEL      = 0xB0181820;
    public static final int BG_ROW        = 0xA0181820;
    public static final int BG_ROW_HOVER  = 0xA0282835;

    // Borders
    public static final int BORDER        = 0xFF383840;
    public static final int BORDER_ACCENT = 0xFF55FFFF;

    // Text
    public static final int TEXT_PRIMARY   = 0xFFFFFFFF;
    public static final int TEXT_SECONDARY = 0xFFAAAAAA;
    public static final int TEXT_MUTED     = 0xFF666670;
    public static final int TEXT_ACCENT    = 0xFF55FFFF;

    // Status
    public static final int OK      = 0xFF55FF55;
    public static final int WARNING = 0xFFFFFF55;
    public static final int ALERT   = 0xFFFF5555;
    public static final int UNKNOWN = 0xFF888888;

    public static int statusColor(String status) {
        return switch (status) {
            case "OK"      -> OK;
            case "WARNING" -> WARNING;
            case "ALERT"   -> ALERT;
            default        -> UNKNOWN;
        };
    }

    public static void panel(DrawContext ctx, int x, int y, int w, int h) {
        ctx.fill(x, y, x + w, y + h, BG_PANEL);
        ctx.drawBorder(x, y, w, h, BORDER);
    }

    public static void card(DrawContext ctx, int x, int y, int w, int h, boolean hovered) {
        ctx.fill(x, y, x + w, y + h, hovered ? BG_ROW_HOVER : BG_ROW);
        ctx.drawBorder(x, y, w, h, hovered ? BORDER_ACCENT : BORDER);
    }

    public static void headerBar(DrawContext ctx, TextRenderer tr, int width,
                                  String title, String subtitle) {
        ctx.fill(0, 0, width, 44, BG_HEADER);
        ctx.fill(0, 44, width, 45, BORDER_ACCENT);
        ctx.drawTextWithShadow(tr, Text.literal(title), 16, 8, TEXT_PRIMARY);
        if (subtitle != null && !subtitle.isEmpty()) {
            ctx.drawTextWithShadow(tr, Text.literal(subtitle), 16, 24, TEXT_SECONDARY);
        }
    }

    public static void footerBar(DrawContext ctx, int height, int screenHeight) {
        ctx.fill(0, screenHeight - height, ctx.getScaledWindowWidth(), screenHeight, BG_HEADER);
        ctx.fill(0, screenHeight - height, ctx.getScaledWindowWidth(),
                screenHeight - height + 1, BORDER);
    }

    public static void statusDot(DrawContext ctx, int x, int y, int color) {
        ctx.fill(x, y, x + 8, y + 8, color);
        ctx.drawBorder(x - 1, y - 1, 10, 10, 0xFF000000);
    }

    public static void statusBadge(DrawContext ctx, TextRenderer tr, int x, int y, String status) {
        int color = statusColor(status);
        int textW = tr.getWidth(status);
        int badgeW = textW + 12;
        int badgeH = 14;
        ctx.fill(x, y, x + badgeW, y + badgeH, (color & 0x00FFFFFF) | 0x30000000);
        ctx.drawBorder(x, y, badgeW, badgeH, color);
        ctx.drawTextWithShadow(tr, Text.literal(status), x + 6, y + 3, color);
    }

    public static void sectionHeader(DrawContext ctx, TextRenderer tr, int x, int y, String label) {
        ctx.drawTextWithShadow(tr, Text.literal(label.toUpperCase()), x, y, TEXT_ACCENT);
    }

    private WatchdogUi() {}
}