package com.coffee.tradepreset.client;

import com.coffee.tradepreset.mixin.client.MerchantScreenAccessor;
import com.coffee.tradepreset.network.NetworkHandler;
import com.coffee.tradepreset.network.ReplaceTradePacket;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.MerchantScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.network.NetworkDirection;

/**
 * 交易替换流程的客户端控制器。
 * <p>
 * 玩家在选中一项预设交易后，这里保存该交易并返回村民交易界面；随后玩家点击某个交易槽位时，本类拦截该点击，把槽位替换为预设交易并发送网络包到服务端。
 * <p>

 */
public final class TradeReplaceFlow {


    private static final long VALIDITY_MS = 30_000;

    // 原版 MerchantScreen 交易按钮布局常量
    private static final int BUTTON_X = 5;
    private static final int BUTTON_WIDTH = 88;
    private static final int BUTTON_TOP = 18;
    private static final int BUTTON_HEIGHT = 20;
    private static final int BUTTON_COUNT = 7;

    private static MerchantOffer pendingOffer;
    private static int villagerId = -1;
    private static int tradeLevel = -1;
    private static long pendingTime = 0;

    private TradeReplaceFlow() {
    }

    /**
     * 供事件总线实例化注册。
     */
    public static TradeReplaceFlow create() {
        return new TradeReplaceFlow();
    }

    /**
     * 开始替换流程
     *
     * @param villager 目标村民
     * @param offer    选中的预设交易
     * @param level    该交易所属的村民等级（用于服务端校验）
     */
    public static void startReplace(Villager villager, MerchantOffer offer, int level) {
        pendingOffer = offer;
        villagerId = villager.getId();
        tradeLevel = level;
        pendingTime = System.currentTimeMillis();
    }

    public static boolean isActive() {
        return pendingOffer != null
            && System.currentTimeMillis() - pendingTime < VALIDITY_MS;
    }

    /** 取消替换流程 */
    public static void cancel() {
        pendingOffer = null;
        villagerId = -1;
        tradeLevel = -1;
    }

    // ========== 事件 ==========

    /**
     * 替换模式下拦截村民交易界面交易按钮的点击：
     * 把对应槽位替换为预设交易并发送网络包，同时取消原版按钮处理。
     */
    @SubscribeEvent
    public void onMousePressed(ScreenEvent.MouseButtonPressed.Pre event) {
        if (event.getButton() != 0 || !isActive()) {
            return;
        }
        if (!(event.getScreen() instanceof MerchantScreen screen)) {
            return;
        }

        int mouseX = (int) event.getMouseX();
        int mouseY = (int) event.getMouseY();
        int guiLeft = screen.getGuiLeft();
        int guiTop = screen.getGuiTop();

        // 仅拦截交易按钮区域
        if (mouseX < guiLeft + BUTTON_X || mouseX >= guiLeft + BUTTON_X + BUTTON_WIDTH
            || mouseY < guiTop + BUTTON_TOP
            || mouseY >= guiTop + BUTTON_TOP + BUTTON_COUNT * BUTTON_HEIGHT) {
            return;
        }

        int buttonIndex = (mouseY - (guiTop + BUTTON_TOP)) / BUTTON_HEIGHT;
        int scrollOff = ((MerchantScreenAccessor) screen).tradepreset$getScrollOff();
        int offerIndex = buttonIndex + scrollOff;

        if (offerIndex >= screen.getMenu().getOffers().size()) {
            return;
        }

        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.getConnection() == null) {
            cancel();
            return;
        }


        minecraft.getConnection().send(NetworkHandler.CHANNEL.toVanillaPacket(
            new ReplaceTradePacket(villagerId, offerIndex, tradeLevel, pendingOffer),
            NetworkDirection.PLAY_TO_SERVER
        ));
        cancel();
        // 取消本次点击
        event.setCanceled(true);
    }

    /**
     * 替换模式下在村民交易界面绘制提示：高亮可点击的交易槽位 + 顶部说明文字。
     */
    @SubscribeEvent
    public void onRender(ScreenEvent.Render.Post event) {
        if (!isActive() || !(event.getScreen() instanceof MerchantScreen screen)) {
            return;
        }

        GuiGraphics guiGraphics = event.getGuiGraphics();
        int guiLeft = screen.getGuiLeft();
        int guiTop = screen.getGuiTop();

        // 顶部提示：点击一个交易槽位以替换为 [结果物品]
        var font = Minecraft.getInstance().font;
        String resultName = pendingOffer.getResult().getHoverName().getString();
        Component hint = Component.translatable("gui.tradepreset.replace_hint", resultName);
        int hintY = Math.max(guiTop - 18, 2);
        int hintX = guiLeft + 5;
        guiGraphics.fill(hintX - 2, hintY - 2,
            hintX + font.width(hint) + 2, hintY + 10, 0xAA_00_00_00);
        guiGraphics.drawString(font, hint, hintX, hintY, 0x55_FF_55, false);

        // 高亮 7 个可点击槽位
        for (int i = 0; i < BUTTON_COUNT; i++) {
            int x = guiLeft + BUTTON_X;
            int y = guiTop + BUTTON_TOP + i * BUTTON_HEIGHT;
            int right = x + BUTTON_WIDTH;
            int bottom = y + BUTTON_HEIGHT;
            guiGraphics.fill(x, y, right, y + 1, 0xFF_00_CC_00);
            guiGraphics.fill(x, bottom - 1, right, bottom, 0xFF_00_CC_00);
            guiGraphics.fill(x, y, x + 1, bottom, 0xFF_00_CC_00);
            guiGraphics.fill(right - 1, y, right, bottom, 0xFF_00_CC_00);
        }
    }

    /**
     * 关闭村民交易界面时取消替换流程。
     */
    @SubscribeEvent
    public void onClose(ScreenEvent.Closing event) {
        if (event.getScreen() instanceof MerchantScreen) {
            cancel();
        }
    }
}
