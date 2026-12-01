package com.ludwici.anchorui.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.ludwici.anchorui.AnchorUI;
import com.ludwici.anchorui.api.UiDocument;
import com.ludwici.anchorui.api.widget.WidgetDefinitionRegistry;
import com.ludwici.anchorui.api.style.UiStyle;
import com.ludwici.anchorui.client.gui.TextureRegion;
import com.ludwici.anchorui.client.gui.TextureImageFormats;
import net.minecraft.resources.ResourceLocation;
import net.fabricmc.fabric.api.resource.IdentifiableResourceReloadListener;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.LinkedHashMap;

import static com.ludwici.anchorui.AnchorUI.GSON;

public class UiResourceManager extends SimpleJsonResourceReloadListener implements IdentifiableResourceReloadListener {
    public static final UiResourceManager INSTANCE = new UiResourceManager();
    private record Published(UiResourceCompiler.Snapshot snapshot, long revision) {
    }

    private volatile Published published = new Published(UiResourceCompiler.empty(), 0);
    private Map<ResourceLocation, JsonElement> resourceObjects = Map.of();
    private final Set<ResourceLocation> warnedMissingStyles = ConcurrentHashMap.newKeySet();

    public record HudDocument(UiDocument entity, boolean testOnly, String testGroup) {
    }

    public record HudMetadata(boolean testOnly, String testGroup) {
    }

    private UiResourceManager() {
        super(GSON, "anchorui");
    }

    @Override
    public ResourceLocation getFabricId() {
        return ResourceLocation.fromNamespaceAndPath("anchorui", "resources");
    }

    @Override
    protected synchronized void apply(Map<ResourceLocation, JsonElement> objects, ResourceManager resourceManager, ProfilerFiller profiler) {
        resourceObjects = new LinkedHashMap<>(objects);
        publishDocuments();
    }

    /** Refresh locally created documents immediately, without forcing a full resource-pack reload. */
    public synchronized void refreshUserDocuments() {
        publishDocuments();
    }

    private void publishDocuments() {
        Map<ResourceLocation, JsonElement> merged = new LinkedHashMap<>(resourceObjects);
        for (var entry : UserUiStorage.load().entrySet()) {
            if (merged.putIfAbsent(entry.getKey(), entry.getValue()) != null) {
                AnchorUI.LOGGER.warn("Local Anchor UI document '{}' conflicts with a resource pack; resource-pack definition takes precedence", entry.getKey());
            }
        }
        UiResourceCompiler.Snapshot updated = UiResourceCompiler.compile(merged);
        for (UiResourceCompiler.Issue issue : updated.issues()) {
            if (issue.severity() == UiResourceCompiler.Severity.ERROR) {
                if (issue.cause() == null) {
                    AnchorUI.LOGGER.error("Anchor UI resource '{}': {}", issue.resource(), issue.message());
                } else {
                    AnchorUI.LOGGER.error("Anchor UI resource '{}': {}", issue.resource(), issue.message(), issue.cause());
                }
            } else {
                AnchorUI.LOGGER.warn("Anchor UI resource '{}': {}", issue.resource(), issue.message());
            }
        }
        warnedMissingStyles.clear();
        TextureRegion.clearMissingResourceWarnings();
        TextureImageFormats.clear();
        published = new Published(updated, published.revision() + 1);
    }

    public UiStyle getStyle(String id) {
        UiResourceCompiler.Snapshot snapshot = published.snapshot();
        ResourceLocation key = ResourceLocation.tryParse(id);
        if (key != null && !key.getPath().startsWith("style/")) {
            key = ResourceLocation.fromNamespaceAndPath(key.getNamespace(), "style/" + key.getPath());
        }
        UiStyle style = key == null ? null : snapshot.styles().get(key);
        if (style == null) {
            if (id != null && !id.isBlank() && key != null && warnedMissingStyles.add(key)) {
                AnchorUI.LOGGER.warn("Missing Anchor UI style '{}'; using anchorui:style/default. " + "Expected asset: assets/{}/anchorui/{}.json", key, key.getNamespace(), key.getPath());
            }
            style = snapshot.styles().get(ResourceLocation.fromNamespaceAndPath("anchorui", "style/default"));
        }
        return style == null ? new UiStyle(new JsonObject()) : style;
    }

    public JsonObject getOptionStyle(String id, String defaultNamespace) {
        String qualified = id.contains(":") ? id : defaultNamespace + ":" + id;
        ResourceLocation key = ResourceLocation.tryParse(qualified);
        if (key == null) {
            throw new IllegalArgumentException("Invalid select option style id: " + id);
        }
        if (!key.getPath().startsWith("style/")) {
            key = ResourceLocation.fromNamespaceAndPath(key.getNamespace(), "style/" + key.getPath());
        }
        UiStyle style = published.snapshot().styles().get(key);
        if (style == null) {
            throw new IllegalArgumentException("Missing select option style: " + key);
        }
        JsonObject root = style.root();
        if (root.has("anchorui:option")) {
            if (!root.get("anchorui:option").isJsonObject()) {
                throw new IllegalArgumentException("Select option style 'anchorui:option' must be an object: " + key);
            }
            return root.getAsJsonObject("anchorui:option");
        }
        return root;
    }

    public UiDocument getScreen(ResourceLocation id) {
        return published.snapshot().screen(id);
    }

    public Set<ResourceLocation> getScreenIds() {
        return published.snapshot().screenIds();
    }

    public Set<ResourceLocation> getHudIds() {
        return published.snapshot().hudIds();
    }

    public boolean hasScreen(ResourceLocation id) {
        return published.snapshot().hasScreen(id);
    }

    public boolean hasHud(ResourceLocation id) {
        return published.snapshot().hasHud(id);
    }

    public HudDocument getHud(ResourceLocation id) {
        return published.snapshot().hud(id);
    }

    public HudMetadata getHudMetadata(ResourceLocation id) {
        return published.snapshot().hudMetadata(id);
    }

    public UiResourceCompiler.HudSources getHudSources(Set<String> enabledTestGroups) {
        return published.snapshot().hudSources(enabledTestGroups);
    }

    public JsonArray getHudAnimationsForWidget(String widgetId) {
        return published.snapshot().hudAnimationsForWidget(widgetId);
    }

    public Map<ResourceLocation, UiDocument> getData() {
        return published.snapshot().screens();
    }

    public WidgetDefinitionRegistry getDefinitions() {
        return published.snapshot().definitions();
    }

    public Map<ResourceLocation, HudDocument> getHudDocuments() {
        return published.snapshot().huds();
    }

    public long getRevision() {
        return published.revision();
    }

    public List<UiResourceCompiler.Issue> getResourceIssues() {
        return published.snapshot().issues();
    }

    public Map<ResourceLocation, UiStyle> getStyles() {
        return published.snapshot().styles();
    }
}
