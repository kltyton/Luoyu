package com.kltyton.luoyu.client.command;

import com.kltyton.luoyu.client.RainClient;
import com.kltyton.luoyu.client.config.RainSettings;
import com.kltyton.luoyu.client.gui.RainConfigScreen;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import java.util.function.BiConsumer;
import java.util.function.BiFunction;
import net.minecraft.client.Minecraft;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;

public final class RainCommands {
    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        register(dispatcher, (source, message) -> source.sendSuccess(() -> message, false));
    }

    public static <S> void register(CommandDispatcher<S> dispatcher, BiConsumer<S, Component> feedback) {
        RainClient client = RainClient.INSTANCE;
        var root = LiteralArgumentBuilder.<S>literal("luoyu")
                .executes(ctx -> report(ctx.getSource(), feedback, true));

        root.then(LiteralArgumentBuilder.<S>literal("config").executes(ctx -> {
            Minecraft minecraft = Minecraft.getInstance();
            minecraft.execute(() -> minecraft.setScreen(new RainConfigScreen(minecraft.screen)));
            return 1;
        }));

        root.then(LiteralArgumentBuilder.<S>literal("reset").executes(ctx ->
                report(ctx.getSource(), feedback, client.change(old -> RainSettings.DEFAULT))));

        var quality = LiteralArgumentBuilder.<S>literal("quality");
        for (var level : RainSettings.Quality.values()) {
            quality.then(LiteralArgumentBuilder.<S>literal(level.id()).executes(ctx ->
                    report(ctx.getSource(), feedback, client.change(old -> old.withQuality(level)))));
        }
        root.then(quality);

        addToggle(root, feedback, "entities", RainSettings::withEntities);
        addToggle(root, feedback, "blocks", RainSettings::withBlocks);
        addToggle(root, feedback, "entity_wetness", RainSettings::withEntityWetness);
        addToggle(root, feedback, "entity_runoff", RainSettings::withEntityRunoff);
        addToggle(root, feedback, "eave_drips", RainSettings::withEaveDrips);
        addToggle(root, feedback, "glass_beads", RainSettings::withGlassBeads);
        addToggle(root, feedback, "nearby_rain", RainSettings::withNearbyRain);
        addToggle(root, feedback, "splashes", RainSettings::withSplashes);
        addToggle(root, feedback, "water_ripples", RainSettings::withWaterRipples);
        addToggle(root, feedback, "canopies", RainSettings::withCanopies);

        dispatcher.register(root);
    }

    private static <S> void addToggle(
            LiteralArgumentBuilder<S> root,
            BiConsumer<S, Component> feedback,
            String name,
            BiFunction<RainSettings, Boolean, RainSettings> updater) {
        var branch = LiteralArgumentBuilder.<S>literal(name);
        for (boolean on : new boolean[]{true, false}) {
            branch.then(LiteralArgumentBuilder.<S>literal(on ? "on" : "off").executes(ctx ->
                    report(ctx.getSource(), feedback,
                            RainClient.INSTANCE.change(old -> updater.apply(old, on)))));
        }
        root.then(branch);
    }

    private static <S> int report(S source, BiConsumer<S, Component> feedback, boolean saved) {
        var current = RainClient.INSTANCE.settings();
        feedback.accept(source, saved ? Component.translatable("luoyu.settings",
                Component.translatable("luoyu.quality." + current.quality().id()),
                switchText(current.entities()), switchText(current.blocks()))
                : Component.translatable("luoyu.save_failed"));
        return saved ? 1 : 0;
    }

    private static Component switchText(boolean enabled) {
        return Component.translatable(enabled ? "options.on" : "options.off");
    }
}
