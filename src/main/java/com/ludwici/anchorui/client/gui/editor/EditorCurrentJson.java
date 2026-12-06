package com.ludwici.anchorui.client.gui.editor;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.ludwici.anchorui.api.layout.WidgetContainers;
import com.ludwici.anchorui.api.style.ElementAnchor;
import com.ludwici.anchorui.api.style.PositionElement;
import com.ludwici.anchorui.api.widget.WidgetInstanceRegistry;
import com.ludwici.anchorui.client.UiResourceManager;
import com.ludwici.anchorui.client.hud.HudLayoutOffsets;
import com.ludwici.anchorui.client.layout.WidgetVisibility;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class EditorCurrentJson {
    private EditorCurrentJson() {
    }

    public static JsonObject export(WidgetVisibility.Entry selected, List<? extends WidgetVisibility.Entry> entries, WidgetInstanceRegistry registry, HudLayoutOffsets offsets) {
        return export(selected, entries, registry, offsets, new HashSet<>());
    }

    private static JsonObject export(WidgetVisibility.Entry selected, List<? extends WidgetVisibility.Entry> entries, WidgetInstanceRegistry registry, HudLayoutOffsets offsets, Set<String> visiting) {
        String id = selected.id();
        var definition = registry.definition(id).orElseThrow();
        JsonObject source = definition.settings;
        String themeId = source.has("style") ? source.get("style").getAsString() : selected.context().entity().style;
        boolean inheritedPosition = UiResourceManager.INSTANCE.getStyle(themeId).get(definition.type, new JsonObject()).resolvedSettings.has("position");
        String parent = offsets.containerParent(id, selected.containerParent());
        JsonObject result = merge(id, source, selected.style().resolvedSettings, selected.frame(offsets).position(), parent, inheritedPosition, offsets);
        if (!visiting.add(id)) {
            return result;
        }
        if (WidgetContainers.supportsChildren(definition.type.toString())) {
            JsonArray children = new JsonArray();
            for (WidgetVisibility.Entry child : entries) {
                if (id.equals(offsets.containerParent(child.id(), child.containerParent()))
                        && child.context().itemContext() == selected.context().itemContext() && !visiting.contains(child.id())) {
                    children.add(export(child, entries, registry, offsets, visiting));
                }
            }
            if (!children.isEmpty()) {
                result.add("children", children);
            }
        }
        visiting.remove(id);
        return result;
    }

    public static JsonObject merge(String id, JsonObject source, JsonObject resolvedStyle, PositionElement position, String parent, boolean inheritedPosition, HudLayoutOffsets offsets) {
        JsonObject result = offsets.widgetSettings(id, source);
        JsonObject effectiveLayout = offsets.effectiveSettings(id, resolvedStyle);
        JsonObject layoutOverrides = offsets.effectiveSettings(id, new JsonObject());
        for (String section : List.of("layout", "layoutItem")) {
            if (layoutOverrides.has(section) && effectiveLayout.has(section)) {
                result.add(section, effectiveLayout.get(section).deepCopy());
            }
        }
        result.addProperty("id", id);
        if (offsets.anchor(id) != null || offsets.anchorConstraints(id) != null || !offsets.get(id).equals(HudLayoutOffsets.Offset.ZERO) || offsets.hasContainerParentOverride(id)) {
            JsonObject serialized = position(position, parent, inheritedPosition);
            if (serialized.isEmpty()) {
                result.remove("position");
            } else {
                result.add("position", serialized);
            }
        }
        switch (offsets.visibility(id)) {
            case VISIBLE -> result.addProperty("hidden", false);
            case HIDDEN -> result.addProperty("hidden", true);
            case DEFAULT -> {
            }
        }
        return result;
    }

    public static JsonObject position(PositionElement position, String parent, boolean inheritedPosition) {
        if (position.anchors.size() == 1 && !inheritedPosition) {
            return constraint(position.anchors.getFirst(), parent);
        }
        JsonObject result = new JsonObject();
        JsonArray anchors = new JsonArray();
        for (PositionElement.Constraint anchor : position.anchors) {
            anchors.add(constraint(anchor, parent));
        }
        result.add("anchors", anchors);
        return result;
    }

    private static JsonObject constraint(PositionElement.Constraint anchor, String parent) {
        JsonObject result = new JsonObject();
        if (anchor.point() != ElementAnchor.TOPLEFT || anchor.point() != anchor.anchor()) {
            result.addProperty("point", anchor.point().name());
        }
        if (anchor.anchor() != anchor.point()) {
            result.addProperty("anchor", anchor.anchor().name());
        }
        if (!"screen".equals(anchor.relativeTo()) || parent != null) {
            result.addProperty("relativeTo", anchor.relativeTo());
        }
        if (anchor.x() != 0) {
            result.addProperty("x", anchor.x());
        }
        if (anchor.y() != 0) {
            result.addProperty("y", anchor.y());
        }
        return result;
    }
}
