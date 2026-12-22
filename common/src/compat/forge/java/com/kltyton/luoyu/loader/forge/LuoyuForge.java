package com.kltyton.luoyu.loader.forge;

import com.kltyton.luoyu.BuildInfo;
import com.kltyton.luoyu.client.RainClient;
import com.kltyton.luoyu.client.command.RainCommands;
import com.kltyton.luoyu.client.gui.RainConfigScreen;
import com.kltyton.luoyu.loader.forge.resource.RainAppearance;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.ConfigScreenHandler;
import net.minecraftforge.client.event.RegisterClientCommandsEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLEnvironment;

@Mod(BuildInfo.MOD_ID)
public final class LuoyuForge {
    public LuoyuForge() {
        if (FMLEnvironment.dist == Dist.CLIENT) Client.install();
    }

    private static final class Client {
        static void install() {
            RainClient.initialize();
            ModLoadingContext.get().registerExtensionPoint(
                    ConfigScreenHandler.ConfigScreenFactory.class,
                    () -> new ConfigScreenHandler.ConfigScreenFactory((mc, parent) -> new RainConfigScreen(parent)));
            FMLJavaModLoadingContext.get().getModEventBus().addListener(RainAppearance::register);
            MinecraftForge.EVENT_BUS.addListener((RegisterClientCommandsEvent event) ->
                    RainCommands.register(event.getDispatcher()));
        }
    }
}
