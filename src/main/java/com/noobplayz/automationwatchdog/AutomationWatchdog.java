package com.noobplayz.automationwatchdog;

import com.noobplayz.automationwatchdog.command.WatchdogCommand;
import com.noobplayz.automationwatchdog.core.WatchdogManager;
import com.noobplayz.automationwatchdog.net.NetworkHandler;
import net.fabricmc.api.ModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class AutomationWatchdog implements ModInitializer {
    public static final String MOD_ID = "automation-watchdog";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitialize() {
        NetworkHandler.registerCommon();
        WatchdogManager.initialize();
        WatchdogCommand.register();
        LOGGER.info("Automation WatchDog initialized");
    }
}