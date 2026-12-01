package com.ludwici.anchorui.client.gui.editor;

import com.google.gson.JsonArray;
import com.ludwici.anchorui.client.gui.editor.EditorInspector.AnimationAction;

import java.util.function.Consumer;

public final class EditorAnimationController {
    private EditorAnimationController() {
    }

    public static JsonArray apply(JsonArray before, AnimationAction action) {
        return switch (action.operation()) {
            case "add" -> AnimationInspectorControls.create(before);
            case "duplicate" -> AnimationInspectorControls.duplicate(before, action.trackIndex());
            case "delete" -> AnimationInspectorControls.delete(before, action.trackIndex());
            case "up" -> AnimationInspectorControls.move(before, action.trackIndex(), -1);
            case "down" -> AnimationInspectorControls.move(before, action.trackIndex(), 1);
            default -> before;
        };
    }

    public static boolean click(EditorTarget target, AnimationAction action, String id, Consumer<String> status) {
        if (action == null || id == null) {
            return false;
        }
        try {
            JsonArray after = apply(target.animations(id), action);
            status.accept(target.setAnimations(id, after) ? "" : target.saveError());
            target.refresh();
        } catch (RuntimeException exception) {
            status.accept(exception.getMessage());
        }
        return true;
    }
}
