package com.kltyton.luoyu.client.config;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Locale;

/** Optional overrides. A fresh installation does not need a config file. */
public record RainSettings(Quality quality, boolean entities, boolean blocks) {
    public static final RainSettings DEFAULT = new RainSettings(Quality.BALANCED, true, true);

    public enum Quality {
        PERFORMANCE(7, 52, 2), BALANCED(11, 112, 4), FINE(14, 192, 6);

        public final int radius;
        public final int nearbyDrops;
        public final int splashCount;

        Quality(int radius, int nearbyDrops, int splashCount) {
            this.radius = radius;
            this.nearbyDrops = nearbyDrops;
            this.splashCount = splashCount;
        }

        public String id() { return name().toLowerCase(Locale.ROOT); }
    }

    public static RainSettings read(Path file) throws IOException {
        if (Files.notExists(file)) return DEFAULT;
        JsonObject root = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
        Quality quality = root.has("quality")
                ? Quality.valueOf(root.get("quality").getAsString().toUpperCase(Locale.ROOT))
                : DEFAULT.quality;
        return new RainSettings(quality, flag(root, "entities"), flag(root, "blocks"));
    }

    private static boolean flag(JsonObject root, String key) {
        JsonElement value = root.get(key);
        if (value == null) return true;
        if (!value.isJsonPrimitive() || !value.getAsJsonPrimitive().isBoolean()) {
            throw new IllegalArgumentException(key + " must be true or false");
        }
        return value.getAsBoolean();
    }

    public void write(Path file) throws IOException {
        Files.createDirectories(file.getParent());
        JsonObject root = Files.exists(file)
                ? JsonParser.parseString(Files.readString(file)).getAsJsonObject() : new JsonObject();
        root.addProperty("quality", quality.id());
        root.addProperty("entities", entities);
        root.addProperty("blocks", blocks);
        Path temp = Files.createTempFile(file.getParent(), "client-", ".tmp");
        try {
            Files.writeString(temp, new GsonBuilder().setPrettyPrinting().create().toJson(root) + "\n");
            try {
                Files.move(temp, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException unsupported) {
                Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temp);
        }
    }
}
