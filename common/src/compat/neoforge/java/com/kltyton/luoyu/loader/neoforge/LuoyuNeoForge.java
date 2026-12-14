package com.kltyton.luoyu.loader.neoforge;

import com.kltyton.luoyu.BuildInfo;
import com.kltyton.luoyu.client.RainClient;
import com.kltyton.luoyu.client.command.RainCommands;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;
import net.neoforged.neoforge.common.NeoForge;

@Mod(value = BuildInfo.MOD_ID, dist = Dist.CLIENT)
public final class LuoyuNeoForge {
    public LuoyuNeoForge() {
        RainClient.initialize();
        NeoForge.EVENT_BUS.addListener((RegisterClientCommandsEvent event) ->
                RainCommands.register(event.getDispatcher()));
    }
}
