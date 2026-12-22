package com.kltyton.luoyu.client.gui;

import com.kltyton.luoyu.client.RainClient;
import com.kltyton.luoyu.client.config.RainSettings;
import java.util.function.BiFunction;
import java.util.function.Predicate;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

public final class RainConfigScreen extends RainConfigScreenBase {
    private static final int COLUMN_WIDTH = 150;
    private static final int COLUMN_GAP = 10;
    private static final int ROW_HEIGHT = 24;
    private final @Nullable Screen parent;

    public RainConfigScreen(@Nullable Screen parent) {
        super(Component.translatable("luoyu.config.title"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        int titleWidth = this.font.width(this.title);
        addRenderableOnly(new StringWidget(
                (this.width - titleWidth) / 2, 12, titleWidth, 16, this.title, this.font));

        RainSettings current = RainClient.INSTANCE.settings();
        int left = this.width / 2 - COLUMN_WIDTH - COLUMN_GAP / 2;
        int top = Math.max(36, this.height / 6);

        addRenderableWidget(CycleButton.<RainSettings.Quality>builder(
                        value -> Component.translatable("luoyu.quality." + value.id()))
                .withValues(RainSettings.Quality.values())
                .withInitialValue(current.quality())
                .create(left, top, COLUMN_WIDTH * 2 + COLUMN_GAP, 20,
                        Component.translatable("luoyu.config.quality"),
                        (button, value) -> RainClient.INSTANCE.change(old -> old.withQuality(value))));

        int index = 0;
        index = addToggle(left, top, index, "luoyu.config.entity_wetness",
                RainSettings::entityWetness, RainSettings::withEntityWetness);
        index = addToggle(left, top, index, "luoyu.config.entity_runoff",
                RainSettings::entityRunoff, RainSettings::withEntityRunoff);
        index = addToggle(left, top, index, "luoyu.config.eave_drips",
                RainSettings::eaveDrips, RainSettings::withEaveDrips);
        index = addToggle(left, top, index, "luoyu.config.glass_beads",
                RainSettings::glassBeads, RainSettings::withGlassBeads);
        index = addToggle(left, top, index, "luoyu.config.nearby_rain",
                RainSettings::nearbyRain, RainSettings::withNearbyRain);
        index = addToggle(left, top, index, "luoyu.config.splashes",
                RainSettings::splashes, RainSettings::withSplashes);
        index = addToggle(left, top, index, "luoyu.config.water_ripples",
                RainSettings::waterRipples, RainSettings::withWaterRipples);
        index = addToggle(left, top, index, "luoyu.config.canopies",
                RainSettings::canopies, RainSettings::withCanopies);

        int rows = (index + 1) / 2;
        int footerY = Math.min(this.height - 28, top + ROW_HEIGHT * (rows + 1) + 12);

        addRenderableWidget(Button.builder(Component.translatable("controls.reset"), button -> {
            RainClient.INSTANCE.change(old -> RainSettings.DEFAULT);
            rebuildWidgets();
        }).bounds(left, footerY, COLUMN_WIDTH, 20).build());

        addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, button -> onClose())
                .bounds(left + COLUMN_WIDTH + COLUMN_GAP, footerY, COLUMN_WIDTH, 20).build());
    }

    private int addToggle(int left, int top, int index, String key,
                          Predicate<RainSettings> getter,
                          BiFunction<RainSettings, Boolean, RainSettings> updater) {
        int col = index % 2;
        int row = index / 2 + 1;
        int x = left + col * (COLUMN_WIDTH + COLUMN_GAP);
        int y = top + row * ROW_HEIGHT;
        boolean initial = getter.test(RainClient.INSTANCE.settings());
        addRenderableWidget(CycleButton.onOffBuilder(initial).create(
                x, y, COLUMN_WIDTH, 20, Component.translatable(key),
                (button, value) -> RainClient.INSTANCE.change(old -> updater.apply(old, value))));
        return index + 1;
    }

    @Override
    public void onClose() {
        Minecraft.getInstance().setScreen(parent);
    }
}
