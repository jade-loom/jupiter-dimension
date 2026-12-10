package dev.jupiter;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.util.math.MathHelper;

public record JupiterConfig(double keyHealth, double keyDamage, double detectionRange,
                            double provocationRange, int localSpawnCap) {
    static JupiterConfig load() {
        Path path = FabricLoader.getInstance().getConfigDir().resolve("jupiter.properties");
        Properties values = new Properties();
        values.setProperty("keyHealth", "20");
        values.setProperty("keyDamage", "4");
        values.setProperty("detectionRange", "24");
        values.setProperty("provocationRange", "16");
        values.setProperty("localSpawnCap", "12");

        try {
            if (Files.exists(path)) {
                try (Reader reader = Files.newBufferedReader(path)) {
                    values.load(reader);
                }
            } else {
                Files.createDirectories(path.getParent());
                try (Writer writer = Files.newBufferedWriter(path)) {
                    values.store(writer, "Jupiter Dimension. Distances are in blocks. Changes require a restart.");
                }
            }
        } catch (IOException | IllegalArgumentException e) {
            Jupiter.LOGGER.warn("Could not read or write {}", path, e);
        }

        return new JupiterConfig(read(values, "keyHealth", 20, 1, 200),
                read(values, "keyDamage", 4, 0, 40),
                read(values, "detectionRange", 24, 4, 64),
                read(values, "provocationRange", 16, 1, 64),
                (int) read(values, "localSpawnCap", 12, 1, 40));
    }

    private static double read(Properties values, String name, double fallback, double min, double max) {
        try {
            double value = Double.parseDouble(values.getProperty(name));
            if (Double.isFinite(value)) {
                return MathHelper.clamp(value, min, max);
            }
        } catch (NumberFormatException ignored) {
            // The default keeps invalid edits from preventing server startup.
        }
        Jupiter.LOGGER.warn("Invalid Jupiter setting {}. Using {}.", name, fallback);
        return fallback;
    }
}
