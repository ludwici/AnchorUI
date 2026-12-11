package com.ludwici.anchorui.client.gui.editor;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import com.ludwici.anchorui.api.binding.DataValuePaths;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

final class EditorListPreviewData {
    enum Type {
        TEXT("Text"), NUMBER("Number"), BOOLEAN("Boolean"), OBJECT("Object"), LIST("List"), NULL("Null");

        private final String label;

        Type(String label) {
            this.label = label;
        }

        String label() {
            return label;
        }

        JsonElement initial() {
            return switch (this) {
                case TEXT -> new JsonPrimitive("");
                case NUMBER -> new JsonPrimitive(0);
                case BOOLEAN -> new JsonPrimitive(false);
                case OBJECT -> new JsonObject();
                case LIST -> new JsonArray();
                case NULL -> JsonNull.INSTANCE;
            };
        }

        static Type of(JsonElement value) {
            if (value == null || value.isJsonNull()) {
                return NULL;
            }
            if (value.isJsonObject()) {
                return OBJECT;
            }
            if (value.isJsonArray()) {
                return LIST;
            }
            if (value.getAsJsonPrimitive().isBoolean()) {
                return BOOLEAN;
            }
            return value.getAsJsonPrimitive().isNumber() ? NUMBER : TEXT;
        }

        static List<String> labels() {
            return List.of("Text", "Number", "Boolean", "Object", "List", "Null");
        }

        static Type fromLabel(String label) {
            for (Type type : values()) {
                if (type.label.equals(label)) {
                    return type;
                }
            }
            throw new IllegalArgumentException("Unknown field type");
        }
    }

    private EditorListPreviewData() {
    }

    static JsonPrimitive number(String value) {
        try {
            return new JsonPrimitive(new BigDecimal(value.trim()));
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException("Enter a valid number");
        }
    }

    static List<String> child(List<String> path, String token) {
        List<String> result = new ArrayList<>(path);
        result.add(token);
        return List.copyOf(result);
    }

    static boolean protectsKey(List<String> path, List<String> key) {
        if (key.isEmpty()) {
            return false;
        }
        int common = Math.min(path.size(), key.size());
        return path.subList(0, common).equals(key.subList(0, common));
    }

    static JsonArray replace(JsonArray rows, int row, List<String> path, JsonElement value) {
        JsonArray next = rows.deepCopy();
        if (path.isEmpty()) {
            next.set(row, value.deepCopy());
        } else {
            JsonElement parent = DataValuePaths.resolve(next.get(row), path.subList(0, path.size() - 1));
            String token = path.getLast();
            if (parent.isJsonObject()) {
                parent.getAsJsonObject().add(token, value.deepCopy());
            } else if (parent.isJsonArray()) {
                parent.getAsJsonArray().set(index(token), value.deepCopy());
            } else {
                throw new IllegalArgumentException("Field parent is not a container");
            }
        }
        return next;
    }

    static JsonArray addField(JsonArray rows, int row, List<String> parentPath, String name, Type type) {
        String field = name.trim();
        if (!field.matches("[\\p{L}\\p{N}_-]+") || field.length() > 128) {
            throw new IllegalArgumentException("Use letters, numbers, underscores or hyphens in a field name");
        }
        JsonArray next = rows.deepCopy();
        JsonElement selected = DataValuePaths.resolve(next.get(row), parentPath);
        if (!selected.isJsonObject() || selected.getAsJsonObject().has(field)) {
            throw new IllegalArgumentException("Enter a new field name");
        }
        for (JsonElement entry : next) {
            JsonElement parent = DataValuePaths.resolve(entry, parentPath);
            if (parent.isJsonObject() && !parent.getAsJsonObject().has(field)) {
                parent.getAsJsonObject().add(field, type.initial());
            }
        }
        return next;
    }

    static JsonArray removeField(JsonArray rows, int row, List<String> path) {
        JsonArray next = rows.deepCopy();
        List<String> parentPath = path.subList(0, path.size() - 1);
        String token = path.getLast();
        JsonElement selected = DataValuePaths.resolve(next.get(row), parentPath);
        if (selected.isJsonArray()) {
            selected.getAsJsonArray().remove(index(token));
        } else {
            for (JsonElement entry : next) {
                JsonElement parent = DataValuePaths.resolve(entry, parentPath);
                if (parent.isJsonObject()) {
                    parent.getAsJsonObject().remove(token);
                }
            }
        }
        return next;
    }

    static JsonArray changeType(JsonArray rows, int row, List<String> path, Type type) {
        JsonArray next = rows.deepCopy();
        if (path.isEmpty()) {
            return replace(next, row, path, type.initial());
        }
        List<String> parentPath = path.subList(0, path.size() - 1);
        String token = path.getLast();
        JsonElement selected = DataValuePaths.resolve(next.get(row), parentPath);
        if (selected.isJsonArray()) {
            selected.getAsJsonArray().set(index(token), type.initial());
        } else {
            for (JsonElement entry : next) {
                JsonElement parent = DataValuePaths.resolve(entry, parentPath);
                if (parent.isJsonObject() && parent.getAsJsonObject().has(token)) {
                    parent.getAsJsonObject().add(token, type.initial());
                }
            }
        }
        return next;
    }

    static JsonArray appendItem(JsonArray rows, int row, List<String> path, Type type) {
        JsonArray next = rows.deepCopy();
        JsonArray array = DataValuePaths.resolve(next.get(row), path).getAsJsonArray();
        if (array.size() >= EditorListPreview.MAX_ROWS) {
            throw new IllegalArgumentException("Too many array entries");
        }
        array.add(type.initial());
        return next;
    }

    private static int index(String token) {
        return Integer.parseInt(token.substring(1, token.length() - 1));
    }
}
