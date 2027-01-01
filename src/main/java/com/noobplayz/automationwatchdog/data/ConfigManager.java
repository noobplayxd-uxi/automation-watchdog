package com.noobplayz.automationwatchdog.data;

import com.noobplayz.automationwatchdog.AutomationWatchdog;
import com.noobplayz.automationwatchdog.core.MonitorTarget;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

public final class ConfigManager {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static Config config = new Config();

    public static class Config {
        public int checkIntervalTicks = 20;
        public int farmIdleWarnChecks = 10;
        public int farmIdleAlertChecks = 60;
        public int storageWarnPercent = 75;
        public int storageFullPercent = 90;
        public int farmProximityRadius = 16;
        public List<TargetConfig> targets = new ArrayList<>();
    }

    public static class TargetConfig {
        public String dimension;
        public int x, y, z;
        public int x2, y2, z2;
        public String type;
        public String label = "";
        public String owner = "";
        public String ownerName = "";                 // NEW — display name
        public List<String> filterItems = new ArrayList<>();

        public TargetConfig() {}

        public TargetConfig(String dimension, BlockPos pos, String type,
                            String label, String owner) {
            this.dimension = dimension;
            this.x = pos.getX();
            this.y = pos.getY();
            this.z = pos.getZ();
            this.type = type;
            this.label = label == null ? "" : label;
            this.owner = owner == null ? "" : owner;
        }

        public TargetConfig(String dimension, BlockPos pos, BlockPos pos2, String type,
                            String label, String owner) {
            this(dimension, pos, type, label, owner);
            if (pos2 != null) {
                this.x2 = pos2.getX();
                this.y2 = pos2.getY();
                this.z2 = pos2.getZ();
            }
        }

        public MonitorTarget toTarget() {
            Identifier id = Identifier.tryParse(dimension == null ? "" : dimension);
            RegistryKey<World> key = id != null
                    ? RegistryKey.of(RegistryKeys.WORLD, id)
                    : World.OVERWORLD;
            BlockPos pos2 = "region".equals(type) ? new BlockPos(x2, y2, z2) : null;
            return new MonitorTarget(key, new BlockPos(x, y, z), pos2, type, label,
                    owner, ownerName == null ? "" : ownerName,
                    filterItems == null ? new ArrayList<>() : filterItems);
        }
    }

    private static File configFile() {
        File dir = FabricLoader.getInstance().getConfigDir().toFile();
        if (!dir.exists()) dir.mkdirs();
        return new File(dir, "automation-watchdog.json");
    }

    public static void load() {
        File file = configFile();
        if (file.exists()) {
            try (FileReader reader = new FileReader(file)) {
                Config loaded = GSON.fromJson(reader, Config.class);
                if (loaded != null) config = loaded;
                if (config.targets == null) config.targets = new ArrayList<>();
            } catch (IOException e) {
                AutomationWatchdog.LOGGER.error("Failed to load config", e);
            }
        } else {
            save();
        }
    }

    public static void save() {
        File file = configFile();
        try (FileWriter writer = new FileWriter(file)) {
            GSON.toJson(config, writer);
        } catch (IOException e) {
            AutomationWatchdog.LOGGER.error("Failed to save config", e);
        }
    }

    public static Config getConfig() { return config; }

    private ConfigManager() {}
}