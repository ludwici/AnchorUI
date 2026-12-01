package com.ludwici.anchorui.client;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Assertions;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class UiResourceCompilerTest {
    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath("reload_test", path);
    }

    private static JsonElement json(String source) {
        return JsonParser.parseString(source);
    }

    @Test
    public void malformedResourcesDoNotPreventOtherScreensOrHudsFromLoading() {
        Map<ResourceLocation, JsonElement> resources = new LinkedHashMap<>();
        resources.put(id("style/valid"), json("""
                {"anchorui:text":{"text":{"color":"#FFFFFFFF"}}}
                """));
        resources.put(id("style/broken_option"), json("""
                {"anchorui:option":"not an object"}
                """));
        resources.put(id("widgets/valid"), json("""
                {"type":"anchorui:text","text":"Shared"}
                """));
        resources.put(id("widgets/broken"), json("""
                {"text":"Missing both type and ref"}
                """));
        resources.put(id("screens/good"), json("""
                {"imports":["reload_test:valid"],"entities":[{"type":"anchorui:text","id":"local"}]}
                """));
        resources.put(id("screens/bad"), json("""
                {"entities":[{"id":"missing_type"}]}
                """));
        resources.put(id("hud/good"), json("""
                {"testOnly":true,"testGroup":"rpg","entities":[{"type":"anchorui:progress","id":"health"}]}
                """));
        resources.put(id("hud/bad"), json("""
                {"entities":"not an array"}
                """));
        resources.put(id("screens/not_object"), json("""
                [1,2,3]
                """));

        UiResourceCompiler.Snapshot compiled = UiResourceCompiler.compile(resources);
        assertEquals(1, compiled.screens().size());
        assertEquals(2, compiled.screens().get(id("screens/good")).entities.size());
        assertEquals(1, compiled.huds().size());
        assertTrue(compiled.huds().get(id("hud/good")).testOnly());
        assertEquals("rpg", compiled.huds().get(id("hud/good")).testGroup());
        assertEquals(1, compiled.styles().size());
        assertTrue(compiled.styles().containsKey(id("style/valid")));
        assertEquals(1, compiled.definitions().ids().size());
        assertTrue(compiled.definitions().find(id("valid")).isPresent());
        assertEquals(5, compiled.issues().size());
        for (String path : List.of("style/broken_option", "widgets/broken", "screens/bad", "hud/bad", "screens/not_object")) {
            assertTrue(compiled.issues().stream().anyMatch(issue -> issue.resource().equals(id(path)) && issue.severity() == UiResourceCompiler.Severity.ERROR), path);
        }
    }

    @Test
    public void malformedTemplateCannotOverrideAValidWidgetsDefinition() {
        Map<ResourceLocation, JsonElement> resources = new LinkedHashMap<>();
        resources.put(id("widgets/shared"), json("""
                {"type":"anchorui:text","text":"Valid fallback"}
                """));
        resources.put(id("templates/shared"), json("""
                {"type":17,"text":"Broken replacement"}
                """));
        resources.put(id("screens/consumer"), json("""
                {"imports":["reload_test:shared"]}
                """));
        UiResourceCompiler.Snapshot first = UiResourceCompiler.compile(resources);
        assertEquals(1, first.screens().get(id("screens/consumer")).entities.size());
        assertEquals("Valid fallback", first.screens().get(id("screens/consumer")).entities.getFirst().text);
        assertEquals(1, first.issues().size());
        assertEquals(id("templates/shared"), first.issues().getFirst().resource());

        resources.put(id("templates/shared"), json("""
                {"type":"anchorui:text","text":"Valid replacement"}
                """));
        UiResourceCompiler.Snapshot second = UiResourceCompiler.compile(resources);
        assertEquals("Valid replacement", second.screens().get(id("screens/consumer")).entities.getFirst().text);
        assertEquals(1, second.issues().size());
        assertEquals(UiResourceCompiler.Severity.WARNING, second.issues().getFirst().severity());
        assertEquals(id("templates/shared"), second.issues().getFirst().resource());
    }

    @Test
    public void reloadBuildsFreshSnapshotsAndKeepsBrokenOptionalImportsIsolated() {
        Map<ResourceLocation, JsonElement> initial = new LinkedHashMap<>();
        initial.put(id("screens/good"), json("""
                {"imports":["reload_test:missing"],"entities":[{"type":"anchorui:text","id":"survivor"}]}
                """));
        UiResourceCompiler.Snapshot first = UiResourceCompiler.compile(initial);
        assertEquals(1, first.screens().get(id("screens/good")).entities.size());
        assertEquals(UiResourceCompiler.Severity.WARNING, first.issues().getFirst().severity());
        assertTrue(first.issues().getFirst().message().contains("reload_test:missing"));
        assertTrue(first.issues().getFirst().message().contains("assets/reload_test/anchorui/widgets/missing.json"));

        Map<ResourceLocation, JsonElement> fixed = new LinkedHashMap<>(initial);
        fixed.put(id("widgets/missing"), json("""
                {"type":"anchorui:text","id":"header"}
                """));
        UiResourceCompiler.Snapshot second = UiResourceCompiler.compile(fixed);
        assertEquals(2, second.screens().get(id("screens/good")).entities.size());
        assertTrue(second.issues().isEmpty());
        assertFalse(first.issues().isEmpty());
        assertEquals(1, first.screens().get(id("screens/good")).entities.size());

        UiResourceCompiler.Snapshot empty = UiResourceCompiler.compile(Map.of());
        assertTrue(empty.screens().isEmpty());
        assertTrue(empty.huds().isEmpty());
        assertTrue(empty.styles().isEmpty());
        assertTrue(empty.definitions().ids().isEmpty());
        assertTrue(empty.issues().isEmpty());
    }
    @Test
    public void exposedDocumentsCannotMutatePublishedSnapshot() {
        var compiled = UiResourceCompiler.compile(Map.of( id("screens/example"), json("{\"state\":{\"tab\":\"home\"},\"entities\":[{\"type\":\"anchorui:text\",\"id\":\"label\",\"text\":\"Original\"}]}"), id("hud/example"), json("{\"entities\":[{\"type\":\"anchorui:text\",\"id\":\"label\",\"text\":\"HUD\"}]}")));
        var screen = compiled.screens().get(id("screens/example"));
        screen.initialState.addProperty("tab", "changed");
        screen.entities.getFirst().settings.addProperty("text", "Changed");
        var hud = compiled.huds().get(id("hud/example")).entity();
        hud.entities.getFirst().settings.addProperty("text", "Changed");
        assertEquals("home", compiled.screen(id("screens/example")).initialState.get("tab").getAsString());
        assertEquals("Original", compiled.screen(id("screens/example")).entities.getFirst().settings.get("text").getAsString());
        assertEquals("HUD", compiled.huds().get(id("hud/example")).entity().entities.getFirst().settings.get("text").getAsString());
        Assertions.assertThrows(UnsupportedOperationException.class, () -> screen.entities.clear());
    }

    @Test
    public void targetedLookupsExposeIdsAndMetadataWithoutExposingDocuments() {
        var compiled = UiResourceCompiler.compile(Map.of(id("screens/example"), json("{\"entities\":[{\"type\":\"anchorui:text\",\"id\":\"label\"}]}"), id("hud/example"), json("{\"testOnly\":true,\"testGroup\":\"rpg\",\"entities\":[{\"type\":\"anchorui:text\",\"id\":\"label\",\"text\":\"Original\"}]}")));
        assertEquals(Set.of(id("screens/example")), compiled.screenIds());
        assertEquals(Set.of(id("hud/example")), compiled.hudIds());
        assertTrue(compiled.hasScreen(id("screens/example")));
        assertTrue(compiled.hasHud(id("hud/example")));
        assertFalse(compiled.hasScreen(id("screens/missing")));
        assertFalse(compiled.hasHud(id("hud/missing")));
        assertNull(compiled.hud(id("hud/missing")));
        assertNull(compiled.hudMetadata(id("hud/missing")));
        assertEquals(new UiResourceManager.HudMetadata(true, "rpg"), compiled.hudMetadata(id("hud/example")));
        Assertions.assertThrows(UnsupportedOperationException.class, () -> compiled.screenIds().clear());
        Assertions.assertThrows(UnsupportedOperationException.class, () -> compiled.hudIds().clear());
        compiled.hud(id("hud/example")).entity().entities.getFirst().settings.addProperty("text", "Changed");
        assertEquals("Original", compiled.hud(id("hud/example")).entity().entities.getFirst().settings.get("text").getAsString());
    }

    @Test
    public void hudSelectionRetainsDisabledWidgetOwnersWithoutReturningDisabledDocuments() {
        var compiled = UiResourceCompiler.compile(Map.of(id("hud/a_disabled"), json("{\"testOnly\":true,\"testGroup\":\"rpg\",\"entities\":[{\"type\":\"anchorui:text\",\"id\":\"shared\"},{\"type\":\"anchorui:text\"}]}"), id("hud/b_active"), json("{\"entities\":[{\"type\":\"anchorui:text\",\"id\":\"shared\"},{\"type\":\"anchorui:text\",\"id\":\"active\"}]}")));
        var selected = compiled.hudSources(Set.of());
        assertEquals(List.of(id("hud/b_active")), selected.documents().stream().map(Map.Entry::getKey).toList());
        assertEquals(id("hud/a_disabled"), selected.owners().get("reload_test:shared"));
        assertEquals(id("hud/a_disabled"), selected.owners().get("reload_test:text_1"));
        assertEquals(id("hud/b_active"), selected.owners().get("reload_test:active"));
        selected.documents().getFirst().getValue().entity().entities.getFirst().settings.addProperty("text", "Changed");
        assertFalse(compiled.hud(id("hud/b_active")).entity().entities.getFirst().settings.has("text"));
        var enabled = compiled.hudSources(Set.of("rpg"));
        assertEquals(List.of(id("hud/a_disabled"), id("hud/b_active")), enabled.documents().stream().map(Map.Entry::getKey).toList());
    }

    @Test
    public void animationLookupCopiesOnlyTheRequestedAnimationArray() {
        var compiled = UiResourceCompiler.compile(Map.of(id("hud/example"), json("{\"animations\":[{\"id\":\"fade\",\"trigger\":\"open\",\"preset\":\"fade\"}],\"entities\":[{\"type\":\"anchorui:text\",\"id\":\"label\"}]}")));
        var animations = compiled.hudAnimationsForWidget("reload_test:label");
        assertEquals(1, animations.size());
        animations.get(0).getAsJsonObject().addProperty("id", "changed");
        assertEquals("fade", compiled.hudAnimationsForWidget("reload_test:label").get(0).getAsJsonObject().get("id").getAsString());
        assertTrue(compiled.hudAnimationsForWidget("reload_test:missing").isEmpty());
    }
}
