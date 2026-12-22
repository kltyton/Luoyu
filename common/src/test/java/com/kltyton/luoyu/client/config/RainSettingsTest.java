package com.kltyton.luoyu.client.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

final class RainSettingsTest {

    @Test
    void missingFileReturnsDefault(@TempDir Path dir) throws IOException {
        assertEquals(RainSettings.DEFAULT, RainSettings.read(dir.resolve("client.json")));
    }

    @Test
    void legacyFlagsMigrateToGranularDefaults(@TempDir Path dir) throws IOException {
        Path file = dir.resolve("client.json");
        Files.writeString(file, "{\"quality\":\"fine\",\"entities\":false,\"blocks\":false}");
        RainSettings loaded = RainSettings.read(file);
        assertEquals(RainSettings.Quality.FINE, loaded.quality());
        assertFalse(loaded.entityWetness());
        assertFalse(loaded.entityRunoff());
        assertFalse(loaded.eaveDrips());
        assertFalse(loaded.glassBeads());
        assertFalse(loaded.nearbyRain());
        assertFalse(loaded.splashes());
        assertFalse(loaded.waterRipples());
        assertFalse(loaded.canopies());
        assertFalse(loaded.entities());
        assertFalse(loaded.blocks());
    }

    @Test
    void granularKeysOverrideLegacyFlags(@TempDir Path dir) throws IOException {
        Path file = dir.resolve("client.json");
        Files.writeString(file, "{\"blocks\":false,\"eaveDrips\":true,\"glassBeads\":true}");
        RainSettings loaded = RainSettings.read(file);
        assertTrue(loaded.eaveDrips());
        assertTrue(loaded.glassBeads());
        assertFalse(loaded.nearbyRain());
        assertFalse(loaded.splashes());
        assertFalse(loaded.waterRipples());
        assertFalse(loaded.canopies());
        assertTrue(loaded.blocks());
    }

    @Test
    void roundTripPersistsAllGranularOptions(@TempDir Path dir) throws IOException {
        Path file = dir.resolve("luoyu/client.json");
        RainSettings custom = RainSettings.DEFAULT
                .withQuality(RainSettings.Quality.PERFORMANCE)
                .withEntityRunoff(false)
                .withNearbyRain(false)
                .withSplashes(false)
                .withCanopies(false);
        custom.write(file);
        assertEquals(custom, RainSettings.read(file));
        String json = Files.readString(file);
        assertFalse(json.contains("\"entities\""));
        assertFalse(json.contains("\"blocks\""));
    }

    @Test
    void invalidBooleanThrows(@TempDir Path dir) throws IOException {
        Path file = dir.resolve("client.json");
        Files.writeString(file, "{\"nearbyRain\":\"yes\"}");
        assertThrows(IllegalArgumentException.class, () -> RainSettings.read(file));
    }
}
