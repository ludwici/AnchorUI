package com.ludwici.anchorui.client.gui.editor;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import com.ludwici.anchorui.api.widget.TemplateListExpander;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.List;
import com.ludwici.anchorui.client.hud.HudLayoutOffsets;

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
        assertTrue(preview.generatedRow("example:list/preview_entry_abc/text"));
        assertFalse(preview.generatedRow("example:list"));
        preview.set("example:list", new JsonArray());
        assertTrue(preview.get("example:list").isEmpty());
        assertTrue(preview.clear());
        assertNull(preview.get("example:list"));
        assertFalse(preview.generatedRow("example:list/preview_entry_abc/text"));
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
    void previewWidgetsUseSeparateIdsAndTemporaryOverrides() {
        var config = object("""
                {"key":"id","template":{"type":"anchorui:text","text":{"item":"title"}}}
                """);
        var rows = JsonParser.parseString("[{\"id\":\"one\",\"title\":\"Sample\"}]").getAsJsonArray();
        var normal = TemplateListExpander.expand(config, rows, "example:list", Map.of()).getFirst().settings().get("id").getAsString();
        var preview = TemplateListExpander.expand(config, rows, "example:list", Map.of(), true).getFirst().settings().get("id").getAsString();
        assertFalse(normal.equals(preview));
        assertTrue(EditorListPreview.isPreviewWidget(preview));
        assertFalse(EditorListPreview.isPreviewWidget(normal));
        var offsets = new HudLayoutOffsets();
        offsets.setSettingOverride(preview, "appearance", "text", new JsonPrimitive("Preview only"));
        offsets.set(preview + "/child", 10, 20);
        offsets.set(normal, 1, 2);
        var permanent = EditorListPreview.permanentOffsets(offsets);
        assertEquals(1, permanent.allWidgetIds().size());
        assertTrue(permanent.allWidgetIds().contains(normal));
        assertEquals(3, offsets.allWidgetIds().size());
        assertFalse(EditorListPreview.referenceAllowed(normal, preview));
        assertTrue(EditorListPreview.referenceAllowed(preview + "/child", preview));
        assertFalse(EditorListPreview.referenceAllowed(preview, "example:list/preview_entry_other"));
        assertTrue(EditorListPreview.referenceAllowed(preview, "example:list"));
    }

    @Test
    void visualSchemaOperationsPreserveTypesAndProtectKeyPaths() {
        var source = JsonParser.parseString("[{\"id\":\"one\",\"stats\":{\"level\":1}},{\"id\":\"two\",\"stats\":{\"level\":2}}]").getAsJsonArray();
        var added = EditorListPreviewData.addField(source, 0, List.of("stats"), "enabled", EditorListPreviewData.Type.BOOLEAN);
        assertFalse(added.get(1).getAsJsonObject().getAsJsonObject("stats").get("enabled").getAsBoolean());
        var edited = EditorListPreviewData.replace(added, 0, List.of("stats", "enabled"), new JsonPrimitive(true));
        assertTrue(edited.get(0).getAsJsonObject().getAsJsonObject("stats").get("enabled").getAsBoolean());
        assertFalse(edited.get(1).getAsJsonObject().getAsJsonObject("stats").get("enabled").getAsBoolean());
        var typed = EditorListPreviewData.changeType(edited, 0, List.of("stats", "level"), EditorListPreviewData.Type.TEXT);
        assertTrue(typed.get(1).getAsJsonObject().getAsJsonObject("stats").get("level").getAsJsonPrimitive().isString());
        var removed = EditorListPreviewData.removeField(typed, 0, List.of("stats", "enabled"));
        assertFalse(removed.get(1).getAsJsonObject().getAsJsonObject("stats").has("enabled"));
        assertFalse(source.get(0).getAsJsonObject().getAsJsonObject("stats").has("enabled"));
        assertTrue(EditorListPreviewData.protectsKey(List.of("stats"), List.of("stats", "id")));
        assertTrue(EditorListPreviewData.protectsKey(List.of("id"), List.of("id")));
        assertFalse(EditorListPreviewData.protectsKey(List.of("stats", "level"), List.of("stats", "id")));
        assertEquals(2.5, EditorListPreviewData.number("2.5").getAsDouble());
        assertThrows(IllegalArgumentException.class, () -> EditorListPreviewData.number("no"));
        var withList = EditorListPreviewData.addField(source, 0, List.of(), "rewards", EditorListPreviewData.Type.LIST);
        var appended = EditorListPreviewData.appendItem(withList, 0, List.of("rewards"), EditorListPreviewData.Type.NUMBER);
        assertEquals(0, appended.get(0).getAsJsonObject().getAsJsonArray("rewards").get(0).getAsInt());
        assertTrue(appended.get(1).getAsJsonObject().getAsJsonArray("rewards").isEmpty());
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
