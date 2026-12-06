package dev.mittens.story;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import dev.mittens.Mittens;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public final class HorrorConfig {
    private static final Gson JSON = new GsonBuilder().setPrettyPrinting().create();
    public boolean ambientEncounters = true;
    public boolean sound = true;
    public boolean darkness = true;
    public int encounterIntervalSeconds = 110;

    public static HorrorConfig load() {
        Path path = FabricLoader.getInstance().getConfigDir().resolve("mittens.json");
        try {
            if (Files.notExists(path)) {
                HorrorConfig defaults = new HorrorConfig();
                Files.createDirectories(path.getParent());
                Files.writeString(path, JSON.toJson(defaults) + "\n");
                return defaults;
            }
            HorrorConfig config = JSON.fromJson(Files.readString(path), HorrorConfig.class);
            if (config != null) {
                config.encounterIntervalSeconds = Math.clamp(config.encounterIntervalSeconds, 20, 900);
                return config;
            }
        } catch (IOException | RuntimeException error) {
            Mittens.LOGGER.warn("Could not load Mittens configuration. Using defaults.", error);
        }
        return new HorrorConfig();
    }
}
