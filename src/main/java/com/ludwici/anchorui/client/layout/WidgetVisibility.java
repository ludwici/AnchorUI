package com.ludwici.anchorui.client.layout;

import com.ludwici.anchorui.api.condition.BoundCondition;
import com.ludwici.anchorui.api.widget.WidgetContext;
import com.ludwici.anchorui.client.hud.HudLayoutOffsets;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class WidgetVisibility {
    public interface Entry extends WidgetLayoutRuntime.Entry {
        boolean baseVisible();

        boolean baseActive();

        WidgetContext context();

        BoundCondition visibleWhen();

        BoundCondition enabledWhen();
    }

    private static final int VISIBLE = 1;
    private static final int ENABLED = 2;
    private final Map<String, Integer> states = new HashMap<>();

    public void apply(List<? extends Entry> ordered, HudLayoutOffsets offsets) {
        states.clear();
        for (Entry entry : ordered) {
            String parent = offsets.containerParent(entry.id(), entry.containerParent());
            int parentState = parent == null ? VISIBLE | ENABLED : states.getOrDefault(parent, 0);
            boolean shown = (parentState & VISIBLE) != 0 && offsets.visibility(entry.id()).resolve(entry.baseVisible()) && entry.visibleWhen().get(entry.context());
            boolean allowed = shown && (parentState & ENABLED) != 0 && entry.enabledWhen().get(entry.context());
            entry.widget().visible = shown;
            entry.widget().active = allowed && entry.baseActive();
            states.put(entry.id(), (shown ? VISIBLE : 0) | (allowed ? ENABLED : 0));
        }
    }

    public static String reason(Entry entry, HudLayoutOffsets offsets) {
        if (entry.widget().visible) {
            return "Visible";
        }
        if (offsets.isHidden(entry.id())) {
            return "Hidden by user override";
        }
        if (!offsets.visibility(entry.id()).resolve(entry.baseVisible())) {
            return "Hidden by source (hidden: true or widget factory)";
        }
        if (!entry.visibleWhen().get(entry.context())) {
            return "Hidden by visibleWhen (condition is false)";
        }
        String parent = offsets.containerParent(entry.id(), entry.containerParent());
        return parent == null ? "Hidden by widget runtime" : "Hidden by parent: " + parent;
    }

    public boolean enabled(String id) {
        return (states.getOrDefault(id, 0) & ENABLED) != 0;
    }

    public void clear() {
        states.clear();
    }
}
