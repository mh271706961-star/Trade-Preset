package com.coffee.tradepreset.network;

import com.coffee.tradepreset.mixin.client.MerchantMenuAccessor;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * 客户端 → 服务端：请求把某村民交易列表中的指定槽位替换为新的交易。

 */
public final class ReplaceTradePacket {

    private final int villagerId;
    private final int offerIndex;
    private final int tradeLevel;
    private final MerchantOffer offer;

    public ReplaceTradePacket(int villagerId, int offerIndex, int tradeLevel, MerchantOffer offer) {
        this.villagerId = villagerId;
        this.offerIndex = offerIndex;
        this.tradeLevel = tradeLevel;
        this.offer = offer;
    }

    // ========== 编解码 ==========

    public static void encode(ReplaceTradePacket packet, FriendlyByteBuf buffer) {
        buffer.writeVarInt(packet.villagerId);
        buffer.writeVarInt(packet.offerIndex);
        buffer.writeVarInt(packet.tradeLevel);
        writeOffer(buffer, packet.offer);
    }

    public static ReplaceTradePacket decode(FriendlyByteBuf buffer) {
        int villagerId = buffer.readVarInt();
        int offerIndex = buffer.readVarInt();
        int tradeLevel = buffer.readVarInt();
        MerchantOffer offer = readOffer(buffer);
        return new ReplaceTradePacket(villagerId, offerIndex, tradeLevel, offer);
    }


    private static void writeOffer(FriendlyByteBuf buffer, MerchantOffer offer) {
        buffer.writeItem(offer.getBaseCostA());
        buffer.writeItem(offer.getCostB());
        buffer.writeItem(offer.getResult());
        buffer.writeInt(offer.getUses());
        buffer.writeInt(offer.getMaxUses());
        buffer.writeInt(offer.getXp());
        buffer.writeFloat(offer.getPriceMultiplier());
        buffer.writeInt(offer.getDemand());
    }

    private static MerchantOffer readOffer(FriendlyByteBuf buffer) {
        ItemStack costA = buffer.readItem();
        ItemStack costB = buffer.readItem();
        ItemStack result = buffer.readItem();
        int uses = buffer.readInt();
        int maxUses = buffer.readInt();
        int xp = buffer.readInt();
        float priceMultiplier = buffer.readFloat();
        int demand = buffer.readInt();
        return new MerchantOffer(costA, costB, result, uses, maxUses, xp, priceMultiplier, demand);
    }

    // ========== 服务端处理 ==========


    public static void handle(ReplaceTradePacket packet, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> {
            ServerPlayer player = ctx.getSender();
            if (player == null) {
                return;
            }

            // 解析目标村民
            Villager villager = null;
            if (player.containerMenu instanceof MerchantMenu menu
                && ((MerchantMenuAccessor) menu).tradepreset$getTrader() instanceof Villager menuVillager) {
                villager = menuVillager;
            } else if (player.level().getEntity(packet.villagerId) instanceof Villager worldVillager) {
                villager = worldVillager;
            }
            if (villager == null) {
                return;
            }
            // 安全校验：只能替换自己正在交易的村民
            if (villager.getTradingPlayer() != player) {
                return;
            }

            MerchantOffers offers = villager.getOffers();
            if (packet.offerIndex < 0 || packet.offerIndex >= offers.size()) {
                return;
            }
            // 等级校验：新交易等级不得高于村民当前等级（防止注入高级交易）
            if (packet.tradeLevel < 1
                || packet.tradeLevel > villager.getVillagerData().getLevel()) {
                return;
            }

            offers.set(packet.offerIndex, packet.offer);
            // 重发交易列表
            player.sendMerchantOffers(
                player.containerMenu.containerId,
                offers,
                villager.getVillagerData().getLevel(),
                villager.getVillagerXp(),
                villager.showProgressBar(),
                villager.canRestock()
            );
        });
        ctx.setPacketHandled(true);
    }
}
