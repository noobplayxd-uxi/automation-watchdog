package com.noobplayz.automationwatchdog;

import com.noobplayz.automationwatchdog.client.ClientKeyHandler;
import com.noobplayz.automationwatchdog.client.SelectionRenderer;
import com.noobplayz.automationwatchdog.net.NetworkHandler;
import com.noobplayz.automationwatchdog.net.ZoneNetworkHandler;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;

public class AutomationWatchdogClient implements ClientModInitializer {
    public static KeyBinding openDashboardKey;

    @Override
    public void onInitializeClient() {
        openDashboardKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.automation-watchdog.dashboard",
                InputUtil.Type.KEYSYM,
                GLFW.GLFW_KEY_F9,
                "category.automation-watchdog"
        ));

        NetworkHandler.registerClient();
        ZoneNetworkHandler.registerClient();
        ClientKeyHandler.register();
        SelectionRenderer.register();
    }
}