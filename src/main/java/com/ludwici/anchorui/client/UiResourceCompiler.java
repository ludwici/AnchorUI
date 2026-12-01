package com.ludwici.anchorui.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.ludwici.anchorui.api.UiDocument;
import com.ludwici.anchorui.api.style.UiStyle;
import com.ludwici.anchorui.api.widget.WidgetDefinitionRegistry;
import com.ludwici.anchorui.api.widget.WidgetDocumentResolver;
import com.ludwici.anchorui.api.widget.WidgetIds;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.Set;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Builds a complete, isolated resource snapshot before the reload listener publishes it.
 * A broken resource is reported without preventing unrelated screens and HUDs from loading.
 */
public final class UiResourceCompiler {
    public enum Severity {
        WARNING, ERROR
    }

    public record Issue(Severity severity, ResourceLocation resource, String message, Throwable cause) {
        public String display() {
            return resource + ": " + message;
        }

        public boolean appliesToScreen(ResourceLocation screenId) {
            return resource.equals(screenId) || sharedResource();
        }

        public boolean appliesToHud() {
            return resource.getPath().startsWith("hud/") || sharedResource();
        }

        private boolean sharedResource() {
            String path = resource.getPath();
            return path.startsWith("style/") || path.startsWith("widgets/") || path.startsWith("templates/");
        }
    }

    public record HudSources(Map<String, ResourceLocation> owners, List<Map.Entry<ResourceLocation, UiResourceManager.HudDocument>> documents) {
        public HudSources {
            owners = Map.copyOf(owners);
            documents = List.copyOf(documents);
        }
    }

    public record Snapshot(Map<ResourceLocation, UiDocument> screens, Map<ResourceLocation, UiStyle> styles, WidgetDefinitionRegistry definitions, Map<ResourceLocation, UiResourceManager.HudDocument> huds, List<Issue> issues) {
        public Snapshot {
            screens = Map.copyOf(screens);
            styles = Map.copyOf(styles);
            huds = Map.copyOf(huds);
            issues = List.copyOf(issues);
        }

        @Override
        public Map<ResourceLocation, UiDocument> screens() {
            Map<ResourceLocation, UiDocument> copies = new LinkedHashMap<>();
            screens.forEach((id, document) -> copies.put(id, document.copy()));
            return Map.copyOf(copies);
        }

        @Override
        public Map<ResourceLocation, UiResourceManager.HudDocument> huds() {
            Map<ResourceLocation, UiResourceManager.HudDocument> copies = new LinkedHashMap<>();
            huds.forEach((id, hud) -> copies.put(id, copyHud(hud)));
            return Map.copyOf(copies);
        }

        public UiDocument screen(ResourceLocation id) {
            UiDocument document = screens.get(id);
            return document == null ? null : document.copy();
        }

        public Set<ResourceLocation> screenIds() {
            return screens.keySet();
        }

        public Set<ResourceLocation> hudIds() {
            return huds.keySet();
        }

        public boolean hasScreen(ResourceLocation id) {
            return id != null && screens.containsKey(id);
        }

        public boolean hasHud(ResourceLocation id) {
            return id != null && huds.containsKey(id);
        }

        public UiResourceManager.HudDocument hud(ResourceLocation id) {
            return id == null ? null : copyHud(huds.get(id));
        }

        public UiResourceManager.HudMetadata hudMetadata(ResourceLocation id) {
            UiResourceManager.HudDocument hud = id == null ? null : huds.get(id);
            return hud == null ? null : new UiResourceManager.HudMetadata(hud.testOnly(), hud.testGroup());
        }

        public HudSources hudSources(Set<String> enabledTestGroups) {
            Map<String, ResourceLocation> owners = new LinkedHashMap<>();
            List<Map.Entry<ResourceLocation, UiResourceManager.HudDocument>> documents = new ArrayList<>();
            for (var entry : huds.entrySet().stream().sorted(Comparator.comparing(value -> value.getKey().toString())).toList()) {
                ResourceLocation source = entry.getKey();
                UiResourceManager.HudDocument hud = entry.getValue();
                UiDocument document = hud.entity();
                for (int index = 0; index < document.entities.size(); index++) {
                    UiDocument.WidgetDefinition widget = document.entities.get(index);
                    try {
                        String rawId = widget.id.isBlank() ? widget.type.getPath().replace('/', '_') + "_" + index : widget.id;
                        owners.putIfAbsent(WidgetIds.id(rawId, document.namespace), source);
                    } catch (IllegalArgumentException ignored) {
                    }
                }
                if (!hud.testOnly() || enabledTestGroups.contains(hud.testGroup())) {
                    documents.add(Map.entry(source, copyHud(hud)));
                }
            }
            return new HudSources(owners, documents);
        }

        public JsonArray hudAnimationsForWidget(String widgetId) {
            for (UiResourceManager.HudDocument hud : huds.values()) {
                for (UiDocument.WidgetDefinition widget : hud.entity().entities) {
                    if (widgetId.equals(widget.id)) {
                        return hud.entity().animations.deepCopy();
                    }
                }
            }
            return new JsonArray();
        }

        private static UiResourceManager.HudDocument copyHud(UiResourceManager.HudDocument hud) {
            return hud == null ? null : new UiResourceManager.HudDocument(hud.entity().copy(), hud.testOnly(), hud.testGroup());
        }
    }

    private UiResourceCompiler() {
    }

    public static Snapshot empty() {
        return new Snapshot(Map.of(), Map.of(), new WidgetDefinitionRegistry(Map.of()), Map.of(), List.of());
    }

    public static Snapshot compile(Map<ResourceLocation, JsonElement> objects) {
        Map<ResourceLocation, JsonObject> rawDocuments = new LinkedHashMap<>();
        Map<ResourceLocation, JsonObject> rawDefinitions = new LinkedHashMap<>();
        Map<ResourceLocation, JsonObject> rawTemplates = new LinkedHashMap<>();
        Map<ResourceLocation, JsonObject> rawHuds = new LinkedHashMap<>();
        Map<ResourceLocation, UiStyle> loadedStyles = new LinkedHashMap<>();
        List<Issue> issues = new ArrayList<>();

        for (var entry : objects.entrySet()) {
            ResourceLocation resource = entry.getKey();
            JsonElement raw = entry.getValue();
            if (raw == null || !raw.isJsonObject()) {
                issues.add(new Issue(Severity.ERROR, resource, "Expected a JSON object at the resource root", null));
                continue;
            }
            JsonObject json = raw.getAsJsonObject();
            try {
                String path = resource.getPath();
                if (path.startsWith("style/")) {
                    if (json.has("anchorui:option") && !json.get("anchorui:option").isJsonObject()) {
                        throw new IllegalArgumentException("Style 'anchorui:option' must be a JSON object");
                    }
                    loadedStyles.put(resource, new UiStyle(json));
                } else if (path.startsWith("widgets/") || path.startsWith("templates/")) {
                    boolean template = path.startsWith("templates/");
                    String prefix = template ? "templates/" : "widgets/";
                    String definitionPath = path.substring(prefix.length());
                    if (definitionPath.isBlank()) {
                        throw new IllegalArgumentException("Empty widget " + (template ? "template" : "definition") + " path");
                    }
                    ResourceLocation id = ResourceLocation.fromNamespaceAndPath(resource.getNamespace(), definitionPath);
                    validateDefinition(id, json);
                    (template ? rawTemplates : rawDefinitions).put(id, json);
                } else if (path.startsWith("hud/")) {
                    rawHuds.put(resource, json);
                } else {
                    rawDocuments.put(resource, json);
                }
            } catch (RuntimeException exception) {
                issues.add(new Issue(Severity.ERROR, resource, "Invalid resource: " + exception.getMessage(), exception));
            }
        }

        for (var entry : rawTemplates.entrySet()) {
            if (rawDefinitions.put(entry.getKey(), entry.getValue()) != null) {
                ResourceLocation templateResource = ResourceLocation.fromNamespaceAndPath(entry.getKey().getNamespace(), "templates/" + entry.getKey().getPath());
                issues.add(new Issue(Severity.WARNING, templateResource, "Template '" + entry.getKey() + "' overrides a definition from widgets/", null));
            }
        }
        WidgetDefinitionRegistry definitions = new WidgetDefinitionRegistry(rawDefinitions);
        Map<String, JsonObject> available = definitions.exportForResolution();
        Map<ResourceLocation, UiDocument> screens = new LinkedHashMap<>();
        for (var entry : rawDocuments.entrySet()) {
            ResourceLocation resource = entry.getKey();
            try {
                JsonObject expanded = WidgetDocumentResolver.resolve(entry.getValue(), resource.getNamespace(), available, warning -> issues.add(new Issue(Severity.WARNING, resource, warning, null)));
                screens.put(resource, new UiDocument(expanded, resource.getNamespace()));
            } catch (RuntimeException exception) {
                issues.add(new Issue(Severity.ERROR, resource, "Failed to load screen: " + exception.getMessage(), exception));
            }
        }
        Map<ResourceLocation, UiResourceManager.HudDocument> huds = new LinkedHashMap<>();
        for (var entry : rawHuds.entrySet()) {
            ResourceLocation resource = entry.getKey();
            try {
                JsonObject expanded = WidgetDocumentResolver.resolve(entry.getValue(), resource.getNamespace(), available, warning -> issues.add(new Issue(Severity.WARNING, resource, warning, null)));
                boolean testOnly = GsonHelper.getAsBoolean(entry.getValue(), "testOnly", false);
                String testGroup = GsonHelper.getAsString(entry.getValue(), "testGroup", "hud1");
                huds.put(resource, new UiResourceManager.HudDocument(new UiDocument(expanded, resource.getNamespace()), testOnly, testGroup));
            } catch (RuntimeException exception) {
                issues.add(new Issue(Severity.ERROR, resource, "Failed to load HUD: " + exception.getMessage(), exception));
            }
        }
        return new Snapshot(screens, loadedStyles, definitions, huds, issues);
    }

    private static void validateDefinition(ResourceLocation id, JsonObject definition) {
        boolean hasType = definition.has("type");
        boolean hasReference = definition.has("ref");
        if (!hasType && !hasReference) {
            throw new IllegalArgumentException("Widget definition '" + id + "' requires 'type' or 'ref'");
        }
        if (hasType && (!definition.get("type").isJsonPrimitive() || !definition.get("type").getAsJsonPrimitive().isString() || definition.get("type").getAsString().isBlank())) {
            throw new IllegalArgumentException("Widget definition '" + id + "' requires a non-empty string 'type'");
        }
        if (hasReference) {
            JsonElement reference = definition.get("ref");
            if (!reference.isJsonPrimitive() || !reference.getAsJsonPrimitive().isString()) {
                throw new IllegalArgumentException("Widget definition '" + id + "' requires a string 'ref'");
            }
            WidgetIds.id(reference.getAsString(), id.getNamespace());
        }
    }
}
