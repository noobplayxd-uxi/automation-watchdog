package com.noobplayz.automationwatchdog.alerts;

import com.noobplayz.automationwatchdog.core.MonitorStatus;
import net.minecraft.util.Formatting;

public enum AlertLevel {
    INFO(Formatting.GRAY),
    WARNING(Formatting.YELLOW),
    CRITICAL(Formatting.RED);

    private final Formatting color;

    AlertLevel(Formatting color) { this.color = color; }

    public Formatting color() { return color; }

    public static AlertLevel fromStatus(MonitorStatus status) {
        return switch (status) {
            case OK      -> INFO;
            case WARNING -> WARNING;
            case ALERT   -> CRITICAL;
        };
    }
}