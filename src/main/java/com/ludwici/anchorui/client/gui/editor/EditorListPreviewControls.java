package com.ludwici.anchorui.client.gui.editor;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import com.ludwici.anchorui.api.binding.DataValuePaths;
import com.ludwici.anchorui.api.widget.WidgetTemplateRegistry;
import com.ludwici.anchorui.client.UiResourceManager;
import com.ludwici.anchorui.client.gui.editor.EditorInspector.Row;
import com.ludwici.anchorui.client.gui.editor.EditorListPreviewData.Type;
import net.minecraft.client.gui.Font;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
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

    public void append(List<Row> lines, Font font, int width, InspectorSections sections, String id, JsonObject config, JsonArray rows, Supplier<JsonArray> live, Predicate<JsonArray> apply, EditorValueDialog dialog, Consumer<String> status, BiConsumer<List<String>, Consumer<String>> choose, IntConsumer selectWidget) {
        if (config == null) {
            return;
        }
        EditorInspectorRows.section(lines, font, width, sections, "preview_data", "PREVIEW DATA (editor only)", EditorTheme.ACCENT_TEXT);
        if (!sections.expanded("preview_data")) {
            return;
        }
        if (rows == null) {
            action(lines, font, width, sections, "copy_live", "Use test data (copy live rows)", () -> attempt(status, () -> apply.test(EditorListPreview.snapshot(live.get()))));
            action(lines, font, width, sections, "empty", "Use test data (start empty)", () -> apply.test(new JsonArray()));
            return;
        }
        EditorInspectorRows.append(lines, font, width, rows.size() + " test rows | not saved", EditorTheme.MUTED, null, false);
        action(lines, font, width, sections, "live", "Return to live data", () -> apply.test(null));
        action(lines, font, width, sections, "clear", "Clear test rows", () -> apply.test(new JsonArray()));
        if (rows.size() < EditorListPreview.MAX_ROWS) {
            action(lines, font, width, sections, "add", "[+] Add row", () -> attempt(status, () -> {
                JsonElement prototype = rows.isEmpty() ? null : rows.get(0);
                JsonArray next = rows.deepCopy();
                Map<String, JsonObject> templates = new HashMap<>(WidgetTemplateRegistry.definitions());
                templates.putAll(UiResourceManager.INSTANCE.getDefinitions().exportForResolution());
                next.add(EditorListPreview.newRow(config, rows, prototype, templates));
                if (apply.test(next)) {
                    selectedRows.put(id, next.size() - 1);
                }
            }));
        }
        int selected = Math.min(selectedRows.getOrDefault(id, 0), rows.size() - 1);
        if (selected >= 0) {
            String key = config.has("key") ? config.get("key").getAsString() : "";
            List<String> keyPath = DataValuePaths.tokens(key);
            JsonElement row = rows.get(selected);
            String selectedSection = "preview_values:" + id;
            EditorInspectorRows.section(lines, font, width, sections, selectedSection, "ROW " + (selected + 1) + " / " + rows.size(), EditorTheme.ACCENT_TEXT);
            if (sections.expanded(selectedSection)) {
                if (selectWidget != null) {
                    action(lines, font, width, sections, "inspect_widget", "Edit row widget >", () -> selectWidget.accept(selected));
                }
                if (rows.size() < EditorListPreview.MAX_ROWS) {
                    action(lines, font, width, sections, "duplicate", "Duplicate row", () -> attempt(status, () -> {
                        JsonArray next = rows.deepCopy();
                        next.add(EditorListPreview.newRow(config, rows, row));
                        if (apply.test(next)) {
                            selectedRows.put(id, next.size() - 1);
                        }
                    }));
                }
                action(lines, font, width, sections, "delete", "Delete row", () -> {
                    JsonArray next = rows.deepCopy();
                    next.remove(selected);
                    if (apply.test(next)) {
                        selectedRows.put(id, Math.max(0, selected - 1));
                    }
                });
                EditorInspectorRows.append(lines, font, width, "VALUES", EditorTheme.MUTED, null, false);
                values(lines, font, width, sections, rows, selected, row, List.of(), "Value", keyPath, apply, dialog, 0);
                String schemaSection = "preview_structure:" + id;
                EditorInspectorRows.section(lines, font, width, sections, schemaSection, "DATA STRUCTURE", EditorTheme.MUTED);
                if (sections.expanded(schemaSection)) {
                    EditorInspectorRows.append(lines, font, width, "Object fields apply to matching rows.", EditorTheme.MUTED, null, false);
                    structure(lines, font, width, sections, rows, selected, row, List.of(), "Row", keyPath, apply, dialog, choose, status, 0);
                }
            }
        }
        for (int index = 0; index < rows.size(); index++) {
            int rowIndex = index;
            String label = (index == selected ? "> " : "  ") + "Row " + (index + 1) + " - " + summary(rows.get(index));
            action(lines, font, width, sections, "select_" + index, label, () -> selectedRows.put(id, rowIndex));
        }
    }

    private void values(List<Row> lines, Font font, int width, InspectorSections sections, JsonArray rows, int row, JsonElement value, List<String> path, String label, List<String> key, Predicate<JsonArray> apply, EditorValueDialog dialog, int depth) {
        if (depth > 16) {
            return;
        }
        Type type = Type.of(value);
        if (type == Type.OBJECT || type == Type.LIST) {
            if (!path.isEmpty()) {
                String section = "preview_value:" + path;
                EditorInspectorRows.section(lines, font, width, sections, section, label + " (" + type.label() + ")", EditorTheme.MUTED);
                if (!sections.expanded(section)) {
                    return;
                }
            }
            children(value, path, (child, childPath, name) -> values(lines, font, width, sections, rows, row, child, childPath, name, key, apply, dialog, depth + 1));
            return;
        }
        String title = label + ": " + summary(value);
        if (EditorListPreviewData.protectsKey(path, key) || type == Type.NULL) {
            EditorInspectorRows.append(lines, font, width, title + (type == Type.NULL ? "" : " (key)"), EditorTheme.MUTED, null, false);
        } else if (type == Type.BOOLEAN) {
            action(lines, font, width, sections, "value_" + path, (value.getAsBoolean() ? "[x] " : "[ ] ") + label, () -> apply.test(EditorListPreviewData.replace(rows, row, path, new JsonPrimitive(!value.getAsBoolean()))));
        } else {
            action(lines, font, width, sections, "value_" + path, title, () -> dialog.openText(label + " (" + type.label() + ")", value.getAsString(), input -> apply.test(EditorListPreviewData.replace(rows, row, path, type == Type.NUMBER ? EditorListPreviewData.number(input) : new JsonPrimitive(input)))));
        }
    }

    private void structure(List<Row> lines, Font font, int width, InspectorSections sections, JsonArray rows, int row, JsonElement value, List<String> path, String label, List<String> key, Predicate<JsonArray> apply, EditorValueDialog dialog, BiConsumer<List<String>, Consumer<String>> choose, Consumer<String> status, int depth) {
        if (depth > 16) {
            return;
        }
        Type type = Type.of(value);
        boolean protectedPath = EditorListPreviewData.protectsKey(path, key);
        String section = "preview_schema:" + path;
        if (!path.isEmpty()) {
            EditorInspectorRows.section(lines, font, width, sections, section, label + " : " + type.label(), EditorTheme.MUTED);
            if (!sections.expanded(section)) {
                return;
            }
        }
        if (!protectedPath) {
            action(lines, font, width, sections, "type_" + path, "Type: " + type.label() + " >", () -> choose.accept(Type.labels(), choice -> attempt(status, () -> {
                Type next = Type.fromLabel(choice);
                if (next != type) {
                    apply.test(EditorListPreviewData.changeType(rows, row, path, next));
                }
            })));
            if (!path.isEmpty()) {
                action(lines, font, width, sections, "remove_" + path, "Remove field / item: " + label, () -> apply.test(EditorListPreviewData.removeField(rows, row, path)));
            }
        } else if (!path.isEmpty()) {
            EditorInspectorRows.append(lines, font, width, "Required key path", EditorTheme.MUTED, null, false);
        }
        if (type == Type.OBJECT) {
            action(lines, font, width, sections, "add_field_" + path, "[+] Add field >", () -> choose.accept(Type.labels(), choice -> dialog.openText("New " + choice.toLowerCase(Locale.ROOT) + " field name", "", name -> apply.test(EditorListPreviewData.addField(rows, row, path, name, Type.fromLabel(choice))))));
        } else if (type == Type.LIST && !protectedPath) {
            action(lines, font, width, sections, "add_item_" + path, "[+] Add item >", () -> choose.accept(Type.labels(), choice -> attempt(status, () -> apply.test(EditorListPreviewData.appendItem(rows, row, path, Type.fromLabel(choice))))));
        }
        children(value, path, (child, childPath, name) -> structure(lines, font, width, sections, rows, row, child, childPath, name, key, apply, dialog, choose, status, depth + 1));
    }

    private interface Child {
        void accept(JsonElement value, List<String> path, String label);
    }

    private static void children(JsonElement value, List<String> path, Child consumer) {
        if (value.isJsonObject()) {
            for (var field : value.getAsJsonObject().entrySet()) {
                consumer.accept(field.getValue(), EditorListPreviewData.child(path, field.getKey()), field.getKey());
            }
        } else if (value.isJsonArray()) {
            for (int index = 0; index < value.getAsJsonArray().size(); index++) {
                String token = "[" + index + "]";
                consumer.accept(value.getAsJsonArray().get(index), EditorListPreviewData.child(path, token), token);
            }
        }
    }

    private static String summary(JsonElement value) {
        if (value.isJsonObject()) {
            for (String field : List.of("name", "title", "text", "label")) {
                JsonElement label = value.getAsJsonObject().get(field);
                if (label != null && label.isJsonPrimitive() && label.getAsJsonPrimitive().isString()) {
                    return label.getAsString();
                }
            }
            return "Object (" + value.getAsJsonObject().size() + " fields)";
        }
        if (value.isJsonArray()) {
            return "List (" + value.getAsJsonArray().size() + " items)";
        }
        return value.isJsonNull() ? "Null" : value.getAsString();
    }

    private static void attempt(Consumer<String> status, Runnable operation) {
        try {
            operation.run();
        } catch (RuntimeException exception) {
            status.accept(exception.getMessage());
        }
    }

    private void action(List<Row> lines, Font font, int width, InspectorSections sections, String key, String label, Runnable handler) {
        String id = "preview_action:" + key;
        actions.put(id, handler);
        EditorInspectorRows.action(lines, font, width, sections, id, label);
    }
}
