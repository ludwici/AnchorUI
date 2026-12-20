package com.ludwici.anchorui.client.gui.editor;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.ludwici.anchorui.client.gui.editor.EditorInspector.AnchorAction;
import com.ludwici.anchorui.client.gui.editor.EditorInspector.Row;
import com.ludwici.anchorui.client.hud.AnchorHudManager;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import java.util.List;
import java.util.Map;

public final class EditorInspectorRows {
    private static final Gson PRETTY = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    public static String sourceJson(JsonObject source) {
        return source == null ? "{}" : PRETTY.toJson(source);
    }

    public static void action(List<Row> lines, Font font, int width, InspectorSections sections, String id, String label) {
        sections.register(id, lines.size());
        String clipped = font.plainSubstrByWidth(label, Math.max(24, (int) ((width - 22) / EditorInspector.SCALE)));
        lines.add(new Row(Component.literal(clipped).getVisualOrderText(), EditorTheme.ACCENT, null, false, null));
    }

    public static void source(List<Row> lines, Font font, int width, InspectorSections sections, String json) {
        json(lines, font, width, sections, "copy_source", json);
    }

    public static void json(List<Row> lines, Font font, int width, InspectorSections sections, String copyAction, String json) {
        action(lines, font, width, sections, copyAction, "Copy JSON");
        int first = lines.size();
        for (String line : json.split("\\n", -1)) {
            append(lines, font, width, line, EditorTheme.MUTED, null, false);
        }
        sections.plain(first, lines.size());
    }

    public static void diagnostics(List<Row> lines, Font font, int width, InspectorSections sections, EditorDiagnostics.Summary diagnostics) {
        int first = lines.size();
        int number = 0;
        for (EditorDiagnostics.Entry entry : diagnostics.entries()) {
            if (number > 0) {
                lines.add(new Row(Component.empty().getVisualOrderText(), EditorTheme.TEXT, null, false, null));
            }
            int color = entry.severity() == EditorDiagnostics.Severity.ERROR ? EditorTheme.ERROR : EditorTheme.WARNING;
            append(lines, font, width, (++number) + ". " + entry.severity().name(), color, null, false);
            append(lines, font, width, entry.message(), EditorTheme.TEXT, null, false);
        }
        if (diagnostics.omitted() > 0) {
            append(lines, font, width, "... " + diagnostics.omitted() + " more issues (see latest.log)", EditorTheme.MUTED, null, false);
        }
        sections.plain(first, lines.size());
    }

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
        lines.add(new Row(Component.literal(label).getVisualOrderText(), "delete".equals(field) ? EditorTheme.ERROR : EditorTheme.ACCENT, null, false, null));
    }
}
