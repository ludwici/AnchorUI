package com.ludwici.anchorui.client.gui.editor;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

public final class EditorTheme {
    public static final int PANEL = 0xFF191A23;
    public static final int HEADER = 0xFF252631;
    public static final int INSET = 0xFF14151D;
    public static final int ROW = 0xFF20212B;
    public static final int ROW_ALT = 0xFF23242E;
    public static final int SECTION = 0xFF303142;
    public static final int BORDER = 0xFF4C4D61;
    public static final int DIVIDER = 0xFF38394A;
    public static final int CONTROL = 0xFF2C2D3C;
    public static final int HOVER = 0xFF3B3950;
    public static final int SELECTED = 0xFF44365E;
    public static final int ACCENT = 0xFFBEA5F7;
    public static final int ACCENT_TEXT = 0xFFE4D8FF;
    public static final int PRIMARY = 0xFF6045A0;
    public static final int PRIMARY_HOVER = 0xFF7355B7;
    public static final int DANGER = 0xFF452D3A;
    public static final int DANGER_HOVER = 0xFF583343;
    public static final int DANGER_BORDER = 0xFF8F596C;
    public static final int TEXT = 0xFFF1F0F7;
    public static final int MUTED = 0xFFB9B8C9;
    public static final int DISABLED = 0xFF858598;
    public static final int WARNING = 0xFFFFD08A;
    public static final int ERROR = 0xFFFFA9B8;
    public static final int CANVAS_BOUNDS = 0xFFA3B5EB;
    public static final int CANVAS_SELECTION = 0xFFE0C6FF;
    public static final int CANVAS_TARGET = 0xFF83C5FF;
    public static final int CANVAS_GUIDE = 0xFF9CB9FF;
    public static final int CANVAS_VANILLA = 0xFFB8A0DB;
    public static final int CANVAS_INACTIVE = 0xFF888697;
    public static final int CANVAS_LABEL = 0xE8191A23;
    public static final int CANVAS_SELECTION_FILL = 0x28D7B6FF;
    public static final int SCRIM = 0xAD0C0D15;

    private EditorTheme() {
    }

    public static void frame(GuiGraphics graphics, int x, int y, int width, int height, int fill, int border) {
        if (width <= 0 || height <= 0) {
            return;
        }
        graphics.fill(x, y, x + width, y + height, border);
        if (width > 2 && height > 2) {
            graphics.fill(x + 1, y + 1, x + width - 1, y + height - 1, fill);
        }
    }

    public static void panel(GuiGraphics graphics, int x, int y, int width, int height, int headerHeight) {
        frame(graphics, x, y, width, height, PANEL, BORDER);
        graphics.fill(x + 1, y + 1, x + width - 1, y + headerHeight - 1, HEADER);
        graphics.fill(x + 1, y + headerHeight - 1, x + width - 1, y + headerHeight, DIVIDER);
    }

    public static void centered(GuiGraphics graphics, Font font, String label, int x, int y, int width, int height, int color) {
        String clipped = font.plainSubstrByWidth(label, Math.max(0, width - 4));
        graphics.drawString(font, clipped, x + (width - font.width(clipped)) / 2, y + (height - font.lineHeight) / 2 + 1, color, false);
    }

    public static String hex(int color) {
        return String.format("#%08X", color);
    }
}
