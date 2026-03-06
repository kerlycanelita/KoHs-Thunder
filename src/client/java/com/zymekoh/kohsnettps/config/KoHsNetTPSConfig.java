package com.zymekoh.kohsnettps.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public class KoHsNetTPSConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path CONFIG_PATH = FabricLoader.getInstance().getConfigDir().resolve("kohsnettps.json");

    private static KoHsNetTPSConfig instance;

    private boolean enabled = true;
    private boolean netEnabled = true;
    private boolean tpsEnabled = true;

    public static KoHsNetTPSConfig getInstance() {
        if (instance == null) {
            instance = load();
        }
        return instance;
    }

    public static KoHsNetTPSConfig load() {
        if (Files.exists(CONFIG_PATH)) {
            try {
                String json = Files.readString(CONFIG_PATH);
                instance = GSON.fromJson(json, KoHsNetTPSConfig.class);
                if (instance == null) {
                    instance = new KoHsNetTPSConfig();
                }
            } catch (IOException e) {
                System.err.println("[KoHsNetTPS] Failed to load config: " + e.getMessage());
                instance = new KoHsNetTPSConfig();
            }
        } else {
            instance = new KoHsNetTPSConfig();
            instance.save();
        }
        return instance;
    }

    public void save() {
        try {
            Files.createDirectories(CONFIG_PATH.getParent());
            Files.writeString(CONFIG_PATH, GSON.toJson(this));
        } catch (IOException e) {
            System.err.println("[KoHsNetTPS] Failed to save config: " + e.getMessage());
        }
    }

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public boolean isNetEnabled() {
        return netEnabled;
    }

    public void setNetEnabled(boolean netEnabled) {
        this.netEnabled = netEnabled;
    }

    public boolean isTpsEnabled() {
        return tpsEnabled;
    }

    public void setTpsEnabled(boolean tpsEnabled) {
        this.tpsEnabled = tpsEnabled;
    }
}
