package com.ludwici.anchorui.client.gui.editor;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import com.ludwici.anchorui.api.style.ElementAnchor;
import com.ludwici.anchorui.api.style.PositionElement;
import com.ludwici.anchorui.client.hud.HudLayoutOffsets;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class EditorCurrentJsonTest {
    private static JsonObject json(String value) {
        return JsonParser.parseString(value).getAsJsonObject();
    }

    @Test
    public void combinesEditsWithoutChangingSource() {
        String id = "anchorui:label";
        JsonObject source = json("""
                {"type":"anchorui:text","id":"anchorui:label","text":"Original","hidden":true,
                 "visibleWhen":false,"position":{"point":"CENTER","x":10},
                 "size":{"width":80,"height":20}}
                """);
        JsonObject before = source.deepCopy();
        HudLayoutOffsets offsets = new HudLayoutOffsets();
        offsets.set(id, -10, 12);
        offsets.setVisibility(id, HudLayoutOffsets.Visibility.VISIBLE);
        offsets.setSettingOverride(id, "appearance", "text", json("""
                {"key":"example.label","fallback":"Label"}
                """));
        offsets.setSettingOverride(id, "appearance", "size.width", new JsonPrimitive(120));
        PositionElement position = new PositionElement(source.getAsJsonObject("position")).translated(-10, 12);
        JsonObject current = EditorCurrentJson.merge(id, source, source, position, null, false, offsets);
        assertEquals(json("""
                {"point":"CENTER","y":12}
                """), current.getAsJsonObject("position"));
        assertEquals(position.anchors, new PositionElement(current.getAsJsonObject("position")).anchors);
        assertFalse(current.get("hidden").getAsBoolean());
        assertFalse(current.get("visibleWhen").getAsBoolean());
        assertEquals("example.label", current.getAsJsonObject("text").get("key").getAsString());
        assertEquals(120, current.getAsJsonObject("size").get("width").getAsInt());
        assertEquals(20, current.getAsJsonObject("size").get("height").getAsInt());
        assertEquals(before, source);
    }

    @Test
    public void preservesLayoutAndAnimationOverrides() {
        String id = "anchorui:panel";
        JsonObject source = json("""
                {"type":"anchorui:panel","id":"anchorui:panel","layout":{"type":"row","gap":5}}
                """);
        JsonObject style = json("""
                {"layout":{"type":"row","gap":5,"align":"center"}}
                """);
        HudLayoutOffsets offsets = new HudLayoutOffsets();
        offsets.setSettingOverride(id, "layout", "gap", new JsonPrimitive(8));
        offsets.setAnimationOverride(id, JsonParser.parseString("[]").getAsJsonArray());
        JsonObject result = EditorCurrentJson.merge(id, source, style, new PositionElement(new JsonObject()), null, false, offsets);
        assertEquals(8, result.getAsJsonObject("layout").get("gap").getAsInt());
        assertEquals("row", result.getAsJsonObject("layout").get("type").getAsString());
        assertEquals("center", result.getAsJsonObject("layout").get("align").getAsString());
        assertTrue(result.getAsJsonArray("animations").isEmpty());
        assertFalse(result.has("position"));
    }

    @Test
    public void preservesMultiAnchorAndInheritedPosition() {
        PositionElement stretch = new PositionElement(List.of(
                new PositionElement.Constraint(ElementAnchor.LEFT, ElementAnchor.LEFT, "anchorui:panel", 0, 0),
                new PositionElement.Constraint(ElementAnchor.RIGHT, ElementAnchor.RIGHT, "anchorui:panel", -5, 0)));
        JsonObject exported = EditorCurrentJson.position(stretch, "anchorui:panel", false);
        assertEquals(stretch.anchors, new PositionElement(exported).anchors);
        PositionElement root = new PositionElement(ElementAnchor.TOPLEFT, ElementAnchor.TOPLEFT, "screen", 0, 0);
        assertTrue(EditorCurrentJson.position(root, null, false).isEmpty());
        assertEquals("screen", EditorCurrentJson.position(root, "anchorui:panel", false).get("relativeTo").getAsString());
        assertEquals(root.anchors, new PositionElement(EditorCurrentJson.position(root, null, true)).anchors);
    }
}
