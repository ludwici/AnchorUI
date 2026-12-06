package com.ludwici.anchorui.client.hud;

import com.google.gson.JsonObject;
import com.ludwici.anchorui.api.UiDocument;
import com.ludwici.anchorui.api.widget.WidgetIds;
import com.ludwici.anchorui.api.widget.WidgetInstanceRegistry;
import com.ludwici.anchorui.client.UiResourceManager;
import net.minecraft.resources.ResourceLocation;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.Objects;

final class HudDocumentManager {
    record Description(String id, UiDocument entity, UiDocument.WidgetDefinition element) {
    }

    private final Set<String> enabledTestGroups = new HashSet<>();
    private ResourceLocation activeUserHud;
    private final Map<String, ResourceLocation> widgetOwners = new HashMap<>();

    boolean isTestEnabled(String group) {
        return enabledTestGroups.contains(group);
    }

    boolean setTestEnabled(String group, boolean enabled) {
        if (group == null || group.isBlank()) {
            throw new IllegalArgumentException("HUD test group must not be blank");
        }
        return enabled ? enabledTestGroups.add(group) : enabledTestGroups.remove(group);
    }

    Set<String> enabledGroups() {
        return Set.copyOf(enabledTestGroups);
    }

    boolean matchesGroups(Set<String> groups) {
        return enabledTestGroups.equals(groups);
    }

    List<ResourceLocation> getAvailableHuds() {
        return UiResourceManager.INSTANCE.getHudIds().stream().sorted(Comparator.comparing(ResourceLocation::toString)).toList();
    }

    void selectDefaultHud() {
        if (activeUserHud != null && isEnabledHud(activeUserHud)) {
            return;
        }
        activeUserHud = null;
        for (ResourceLocation id : getAvailableHuds()) {
            if (isEnabledHud(id)) {
                activeUserHud = id;
                return;
            }
        }
    }

    private boolean isEnabledHud(ResourceLocation id) {
        UiResourceManager.HudMetadata hud = UiResourceManager.INSTANCE.getHudMetadata(id);
        return hud != null && (!hud.testOnly() || enabledTestGroups.contains(hud.testGroup()));
    }

    void focusWidgetOwner(String id) {
        activeUserHud = owner(id);
    }

    void setActiveUserHud(ResourceLocation id) {
        if (id != null && !UiResourceManager.INSTANCE.hasHud(id)) {
            throw new IllegalArgumentException("Unknown HUD: " + id);
        }
        activeUserHud = id;
    }

    ResourceLocation getActiveUserHud() {
        return activeUserHud;
    }

    boolean inActiveHud(String widgetId) {
        return Objects.equals(widgetOwners.get(widgetId), activeUserHud);
    }

    static ResourceLocation hudOwner(JsonObject settings) {
        String key = settings.has("anchorui:hud") ? "anchorui:hud" : "anchorui:document";
        return settings.has(key) ? ResourceLocation.tryParse(settings.get(key).getAsString()) : null;
    }

    ResourceLocation owner(String widgetId) {
        return widgetOwners.get(widgetId);
    }

    Set<String> ownedWidgetIds() {
        return Set.copyOf(widgetOwners.keySet());
    }

    void forgetHud(ResourceLocation id) {
        if (id.equals(activeUserHud)) {
            activeUserHud = null;
        }
    }

    List<Description> declare(WidgetInstanceRegistry registry, HudLayoutOffsets offsets, List<String> warnings) {
        widgetOwners.clear();
        List<Description> declared = new ArrayList<>();
        var hudSources = UiResourceManager.INSTANCE.getHudSources(enabledTestGroups);
        widgetOwners.putAll(hudSources.owners());
        for (var sourceEntry : hudSources.documents()) {
            ResourceLocation source = sourceEntry.getKey();
            UiResourceManager.HudDocument hud = sourceEntry.getValue();
            int index = 0;
            for (UiDocument.WidgetDefinition element : hud.entity().entities) {
                String defaultId = element.type.getPath().replace('/', '_') + "_" + index;
                try {
                    String id = WidgetIds.id(element.id.isBlank() ? defaultId : element.id, hud.entity().namespace);
                    if (VanillaHudGeometry.reserved(id)) {
                        warnings.add("HUD '" + source + "': reserved vanilla HUD reference id '" + id + "' cannot be declared as a widget");
                        index++;
                        continue;
                    }
                    registry.declare(id, element);
                    declared.add(new Description(id, hud.entity(), element));
                } catch (IllegalArgumentException exception) {
                    warnings.add("HUD '" + source + "': " + exception.getMessage());
                }
                index++;
            }
        }

        for (var entry : offsets.createdWidgets().entrySet()) {
            try {
                if (registry.definition(entry.getKey()).isPresent()) {
                    warnings.add("Created HUD widget ID conflicts with resource widget: " + entry.getKey());
                    continue;
                }
                JsonObject settings = entry.getValue();
                ResourceLocation owner = hudOwner(settings);
                if (owner != null && !UiResourceManager.INSTANCE.hasHud(owner)) {
                    continue;
                }
                if (owner != null) {
                    widgetOwners.put(entry.getKey(), owner);
                }
                UiDocument.WidgetDefinition element = new UiDocument.WidgetDefinition(settings);
                registry.declare(entry.getKey(), element);
                String namespace = entry.getKey().substring(0, entry.getKey().indexOf(':'));
                declared.add(new Description(entry.getKey(), new UiDocument(new JsonObject(), namespace), element));
            } catch (RuntimeException exception) {
                warnings.add("Invalid editor-created HUD widget '" + entry.getKey() + "': " + exception.getMessage());
            }
        }
        return declared;
    }
}
