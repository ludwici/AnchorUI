package com.ludwici.anchorui.client.gui.editor;

import com.ludwici.anchorui.client.gui.editor.EditorInspector.AppearanceHitbox;
import com.ludwici.anchorui.client.gui.editor.EditorInspector.LayoutHitbox;

import java.util.function.Consumer;

public final class EditorPropertyController {
    private final EditorTarget target;
    private final Consumer<String> status;

    public EditorPropertyController(EditorTarget target, Consumer<String> status) {
        this.target = target;
        this.status = status;
    }

    public boolean setAppearance(String id, AppearanceInspectorControls.Control control, String value) {
        boolean changed = target.setAppearance(id, control, value);
        status.accept(changed ? "" : target.saveError());
        target.refresh();
        return changed;
    }

    public void appearance(String id, AppearanceHitbox hitbox, Consumer<AppearanceHitbox> input, Consumer<AppearanceHitbox> dropdown) {
        if (hitbox.direction() == 0) {
            status.accept(target.resetAppearance(id, hitbox.control()) ? "" : target.saveError());
            target.refresh();
        } else if (hitbox.direction() == 2) {
            input.accept(hitbox);
        } else if (hitbox.direction() == 3) {
            dropdown.accept(hitbox);
        } else {
            try {
                String value = AppearanceInspectorControls.stepped(hitbox.control(), hitbox.direction()).getAsString();
                setAppearance(id, hitbox.control(), value);
            } catch (RuntimeException exception) {
                status.accept(exception.getMessage());
            }
        }
    }

    public void layout(String id, LayoutHitbox hitbox, Consumer<LayoutHitbox> dropdown) {
        if (hitbox.direction() == 2) {
            dropdown.accept(hitbox);
            return;
        }
        boolean changed = id != null && (hitbox.direction() == 0 ? target.resetLayout(id, hitbox.control()) : target.adjustLayout(id, hitbox.control(), hitbox.direction()));
        status.accept(changed ? "" : target.layoutError());
        target.refresh();
    }

    public void setLayout(String id, LayoutInspectorControls.Control control, String value) {
        status.accept(target.setLayout(id, control, value) ? "" : target.layoutError());
        target.refresh();
    }
}
