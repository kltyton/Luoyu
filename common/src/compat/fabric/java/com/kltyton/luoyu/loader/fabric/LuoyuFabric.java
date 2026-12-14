package com.kltyton.luoyu.loader.fabric;

import com.kltyton.luoyu.client.RainClient;
import com.kltyton.luoyu.client.command.RainCommands;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;

public final class LuoyuFabric implements ClientModInitializer {
    @Override public void onInitializeClient() {
        RainClient.initialize();
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, context) ->
                RainCommands.register(dispatcher, FabricClientCommandSource::sendFeedback));
    }
}
