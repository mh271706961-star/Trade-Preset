package com.coffee.tradepreset.util;

import com.coffee.tradepreset.mixin.client.EnchantBookForEmeraldsAccessor;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.entity.npc.VillagerTrades;
import net.minecraft.world.entity.npc.VillagerType;
import net.minecraft.world.item.EnchantedBookItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.minecraft.world.item.trading.MerchantOffer;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 从注册表获取某职业所有等级的全部可能交易。
 */
public final class VillagerTradeHelper {

    private VillagerTradeHelper() {
    }

    /** 缓存：按 职业 + 村民类型 缓存展开后的交易列表 */
    private static final Map<String, Map<Integer, List<MerchantOffer>>> CACHE = new ConcurrentHashMap<>();


    public static Map<Integer, List<MerchantOffer>> getProfessionTrades(Villager villager) {
        VillagerProfession profession = villager.getVillagerData().getProfession();
        VillagerType type = villager.getVillagerData().getType();
        String key = profession + "|" + type;

        return CACHE.computeIfAbsent(key, k -> computeProfessionTrades(villager, profession));
    }

    private static Map<Integer, List<MerchantOffer>> computeProfessionTrades(
        Villager villager, VillagerProfession profession
    ) {
        Int2ObjectMap<VillagerTrades.ItemListing[]> professionTrades = VillagerTrades.TRADES.get(profession);

        Map<Integer, List<MerchantOffer>> result = new LinkedHashMap<>();
        if (professionTrades == null) {
            return result;
        }

        for (int level = 1; level <= 5; level++) {
            VillagerTrades.ItemListing[] listings = professionTrades.get(level);
            if (listings == null || listings.length == 0) {
                continue;
            }

            List<MerchantOffer> offers = new ArrayList<>();
            for (VillagerTrades.ItemListing listing : listings) {
                offers.addAll(expandListing(villager, listing));
            }
            if (!offers.isEmpty()) {
                result.put(level, offers);
            }
        }
        return result;
    }


    private static List<MerchantOffer> expandListing(Villager villager, VillagerTrades.ItemListing listing) {
        if (listing instanceof VillagerTrades.EnchantBookForEmeralds enchantBook) {
            return expandEnchantedBookListing(villager, enchantBook);
        }

        MerchantOffer sample = listing.getOffer(villager, RandomSource.create());
        if (sample == null || sample.isOutOfStock()) {
            return List.of();
        }
        return List.of(sample);
    }

    /**
     * 直接枚举附魔书交易的所有可能变体
     */
    @SuppressWarnings("deprecation")
    private static List<MerchantOffer> expandEnchantedBookListing(
        Villager villager, VillagerTrades.EnchantBookForEmeralds listing
    ) {
        int villagerXp = ((EnchantBookForEmeraldsAccessor) listing).tradepreset$getVillagerXp();

        List<MerchantOffer> offers = new ArrayList<>();
        for (Enchantment enchantment : BuiltInRegistries.ENCHANTMENT) {
            // 同时检查 isDiscoverable 和 isTradeable
            if (!enchantment.isDiscoverable() || !enchantment.isTradeable()) {
                continue;
            }
            for (int lvl = enchantment.getMinLevel(); lvl <= enchantment.getMaxLevel(); lvl++) {
                ItemStack book = EnchantedBookItem.createForEnchantment(
                    new EnchantmentInstance(enchantment, lvl)
                );

                // 价格计算公式
                int price = 2 + (5 + lvl * 10) / 2 + 3 * lvl;
                if (enchantment.isTreasureOnly()) {
                    price *= 2;
                }
                price = Math.min(price, 64);

                offers.add(new MerchantOffer(
                    new ItemStack(Items.EMERALD, price),
                    new ItemStack(Items.BOOK),
                    book,
                    12,
                    villagerXp,
                    0.2F
                ));
            }
        }
        return offers;
    }
}
