package com.coffee.tradepreset.network;

import com.coffee.tradepreset.ModConstants;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

/**
 * 注册模组网络通道
 */
public final class NetworkHandler {

    private static final String PROTOCOL_VERSION = "1";

    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
        ResourceLocation.fromNamespaceAndPath(ModConstants.MOD_ID, "main"),
        () -> PROTOCOL_VERSION,
        PROTOCOL_VERSION::equals,
        PROTOCOL_VERSION::equals
    );

    private NetworkHandler() {
    }


    public static void register() {
        int id = 0;
        CHANNEL.registerMessage(id++, ReplaceTradePacket.class,
            ReplaceTradePacket::encode,
            ReplaceTradePacket::decode,
            ReplaceTradePacket::handle);
    }
}
