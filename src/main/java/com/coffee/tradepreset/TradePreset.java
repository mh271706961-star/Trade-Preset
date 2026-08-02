package com.coffee.tradepreset;

import com.coffee.tradepreset.network.NetworkHandler;
import com.mojang.logging.LogUtils;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.slf4j.Logger;

@Mod(ModConstants.MOD_ID)
public final class TradePreset {
    public static final Logger LOGGER = LogUtils.getLogger();

    public TradePreset(FMLJavaModLoadingContext context) {
        IEventBus modEventBus = context.getModEventBus();
        modEventBus.addListener(this::onCommonSetup);

        // 仅在客户端注册交易界面相关事件
        DistExecutor.safeRunWhenOn(Dist.CLIENT, () -> TradePresetClient::init);
    }


    private void onCommonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(NetworkHandler::register);
    }
}
