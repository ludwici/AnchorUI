package com.ludwici.anchorui.client.gui.editor;

import com.ludwici.anchorui.client.gui.editor.EditorInspector.AnchorAction;
import com.ludwici.anchorui.client.gui.editor.EditorInspector.Row;
import com.ludwici.anchorui.client.hud.AnchorHudManager;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import java.util.List;
import java.util.Map;

public final class EditorInspectorRows {
    private EditorInspectorRows() {
    }

    public static void append(List<Row> lines, Font font, int width, String label, int color, AnchorHudManager.EditableProperty property, boolean modified) {
        int reserved = property == null ? 20 : 39;
        int available = Math.max(20, (int) ((width - reserved) / EditorInspector.SCALE));
        boolean first = true;
        for (FormattedCharSequence part : font.split(Component.literal(label), available)) {
            lines.add(new Row(part, color, first ? property : null, modified, null));
            first = false;
        }
    }

    public static void section(List<Row> lines, Font font, int width, InspectorSections sections, String id, String title, int color) {
        sections.register(id, lines.size());
        String clipped = font.plainSubstrByWidth(sections.label(id, title), Math.max(24, (int) ((width - 22) / EditorInspector.SCALE)));
        lines.add(new Row(Component.literal(clipped).getVisualOrderText(), color, null, false, null));
    }

    public static void anchor(List<Row> lines, Font font, int width, Map<Integer, AnchorAction> actions, String text, int index, String field) {
        actions.put(lines.size(), new AnchorAction(index, field));
        String label = font.plainSubstrByWidth(text, Math.max(24, (int) ((width - 28) / EditorInspector.SCALE)));
        lines.add(new Row(Component.literal(label).getVisualOrderText(), "delete".equals(field) ? 0xFFFF9887 : 0xFF92DFCE, null, false, null));
    }
}
