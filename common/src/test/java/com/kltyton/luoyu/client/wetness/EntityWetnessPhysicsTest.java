package com.kltyton.luoyu.client.wetness;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.kltyton.luoyu.client.wetness.EntityWetnessPhysics;
import com.kltyton.luoyu.client.wetness.EntityWetnessPhysics.MoistureState;
import org.junit.jupiter.api.Test;

final class EntityWetnessPhysicsTest {

    @Test
    void rainAccumulatesProgressivelyFromSparseToCoalesced() {
        MoistureState drizzle = new MoistureState();
        MoistureState storm = new MoistureState();

        float drizzleIntensity = EntityWetnessPhysics.stormIntensity(0.30f, 0.0f);
        float stormIntensity = EntityWetnessPhysics.stormIntensity(1.0f, 1.0f);
        assertTrue(stormIntensity > drizzleIntensity * 2.5f);

        // After 2 seconds (40 ticks) of thunderstorm, droplets should still be sparse, not instantly saturated
        for (int t = 0; t < 40; t++) {
            EntityWetnessPhysics.step(drizzle, false, true, drizzleIntensity, 1.0f, EntityWetnessPhysics.DT_SECONDS);
            EntityWetnessPhysics.step(storm, false, true, stormIntensity, 1.0f, EntityWetnessPhysics.DT_SECONDS);
        }
        float earlyStormDrops = storm.dropletActivity();
        assertTrue(earlyStormDrops > 0.05f && earlyStormDrops < 0.30f,
                "Early storm droplets should start sparse, got " + earlyStormDrops);
        assertTrue(storm.wetness > drizzle.wetness);

        // After +14 more seconds (280 ticks), storm droplets coalesce strongly while light drizzle remains modest
        for (int t = 0; t < 280; t++) {
            EntityWetnessPhysics.step(drizzle, false, true, drizzleIntensity, 1.0f, EntityWetnessPhysics.DT_SECONDS);
            EntityWetnessPhysics.step(storm, false, true, stormIntensity, 1.0f, EntityWetnessPhysics.DT_SECONDS);
        }
        assertTrue(storm.dropletActivity() > 0.85f, "Sustained thunderstorm should coalesce dense droplets");
        assertTrue(storm.wetness > 0.85f);
        assertTrue(drizzle.wetness < 0.50f, "Light drizzle must not fully saturate cloth like a storm");
    }

    @Test
    void onlyNewWaterAdvancesTheCatchmentWhileResidualMoistureDriesInShelter() {
        MoistureState state = new MoistureState();
        float dt = EntityWetnessPhysics.DT_SECONDS;
        for (int tick = 0; tick < 400; tick++) {
            EntityWetnessPhysics.step(state, false, true, 1, 1, dt);
        }
        float storm = state.runoffSeconds(1);
        assertEquals(20.0f, storm, 0.0001f);
        assertEquals(1.0f, state.incomingRain());
        float drops = state.dropletActivity();
        float last = storm;
        for (int tick = 0; tick < 120; tick++) {
            EntityWetnessPhysics.step(state, false, false, 0, 1, dt);
            assertEquals(last, state.runoffSeconds(0), 0.00001f);
            float next = state.runoffSeconds(1);
            assertEquals(storm, next, 0.00001f);
            assertEquals(0.0f, state.incomingRain());
            assertTrue(state.dropletActivity() <= drops);
            if (tick == 0) assertTrue(state.rainExposure > 0.9f);
            drops = state.dropletActivity();
            assertEquals((last + next) * 0.5f, state.runoffSeconds(0.5f), 0.00001f);
            last = next;
        }
        assertTrue(EntityWetnessPhysics.runoffRate(1.0f, state.incomingRain(), 1.08f) < 0);
        assertTrue(drops > 0.0f);
        float damp = state.wetness;
        for (int tick = 0; tick < 100; tick++) {
            EntityWetnessPhysics.step(state, false, false, 0, 1, dt);
        }
        assertEquals(last, state.runoffSeconds(1), 0.00001f);
        assertTrue(state.wetness > 0 && state.wetness < damp);
        EntityWetnessPhysics.step(state, false, true, 1, 1, dt);
        assertEquals(last + dt, state.runoffSeconds(1), 0.00001f);

        MoistureState dry = new MoistureState();
        EntityWetnessPhysics.step(dry, false, true, 0, 1, dt);
        EntityWetnessPhysics.step(dry, false, false, 1, 1, dt);
        assertEquals(0.0f, dry.runoffSeconds(1));
        assertEquals(0.0f, dry.wetness);
        EntityWetnessPhysics.step(dry, 0.32f, false, 0, 1, dt);
        assertTrue(dry.runoffSeconds(1) > 0.0f);
        assertEquals(0.0f, dry.incomingRain());
        float wadingDose = dry.runoffSeconds(1);
        EntityWetnessPhysics.step(dry, false, false, 0, 1, dt);
        assertEquals(wadingDose, dry.runoffSeconds(1));
    }

    @Test
    void easingRainDrainsBeadsBeforeTheMaterialDries() {
        MoistureState material = new MoistureState();
        for (int tick = 0; tick < 400; tick++) {
            EntityWetnessPhysics.step(material, false, true, 1.0f, 1.0f, EntityWetnessPhysics.DT_SECONDS);
        }
        float before = material.dropletActivity();
        float stormRunoff = EntityWetnessPhysics.runoffRate(before, material.rainExposure, 1.0f);
        assertTrue(stormRunoff > 1.0f, "A saturated edge should release a drop in under one second");
        for (int tick = 0; tick < 240; tick++) {
            EntityWetnessPhysics.step(material, false, true, 0.22f, 1.0f, EntityWetnessPhysics.DT_SECONDS);
        }
        assertTrue(material.dropletActivity() < before - 0.12f);
        assertTrue(material.dropletActivity() > 0.55f);
        assertEquals(0.22f, material.rainExposure, 0.001f);
        float drizzleRunoff = EntityWetnessPhysics.runoffRate(material.dropletActivity(), material.rainExposure, 1.0f);
        assertTrue(drizzleRunoff < stormRunoff * 0.25f);
        assertTrue(EntityWetnessPhysics.runoffRate(material.dropletActivity(), 0.0f, 1.0f) < 0,
                "Partial saturation under cover must drain instead of producing an infinite drip");
        assertTrue(material.wetness > 0.95f);
    }

    @Test
    void postRainDryingIsGradualInShadeAndAcceleratedByHeatAndAridBiomes() {
        MoistureState shade = new MoistureState();
        MoistureState campfire = new MoistureState();
        MoistureState desert = new MoistureState();

        // Start all three equally soaked after a rainstorm
        for (MoistureState s : new MoistureState[] {shade, campfire, desert}) {
            s.wetness = 0.80f;
            s.rainExposure = 0.80f;
            s.dropletAccumulation = 0.85f;
        }

        float shadeMult = EntityWetnessPhysics.dryingMultiplier(false, false, 0.8f, false, false, 0, 0.0f);
        float campfireMult = EntityWetnessPhysics.dryingMultiplier(false, false, 0.8f, false, false, 14, 3.4f);
        float desertMult = EntityWetnessPhysics.dryingMultiplier(false, false, 2.0f, true, true, 0, 0.0f);

        assertTrue(campfireMult > shadeMult * 3.0f, "Campfire + torch heat should accelerate drying >=3x");
        assertTrue(desertMult > shadeMult * 3.0f, "Sunny arid desert should accelerate drying >=3x");

        // Advance 10 seconds (200 ticks) after rain stops
        for (int t = 0; t < 200; t++) {
            EntityWetnessPhysics.step(shade, false, false, 0.0f, shadeMult, EntityWetnessPhysics.DT_SECONDS);
            EntityWetnessPhysics.step(campfire, false, false, 0.0f, campfireMult, EntityWetnessPhysics.DT_SECONDS);
            EntityWetnessPhysics.step(desert, false, false, 0.0f, desertMult, EntityWetnessPhysics.DT_SECONDS);
        }

        // Shade must NOT snap dry: retains >70% wetness and visible droplets after 10s
        assertTrue(shade.wetness > 0.65f, "Cool shade must retain moisture gradually, got " + shade.wetness);
        assertTrue(shade.dropletActivity() > 0.60f, "Cool shade must still retain visible droplets after 10s");

        // Campfire and sunlit desert dry drastically faster
        assertTrue(campfire.wetness < shade.wetness - 0.30f);
        assertTrue(campfire.dropletActivity() < 0.15f);
        assertTrue(desert.wetness < shade.wetness - 0.25f);
    }

    @Test
    void waterSubmersionSuppressesAirDropletsUntilEmergence() {
        MoistureState state = new MoistureState();
        for (int t = 0; t < 20; t++) {
            EntityWetnessPhysics.step(state, true, false, 0.0f, 1.0f, EntityWetnessPhysics.DT_SECONDS);
        }
        assertEquals(1.0f, state.wetness, 1e-4f);
        assertEquals(0.0f, state.dropletActivity(), 1e-4f, "Fully submerged entity must not render air-interface droplets");

        // Emerge into dry air (10 ticks = 0.5s): submersion drops and wet runoff droplets appear!
        for (int t = 0; t < 10; t++) {
            EntityWetnessPhysics.step(state, false, false, 0.0f, 1.0f, EntityWetnessPhysics.DT_SECONDS);
        }
        assertTrue(state.dropletActivity() > 0.70f, "Emerging from water should immediately reveal surface droplets");
    }

    @Test
    void partialWadingWicksCapillaryWaterlineAboveWaterAndRecedesSlowlyOnLand() {
        MoistureState state = new MoistureState();
        // Stand knee-deep (35% of body height) in clear dry weather for 1.5s (30 ticks)
        for (int t = 0; t < 30; t++) {
            EntityWetnessPhysics.step(state, 0.35f, false, 0.0f, 1.0f, EntityWetnessPhysics.DT_SECONDS);
        }
        assertEquals(0.35f, state.submersion, 0.04f);
        // Capillary wicking climbs ~14% above physical waterline (~0.49), NOT full head saturation!
        assertTrue(state.soakedHeight >= 0.45f && state.soakedHeight <= 0.55f,
                "Knee-deep wading should wick capillary waterline to ~0.49, got " + state.soakedHeight);
        assertTrue(state.wetness >= 0.60f);

        // Step out onto dry shaded land for 6s (120 ticks): tide-mark lingers & dries gradually!
        float soakedAtExit = state.soakedHeight;
        for (int t = 0; t < 120; t++) {
            EntityWetnessPhysics.step(state, 0.0f, false, 0.0f, 1.0f, EntityWetnessPhysics.DT_SECONDS);
        }
        assertEquals(0.0f, state.submersion, 1e-4f);
        assertTrue(state.soakedHeight > 0.35f && state.soakedHeight < soakedAtExit,
                "Wading tide-mark should recede slowly after exiting water, got " + state.soakedHeight);
    }

    @Test
    void shelterPreservesRainMoistureAboveAWadingWaterline() {
        MoistureState state = new MoistureState();
        for (int t = 0; t < 140; t++) {
            EntityWetnessPhysics.step(state, 0.35f, true, 0.85f, 1.0f, EntityWetnessPhysics.DT_SECONDS);
        }
        float rainAtShelter = state.rainWetness;
        assertTrue(rainAtShelter > 0.3f);
        assertTrue(state.soakedHeight < 0.55f);
        for (int t = 0; t < 100; t++) {
            EntityWetnessPhysics.step(state, 0.35f, false, 0.0f, 1.0f, EntityWetnessPhysics.DT_SECONDS);
        }
        assertTrue(state.rainExposure < 0.03f);
        assertTrue(state.rainWetness < rainAtShelter && state.rainWetness > rainAtShelter * 0.75f);
        assertTrue(state.soakedHeight > state.submersion && state.soakedHeight < 0.55f);
    }
}
