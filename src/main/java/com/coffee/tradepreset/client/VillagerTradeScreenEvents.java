package com.coffee.tradepreset.client;

import com.coffee.tradepreset.client.screen.TradePresetSelectScreen;
import com.coffee.tradepreset.client.widget.GreenRectButton;
import com.coffee.tradepreset.mixin.client.MerchantMenuAccessor;
import com.mojang.logging.LogUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.MerchantScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.npc.ClientSideMerchant;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.LogicalSide;
import org.slf4j.Logger;

import java.lang.reflect.Method;
import java.util.List;

/**
 * 监听村民交易界面打开事件，注入"交易预设"绿色按钮。
 *
 */
public final class VillagerTradeScreenEvents {
    private static final Logger LOGGER = LogUtils.getLogger();

    /** 最近一次实际交互过的村民实体 ID */
    private static int lastInteractedVillagerId = -1;
    private static long lastInteractTime = 0;
    private static final long INTERACT_VALIDITY_MS = 10_000;

    /**
     * 最近一次关联的村民实体引用。
     * <p>
     *
     */
    private static Villager villagerRef;

    /**
     * 记录玩家最近右键交互的村民。该事件在客户端点击实体时立即触发，

     */
    @SubscribeEvent
    public void onEntityInteract(PlayerInteractEvent.EntityInteract event) {
        if (event.getSide() != LogicalSide.CLIENT) {
            return;
        }
        if (event.getTarget() instanceof Villager villager) {
            lastInteractedVillagerId = villager.getId();
            lastInteractTime = System.currentTimeMillis();
        }
    }

    /**
     * 记录玩家最近右键的"村民容器"方块
     */
    @SubscribeEvent
    public void onBlockInteract(PlayerInteractEvent.RightClickBlock event) {
        if (event.getSide() != LogicalSide.CLIENT) {
            return;
        }
        if (event.getLevel() == null) {
            return;
        }
        BlockEntity blockEntity = event.getLevel().getBlockEntity(event.getPos());
        if (blockEntity == null) {
            return;
        }
        try {
            Method getter = blockEntity.getClass().getMethod("getVillagerEntity");
            Object result = getter.invoke(blockEntity);
            if (result instanceof Villager villager) {
                lastInteractedVillagerId = villager.getId();
                lastInteractTime = System.currentTimeMillis();
                villagerRef = villager;
            }
        } catch (ReflectiveOperationException ignored) {
            // 不是村民容器方块，忽略
        }
    }

    @SubscribeEvent
    public void onScreenInit(ScreenEvent.Init.Post event) {
        if (!(event.getScreen() instanceof MerchantScreen merchantScreen)) {
            return;
        }

        // 通过 Mixin Accessor 获取 trader
        Object trader;
        try {
            trader = ((MerchantMenuAccessor) merchantScreen.getMenu()).tradepreset$getTrader();
        } catch (Exception e) {
            LOGGER.error("[TradePreset] Failed to get trader via mixin", e);
            return;
        }

        final Villager villager;
        if (trader instanceof Villager directVillager) {
            villager = directVillager;
        } else if (trader instanceof ClientSideMerchant) {
            // 客户端侧：优先使用最近一次实际交互过的村民，其次才回退到最近的村民
            villager = resolveVillager();
            if (villager == null) {
                return;
            }
        } else {
            return;
        }

        int x = merchantScreen.getGuiLeft() + merchantScreen.getXSize() - 88;
        int y = merchantScreen.getGuiTop() + 5;

        event.addListener(new GreenRectButton(x, y, 82, 16,
            Component.translatable("gui.tradepreset.open"),
            button -> {
                Minecraft minecraft = Minecraft.getInstance();
                if (minecraft.player == null) {
                    return;
                }
                minecraft.setScreen(new TradePresetSelectScreen(merchantScreen, villager));
            }
        ));
    }

    /**
     * 解析与当前交易界面对应的真实村民实体。
     * <p>
     * 优先使用最近一次右键交互/打开的村民容器中的村民引用（10 秒内有效）；
     * 若已消失或从未记录，回退为从客户端世界中搜索玩家附近最近的村民。
     */
    private static Villager resolveVillager() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            return null;
        }

        // 虚拟村民引用
        if (villagerRef != null
            && System.currentTimeMillis() - lastInteractTime < INTERACT_VALIDITY_MS) {
            return villagerRef;
        }

        if (lastInteractedVillagerId != -1
            && System.currentTimeMillis() - lastInteractTime < INTERACT_VALIDITY_MS) {
            Entity entity = mc.level.getEntity(lastInteractedVillagerId);
            if (entity instanceof Villager recentVillager) {
                return recentVillager;
            }
        }

        List<Villager> villagers = mc.level.getEntitiesOfClass(
            Villager.class,
            AABB.ofSize(mc.player.position(), 6.0, 6.0, 6.0)
        );
        return villagers.stream()
            .min((a, b) -> Double.compare(
                a.distanceToSqr(mc.player),
                b.distanceToSqr(mc.player)
            ))
            .orElse(null);
    }
}
