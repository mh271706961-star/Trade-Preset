package com.coffee.tradepreset;

import com.coffee.tradepreset.client.TradeReplaceFlow;
import com.coffee.tradepreset.client.VillagerTradeScreenEvents;
import net.minecraftforge.common.MinecraftForge;


public final class TradePresetClient {

    private TradePresetClient() {
    }

    public static void init() {
        MinecraftForge.EVENT_BUS.register(new VillagerTradeScreenEvents());
        MinecraftForge.EVENT_BUS.register(TradeReplaceFlow.create());
    }
}
