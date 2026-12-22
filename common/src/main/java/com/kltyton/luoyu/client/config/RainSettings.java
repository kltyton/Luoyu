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

public record RainSettings(
        Quality quality,
        boolean entityWetness,
        boolean entityRunoff,
        boolean eaveDrips,
        boolean glassBeads,
        boolean nearbyRain,
        boolean splashes,
        boolean waterRipples,
        boolean canopies) {
    public static final RainSettings DEFAULT = new RainSettings(
            Quality.BALANCED, true, true, true, true, true, true, true, true);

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

    public boolean entities() { return entityWetness || entityRunoff; }

    public boolean blocks() {
        return eaveDrips || glassBeads || nearbyRain || splashes || waterRipples || canopies;
    }

    public RainSettings withQuality(Quality value) {
        return new RainSettings(value, entityWetness, entityRunoff, eaveDrips, glassBeads, nearbyRain, splashes, waterRipples, canopies);
    }

    public RainSettings withEntities(boolean value) {
        return new RainSettings(quality, value, value, eaveDrips, glassBeads, nearbyRain, splashes, waterRipples, canopies);
    }

    public RainSettings withBlocks(boolean value) {
        return new RainSettings(quality, entityWetness, entityRunoff, value, value, value, value, value, value);
    }

    public RainSettings withEntityWetness(boolean value) {
        return new RainSettings(quality, value, entityRunoff, eaveDrips, glassBeads, nearbyRain, splashes, waterRipples, canopies);
    }

    public RainSettings withEntityRunoff(boolean value) {
        return new RainSettings(quality, entityWetness, value, eaveDrips, glassBeads, nearbyRain, splashes, waterRipples, canopies);
    }

    public RainSettings withEaveDrips(boolean value) {
        return new RainSettings(quality, entityWetness, entityRunoff, value, glassBeads, nearbyRain, splashes, waterRipples, canopies);
    }

    public RainSettings withGlassBeads(boolean value) {
        return new RainSettings(quality, entityWetness, entityRunoff, eaveDrips, value, nearbyRain, splashes, waterRipples, canopies);
    }

    public RainSettings withNearbyRain(boolean value) {
        return new RainSettings(quality, entityWetness, entityRunoff, eaveDrips, glassBeads, value, splashes, waterRipples, canopies);
    }

    public RainSettings withSplashes(boolean value) {
        return new RainSettings(quality, entityWetness, entityRunoff, eaveDrips, glassBeads, nearbyRain, value, waterRipples, canopies);
    }

    public RainSettings withWaterRipples(boolean value) {
        return new RainSettings(quality, entityWetness, entityRunoff, eaveDrips, glassBeads, nearbyRain, splashes, value, canopies);
    }

    public RainSettings withCanopies(boolean value) {
        return new RainSettings(quality, entityWetness, entityRunoff, eaveDrips, glassBeads, nearbyRain, splashes, waterRipples, value);
    }

    public static RainSettings read(Path file) throws IOException {
        if (Files.notExists(file)) return DEFAULT;
        JsonObject root = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
        Quality quality = root.has("quality")
                ? Quality.valueOf(root.get("quality").getAsString().toUpperCase(Locale.ROOT))
                : DEFAULT.quality;
        boolean legacyEntities = flag(root, "entities", true);
        boolean legacyBlocks = flag(root, "blocks", true);
        return new RainSettings(
                quality,
                flag(root, "entityWetness", legacyEntities),
                flag(root, "entityRunoff", legacyEntities),
                flag(root, "eaveDrips", legacyBlocks),
                flag(root, "glassBeads", legacyBlocks),
                flag(root, "nearbyRain", legacyBlocks),
                flag(root, "splashes", legacyBlocks),
                flag(root, "waterRipples", legacyBlocks),
                flag(root, "canopies", legacyBlocks));
    }

    private static boolean flag(JsonObject root, String key, boolean fallback) {
        JsonElement value = root.get(key);
        if (value == null) return fallback;
        if (!value.isJsonPrimitive() || !value.getAsJsonPrimitive().isBoolean()) {
            throw new IllegalArgumentException(key + " must be true or false");
        }
        return value.getAsBoolean();
    }

    public void write(Path file) throws IOException {
        Files.createDirectories(file.getParent());
        JsonObject root = Files.exists(file)
                ? JsonParser.parseString(Files.readString(file)).getAsJsonObject() : new JsonObject();
        root.remove("entities");
        root.remove("blocks");
        root.addProperty("quality", quality.id());
        root.addProperty("entityWetness", entityWetness);
        root.addProperty("entityRunoff", entityRunoff);
        root.addProperty("eaveDrips", eaveDrips);
        root.addProperty("glassBeads", glassBeads);
        root.addProperty("nearbyRain", nearbyRain);
        root.addProperty("splashes", splashes);
        root.addProperty("waterRipples", waterRipples);
        root.addProperty("canopies", canopies);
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
