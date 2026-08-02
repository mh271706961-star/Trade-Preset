package com.coffee.tradepreset.client.screen;

import com.coffee.tradepreset.client.TradeReplaceFlow;
import com.coffee.tradepreset.client.widget.GreenRectButton;
import com.coffee.tradepreset.util.VillagerTradeHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.MerchantScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.trading.MerchantOffer;

import java.util.*;

/**
 * 交易预设选择界面：展示该职业所有可能的交易选项。
 * 左上角提供搜索框，可按物品名称实时过滤交易。
 * <p>
 * 点击某项交易即可把它与村民现有交易替换：选中后返回村民交易界面，
 * 再点击要替换的槽位完成替换。高于村民当前等级的交易会锁定。
 * <p>
 */
public final class TradePresetSelectScreen extends Screen {

    static final int BG_WIDTH = 276;
    static final int BG_HEIGHT = 166;

    private final MerchantScreen parent;
    private final Villager villager;
    private final int villagerLevel;
    private final Map<Integer, List<MerchantOffer>> leveledTrades;

    // 搜索
    private EditBox searchBox;
    private String searchFilter = "";

    // 缓存过滤结果
    private Map<Integer, List<MerchantOffer>> filteredLeveledTrades;
    private String cachedFilter = "";

    // 滚动
    private double scrollAmount;
    private boolean isScrolling;
    private int maxScroll;
    private static final int TRADE_ROW_HEIGHT = 20;
    private static final int LIST_TOP = 42;
    private static final int LIST_BOTTOM = 140;
    private static final int LIST_LEFT = 6;
    private static final int LIST_RIGHT = 270;
    private static final int VISIBLE_HEIGHT = LIST_BOTTOM - LIST_TOP;

    // 行数据（用于 hover/click 检测）
    private final List<TradeRow> tradeRows = new ArrayList<>();

    private int deniedRowIndex = -1;
    private long deniedTime;

    private static final int BG_COLOR = 0xFF_C6_C6_C6;
    private static final int BORDER_DARK = 0xFF_37_37_37;
    private static final int BORDER_LIGHT = 0xFF_FF_FF_FF;
    private static final int HIGHLIGHT_COLOR = 0x44_FF_FF_FF;

    public TradePresetSelectScreen(MerchantScreen parent, Villager villager) {
        super(Component.translatable("gui.tradepreset.title"));
        this.parent = parent;
        this.villager = villager;
        this.villagerLevel = villager.getVillagerData().getLevel();
        this.leveledTrades = VillagerTradeHelper.getProfessionTrades(villager);
        this.filteredLeveledTrades = new LinkedHashMap<>(this.leveledTrades);
    }

    // ========== 初始化 ==========

    @Override
    protected void init() {
        int left = guiLeft();
        int top = guiTop();

        // 搜索框
        this.searchBox = new EditBox(this.font, left + 6, top + 22, 120, 14,
            Component.translatable("gui.tradepreset.search"));
        this.searchBox.setHint(Component.translatable("gui.tradepreset.search"));
        this.searchBox.setBordered(true);
        this.searchBox.setMaxLength(50);
        this.searchBox.setResponder(text -> {
            this.searchFilter = text;
            this.scrollAmount = 0; // 搜索时重置滚动位置
            rebuildFilteredTrades();
        });
        if (!this.searchFilter.isEmpty()) {
            this.searchBox.setValue(this.searchFilter);
        }
        addRenderableWidget(this.searchBox);

        // 返回按钮
        addRenderableWidget(new GreenRectButton(
            left + BG_WIDTH - 88, top + 5, 82, 16,
            Component.translatable("gui.tradepreset.back"),
            b -> Minecraft.getInstance().setScreen(parent)
        ));
    }

    @Override
    public boolean charTyped(char codePoint, int modifiers) {
        if (this.searchBox != null && this.searchBox.isFocused()) {
            return this.searchBox.charTyped(codePoint, modifiers);
        }
        return super.charTyped(codePoint, modifiers);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (this.searchBox != null && this.searchBox.isFocused()) {
            return this.searchBox.keyPressed(keyCode, scanCode, modifiers);
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public void onClose() {
        Minecraft.getInstance().setScreen(parent);
    }

    // ========== 渲染 ==========

    @Override
    public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {

        this.renderBackground(guiGraphics);

        super.render(guiGraphics, mouseX, mouseY, partialTick);

        int left = guiLeft();
        int top = guiTop();

        // 标题
        guiGraphics.drawString(this.font, this.title, left + 6, top + 6, 0x404040, false);

        // 村民职业标签
        Component professionLabel = Component.translatable(
            "gui.tradepreset.profession",
            villager.getDisplayName()
        );
        guiGraphics.drawString(this.font, professionLabel, left + 6, top + 16, 0x555555, false);

        // 绘制滚动交易列表
        renderTradeList(guiGraphics, mouseX, mouseY, left, top);
    }

    @Override
    public void renderBackground(GuiGraphics guiGraphics) {
        super.renderBackground(guiGraphics);

        int left = guiLeft();
        int top = guiTop();

        guiGraphics.fill(left, top, left + BG_WIDTH, top + BG_HEIGHT, BG_COLOR);

        // 外边框
        guiGraphics.fill(left - 1, top - 1, left + BG_WIDTH + 1, top, BORDER_DARK);
        guiGraphics.fill(left - 1, top + BG_HEIGHT, left + BG_WIDTH + 1, top + BG_HEIGHT + 1, BORDER_DARK);
        guiGraphics.fill(left - 1, top - 1, left, top + BG_HEIGHT + 1, BORDER_DARK);
        guiGraphics.fill(left + BG_WIDTH, top - 1, left + BG_WIDTH + 1, top + BG_HEIGHT + 1, BORDER_DARK);

        // 内边框
        guiGraphics.fill(left, top, left + BG_WIDTH, top + 1, BORDER_LIGHT);
        guiGraphics.fill(left, top + BG_HEIGHT - 1, left + BG_WIDTH, top + BG_HEIGHT, BORDER_DARK);
        guiGraphics.fill(left, top, left + 1, top + BG_HEIGHT, BORDER_LIGHT);
        guiGraphics.fill(left + BG_WIDTH - 1, top, left + BG_WIDTH, top + BG_HEIGHT, BORDER_DARK);

        // 交易列表区域背景
        guiGraphics.fill(left + LIST_LEFT, top + LIST_TOP,
            left + LIST_RIGHT, top + LIST_BOTTOM, 0xFF_8B_8B_8B);
        guiGraphics.fill(left + LIST_LEFT + 1, top + LIST_TOP + 1,
            left + LIST_RIGHT - 1, top + LIST_BOTTOM - 1, 0xFF_37_37_37);
    }

    // ========== 搜索过滤 ==========


    private boolean matchesFilter(MerchantOffer offer) {
        if (searchFilter.isEmpty()) return true;
        String filter = searchFilter.toLowerCase();

        if (matchesStack(offer.getResult(), filter)) return true;
        if (!offer.getBaseCostA().isEmpty() && matchesStack(offer.getBaseCostA(), filter)) return true;
        if (!offer.getCostB().isEmpty() && matchesStack(offer.getCostB(), filter)) return true;
        return false;
    }

    /** 检查物品是否匹配：名称 + 完整 Tooltip 行 */
    private boolean matchesStack(ItemStack stack, String filter) {
        // 物品名称
        if (stack.getHoverName().getString().toLowerCase().contains(filter)) {
            return true;
        }

        // 完整 Tooltip
        Minecraft mc = Minecraft.getInstance();
        List<Component> tooltip = stack.getTooltipLines(mc.player, TooltipFlag.NORMAL);
        for (Component line : tooltip) {
            if (line.getString().toLowerCase().contains(filter)) {
                return true;
            }
        }
        return false;
    }


    private void rebuildFilteredTrades() {
        if (searchFilter.equals(cachedFilter)) return;
        cachedFilter = searchFilter;

        filteredLeveledTrades.clear();
        for (Map.Entry<Integer, List<MerchantOffer>> entry : leveledTrades.entrySet()) {
            List<MerchantOffer> filtered = new ArrayList<>();
            for (MerchantOffer offer : entry.getValue()) {
                if (matchesFilter(offer)) {
                    filtered.add(offer);
                }
            }
            if (!filtered.isEmpty()) {
                filteredLeveledTrades.put(entry.getKey(), filtered);
            }
        }
    }

    // ========== 交易列表 ==========

    private void renderTradeList(GuiGraphics guiGraphics, int mouseX, int mouseY, int left, int top) {
        tradeRows.clear();

        int totalRows = countTotalRows();
        maxScroll = Math.max(0, totalRows * TRADE_ROW_HEIGHT - VISIBLE_HEIGHT);
        clampScroll();

        guiGraphics.enableScissor(
            left + LIST_LEFT, top + LIST_TOP,
            left + LIST_RIGHT, top + LIST_BOTTOM
        );

        int baseX = left + LIST_LEFT + 3;
        int baseY = top + LIST_TOP + 2 - (int) scrollAmount;

        int rowY = baseY;

        for (Map.Entry<Integer, List<MerchantOffer>> entry : filteredLeveledTrades.entrySet()) {
            int level = entry.getKey();
            List<MerchantOffer> offers = entry.getValue();

            // 等级标签行
            boolean locked = level > villagerLevel;
            addTradeRow(rowY, null, true, level);
            if (isRowVisible(rowY, top)) {
                boolean hovered = isMouseInRow(mouseX, mouseY, left, top, rowY);
                int color = locked ? 0x88_88_88 : (hovered ? 0xFF_FF_55 : 0xCC_CC_CC);
                Component levelLabel = locked
                    ? Component.translatable("gui.tradepreset.level_locked", level)
                    : Component.translatable("gui.tradepreset.level", level);
                guiGraphics.drawString(this.font, levelLabel, baseX, rowY + 2, color, false);
            }
            rowY += TRADE_ROW_HEIGHT;

            // 每条交易行
            for (MerchantOffer offer : offers) {
                addTradeRow(rowY, offer, false, level);
                if (isRowVisible(rowY, top)) {
                    boolean hovered = isMouseInRow(mouseX, mouseY, left, top, rowY);

                    if (locked) {
                        // 等级不足：整行压暗
                        guiGraphics.fill(
                            left + LIST_LEFT + 1, rowY,
                            left + LIST_RIGHT - 1, rowY + TRADE_ROW_HEIGHT,
                            0x44_00_00_00
                        );
                    } else if (hovered) {
                        guiGraphics.fill(
                            left + LIST_LEFT + 1, rowY,
                            left + LIST_RIGHT - 1, rowY + TRADE_ROW_HEIGHT,
                            HIGHLIGHT_COLOR
                        );
                    }

                    if (tradeRows.size() - 1 == deniedRowIndex
                        && System.currentTimeMillis() - deniedTime < 500) {
                        guiGraphics.fill(
                            left + LIST_LEFT + 1, rowY,
                            left + LIST_RIGHT - 1, rowY + TRADE_ROW_HEIGHT,
                            0x66_FF_55_55
                        );
                    }

                    renderTradeRow(guiGraphics, offer, baseX, rowY);
                }
                rowY += TRADE_ROW_HEIGHT;
            }
        }

        guiGraphics.disableScissor();

        // 滚动条
        if (maxScroll > 0) {
            int scrollBarX = left + LIST_RIGHT - 5;
            int scrollBarTop = top + LIST_TOP + 1;
            int scrollBarBottom = top + LIST_BOTTOM - 1;
            int scrollBarHeight = scrollBarBottom - scrollBarTop;
            int handleHeight = Math.max(10,
                (int) ((float) VISIBLE_HEIGHT / (totalRows * TRADE_ROW_HEIGHT) * scrollBarHeight));
            int handleY = scrollBarTop + (int) ((float) scrollAmount / maxScroll * (scrollBarHeight - handleHeight));

            guiGraphics.fill(scrollBarX, scrollBarTop, scrollBarX + 3, scrollBarBottom, 0x44_00_00_00);
            guiGraphics.fill(scrollBarX, handleY, scrollBarX + 3, handleY + handleHeight, 0xCC_AA_AA_AA);
        }

        renderItemTooltips(guiGraphics, mouseX, mouseY, left, top);
    }

    /** 绘制单行交易 */
    private void renderTradeRow(GuiGraphics guiGraphics, MerchantOffer offer, int x, int y) {
        if (!offer.getBaseCostA().isEmpty()) {
            guiGraphics.renderItem(offer.getBaseCostA(), x + 1, y + 2);
            guiGraphics.renderItemDecorations(this.font, offer.getBaseCostA(), x + 1, y + 2);
        }
        if (!offer.getCostB().isEmpty()) {
            guiGraphics.renderItem(offer.getCostB(), x + 21, y + 2);
            guiGraphics.renderItemDecorations(this.font, offer.getCostB(), x + 21, y + 2);
        }
        guiGraphics.drawString(this.font, "→", x + 44, y + 5, 0x404040, false);
        guiGraphics.renderItem(offer.getResult(), x + 62, y + 2);
        guiGraphics.renderItemDecorations(this.font, offer.getResult(), x + 62, y + 2);

        String xpText = offer.getXp() + "xp";
        guiGraphics.drawString(this.font, xpText, x + 82, y + 5, 0x607050, false);
    }

    /** 渲染悬停物品的 Tooltip */
    private void renderItemTooltips(GuiGraphics guiGraphics, int mouseX, int mouseY, int left, int top) {
        for (int i = 0; i < tradeRows.size(); i++) {
            TradeRow row = tradeRows.get(i);
            if (row.isHeader || !isRowVisible(row.y, top)) continue;

            int rowBaseY = row.y;
            int baseX = left + LIST_LEFT + 3;

            if (!row.offer.getBaseCostA().isEmpty()
                && mouseX >= baseX + 1 && mouseX <= baseX + 17
                && mouseY >= rowBaseY + 2 && mouseY <= rowBaseY + 18) {
                guiGraphics.renderTooltip(this.font, row.offer.getBaseCostA(), mouseX, mouseY);
                return;
            }
            if (!row.offer.getCostB().isEmpty()
                && mouseX >= baseX + 21 && mouseX <= baseX + 37
                && mouseY >= rowBaseY + 2 && mouseY <= rowBaseY + 18) {
                guiGraphics.renderTooltip(this.font, row.offer.getCostB(), mouseX, mouseY);
                return;
            }
            if (!row.offer.getResult().isEmpty()
                && mouseX >= baseX + 62 && mouseX <= baseX + 78
                && mouseY >= rowBaseY + 2 && mouseY <= rowBaseY + 18) {
                guiGraphics.renderTooltip(this.font, row.offer.getResult(), mouseX, mouseY);
                return;
            }
        }
    }

    // ========== 行数据管理 ==========

    private static class TradeRow {
        final int y;
        final MerchantOffer offer;
        final boolean isHeader;
        final int level;

        TradeRow(int y, MerchantOffer offer, boolean isHeader, int level) {
            this.y = y;
            this.offer = offer;
            this.isHeader = isHeader;
            this.level = level;
        }
    }

    private void addTradeRow(int y, MerchantOffer offer, boolean isHeader, int level) {
        tradeRows.add(new TradeRow(y, offer, isHeader, level));
    }

    private boolean isRowVisible(int rowY, int guiTop) {
        int listTop = guiTop + LIST_TOP + 2;
        int listBottom = guiTop + LIST_BOTTOM;
        return rowY + TRADE_ROW_HEIGHT > listTop && rowY < listBottom;
    }

    private boolean isMouseInRow(double mouseX, double mouseY, int guiLeft, int guiTop, int rowY) {
        int listTop = guiTop + LIST_TOP;
        return mouseX >= guiLeft + LIST_LEFT && mouseX <= guiLeft + LIST_RIGHT
            && mouseY >= rowY && mouseY <= rowY + TRADE_ROW_HEIGHT
            && mouseY >= listTop && mouseY <= guiTop + LIST_BOTTOM;
    }

    private TradeRow getRowAt(double mouseX, double mouseY) {
        int left = guiLeft();
        int top = guiTop();
        for (TradeRow row : tradeRows) {
            if (isMouseInRow(mouseX, mouseY, left, top, row.y)) {
                return row;
            }
        }
        return null;
    }

    /** 钳制滚动量到 [0, maxScroll] */
    private void clampScroll() {
        scrollAmount = Math.max(0, Math.min(maxScroll, scrollAmount));
    }

    /** 计算总行数（直接使用缓存过的过滤结果） */
    private int countTotalRows() {
        int rows = 0;
        for (List<MerchantOffer> offers : filteredLeveledTrades.values()) {
            rows += 1 + offers.size(); // 等级标签 + 交易行
        }
        return rows;
    }

    // ========== 布局 ==========

    private int guiLeft() {
        return (width - BG_WIDTH) / 2;
    }

    private int guiTop() {
        return (height - BG_HEIGHT) / 2;
    }

    // ========== 鼠标/滚轮 ==========

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        if (isMouseInListArea(mouseX, mouseY)) {
            scrollAmount = Math.max(0, Math.min(maxScroll, scrollAmount - delta * 10));
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, delta);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (isScrolling && maxScroll > 0) {
            int barTop = guiTop() + LIST_TOP + 1;
            int barHeight = VISIBLE_HEIGHT - 2;
            scrollAmount = Math.max(0, Math.min(maxScroll,
                (mouseY - barTop) / barHeight * maxScroll));
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        // 先让父类处理所有 widget 点击
        if (super.mouseClicked(mouseX, mouseY, button)) {
            return true;
        }

        if (isMouseOnScrollBar(mouseX, mouseY)) {
            isScrolling = true;
            return true;
        }

        TradeRow clicked = getRowAt(mouseX, mouseY);
        if (clicked != null && !clicked.isHeader) {
            if (clicked.level > villagerLevel) {
                // 等级不足：红色反馈，不进入替换
                deniedRowIndex = tradeRows.indexOf(clicked);
                deniedTime = System.currentTimeMillis();
                return true;
            }
            // 选中该项交易 → 进入替换模式 → 返回村民交易界面等待点击槽位
            TradeReplaceFlow.startReplace(villager, clicked.offer, clicked.level);
            Minecraft.getInstance().setScreen(parent);
            return true;
        }

        return false;
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (isScrolling) {
            isScrolling = false;
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    private boolean isMouseInListArea(double mouseX, double mouseY) {
        int left = guiLeft();
        int top = guiTop();
        return mouseX >= left + LIST_LEFT && mouseX <= left + LIST_RIGHT
            && mouseY >= top + LIST_TOP && mouseY <= top + LIST_BOTTOM;
    }

    private boolean isMouseOnScrollBar(double mouseX, double mouseY) {
        int left = guiLeft();
        int top = guiTop();
        return mouseX >= left + LIST_RIGHT - 6 && mouseX <= left + LIST_RIGHT
            && mouseY >= top + LIST_TOP && mouseY <= top + LIST_BOTTOM;
    }
}
