package com.noobplayz.automationwatchdog.alerts;

import com.noobplayz.automationwatchdog.AutomationWatchdog;
import com.noobplayz.automationwatchdog.core.MonitorStatus;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;

public final class NotificationHandler {

    public static void sendStatusChange(MinecraftServer server, String monitorName, MonitorStatus status) {
        Text message = Text.translatable("alert.automation-watchdog.status_changed",
                monitorName, status.name());
        broadcast(server, message, AlertLevel.fromStatus(status));
    }

    public static void sendRecovery(MinecraftServer server, String monitorName) {
        Text message = Text.translatable("alert.automation-watchdog.recovered", monitorName);
        broadcast(server, message, AlertLevel.INFO);
    }

    private static void broadcast(MinecraftServer server, Text message, AlertLevel level) {
        Text fullMessage = Text.translatable("alert.automation-watchdog.prefix")
                .append(" ")
                .append(message);
        fullMessage = fullMessage.copy().formatted(level.color());

        for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
            if (player.hasPermissionLevel(2)) {
                player.sendMessage(fullMessage, false);
            }
        }

        switch (level) {
            case CRITICAL -> AutomationWatchdog.LOGGER.warn(message.getString());
            case WARNING  -> AutomationWatchdog.LOGGER.info(message.getString());
            case INFO     -> AutomationWatchdog.LOGGER.debug(message.getString());
        }
    }

    private NotificationHandler() {}
}
