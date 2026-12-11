package com.ludwici.anchorui.client.gui.editor;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import com.ludwici.anchorui.api.widget.TemplateListExpander;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EditorListPreviewTest {
    private static JsonObject object(String json) {
        return JsonParser.parseString(json).getAsJsonObject();
    }

    @Test
    void snapshotsAreIsolatedPerWidgetAndNeverMutateLiveData() {
        var preview = new EditorListPreview();
        JsonArray live = JsonParser.parseString("[{\"name\":\"Live\"}]").getAsJsonArray();
        JsonArray copy = EditorListPreview.snapshot(live);
        preview.set("example:list", copy);
        copy.get(0).getAsJsonObject().addProperty("name", "Changed");
        preview.get("example:list").get(0).getAsJsonObject().addProperty("name", "Also changed");
        assertEquals("Live", preview.get("example:list").get(0).getAsJsonObject().get("name").getAsString());
        assertEquals("Live", live.get(0).getAsJsonObject().get("name").getAsString());
        assertNull(preview.get("example:other"));
        assertTrue(preview.generatedRow("example:list/entry_abc/text"));
        assertFalse(preview.generatedRow("example:list"));
        preview.set("example:list", new JsonArray());
        assertTrue(preview.get("example:list").isEmpty());
        assertTrue(preview.clear());
        assertNull(preview.get("example:list"));
        assertFalse(preview.generatedRow("example:list/entry_abc/text"));
    }

    @Test
    void emptyTemplateSuggestsFieldsFromNamedTemplatesAndNestedPaths() {
        var config = object("""
                {"id":"example:list","key":"id","template":"example:row"}
                """);
        var template = object("""
                {"type":"anchorui:button","text":"Quest: {{item#title}}","enabledWhen":{"item":"enabled","fallback":true},"onClick":{"type":"example:accept","quest":{"item":"id"}}}
                """);
        var rows = new JsonArray();
        var first = EditorListPreview.newRow(config, rows, null, Map.of("example:row", template)).getAsJsonObject();
        assertEquals("Sample 1", first.get("title").getAsString());
        assertTrue(first.get("enabled").getAsBoolean());
        rows.add(first);
        var second = EditorListPreview.newRow(config, rows, first);
        rows.add(second);
        assertFalse(first.get("id").equals(second.getAsJsonObject().get("id")));
        assertEquals(2, TemplateListExpander.expand(config, rows, "example:list", Map.of("example:row", template)).size());
        assertEquals("Sample 1", first.get("title").getAsString());
    }

    @Test
    void newRowsSupportNestedNumericKeysAndPlainDataLists() {
        var config = object("""
                {"key":"stats.ids[0]","template":{"type":"anchorui:text","text":{"item":"name"}}}
                """);
        var rows = new JsonArray();
        var first = object("""
                {"stats":{"ids":[3]},"name":"Example"}
                """);
        rows.add(first);
        var second = EditorListPreview.newRow(config, rows, first).getAsJsonObject();
        assertEquals(-1, second.getAsJsonObject("stats").getAsJsonArray("ids").get(0).getAsInt());
        assertEquals(3, first.getAsJsonObject("stats").getAsJsonArray("ids").get(0).getAsInt());
        assertEquals(new JsonPrimitive("Sample 1"), EditorListPreview.newRow(new JsonObject(), new JsonArray(), null));
        var plain = EditorListPreview.newRow(object("{\"itemPath\":\"stats.title\"}"), new JsonArray(), null).getAsJsonObject();
        assertEquals("Sample 1", plain.getAsJsonObject("stats").get("title").getAsString());
    }

    @Test
    void previewLimitsAndDisabledStateAreExplicit() {
        var preview = new EditorListPreview();
        var tooMany = new JsonArray();
        for (int index = 0; index <= EditorListPreview.MAX_ROWS; index++) {
            tooMany.add(index);
        }
        assertThrows(IllegalArgumentException.class, () -> preview.set("list", tooMany));
        assertEquals(EditorListPreview.MAX_ROWS, EditorListPreview.snapshot(tooMany).size());
        preview.set("list", new JsonArray());
        preview.set("list", null);
        assertNull(preview.get("list"));
    }
}
