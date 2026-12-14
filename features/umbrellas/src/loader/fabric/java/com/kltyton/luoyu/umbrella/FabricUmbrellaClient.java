package com.kltyton.luoyu.umbrella;

import com.kltyton.luoyu.umbrella.client.HeldCanopies;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.VersionParsingException;
import net.fabricmc.loader.api.metadata.version.VersionPredicate;

public final class FabricUmbrellaClient implements ClientModInitializer {
    @Override public void onInitializeClient() {
        var library = FabricLoader.getInstance().getModContainer("lumenfx");
        try {
            if (library.isEmpty() || !VersionPredicate.parse(">=0.4.7").test(library.get().getMetadata().getVersion())) {
                throw new IllegalStateException("Luoyu Umbrellas needs LumenFX 0.4.7 or later on the client.");
            }
        } catch (VersionParsingException error) {
            throw new IllegalStateException(error);
        }
        HeldCanopies.install();
    }
}
