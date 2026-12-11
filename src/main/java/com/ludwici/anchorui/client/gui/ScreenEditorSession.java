package com.ludwici.anchorui.client.gui;

import com.ludwici.anchorui.api.state.UiLocalState;
import com.ludwici.anchorui.AnchorUI;
import com.ludwici.anchorui.client.hud.HudLayoutOffsets;
import com.ludwici.anchorui.client.gui.editor.EditorListPreview;
import com.ludwici.anchorui.client.hud.HudLayoutStorage;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.resources.ResourceLocation;
import java.io.IOException;
import java.nio.file.Path;

final class ScreenEditorSession {
    private final ResourceLocation documentId;
    private HudLayoutOffsets savedScreenOffsets = new HudLayoutOffsets();
    private HudLayoutOffsets editingScreenOffsets;
    private boolean screenOffsetsLoaded;
    private String screenSaveError = "";
    private UiLocalState runtimeStateBeforeEditing;

    ScreenEditorSession(ResourceLocation documentId) {
        this.documentId = documentId;
    }

    private Path screenLayoutPath() {
        if (documentId == null) {
            return null;
        }
        Path root = FabricLoader.getInstance().getConfigDir().resolve("anchorui").resolve("screens").resolve(documentId.getNamespace());
        Path path = root.resolve(documentId.getPath() + ".json").normalize();
        if (!path.startsWith(root.normalize())) {
            throw new IllegalArgumentException("Invalid screen layout path: " + documentId);
        }
        return path;
    }

    void load() {
        if (screenOffsetsLoaded) {
            return;
        }
        screenOffsetsLoaded = true;
        Path path = screenLayoutPath();
        if (path == null) {
            return;
        }
        try {
            savedScreenOffsets = HudLayoutStorage.load(path);
        } catch (IOException | RuntimeException exception) {
            AnchorUI.LOGGER.warn("Could not load screen layout for {}; using resource defaults", documentId, exception);
            savedScreenOffsets = new HudLayoutOffsets();
        }
    }

    HudLayoutOffsets current() {
        return editingScreenOffsets == null ? savedScreenOffsets : editingScreenOffsets;
    }

    HudLayoutOffsets editing() {
        return editingScreenOffsets;
    }

    void setEditing(HudLayoutOffsets offsets) {
        editingScreenOffsets = offsets;
    }

    boolean dirty() {
        return editingScreenOffsets != null && !EditorListPreview.permanentOffsets(editingScreenOffsets).sameAs(savedScreenOffsets);
    }

    UiLocalState begin(UiLocalState state) {
        load();
        if (editingScreenOffsets == null) {
            editingScreenOffsets = savedScreenOffsets.copy();
            runtimeStateBeforeEditing = state;
            return new UiLocalState(state.snapshot());
        }
        return state;
    }

    UiLocalState endPreview(UiLocalState state) {
        if (runtimeStateBeforeEditing == null) {
            return state;
        }
        UiLocalState previous = runtimeStateBeforeEditing;
        runtimeStateBeforeEditing = null;
        return previous;
    }

    boolean cancel() {
        boolean definitionsChanged = !editingScreenOffsets.createdWidgets().equals(savedScreenOffsets.createdWidgets());
        editingScreenOffsets = null;
        return definitionsChanged;
    }

    String error() {
        return screenSaveError;
    }

    void error(String error) {
        screenSaveError = error;
    }

    boolean save() {
        if (editingScreenOffsets == null) {
            return true;
        }
        Path path = screenLayoutPath();
        if (path == null) {
            screenSaveError = "Screen needs a resource ID for saving";
            return false;
        }
        try {
            HudLayoutOffsets permanent = EditorListPreview.permanentOffsets(editingScreenOffsets);
            HudLayoutStorage.save(path, permanent);
            savedScreenOffsets = permanent;
            editingScreenOffsets = null;
            screenSaveError = "";
            return true;
        } catch (IOException | RuntimeException exception) {
            screenSaveError = "Save failed: " + exception.getMessage();
            AnchorUI.LOGGER.error("Could not save Anchor UI screen layout {}", documentId, exception);
            return false;
        }
    }
}
