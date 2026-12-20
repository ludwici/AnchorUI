package com.ludwici.anchorui.client.gui.editor;

import net.minecraft.client.gui.GuiGraphics;

public final class EditorInspectorCheckbox {
    private EditorInspectorCheckbox() {
    }

    public static void render(GuiGraphics graphics, int x, int y, boolean checked, int mouseX, int mouseY) {
        int left = x + EditorInspectorButton.HITBOX_OFFSET;
        int size = EditorInspectorButton.SIZE;
        EditorTheme.frame(graphics, left, y, size, size, checked ? EditorTheme.PRIMARY : EditorTheme.INSET, checked ? EditorTheme.ACCENT : EditorTheme.BORDER);
        if (checked) {
            int mark = 5;
            int inset = (size - mark) / 2;
            graphics.fill(left + inset, y + inset, left + inset + mark, y + inset + mark, EditorTheme.TEXT);
        }
        if (EditorInspectorButton.contains(mouseX, mouseY, x, y)) {
            EditorInspectorButton.drawHoverBorder(graphics, left, y);
        }
    }
}
