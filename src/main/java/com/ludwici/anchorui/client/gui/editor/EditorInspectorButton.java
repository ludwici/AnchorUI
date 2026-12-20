package com.ludwici.anchorui.client.gui.editor;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

public final class EditorInspectorButton {
    public static final int SIZE = 11;
    public static final int HITBOX_WIDTH = 14;
    public static final int HITBOX_OFFSET = 2;
    private static final int HOVER_BACKGROUND = EditorTheme.HOVER;
    private static final int HOVER_BORDER = EditorTheme.ACCENT;

    public static int anchorMinusX(int panelRight) {
        return panelRight - 43;
    }

    public static int anchorPlusX(int panelRight) {
        return panelRight - 25;
    }

    private EditorInspectorButton() {
    }

    public static void draw(GuiGraphics graphics, Font font, String symbol, int x, int y, int background, int foreground, int mouseX, int mouseY) {
        draw(graphics, font, symbol, x, y, background, foreground, mouseX, mouseY, true);
    }

    public static void draw(GuiGraphics graphics, Font font, String symbol, int x, int y, int background, int foreground, int mouseX, int mouseY, boolean enabled) {
        boolean hovered = enabled && contains(mouseX, mouseY, x, y);
        renderSquare(graphics, font, symbol, x + HITBOX_OFFSET, y, background, foreground, hovered);
    }

    public static void drawSquare(GuiGraphics graphics, Font font, String symbol, int x, int y, int background, int foreground, int mouseX, int mouseY, boolean enabled) {
        boolean hovered = enabled && mouseX >= x && mouseX < x + SIZE && mouseY >= y && mouseY < y + SIZE;
        renderSquare(graphics, font, symbol, x, y, background, foreground, hovered);
    }

    private static void renderSquare(GuiGraphics graphics, Font font, String symbol, int x, int y, int background, int foreground, boolean hovered) {
        EditorTheme.frame(graphics, x, y, SIZE, SIZE, hovered ? HOVER_BACKGROUND : background, hovered ? HOVER_BORDER : background == EditorTheme.ROW ? EditorTheme.DIVIDER : EditorTheme.BORDER);
        float glyphWidth = font.width(symbol);
        float glyphHeight = font.lineHeight;
        graphics.pose().pushPose();
        graphics.pose().translate(x + (SIZE - glyphWidth) / 2.0F + 0.5F, y + (SIZE - glyphHeight) / 2.0F + 1.0F, 0.0F);
        graphics.drawString(font, symbol, 0, 0, hovered ? EditorTheme.TEXT : foreground, false);
        graphics.pose().popPose();
    }

    public static void drawHoverBorder(GuiGraphics graphics, int x, int y) {
        graphics.fill(x, y, x + SIZE, y + 1, HOVER_BORDER);
        graphics.fill(x, y + SIZE - 1, x + SIZE, y + SIZE, HOVER_BORDER);
        graphics.fill(x, y + 1, x + 1, y + SIZE - 1, HOVER_BORDER);
        graphics.fill(x + SIZE - 1, y + 1, x + SIZE, y + SIZE - 1, HOVER_BORDER);
    }

    public static int centeredInRow(int rowY, int rowHeight) {
        return rowY + (rowHeight - SIZE) / 2;
    }

    public static float centeredTextInRow(int rowY, int rowHeight, int fontHeight, float scale) {
        return rowY + (rowHeight - (fontHeight - 1) * scale) / 2.0F;
    }

    public static void drawColor(GuiGraphics graphics, int x, int y, int argb) {
        int left = x + HITBOX_OFFSET;
        graphics.fill(left, y, left + SIZE, y + SIZE, EditorTheme.BORDER);
        graphics.fill(left + 1, y + 1, left + SIZE - 1, y + SIZE - 1, EditorTheme.INSET);
        graphics.fill(left + 1, y + 1, left + SIZE - 1, y + SIZE - 1, argb);
    }

    public static boolean contains(double mouseX, double mouseY, int x, int y) {
        return mouseX >= x && mouseX < x + HITBOX_WIDTH
                && mouseY >= y && mouseY < y + SIZE;
    }
}
