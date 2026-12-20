package com.ludwici.anchorui.client.gui.editor;

import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

import java.util.List;

public final class EditorInspectorChrome {
    public static final int WIDTH = 234;
    public static final int HEADER_HEIGHT = 27;
    public static final int ADD_TOP = 27;
    public static final int ACTION_TOP = 47;
    public static final int TABS_TOP = 77;
    public static final int CONTENT_TOP = 101;
    public static final int BUTTON_HEIGHT = 17;
    public static final int MIN_HEIGHT = 168;
    private static final int COLLAPSED_WIDTH = 104;

    private EditorInspectorChrome() {
    }

    public static int expandedHeight(int screenHeight, int y) {
        return Math.max(160, Math.min(440, screenHeight - y - 8));
    }

    public static int contentBottom(int y, int height) {
        return y + height - 42;
    }

    public static int visibleX(int x, int width, boolean collapsed) {
        return collapsed ? x + width - COLLAPSED_WIDTH : x;
    }

    public static int visibleWidth(int width, boolean collapsed) {
        return collapsed ? COLLAPSED_WIDTH : width;
    }

    public static boolean collapseHit(double mouseX, double mouseY, int x, int y, int width) {
        return mouseX >= x + width - 30 && mouseX < x + width && mouseY >= y && mouseY < y + HEADER_HEIGHT;
    }

    public static void positionControls(List<Button> controls, Button headerAction, int x, int y, int width, int height) {
        int left = x + 7;
        int usable = width - 14;
        int half = (usable - 6) / 2;
        int third = (usable - 8) / 3;
        place(controls.get(0), left, y + ADD_TOP, half);
        place(controls.get(1), left + half + 6, y + ADD_TOP, usable - half - 6);
        for (int index = 0; index < 3; index++) {
            place(controls.get(index + 2), left + (third + 4) * index, y + ACTION_TOP, index == 2 ? usable - (third + 4) * 2 : third);
        }
        place(controls.get(5), left, y + height - 22, half);
        place(controls.get(6), left + half + 6, y + height - 22, usable - half - 6);
        place(headerAction, x + width - 77, y + 5, 44);
    }

    private static void place(Button button, int x, int y, int width) {
        button.setWidth(width);
        button.setPosition(x, y);
    }

    public static void renderPanel(GuiGraphics graphics, Font font, int x, int y, int width, int expandedHeight, boolean collapsed, int mouseX, int mouseY) {
        int height = collapsed ? HEADER_HEIGHT : expandedHeight;
        EditorTheme.panel(graphics, x, y, width, height, HEADER_HEIGHT);
        if (!collapsed) {
            graphics.fill(x + 1, y + height - 42, x + width - 1, y + height - 1, EditorTheme.HEADER);
            graphics.fill(x + 1, y + height - 42, x + width - 1, y + height - 41, EditorTheme.DIVIDER);
        }
        graphics.drawString(font, Component.literal("Inspector").withStyle(ChatFormatting.BOLD), x + 8, y + 9, EditorTheme.TEXT, false);
        boolean collapseHovered = collapseHit(mouseX, mouseY, x, y, width);
        EditorTheme.frame(graphics, x + width - 25, y + 5, 19, 17, collapseHovered ? EditorTheme.HOVER : EditorTheme.CONTROL, collapseHovered ? EditorTheme.ACCENT : EditorTheme.BORDER);
        EditorTheme.centered(graphics, font, collapsed ? "+" : "-", x + width - 25, y + 5, 19, 17, EditorTheme.MUTED);
    }

    public static void renderTabs(EditorInspectorTabs tabs, GuiGraphics graphics, Font font, int x, int y, int width, int mouseX, int mouseY) {
        tabs.render(graphics, font, x + 7, y + TABS_TOP, width - 14, mouseX, mouseY);
    }

    public static boolean clickTabs(EditorInspectorTabs tabs, double mouseX, double mouseY, int x, int y, int width) {
        return tabs.click(mouseX, mouseY, x + 7, y + TABS_TOP, width - 14);
    }

    public static void renderStatus(GuiGraphics graphics, Font font, String status, int x, int y, int width, int height) {
        if (!status.isEmpty()) {
            graphics.drawString(font, font.plainSubstrByWidth(status, width - 18), x + 8, y + height - 35, EditorTheme.ACCENT_TEXT, false);
        }
    }
}
