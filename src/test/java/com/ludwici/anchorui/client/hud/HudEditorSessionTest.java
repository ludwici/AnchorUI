package com.ludwici.anchorui.client.hud;

import com.google.gson.JsonObject;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class HudEditorSessionTest {
    @TempDir
    Path root;

    @Test
    public void cancelRestoresSavedOffsetsAndReportsCreatedDefinitions() {
        HudEditorSession session = new HudEditorSession(() -> root);
        assertTrue(session.begin());
        assertFalse(session.begin());
        session.editing().set("demo:widget", 20, 30);
        assertTrue(session.dirty());
        assertFalse(session.cancel());
        assertEquals(HudLayoutOffsets.Offset.ZERO, session.current().get("demo:widget"));
        assertTrue(session.begin());
        JsonObject settings = new JsonObject();
        settings.addProperty("type", "anchorui:text");
        settings.addProperty("id", "demo:created");
        session.editing().addCreatedWidget("demo:created", settings);
        assertTrue(session.cancel());
        assertFalse(session.current().isCreatedWidget("demo:created"));
        assertNull(session.editing());
    }

    @Test
    public void savePartitionsScopedAndGlobalOffsetsAndReloadMergesThem() throws Exception {
        ResourceLocation first = ResourceLocation.parse("demo:hud/first");
        ResourceLocation second = ResourceLocation.parse("demo:hud/second");
        HudEditorSession session = new HudEditorSession(() -> root);
        session.begin();
        session.editing().set("demo:first", 1, 2);
        session.editing().set("demo:second", 3, 4);
        session.editing().set("demo:global", 5, 6);
        Map<String, ResourceLocation> owners = Map.of("demo:first", first, "demo:second", second);
        assertTrue(session.save(owners::get, List.of(first, second)));
        assertFalse(session.dirty());
        assertEquals(Set.of("demo:first"), HudLayoutStorage.load(HudScopeStorage.path(root, first)).allWidgetIds());
        assertEquals(Set.of("demo:second"), HudLayoutStorage.load(HudScopeStorage.path(root, second)).allWidgetIds());
        assertEquals(Set.of("demo:global"), HudLayoutStorage.load(root.resolve("hud-layout.json")).allWidgetIds());
        HudEditorSession reloaded = new HudEditorSession(() -> root);
        assertTrue(session.current().sameAs(reloaded.current()));
    }

    @Test
    public void documentGroupsAreIndependentAndSnapshotsAreStable() {
        HudDocumentManager documents = new HudDocumentManager();
        assertTrue(documents.setTestEnabled("rpg", true));
        assertFalse(documents.setTestEnabled("rpg", true));
        Set<String> groups = documents.enabledGroups();
        assertTrue(documents.setTestEnabled("vanilla", true));
        assertTrue(documents.setTestEnabled("rpg", false));
        assertEquals(Set.of("rpg"), groups);
        assertTrue(documents.matchesGroups(Set.of("vanilla")));
        assertFalse(documents.isTestEnabled("rpg"));
    }

    @Test
    public void createdWidgetOwnerPrefersHudKeyAndAcceptsLegacyDocumentKey() {
        JsonObject settings = new JsonObject();
        settings.addProperty("anchorui:document", "demo:hud/legacy");
        assertEquals(ResourceLocation.parse("demo:hud/legacy"), HudDocumentManager.hudOwner(settings));
        settings.addProperty("anchorui:hud", "demo:hud/current");
        assertEquals(ResourceLocation.parse("demo:hud/current"), HudDocumentManager.hudOwner(settings));
    }
}
