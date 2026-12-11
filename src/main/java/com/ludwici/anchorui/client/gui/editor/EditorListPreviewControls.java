package com.ludwici.anchorui.client.gui.editor;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import com.ludwici.anchorui.client.gui.editor.EditorInspector.Row;
import com.ludwici.anchorui.api.widget.WidgetTemplateRegistry;
import com.ludwici.anchorui.client.UiResourceManager;
import net.minecraft.client.gui.Font;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.function.Supplier;

public final class EditorListPreviewControls {
    private final Map<String, Runnable> actions = new HashMap<>();
    private final Map<String, Integer> selectedRows = new HashMap<>();

    public void clearActions() {
        actions.clear();
    }

    public boolean click(String action) {
        Runnable handler = actions.get(action);
        if (handler == null) {
            return false;
        }
        handler.run();
        return true;
    }

    public void append(List<Row> lines, Font font, int width, InspectorSections sections, String id, JsonObject config, JsonArray rows, Supplier<JsonArray> live, Predicate<JsonArray> apply, EditorValueDialog dialog, Consumer<String> status) {
        if (config == null) {
            return;
        }
        EditorInspectorRows.section(lines, font, width, sections, "preview_data", "PREVIEW DATA (editor only)", 0xFFFFD16B);
        if (!sections.expanded("preview_data")) {
            return;
        }
        if (rows == null) {
            action(lines, font, width, sections, "copy_live", "Use test data (copy live rows)", () -> {
                try {
                    apply.test(EditorListPreview.snapshot(live.get()));
                } catch (RuntimeException exception) {
                    status.accept(exception.getMessage());
                }
            });
            action(lines, font, width, sections, "empty", "Use test data (start empty)", () -> apply.test(new JsonArray()));
            return;
        }
        EditorInspectorRows.append(lines, font, width, rows.size() + " test rows | not saved", 0xFF96AEBE, null, false);
        action(lines, font, width, sections, "live", "Return to live data", () -> apply.test(null));
        action(lines, font, width, sections, "clear", "Clear test rows", () -> apply.test(new JsonArray()));
        if (rows.size() < EditorListPreview.MAX_ROWS) {
            action(lines, font, width, sections, "add", "[+] Add row", () -> {
                try {
                    JsonElement prototype = rows.isEmpty() ? null : rows.get(0);
                    JsonArray next = rows.deepCopy();
                    Map<String, JsonObject> templates = new HashMap<>(WidgetTemplateRegistry.definitions());
                    templates.putAll(UiResourceManager.INSTANCE.getDefinitions().exportForResolution());
                    next.add(EditorListPreview.newRow(config, rows, prototype, templates));
                    if (apply.test(next)) {
                        selectedRows.put(id, next.size() - 1);
                    }
                } catch (RuntimeException exception) {
                    status.accept(exception.getMessage());
                }
            });
        }
        int selected = Math.min(selectedRows.getOrDefault(id, 0), rows.size() - 1);
        if (selected >= 0) {
            JsonElement row = rows.get(selected);
            EditorInspectorRows.append(lines, font, width, "ROW " + (selected + 1) + " / " + rows.size(), 0xFFFFD16B, null, false);
            action(lines, font, width, sections, "edit", "Edit row value (JSON)", () -> dialog.openText("Row value (JSON)", row.toString(), value -> replace(rows, selected, JsonParser.parseString(value), apply)));
            if (row.isJsonObject()) {
                int fieldIndex = 0;
                for (var field : row.getAsJsonObject().entrySet()) {
                    String key = field.getKey();
                    JsonElement value = field.getValue();
                    String index = Integer.toString(fieldIndex++);
                    action(lines, font, width, sections, "field_" + index, key + ": " + value, () -> dialog.openText(key + (value.isJsonPrimitive() && value.getAsJsonPrimitive().isString() ? " (text)" : " (JSON value)"), value.isJsonPrimitive() && value.getAsJsonPrimitive().isString() ? value.getAsString() : value.toString(), input -> {
                        JsonObject changed = row.getAsJsonObject().deepCopy();
                        changed.add(key, value.isJsonPrimitive() && value.getAsJsonPrimitive().isString() ? new JsonPrimitive(input) : JsonParser.parseString(input));
                        return replace(rows, selected, changed, apply);
                    }));
                    action(lines, font, width, sections, "remove_" + index, "    Remove " + key, () -> {
                        JsonObject changed = row.getAsJsonObject().deepCopy();
                        changed.remove(key);
                        replace(rows, selected, changed, apply);
                    });
                }
                action(lines, font, width, sections, "add_field", "[+] Add field", () -> dialog.openText("New field name", "", input -> {
                    String key = input.trim();
                    if (key.isEmpty() || row.getAsJsonObject().has(key)) {
                        throw new IllegalArgumentException("Enter a new, non-empty field name");
                    }
                    JsonObject changed = row.getAsJsonObject().deepCopy();
                    changed.add(key, new JsonPrimitive(""));
                    return replace(rows, selected, changed, apply);
                }));
            }
            if (rows.size() < EditorListPreview.MAX_ROWS) {
                action(lines, font, width, sections, "duplicate", "Duplicate row", () -> {
                    try {
                        JsonArray next = rows.deepCopy();
                        next.add(EditorListPreview.newRow(config, rows, row));
                        if (apply.test(next)) {
                            selectedRows.put(id, next.size() - 1);
                        }
                    } catch (RuntimeException exception) {
                        status.accept(exception.getMessage());
                    }
                });
            }
            action(lines, font, width, sections, "delete", "Delete row", () -> {
                JsonArray next = rows.deepCopy();
                next.remove(selected);
                if (apply.test(next)) {
                    selectedRows.put(id, Math.max(0, selected - 1));
                }
            });
        }
        for (int index = 0; index < rows.size(); index++) {
            int rowIndex = index;
            String label = (index == selected ? "> " : "  ") + (index + 1) + ": " + rows.get(index);
            action(lines, font, width, sections, "select_" + index, label, () -> selectedRows.put(id, rowIndex));
        }
    }

    private static boolean replace(JsonArray rows, int index, JsonElement value, Predicate<JsonArray> apply) {
        JsonArray next = rows.deepCopy();
        next.set(index, value);
        return apply.test(next);
    }

    private void action(List<Row> lines, Font font, int width, InspectorSections sections, String key, String label, Runnable handler) {
        String id = "preview_action:" + key;
        actions.put(id, handler);
        EditorInspectorRows.action(lines, font, width, sections, id, label);
    }
}
