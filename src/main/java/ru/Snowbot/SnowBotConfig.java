package ru.snowbot;

import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

public final class SnowBotConfig {
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("snowbot.properties");

    public static int salaryThreshold = 1000;
    public static int searchRadius = 8;
    public static String npcName = "Прораб";

    private SnowBotConfig() {}

    public static void load() {
        if (!Files.exists(FILE)) {
            save();
            return;
        }
        Properties p = new Properties();
        try (InputStream in = Files.newInputStream(FILE)) {
            p.load(in);
            salaryThreshold = Math.max(0, Integer.parseInt(p.getProperty("salaryThreshold", "1000")));
            searchRadius = Math.max(2, Math.min(32, Integer.parseInt(p.getProperty("searchRadius", "8"))));
            npcName = p.getProperty("npcName", "Прораб");
        } catch (IOException | NumberFormatException ignored) {
            salaryThreshold = 1000;
            searchRadius = 8;
            npcName = "Прораб";
        }
    }

    public static void save() {
        Properties p = new Properties();
        p.setProperty("salaryThreshold", Integer.toString(salaryThreshold));
        p.setProperty("searchRadius", Integer.toString(searchRadius));
        p.setProperty("npcName", npcName);
        try {
            Files.createDirectories(FILE.getParent());
            try (OutputStream out = Files.newOutputStream(FILE)) {
                p.store(out, "SnowBot settings");
            }
        } catch (IOException ignored) {
        }
    }
}
