package com.ludwici.anchorui.api.binding;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.locale.Language;

public final class LocalizedText {
    private LocalizedText() {
    }

    public static boolean isTranslation(JsonElement value) {
        return value != null && value.isJsonObject() && value.getAsJsonObject().has("key");
    }

    public static String resolve(JsonObject value) {
        JsonElement key = value.get("key");
        if (key == null || !key.isJsonPrimitive() || !key.getAsJsonPrimitive().isString() || key.getAsString().isBlank()) {
            throw new IllegalArgumentException("text.key must be a non-empty string");
        }
        if (value.has("bind")) {
            throw new IllegalArgumentException("text.key and text.bind cannot be combined");
        }
        JsonElement fallback = value.get("fallback");
        if (fallback != null && (!fallback.isJsonPrimitive() || !fallback.getAsJsonPrimitive().isString())) {
            throw new IllegalArgumentException("text.fallback must be a string");
        }
        return Language.getInstance().getOrDefault(key.getAsString(), fallback == null ? "" : fallback.getAsString());
    }
}
