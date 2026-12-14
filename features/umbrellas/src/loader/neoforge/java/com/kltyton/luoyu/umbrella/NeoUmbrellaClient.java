package com.kltyton.luoyu.umbrella;

import com.kltyton.luoyu.umbrella.client.HeldCanopies;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.Mod;

@Mod(value = Umbrellas.ID, dist = Dist.CLIENT)
public final class NeoUmbrellaClient {
    public NeoUmbrellaClient() { HeldCanopies.install(); }
}
