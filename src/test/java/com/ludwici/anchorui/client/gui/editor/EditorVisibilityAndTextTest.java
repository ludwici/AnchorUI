package com.ludwici.anchorui.client.gui.editor;

import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import com.ludwici.anchorui.api.WidgetTypeIds;
import com.ludwici.anchorui.client.hud.HudLayoutOffsets;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class EditorVisibilityAndTextTest {
    @Test
    void visibilityOverridesRoundTripAndReset() {
        String id = "anchorui:invisible";
        var offsets = new HudLayoutOffsets();
        var mode = HudLayoutOffsets.Visibility.DEFAULT;
        assertEquals(mode, offsets.visibility(id));
        assertFalse(mode.resolve(false));
        assertTrue(mode.resolve(true));
        offsets.setVisibility(id, HudLayoutOffsets.Visibility.VISIBLE);
        assertTrue(offsets.visibility(id).resolve(false));
        assertTrue(offsets.toJson().toString().contains("\"hidden\":false"));
        var loaded = HudLayoutOffsets.fromJson(offsets.toJson());
        assertEquals(HudLayoutOffsets.Visibility.VISIBLE, loaded.visibility(id));
        assertEquals(HudLayoutOffsets.Visibility.VISIBLE, loaded.copy().visibility(id));
        assertEquals(HudLayoutOffsets.Visibility.VISIBLE, loaded.onlyIds(Set.of(id)).visibility(id));
        loaded.setVisibility(id, HudLayoutOffsets.Visibility.HIDDEN);
        assertFalse(loaded.visibility(id).resolve(true));
        assertEquals(HudLayoutOffsets.Visibility.HIDDEN, HudLayoutOffsets.fromJson(loaded.toJson()).visibility(id));
        loaded.setVisibility(id, HudLayoutOffsets.Visibility.DEFAULT);
        assertTrue(loaded.sameAs(new HudLayoutOffsets()));
    }

    @Test
    void localizedTextRemainsAnObjectAndLiteralJsonRemainsAString() {
        String id = "anchorui:label";
        var offsets = new HudLayoutOffsets();
        var source = new JsonObject();
        source.addProperty("type", "anchorui:text");
        source.addProperty("text", "Original");
        var control = textControl(id, source, offsets);
        var translation = new JsonObject();
        translation.addProperty("key", "anchorui.test.unknown");
        translation.addProperty("fallback", "Example");
        var parsed = AppearanceInspectorControls.parseEditorInput(control, translation.toString());
        offsets.setSettingOverride(id, "appearance", "text", parsed);
        var loaded = HudLayoutOffsets.fromJson(offsets.toJson());
        assertEquals(translation, loaded.widgetSettings(id, source).get("text"));
        assertEquals(translation, textControl(id, source, loaded).textValue());
        assertTrue(textControl(id, source, loaded).modified());
        assertTrue(AppearanceInspectorControls.matchesSource(textControl(id, source, loaded), new JsonPrimitive("Original")));
        var literal = new JsonPrimitive(translation.toString());
        assertEquals(literal, AppearanceInspectorControls.parseEditorInput(control, literal.toString()));
        translation.addProperty("fallback", "");
        var withoutFallback = AppearanceInspectorControls.parseEditorInput(control, translation.toString()).getAsJsonObject();
        assertFalse(withoutFallback.has("fallback"));
        loaded.clearSettingOverride(id, "appearance", "text");
        assertEquals(source, loaded.widgetSettings(id, source));
    }

    private AppearanceInspectorControls.Control textControl(String id, JsonObject source, HudLayoutOffsets offsets) {
        return AppearanceInspectorControls.describe(id, WidgetTypeIds.TEXT, source, offsets).stream()
                .filter(control -> control.field().path().equals("text")).findFirst().orElseThrow();
    }
}
