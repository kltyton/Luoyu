package com.kltyton.luoyu.loader.neoforge;

import com.kltyton.luoyu.BuildInfo;
import com.kltyton.luoyu.client.RainClient;
import com.kltyton.luoyu.client.command.RainCommands;
import com.kltyton.luoyu.client.gui.RainConfigScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddPackFindersEvent;

@Mod(value = BuildInfo.MOD_ID, dist = Dist.CLIENT)
public final class LuoyuNeoForge {
    public LuoyuNeoForge(IEventBus modBus, ModContainer container) {
        RainClient.initialize();
        container.registerExtensionPoint(IConfigScreenFactory.class,
                (mod, parent) -> new RainConfigScreen(parent));
        modBus.addListener((AddPackFindersEvent event) -> {
            if (event.getPackType() != PackType.CLIENT_RESOURCES) return;
            event.addPackFinders(
                    Identifier.fromNamespaceAndPath(BuildInfo.MOD_ID, "resourcepacks/rain_appearance"),
                    PackType.CLIENT_RESOURCES,
                    Component.translatable("pack.luoyu.rain_appearance"),
                    PackSource.BUILT_IN,
                    false,
                    Pack.Position.TOP);
        });
        NeoForge.EVENT_BUS.addListener((RegisterClientCommandsEvent event) ->
                RainCommands.register(event.getDispatcher()));
    }
}
