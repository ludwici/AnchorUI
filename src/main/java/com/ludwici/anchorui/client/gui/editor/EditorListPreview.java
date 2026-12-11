package com.ludwici.anchorui.client.gui.editor;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import com.ludwici.anchorui.api.binding.DataValuePaths;
import com.ludwici.anchorui.client.hud.HudLayoutOffsets;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Set;
import java.util.regex.Pattern;

public final class EditorListPreview {
    public static final int MAX_ROWS = 256;
    private static final Pattern ITEM_TEXT = Pattern.compile("\\{\\{item#([a-zA-Z0-9_.\\[\\]-]+)\\}\\}");
    private final Map<String, JsonArray> previews = new HashMap<>();

    public JsonArray get(String id) {
        JsonArray rows = previews.get(id);
        return rows == null ? null : rows.deepCopy();
    }

    public void set(String id, JsonArray rows) {
        if (rows == null) {
            previews.remove(id);
        } else {
            if (rows.size() > MAX_ROWS) {
                throw new IllegalArgumentException("Preview supports at most " + MAX_ROWS + " rows");
            }
            previews.put(id, rows.deepCopy());
        }
    }

    public boolean clear() {
        boolean changed = !previews.isEmpty();
        previews.clear();
        return changed;
    }

    public boolean generatedRow(String id) {
        return previews.keySet().stream().anyMatch(listId -> id.startsWith(listId + "/preview_entry_"));
    }

    public static boolean isPreviewWidget(String id) {
        return id != null && id.contains("/preview_entry_");
    }

    public static boolean referenceAllowed(String source, String target) {
        if (!isPreviewWidget(target)) {
            return true;
        }
        return isPreviewWidget(source) && previewRoot(source).equals(previewRoot(target));
    }

    private static String previewRoot(String id) {
        int start = id.indexOf("/preview_entry_") + "/preview_entry_".length();
        int end = id.indexOf('/', start);
        return end < 0 ? id : id.substring(0, end);
    }

    public static HudLayoutOffsets permanentOffsets(HudLayoutOffsets offsets) {
        Set<String> ids = new HashSet<>(offsets.allWidgetIds());
        ids.removeIf(EditorListPreview::isPreviewWidget);
        return offsets.onlyIds(ids);
    }

    public static JsonArray snapshot(JsonArray source) {
        JsonArray rows = new JsonArray();
        for (int index = 0; index < Math.min(source.size(), MAX_ROWS); index++) {
            rows.add(source.get(index).deepCopy());
        }
        return rows;
    }

    public static JsonElement newRow(JsonObject settings, JsonArray rows, JsonElement prototype) {
        return newRow(settings, rows, prototype, Map.of());
    }

    public static JsonElement newRow(JsonObject settings, JsonArray rows, JsonElement prototype, Map<String, JsonObject> templates) {
        String key = string(settings, "key");
        String itemPath = string(settings, "itemPath");
        JsonElement row = prototype == null ? new JsonObject() : prototype.deepCopy();
        if (prototype == null && !itemPath.isEmpty()) {
            row = writePath(row, DataValuePaths.tokens(itemPath), 0, new JsonPrimitive("Sample " + (rows.size() + 1)));
        } else if (prototype == null && !settings.has("template") && itemPath.isEmpty() && key.isEmpty()) {
            row = new JsonPrimitive("Sample " + (rows.size() + 1));
        }
        if (prototype == null && settings.has("template")) {
            Map<String, JsonElement> fields = new LinkedHashMap<>();
            String namespace = settings.has("id") && settings.get("id").getAsString().contains(":") ? settings.get("id").getAsString().split(":", 2)[0] : "anchorui";
            collectTemplate(settings.get("template"), namespace, templates, new HashSet<>(), fields, rows.size() + 1, 0);
            for (var field : fields.entrySet()) {
                List<String> tokens = DataValuePaths.tokens(field.getKey());
                if (DataValuePaths.resolve(row, tokens).isJsonNull()) {
                    row = writePath(row, tokens, 0, field.getValue());
                }
            }
        }
        if (!key.isEmpty()) {
            List<String> tokens = DataValuePaths.tokens(key);
            JsonElement previous = DataValuePaths.resolve(row, tokens);
            boolean numeric = previous.isJsonPrimitive() && previous.getAsJsonPrimitive().isNumber();
            for (int index = 1; index <= MAX_ROWS + 1; index++) {
                JsonPrimitive candidate = numeric ? new JsonPrimitive(-index) : new JsonPrimitive("anchorui:preview_" + index);
                boolean used = false;
                for (JsonElement existing : rows) {
                    JsonElement value = DataValuePaths.resolve(existing, tokens);
                    if (value.isJsonPrimitive() && value.getAsString().equals(candidate.getAsString())) {
                        used = true;
                        break;
                    }
                }
                if (!used) {
                    return writePath(row, tokens, 0, candidate);
                }
            }
            throw new IllegalArgumentException("No unique preview key available");
        }
        return row;
    }

    private static void collectTemplate(JsonElement template, String namespace, Map<String, JsonObject> templates, Set<String> visiting, Map<String, JsonElement> fields, int number, int depth) {
        if (template == null || depth > 32) {
            return;
        }
        if (template.isJsonPrimitive() && template.getAsJsonPrimitive().isString()) {
            String ref = template.getAsString();
            String id = ref.contains(":") ? ref : namespace + ":" + ref;
            if (visiting.add(id)) {
                collectTemplate(templates.get(id), id.split(":", 2)[0], templates, visiting, fields, number, depth + 1);
                visiting.remove(id);
            }
            return;
        }
        if (!template.isJsonObject()) {
            return;
        }
        JsonObject object = template.getAsJsonObject();
        if (object.has("ref")) {
            collectTemplate(object.get("ref"), namespace, templates, visiting, fields, number, depth + 1);
        }
        for (var entry : object.entrySet()) {
            collectFields(entry.getValue(), entry.getKey(), namespace, templates, visiting, fields, number, depth + 1);
        }
    }

    private static void collectFields(JsonElement value, String property, String namespace, Map<String, JsonObject> templates, Set<String> visiting, Map<String, JsonElement> fields, int number, int depth) {
        if (value == null || depth > 32) {
            return;
        }
        if (value.isJsonObject()) {
            JsonObject object = value.getAsJsonObject();
            if (object.has("item") && object.get("item").isJsonPrimitive() && object.get("item").getAsJsonPrimitive().isString()) {
                String path = object.get("item").getAsString();
                if (!path.isEmpty() && !fields.containsKey(path)) {
                    JsonElement fallback = object.get("fallback");
                    JsonElement sample = fallback != null && !fallback.isJsonNull() ? fallback.deepCopy() : switch (property) {
                        case "value", "max", "min", "width", "height", "x", "y", "u", "v" -> new JsonPrimitive(number);
                        case "hidden", "visibleWhen", "enabledWhen" -> new JsonPrimitive(true);
                        case "texture" -> new JsonPrimitive("minecraft:textures/block/stone.png");
                        case "color", "fillColor", "tint" -> new JsonPrimitive("#FFFFFFFF");
                        default -> new JsonPrimitive("Sample " + number);
                    };
                    fields.put(path, sample);
                }
                return;
            }
            collectTemplate(object, namespace, templates, visiting, fields, number, depth + 1);
        } else if (value.isJsonArray()) {
            for (JsonElement child : value.getAsJsonArray()) {
                collectFields(child, property, namespace, templates, visiting, fields, number, depth + 1);
            }
        } else if (value.isJsonPrimitive() && value.getAsJsonPrimitive().isString()) {
            var matcher = ITEM_TEXT.matcher(value.getAsString());
            while (matcher.find()) {
                fields.putIfAbsent(matcher.group(1), new JsonPrimitive("Sample " + number));
            }
        }
    }

    private static String string(JsonObject settings, String name) {
        return settings.has(name) ? settings.get(name).getAsString() : "";
    }

    private static JsonElement writePath(JsonElement value, List<String> tokens, int offset, JsonElement replacement) {
        if (offset == tokens.size()) {
            return replacement.deepCopy();
        }
        String token = tokens.get(offset);
        if (token.startsWith("[")) {
            int index = Integer.parseInt(token.substring(1, token.length() - 1));
            if (index >= MAX_ROWS) {
                throw new IllegalArgumentException("Preview array path index exceeds 255");
            }
            JsonArray array = value != null && value.isJsonArray() ? value.getAsJsonArray() : new JsonArray();
            while (array.size() <= index) {
                array.add(JsonNull.INSTANCE);
            }
            array.set(index, writePath(array.get(index), tokens, offset + 1, replacement));
            return array;
        }
        JsonObject object = value != null && value.isJsonObject() ? value.getAsJsonObject() : new JsonObject();
        object.add(token, writePath(object.get(token), tokens, offset + 1, replacement));
        return object;
    }
}
