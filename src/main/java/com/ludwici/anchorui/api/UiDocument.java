package com.ludwici.anchorui.api;

import com.google.gson.JsonElement;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.ludwici.anchorui.api.binding.LocalizedText;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.LinkedHashMap;

public class UiDocument {
    public final String style;
    public final String namespace;
    public final JsonElement onOpen;
    public final JsonElement onClose;
    public final JsonObject initialState;
    public final JsonArray animations;
    public final List<WidgetDefinition> entities;
    public final Map<String, String> widgetParents;
    private final JsonObject source;

    public UiDocument(JsonObject root) {
        this(root, "anchorui");
    }

    public UiDocument(JsonObject root, String namespace) {
        this.namespace = namespace;
        source = root.deepCopy();
        if (root.has("state") && !root.get("state").isJsonObject()) {
            throw new IllegalArgumentException("Screen 'state' must be a JSON object");
        }
        initialState = root.has("state") ? root.getAsJsonObject("state").deepCopy() : new JsonObject();
        if (root.has("animation")) {
            throw new IllegalArgumentException("Unsupported 'animation' object; use 'animations' array");
        }
        if (root.has("animations") && !root.get("animations").isJsonArray()) {
            throw new IllegalArgumentException("'animations' must be a JSON array");
        }
        animations = root.has("animations") ? root.getAsJsonArray("animations").deepCopy() : new JsonArray();
        onOpen = root.has("onOpen") ? root.get("onOpen").deepCopy() : null;
        onClose = root.has("onClose") ? root.get("onClose").deepCopy() : null;
        style = GsonHelper.getAsString(root, "style", "anchorui:style/default");
        Map<String, String> parents = new LinkedHashMap<>();
        if (root.has("widgetParents")) {
            JsonObject parentDefinitions = GsonHelper.getAsJsonObject(root, "widgetParents");
            for (var entry : parentDefinitions.entrySet()) {
                parents.put(entry.getKey(), entry.getValue().getAsString());
            }
        }
        widgetParents = Map.copyOf(parents);
        List<WidgetDefinition> elements = new ArrayList<>();
        if (root.has("entities")) {
            for (var entry : GsonHelper.getAsJsonArray(root, "entities")) {
                elements.add(new WidgetDefinition(entry.getAsJsonObject()));
            }
        }
        entities = List.copyOf(elements);
    }

    public UiDocument copy() {
        return new UiDocument(source, namespace);
    }

    public static class WidgetDefinition {
        public final ResourceLocation type;
        public final String id;
        public final String text;
        public final String path;
        public final float scale;
        public final JsonObject settings;

        public WidgetDefinition(JsonObject root) {
            type = WidgetTypeIds.parse(GsonHelper.getAsString(root, "type"));
            id = GsonHelper.getAsString(root, "id", "");
            JsonElement value = root.get("text");
            text = LocalizedText.isTranslation(value) ? LocalizedText.resolve(value.getAsJsonObject())
                    : value != null && value.isJsonPrimitive() && value.getAsJsonPrimitive().isString() ? value.getAsString() : "";
            path = GsonHelper.getAsString(root, "path", "");
            scale = GsonHelper.getAsFloat(root, "scale", 1.0F);
            settings = root.deepCopy();
        }
    }
}
