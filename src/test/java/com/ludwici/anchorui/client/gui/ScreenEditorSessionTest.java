package com.ludwici.anchorui.client.gui;

import com.google.gson.JsonObject;
import com.ludwici.anchorui.api.state.UiLocalState;
import com.ludwici.anchorui.client.hud.HudLayoutOffsets;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class ScreenEditorSessionTest {
    @Test
    public void previewStateIsIsolatedAndRestored() {
        JsonObject values = new JsonObject();
        values.addProperty("tab", "home");
        UiLocalState runtime = new UiLocalState(values);
        ScreenEditorSession session = new ScreenEditorSession(null);
        UiLocalState preview = session.begin(runtime);
        assertNotSame(runtime, preview);
        assertSame(preview, session.begin(preview));
        assertEquals(runtime.snapshot(), preview.snapshot());
        assertFalse(session.dirty());
        assertSame(runtime, session.endPreview(preview));
        assertSame(runtime, session.endPreview(runtime));
    }

    @Test
    public void cancellationRestoresSavedOffsetsAndReportsCreatedWidgets() {
        ScreenEditorSession session = new ScreenEditorSession(null);
        session.begin(new UiLocalState(new JsonObject()));
        HudLayoutOffsets saved = session.current().copy();
        HudLayoutOffsets edited = session.editing().copy();
        JsonObject settings = new JsonObject();
        settings.addProperty("type", "anchorui:text");
        settings.addProperty("id", "anchorui:example");
        edited.addCreatedWidget("anchorui:example", settings);
        session.setEditing(edited);
        assertTrue(session.dirty());
        assertTrue(session.cancel());
        assertNull(session.editing());
        assertTrue(session.current().sameAs(saved));
    }

    @Test
    public void missingResourceIdCannotSaveAndKeepsTransaction() {
        ScreenEditorSession session = new ScreenEditorSession(null);
        assertTrue(session.save());
        session.begin(new UiLocalState(new JsonObject()));
        assertFalse(session.save());
        assertEquals("Screen needs a resource ID for saving", session.error());
        assertSame(session.editing(), session.current());
    }
}
