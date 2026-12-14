package com.kltyton.luoyu.client.command;

import com.kltyton.luoyu.client.RainClient;
import com.kltyton.luoyu.client.config.RainSettings;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import java.util.function.BiConsumer;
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
        var quality = LiteralArgumentBuilder.<S>literal("quality");
        for (var level : RainSettings.Quality.values()) {
            quality.then(LiteralArgumentBuilder.<S>literal(level.id()).executes(ctx ->
                    report(ctx.getSource(), feedback, client.change(old ->
                            new RainSettings(level, old.entities(), old.blocks())))));
        }
        root.then(quality);
        for (String target : new String[]{"entities", "blocks"}) {
            var branch = LiteralArgumentBuilder.<S>literal(target);
            for (boolean on : new boolean[]{true, false}) {
                branch.then(LiteralArgumentBuilder.<S>literal(on ? "on" : "off").executes(ctx ->
                        report(ctx.getSource(), feedback, client.change(old -> target.equals("entities")
                                ? new RainSettings(old.quality(), on, old.blocks())
                                : new RainSettings(old.quality(), old.entities(), on)))));
            }
            root.then(branch);
        }
        dispatcher.register(root);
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
