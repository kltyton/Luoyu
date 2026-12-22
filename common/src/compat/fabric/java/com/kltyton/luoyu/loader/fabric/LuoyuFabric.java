package com.kltyton.luoyu.loader.fabric;

import com.kltyton.luoyu.BuildInfo;
import com.kltyton.luoyu.client.RainClient;
import com.kltyton.luoyu.client.command.RainCommands;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.fabric.api.resource.ResourcePackActivationType;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

public final class LuoyuFabric implements ClientModInitializer {
    @Override public void onInitializeClient() {
        RainClient.initialize();
        FabricLoader.getInstance().getModContainer(BuildInfo.MOD_ID).ifPresent(container ->
                ResourceManagerHelper.registerBuiltinResourcePack(
                        Identifier.fromNamespaceAndPath(BuildInfo.MOD_ID, "rain_appearance"),
                        container,
                        Component.translatable("pack.luoyu.rain_appearance"),
                        ResourcePackActivationType.NORMAL));
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, context) ->
                RainCommands.register(dispatcher, FabricClientCommandSource::sendFeedback));
    }
}
