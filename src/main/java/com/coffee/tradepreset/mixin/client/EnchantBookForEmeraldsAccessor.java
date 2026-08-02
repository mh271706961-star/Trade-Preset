package com.coffee.tradepreset.mixin.client;

import net.minecraft.world.entity.npc.VillagerTrades;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * 暴露原版图书管理员附魔书交易
 */
@Mixin(VillagerTrades.EnchantBookForEmeralds.class)
public interface EnchantBookForEmeraldsAccessor {

    @Accessor("villagerXp")
    int tradepreset$getVillagerXp();
}
