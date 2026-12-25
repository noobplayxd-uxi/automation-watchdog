package com.noobplayz.automationwatchdog.monitors;

import com.noobplayz.automationwatchdog.core.MonitorStatus;
import com.noobplayz.automationwatchdog.core.MonitorTarget;
import net.minecraft.server.MinecraftServer;

public interface Monitor {
    /** Run one detection pass. Must update internal status. */
    void check(MinecraftServer server);

    /** Human-readable name for alerts/logs. */
    String getName();

    /** Current status (set by the last check()). */
    MonitorStatus getStatus();

    /** The target this monitor watches. */
    MonitorTarget getTarget();
}