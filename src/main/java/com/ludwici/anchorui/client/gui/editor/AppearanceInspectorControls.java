package com.ludwici.anchorui.client.gui.editor;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import com.google.gson.JsonParser;
import com.ludwici.anchorui.api.binding.DataBindingSpec;
import com.google.gson.JsonParseException;
import com.ludwici.anchorui.api.binding.LocalizedText;
import com.ludwici.anchorui.api.widget.WidgetEditorRegistry;
import com.ludwici.anchorui.api.WidgetTypeIds;
import com.ludwici.anchorui.client.hud.HudLayoutOffsets;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class AppearanceInspectorControls {
    public record Control(WidgetEditorRegistry.Field field, String value, boolean modified, String sourceValue, JsonElement textValue, JsonElement sourceTextValue, boolean supportsBinding) {
        public Control(WidgetEditorRegistry.Field field, String value, boolean modified, String sourceValue) {
            this(field, value, modified, sourceValue, null, null, false);
        }

        public Control(WidgetEditorRegistry.Field field, String value, boolean modified) {
            this(field, value, modified, value);
        }

        public boolean textual() {
            return switch (field.kind()) {
                case TEXT, COLOR, TEXTURE -> true;
                default -> false;
            };
        }

        public boolean booleanField() {
            return field.kind() == WidgetEditorRegistry.Kind.BOOLEAN;
        }
    }

    private AppearanceInspectorControls() {
    }

    public static List<Control> describe(String id, ResourceLocation type, JsonObject settings, HudLayoutOffsets offsets) {
        List<Control> result = new ArrayList<>();
        for (WidgetEditorRegistry.Field field : WidgetEditorRegistry.fields(type)) {
            JsonElement source = read(settings, field.path());
            if (isWidgetText(field)) {
                JsonElement original = isTextValue(source) ? source : field.fallback();
                JsonElement override = offsets.settingOverride(id, "appearance", field.path());
                JsonElement current = override == null ? original : override;
                result.add(new Control(field, textLabel(current), override != null && !current.equals(original), textLabel(original), current.deepCopy(), original.deepCopy(), WidgetTypeIds.TEXT.equals(type)));
                continue;
            }
            String value = source != null && source.isJsonPrimitive()
                    ? source.getAsString() : field.fallback().getAsString();
            String original = value;
            JsonElement override = offsets.settingOverride(id, "appearance", field.path());
            if (override != null) {
                value = override.getAsString();
            }
            result.add(new Control(field, value, override != null && !sameValue(field, value, original), original));
        }
        return List.copyOf(result);
    }

    public static boolean isWidgetText(WidgetEditorRegistry.Field field) {
        return field.kind() == WidgetEditorRegistry.Kind.TEXT && "text".equals(field.path());
    }

    private static boolean isTextValue(JsonElement value) {
        return value != null && (value.isJsonPrimitive() && value.getAsJsonPrimitive().isString()
                || value.isJsonObject() && (value.getAsJsonObject().has("key") || value.getAsJsonObject().has("bind")));
    }

    private static String textLabel(JsonElement value) {
        if (value.isJsonPrimitive()) {
            return value.getAsString();
        }
        return LocalizedText.isTranslation(value) ? "Key: " + value.getAsJsonObject().get("key").getAsString() : value.toString();
    }

    public static JsonElement parseEditorValue(WidgetEditorRegistry.Field field, String value) {
        if (isWidgetText(field) && value.stripLeading().startsWith("{")) {
            JsonElement candidate;
            try {
                candidate = JsonParser.parseString(value);
            } catch (JsonParseException exception) {
                return parse(field, value);
            }
            if (isTextValue(candidate) && candidate.isJsonObject()) {
                return validateStored(field, candidate);
            }
        }
        return parse(field, value);
    }

    public static JsonElement parseEditorInput(Control control, String value) {
        if (control.textValue() != null) {
            JsonElement parsed = validateStored(control.field(), JsonParser.parseString(value));
            if (parsed.isJsonObject() && parsed.getAsJsonObject().has("bind") && !control.supportsBinding()) {
                throw new IllegalArgumentException("This widget does not support text bindings");
            }
            return parsed;
        }
        return parse(control.field(), value);
    }

    public static JsonElement validateStored(WidgetEditorRegistry.Field field, JsonElement value) {
        if (isWidgetText(field) && value.isJsonObject()) {
            JsonObject object = value.getAsJsonObject();
            if (LocalizedText.isTranslation(object)) {
                LocalizedText.resolve(object);
                String key = object.get("key").getAsString();
                String fallback = object.has("fallback") ? object.get("fallback").getAsString() : "";
                if (key.length() > field.max() || fallback.length() > field.max()) {
                    throw new IllegalArgumentException("Text exceeds " + (int) field.max() + " characters");
                }
                JsonObject result = new JsonObject();
                result.addProperty("key", key);
                if (!fallback.isEmpty()) {
                    result.addProperty("fallback", fallback);
                }
                return result;
            }
            if (object.has("bind")) {
                DataBindingSpec.parse(object, new JsonPrimitive(""), DataBindingSpec.Kind.STRING);
                return object.deepCopy();
            }
            throw new IllegalArgumentException("Expected text.key or text.bind");
        }
        if (!value.isJsonPrimitive() || isWidgetText(field) && !value.getAsJsonPrimitive().isString()) {
            throw new IllegalArgumentException("Invalid appearance value");
        }
        return parse(field, value.getAsString());
    }

    public static boolean matchesSource(Control control, JsonElement value) {
        if (control.sourceTextValue() != null) {
            if (value.equals(control.sourceTextValue())) {
                return true;
            }
            try {
                return value.equals(validateStored(control.field(), control.sourceTextValue()));
            } catch (RuntimeException exception) {
                return false;
            }
        }
        return sameValue(control.field(), value.getAsString(), control.sourceValue());
    }

    public static boolean sameValue(WidgetEditorRegistry.Field field, String current, String original) {
        try {
            return parse(field, current).equals(parse(field, original));
        } catch (RuntimeException exception) {
            return current.equals(original);
        }
    }

    public static JsonElement read(JsonObject settings, String path) {
        String[] segments = path.split("\\.");
        JsonElement current = settings;
        for (String segment : segments) {
            if (!current.isJsonObject()) {
                return null;
            }
            current = current.getAsJsonObject().get(segment);
            if (current == null || current.isJsonNull()) {
                return null;
            }
        }
        return current;
    }

    public static JsonPrimitive parse(WidgetEditorRegistry.Field field, String value) {
        String trimmed = value.trim();
        return switch (field.kind()) {
            case TEXT -> {
                if (value.length() > field.max()) {
                    throw new IllegalArgumentException("Text exceeds " + (int) field.max() + " characters");
                }
                yield new JsonPrimitive(value);
            }
            case COLOR -> {
                if (!trimmed.matches("#(?:[a-fA-F0-9]{6}|[a-fA-F0-9]{8})")) {
                    throw new IllegalArgumentException("Color must be #RRGGBB or #AARRGGBB");
                }
                yield new JsonPrimitive(trimmed.toUpperCase(Locale.ROOT));
            }
            case TEXTURE -> {
                if (trimmed.isBlank() || ResourceLocation.tryParse(trimmed) == null) {
                    throw new IllegalArgumentException("Texture must be a valid namespaced resource location");
                }
                yield new JsonPrimitive(trimmed);
            }
            case INTEGER -> {
                int number = Integer.parseInt(trimmed);
                if (number < field.min() || number > field.max()) {
                    throw new IllegalArgumentException("Value must be between " + (int) field.min() + " and " + (int) field.max());
                }
                yield new JsonPrimitive(number);
            }
            case NUMBER -> {
                double number = Double.parseDouble(trimmed);
                if (!Double.isFinite(number) || number < field.min() || number > field.max()) {
                    throw new IllegalArgumentException("Value must be finite and within the configured range");
                }
                yield new JsonPrimitive(number);
            }
            case BOOLEAN -> {
                if (!"true".equalsIgnoreCase(trimmed) && !"false".equalsIgnoreCase(trimmed)) {
                    throw new IllegalArgumentException("Expected true or false");
                }
                yield new JsonPrimitive(Boolean.parseBoolean(trimmed));
            }
            case CHOICE -> {
                if (!field.choices().contains(trimmed)) {
                    throw new IllegalArgumentException("Expected one of " + field.choices());
                }
                yield new JsonPrimitive(trimmed);
            }
        };
    }

    public static JsonPrimitive stepped(Control control, int direction) {
        WidgetEditorRegistry.Field field = control.field();
        if (direction == 0) {
            throw new IllegalArgumentException("Step direction must not be zero");
        }
        if (field.kind() == WidgetEditorRegistry.Kind.BOOLEAN) {
            return new JsonPrimitive(!Boolean.parseBoolean(control.value()));
        }
        if (field.kind() == WidgetEditorRegistry.Kind.CHOICE) {
            List<String> values = field.choices();
            int index = Math.max(0, values.indexOf(control.value()));
            return new JsonPrimitive(values.get(Math.floorMod(index + (direction > 0 ? 1 : -1), values.size())));
        }
        if (field.kind() == WidgetEditorRegistry.Kind.INTEGER || field.kind() == WidgetEditorRegistry.Kind.NUMBER) {
            double number = Double.parseDouble(control.value());
            double next = Math.max(field.min(), Math.min(field.max(), number + (direction > 0 ? field.step() : -field.step())));
            return field.kind() == WidgetEditorRegistry.Kind.INTEGER
                    ? new JsonPrimitive((int) next) : new JsonPrimitive(next);
        }
        throw new IllegalArgumentException("Textual fields require the editor input");
    }
}
