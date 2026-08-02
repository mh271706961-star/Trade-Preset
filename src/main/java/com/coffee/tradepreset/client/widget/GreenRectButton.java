package com.coffee.tradepreset.client.widget;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;

/** 交易预设专用的绿色矩形按钮 */
public final class GreenRectButton extends AbstractButton {
    private final OnPress onPress;

    public GreenRectButton(int x, int y, int width, int height, Component message, OnPress onPress) {
        super(x, y, width, height, message);
        this.onPress = onPress;
    }

    @Override
    public void onPress() {
        this.onPress.onPress(this);
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput narration) {
        this.defaultButtonNarrationText(narration);
    }

    @Override
    protected void renderWidget(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        int backgroundColor = this.isHoveredOrFocused() ? 0xFF1DB954 : 0xFF17A34A;
        guiGraphics.fill(getX(), getY(), getX() + width, getY() + height, backgroundColor);

        int borderColor = 0xFF0B5A1B;
        guiGraphics.fill(getX(), getY(), getX() + width, getY() + 1, borderColor);
        guiGraphics.fill(getX(), getY() + height - 1, getX() + width, getY() + height, borderColor);
        guiGraphics.fill(getX(), getY(), getX() + 1, getY() + height, borderColor);
        guiGraphics.fill(getX() + width - 1, getY(), getX() + width, getY() + height, borderColor);

        guiGraphics.drawCenteredString(Minecraft.getInstance().font, getMessage(),
            getX() + width / 2, getY() + (height - 8) / 2, 0xFFFFFFFF);
    }

    public interface OnPress {
        void onPress(GreenRectButton button);
    }
}
