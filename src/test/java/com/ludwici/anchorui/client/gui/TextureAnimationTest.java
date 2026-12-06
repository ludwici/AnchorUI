package com.ludwici.anchorui.client.gui;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import com.ludwici.anchorui.api.WidgetTypeIds;
import com.ludwici.anchorui.api.style.UiStyle;
import com.ludwici.anchorui.client.gui.editor.AppearanceInspectorControls;
import com.ludwici.anchorui.client.hud.HudLayoutOffsets;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TextureAnimationTest {
    private static JsonObject json(String source) {
        return JsonParser.parseString(source).getAsJsonObject();
    }

    @Test
    void verticalPhoneStripLoopsUsingElapsedMilliseconds() {
        var animation = TextureAnimation.parse(json("""
                {"regionWidth":450,"regionHeight":20,"textureAnimation":{"frameCount":46,"frameDuration":60,"loop":true}}
                """), 450, 920, 0, 0);
        assertEquals(450, animation.width());
        assertEquals(20, animation.height());
        assertEquals(0, animation.frameIndex(0));
        assertEquals(0, animation.frameIndex(59));
        assertEquals(1, animation.frameIndex(60));
        assertEquals(45, animation.frameIndex(2759));
        assertEquals(900, animation.frameV(45));
        assertEquals(0, animation.frameU(45));
        assertEquals(0, animation.frameIndex(2760));
        assertEquals(1, animation.frameIndex(2820));
    }

    @Test
    void horizontalStripRespectsOriginAndStopsAtLastFrame() {
        var animation = TextureAnimation.parse(json("""
                {"regionWidth":16,"regionHeight":12,"textureAnimation":{"frameCount":3,"frameDuration":100,"direction":"horizontal","loop":false}}
                """), 64, 32, 8, 4);
        assertEquals(8, animation.frameU(0));
        assertEquals(40, animation.frameU(2));
        assertEquals(4, animation.frameV(2));
        assertEquals(2, animation.frameIndex(300));
        assertEquals(2, animation.frameIndex(Long.MAX_VALUE));
        assertEquals(0, animation.frameIndex(-1));
    }

    @Test
    void automaticFrameDimensionsAndStaticImagesUseTheSourceRegion() {
        var animation = TextureAnimation.parse(json("""
                {"textureAnimation":{"frameCount":46}}
                """), 450, 920, 0, 0);
        assertEquals(450, animation.width());
        assertEquals(20, animation.height());
        var image = TextureAnimation.parse(new JsonObject(), 64, 32, 4, 2);
        assertEquals(60, image.width());
        assertEquals(30, image.height());
        assertEquals(0, image.frameIndex(Long.MAX_VALUE));
        var cropped = TextureAnimation.parse(json("""
                {"regionWidth":16,"regionHeight":12}
                """), 64, 32, 4, 2);
        assertEquals(16, cropped.width());
        assertEquals(12, cropped.height());
    }

    @Test
    void invalidFramesAreRejectedBeforeRendering() {
        for (String source : new String[]{
                "{\"textureAnimation\":false}",
                "{\"textureAnimation\":{\"frameCount\":0}}",
                "{\"textureAnimation\":{\"frameCount\":2.5}}",
                "{\"textureAnimation\":{\"frameDuration\":0}}",
                "{\"textureAnimation\":{\"direction\":\"diagonal\"}}",
                "{\"textureAnimation\":{\"loop\":\"true\"}}",
                "{\"regionHeight\":20,\"textureAnimation\":{\"frameCount\":4}}",
                "{\"textureAnimation\":{\"frameCount\":100}}",
                "{\"regionWidth\":-1}"}) {
            assertThrows(IllegalArgumentException.class, () -> TextureAnimation.parse(json(source), 64, 64, 0, 0));
        }
        assertThrows(IllegalArgumentException.class, () -> TextureAnimation.parse(new JsonObject(), 64, 64, 64, 0));
    }

    @Test
    void editorOverridesAndStyleInheritancePreserveAnimationSettings() {
        var style = new UiStyle(json("""
                {"anchorui:image":{"textureAnimation":{"frameCount":6,"frameDuration":120,"loop":true},"regionWidth":48,"regionHeight":12}}
                """));
        var source = json("""
                {"id":"test:strip","type":"anchorui:image","textureAnimation":{"frameDuration":60}}
                """);
        var offsets = new HudLayoutOffsets();
        offsets.setSettingOverride("test:strip", "appearance", "textureAnimation.loop", new JsonPrimitive(false));
        var saved = HudLayoutOffsets.fromJson(offsets.toJson());
        var effective = style.get(WidgetTypeIds.IMAGE, saved.widgetSettings("test:strip", source)).resolvedSettings;
        var animation = TextureAnimation.parse(effective, 48, 72, 0, 0);
        assertEquals(6, animation.frameCount());
        assertEquals(60, animation.frameDuration());
        assertEquals(5, animation.frameIndex(600));
        assertTrue(AppearanceInspectorControls.describe("test:strip", WidgetTypeIds.IMAGE, effective, saved).stream().anyMatch(control -> control.field().path().equals("textureAnimation.loop")));
    }
}
