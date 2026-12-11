package com.ludwici.anchorui.client.hud;

import com.google.gson.JsonObject;
import com.ludwici.anchorui.client.gui.editor.EditorCurrentJson;
import com.google.gson.JsonArray;
import com.ludwici.anchorui.client.gui.DataListWidget;
import com.ludwici.anchorui.client.gui.editor.EditorListPreview;
import com.ludwici.anchorui.client.gui.editor.AnimationInspectorControls;
import com.ludwici.anchorui.AnchorUI;
import com.ludwici.anchorui.api.UiDocument;
import com.ludwici.anchorui.api.animation.UiAnimationSpec;
import com.ludwici.anchorui.api.layout.AnchorLayout;
import com.ludwici.anchorui.api.layout.ContainerLayout;
import com.ludwici.anchorui.api.layout.ContainerAutoLayout;
import com.ludwici.anchorui.client.gui.editor.LayoutInspectorControls;
import com.ludwici.anchorui.client.gui.editor.AppearanceInspectorControls;
import com.ludwici.anchorui.client.gui.editor.EditorWidgetCreation;
import com.google.gson.JsonElement;
import com.ludwici.anchorui.client.gui.editor.WidgetListPanel;
import com.ludwici.anchorui.api.layout.ContainerScroll;
import com.ludwici.anchorui.api.layout.WidgetTransforms;
import com.ludwici.anchorui.api.style.ElementAnchor;
import com.ludwici.anchorui.client.layout.WidgetVisibility;
import com.ludwici.anchorui.api.style.PositionElement;
import com.ludwici.anchorui.client.UiResourceManager;
import com.ludwici.anchorui.client.UserUiStorage;
import com.ludwici.anchorui.client.gui.WidgetAnimation;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.resources.ResourceLocation;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import com.google.gson.JsonPrimitive;
import com.ludwici.anchorui.api.layout.GridLayout;
import com.ludwici.anchorui.api.widget.WidgetEditorRegistry;
import com.ludwici.anchorui.client.gui.PanelWidget;
import com.ludwici.anchorui.client.gui.TextureImageFormats;
import com.ludwici.anchorui.client.gui.editor.EditorTextureCatalog;

public final class AnchorHudManager {
    public static final AnchorHudManager INSTANCE = new AnchorHudManager();

    public enum EditableProperty {
        OFFSET, PARENT, POINT, ANCHOR, VISIBILITY
    }

    public record HudHandle(String id, AnchorLayout.Bounds bounds, String relativeTo, ElementAnchor point, ElementAnchor anchor, HudLayoutOffsets.Offset offset, boolean visible, HudLayoutOffsets.Visibility visibilityOverride, String defaultParent, ElementAnchor defaultPoint, ElementAnchor defaultAnchor, boolean defaultVisible) {
        public boolean isModified(EditableProperty property) {
            return switch (property) {
                case OFFSET -> !offset.equals(HudLayoutOffsets.Offset.ZERO);
                case PARENT -> !relativeTo.equals(defaultParent);
                case POINT -> point != defaultPoint;
                case ANCHOR -> anchor != defaultAnchor;
                case VISIBILITY -> visibilityOverride != HudLayoutOffsets.Visibility.DEFAULT;
            };
        }
    }

    private final HudDocumentManager documents = new HudDocumentManager();
    private final HudWidgetManager widgetManager = new HudWidgetManager();
    private final HudLayout layout = new HudLayout();
    private final HudAnimations animations = new HudAnimations();
    private final HudRenderer renderer = new HudRenderer();
    private final HudEditorSession editorSession = new HudEditorSession(HudScopeStorage::root);
    private final EditorListPreview listPreview = new EditorListPreview();
    private String previewLayoutFailure;
    private String layoutError;
    private List<String> layoutWarnings = List.of();
    private long builtRevision = -1;
    private int builtWidth = -1;
    private int builtHeight = -1;
    private ClientLevel builtLevel;
    private Set<String> builtTestGroups = Set.of();

    private AnchorHudManager() {
    }

    public boolean isTestEnabled() {
        return isTestEnabled("hud1");
    }

    public boolean isTestEnabled(String group) {
        return documents.isTestEnabled(group);
    }

    public void setTestEnabled(boolean enabled) {
        setTestEnabled("hud1", enabled);
    }

    public void setTestEnabled(String group, boolean enabled) {
        if (documents.setTestEnabled(group, enabled)) {
            builtRevision = -1;
        }
    }

    public boolean isEditing() {
        return editorSession.editing() != null;
    }

    public List<ResourceLocation> getAvailableHuds() {
        return documents.getAvailableHuds();
    }

    public void setCreationHud(ResourceLocation id) {
        documents.setCreationHud(id);
    }

    public void removeUserHudWidgets(ResourceLocation hudId) throws IOException {
        editorSession.removeUserHudWidgets(hudId, documents);
        documents.forgetHud(hudId);
        builtRevision = -1;
    }

    public void beginEditing() {
        if (editorSession.begin()) {
            relayout(null);
        }
    }

    public HudLayoutOffsets.Offset getOffset(String id) {
        return currentOffsets().get(id);
    }

    public void setPreviewOffset(String id, int x, int y) {
        if (editorSession.editing() == null || !isCustomWidget(id)) {
            return;
        }
        editorSession.editing().set(id, x, y);
        relayout(null);
    }

    public HudLayoutOffsets.Visibility getVisibilityOverride(String id) {
        return currentOffsets().visibility(id);
    }

    public void setPreviewVisibility(String id, HudLayoutOffsets.Visibility value) {
        if (editorSession.editing() == null || !isCustomWidget(id)) {
            return;
        }
        editorSession.editing().setVisibility(id, value);
        layout.applyVisibility(widgetManager.placed(), currentOffsets());
    }

    public boolean cyclePreviewPoint(String id) {
        HudHandle handle = handle(id);
        if (handle == null) {
            return false;
        }
        ElementAnchor[] values = ElementAnchor.values();
        ElementAnchor next = values[(handle.point().ordinal() + 1) % values.length];
        return changePreviewAnchor(id, new HudLayoutOffsets.AnchorOverride(handle.relativeTo(), next, handle.anchor()));
    }

    public boolean cyclePreviewAnchor(String id) {
        HudHandle handle = handle(id);
        if (handle == null) {
            return false;
        }
        ElementAnchor[] values = ElementAnchor.values();
        ElementAnchor next = values[(handle.anchor().ordinal() + 1) % values.length];
        return changePreviewAnchor(id, new HudLayoutOffsets.AnchorOverride(handle.relativeTo(), handle.point(), next));
    }

    public boolean setPreviewPoint(String id, ElementAnchor value) {
        HudHandle handle = handle(id);
        return handle != null && changePreviewAnchor(id, new HudLayoutOffsets.AnchorOverride(handle.relativeTo(), value, handle.anchor()));
    }

    public boolean setPreviewAnchor(String id, ElementAnchor value) {
        HudHandle handle = handle(id);
        return handle != null && changePreviewAnchor(id, new HudLayoutOffsets.AnchorOverride(handle.relativeTo(), handle.point(), value));
    }

    public boolean setPreviewParent(String id, String parent) {
        HudHandle handle = handle(id);
        if (handle == null || id.equals(parent)) {
            return false;
        }
        if (!"screen".equals(parent) && !layout.bounds().containsKey(parent)) {
            return false;
        }
        return changePreviewAnchor(id, new HudLayoutOffsets.AnchorOverride(parent, handle.point(), handle.anchor()));
    }

    public String getStructuralParent(String id) {
        for (HudWidget placed : widgetManager.placed()) {
            if (placed.id().equals(id)) {
                String parent = currentOffsets().containerParent(id, placed.containerParent());
                return parent == null ? "(none)" : parent;
            }
        }
        return "(none)";
    }

    public boolean isPreviewContainer(String id) {
        for (HudWidget placed : widgetManager.placed()) {
            if (placed.id().equals(id)) {
                return placed.widget() instanceof PanelWidget;
            }
        }
        return false;
    }

    public boolean movePreviewIntoContainer(String id, String containerId) {
        if (editorSession.editing() == null || !isCustomWidget(id) || id.equals(containerId)
                || !isPreviewContainer(containerId)) {
            return false;
        }
        for (HudWidget placed : widgetManager.placed()) {
            if (placed.id().equals(id)) {
                HudLayoutOffsets candidate = editorSession.editing().copy();
                candidate.setContainerParent(id, containerId);
                boolean grid = false;
                for (HudWidget container : widgetManager.placed()) {
                    if (container.id().equals(containerId)) {
                        JsonObject settings = candidate.effectiveSettings(containerId, container.style().resolvedSettings);
                        grid = ContainerAutoLayout.parse(settings) instanceof GridLayout.Config;
                        break;
                    }
                }
                if (grid) {
                    candidate.clearAnchor(id);
                    candidate.set(id, 0, 0);
                } else {
                    candidate.setAnchor(id, new HudLayoutOffsets.AnchorOverride(containerId, ElementAnchor.TOPLEFT, ElementAnchor.TOPLEFT));
                    candidate.set(id, -placed.position().x, -placed.position().y);
                    candidate.setSettingOverride(id, "layoutItem", "enabled", new JsonPrimitive(true));
                }
                return usePreviewLayout(candidate);
            }
        }
        return false;
    }

    public boolean movePreviewToRoot(String id) {
        if (editorSession.editing() == null || !isCustomWidget(id)) {
            return false;
        }
        HudLayoutOffsets candidate = editorSession.editing().copy();
        candidate.setContainerParent(id, "screen");
        candidate.setAnchor(id, new HudLayoutOffsets.AnchorOverride("screen", ElementAnchor.TOPLEFT, ElementAnchor.TOPLEFT));
        candidate.set(id, 0, 0);
        candidate.clearSettingOverride(id, "layoutItem", "enabled");
        return usePreviewLayout(candidate);
    }

    private HudHandle handle(String id) {
        if (editorSession.editing() == null) {
            return null;
        }
        for (HudHandle handle : getHandles()) {
            if (handle.id().equals(id)) {
                return handle;
            }
        }
        return null;
    }

    private boolean changePreviewAnchor(String id, HudLayoutOffsets.AnchorOverride override) {
        previewLayoutFailure = null;
        if (editorSession.editing() == null) {
            return false;
        }
        if (!isCustomWidget(id)) {
            return false;
        }
        HudLayoutOffsets candidate = editorSession.editing().copy();
        for (HudWidget placed : widgetManager.placed()) {
            if (placed.id().equals(id) && candidate.anchorConstraints(id) == null && placed.position().relativeTo.equals(override.relativeTo())
                    && placed.position().point == override.point() && placed.position().anchor == override.anchor()) {
                candidate.clearAnchor(id);
                break;
            }
            if (placed.id().equals(id)) {
                candidate.setAnchor(id, override);
                break;
            }
        }
        try {
            resolveBounds(candidate);
        } catch (IllegalArgumentException exception) {
            previewLayoutFailure = exception.getMessage();
            return false;
        }
        editorSession.setEditing(candidate);
        relayout(null);
        return true;
    }

    private boolean isCustomWidget(String id) {
        return widgetManager.registry().definition(id).isPresent();
    }

    public List<VanillaHudGeometry.Reference> getVanillaHandles() {
        return layout.vanillaHandles();
    }

    private ContainerLayout.Result resolveLayout(HudLayoutOffsets offsets, List<String> warnings) {
        return layout.resolve(widgetManager.placed(), offsets, builtWidth, builtHeight, warnings);
    }

    private Map<String, AnchorLayout.Bounds> resolveBounds(HudLayoutOffsets offsets) {
        return resolveLayout(offsets, null).bounds();
    }

    private void updateScrolledTransforms() {
        layout.refresh(widgetManager.placed());
    }

    public boolean mouseClickedScrollBar(double mouseX, double mouseY, int button) {
        if (editorSession.editing() == null) {
            return false;
        }
        return layout.scroll().mouseClicked(widgetManager.placed(), entry -> entry.widget().visible && entry.widget().active, mouseX, mouseY, button);
    }

    public boolean mouseDraggedScrollBar(double mouseX, double mouseY, int button, double dragX, double dragY) {
        return layout.scroll().mouseDragged(mouseX, mouseY, button, dragX, dragY, this::scrollChanged);
    }

    public boolean mouseReleasedScrollBar(double mouseX, double mouseY, int button) {
        return layout.scroll().mouseReleased(mouseX, mouseY, button);
    }

    public void renderScrollBars(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        if (editorSession.editing() == null) {
            return;
        }
        layout.scroll().render(widgetManager.placed(), entry -> entry.widget().visible, graphics, mouseX, mouseY, partialTick);
    }

    public boolean scrollContentsAt(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (editorSession.editing() == null) {
            return false;
        }
        return layout.scroll().scroll(widgetManager.placed(), entry -> entry.widget().visible && entry.widget().active, mouseX, mouseY, scrollX, scrollY, this::scrollChanged);
    }

    private void scrollChanged(String id, ContainerScroll.Offset next) {
        updateScrolledTransforms();
    }

    public boolean resetPreviewProperty(String id, EditableProperty property) {
        if (editorSession.editing() == null || !isCustomWidget(id)) {
            return false;
        }
        HudWidget placed = null;
        for (HudWidget candidate : widgetManager.placed()) {
            if (candidate.id().equals(id)) {
                placed = candidate;
                break;
            }
        }
        if (placed == null) {
            return false;
        }
        switch (property) {
            case OFFSET -> {
                editorSession.editing().set(id, 0, 0);
                relayout(null);
                return true;
            }
            case VISIBILITY -> {
                editorSession.editing().setVisibility(id, HudLayoutOffsets.Visibility.DEFAULT);
                layout.applyVisibility(widgetManager.placed(), currentOffsets());
                return true;
            }
            case PARENT, POINT, ANCHOR -> {
                HudHandle current = handle(id);
                if (current == null) {
                    return false;
                }
                PositionElement defaults = placed.position();
                String parent = property == EditableProperty.PARENT ? defaults.relativeTo : current.relativeTo();
                ElementAnchor point = property == EditableProperty.POINT ? defaults.point : current.point();
                ElementAnchor anchor = property == EditableProperty.ANCHOR ? defaults.anchor : current.anchor();
                if (property == EditableProperty.PARENT) {
                    HudLayoutOffsets candidate = editorSession.editing().copy();
                    candidate.clearContainerParent(id);
                    candidate.setAnchor(id, new HudLayoutOffsets.AnchorOverride(parent, point, anchor));
                    candidate.set(id, 0, 0);
                    candidate.clearSettingOverride(id, "layoutItem", "enabled");
                    return usePreviewLayout(candidate);
                }
                return changePreviewAnchor(id, new HudLayoutOffsets.AnchorOverride(parent, point, anchor));
            }
        }
        return false;
    }

    public boolean resetPreviewWidget(String id) {
        if (editorSession.editing() == null || !isCustomWidget(id)) {
            return false;
        }
        HudLayoutOffsets candidate = editorSession.editing().copy();
        candidate.reset(id);
        return previewAppearance(id, candidate);
    }

    public void resetPreviewOffset(String id) {
        if (editorSession.editing() != null && isCustomWidget(id)) {
            editorSession.editing().set(id, 0, 0);
            relayout(null);
        }
    }

    public void resetAllPreviewOffsets() {
        if (editorSession.editing() != null) {
            HudLayoutOffsets candidate = editorSession.editing().copy();
            for (String id : widgetManager.registry().ids()) {
                candidate.reset(id);
            }
            editorSession.setEditing(candidate);
            relayout(null);
        }
    }

    public boolean hasUnsavedChanges() {
        return editorSession.dirty();
    }

    public boolean isCreatedWidget(String id) {
        return currentOffsets().isCreatedWidget(id);
    }

    public String createPreviewWidget(String type, String selectedId) {
        if (editorSession.editing() == null || builtWidth <= 0 || builtHeight <= 0) {
            editorSession.error("HUD editor is not initialized");
            return null;
        }
        ResourceLocation owner = selectedId == null ? documents.creationHud() : documents.owner(selectedId);
        if (owner != null && !UiResourceManager.INSTANCE.hasHud(owner)) {
            editorSession.error("The target HUD is no longer available");
            return null;
        }
        String namespace = owner == null ? "anchorui" : owner.getNamespace();
        String documentPart = owner == null ? "" : owner.getPath()
                .substring(UserUiStorage.Kind.HUD.prefix().length()).replace('/', '_') + "_";
        for (int index = 1; index <= 10000; index++) {
            String id = namespace + ":editor_" + documentPart
                    + ResourceLocation.parse(type).getPath().replace('/', '_') + "_" + index;
            if (widgetManager.registry().definition(id).isPresent() || editorSession.editing().isCreatedWidget(id)) {
                continue;
            }
            HudLayoutOffsets candidate = editorSession.editing().copy();
            int delta = ((index - 1) % 7) * 12;
            JsonObject definition = EditorWidgetCreation.newWidget(type, id, delta, delta);
            if (owner != null) {
                definition.addProperty("anchorui:hud", owner.toString());
            }
            candidate.addCreatedWidget(id, definition);
            return applyCreatedWidgets(candidate, id) ? id : null;
        }
        editorSession.error("Too many editor-created widgets");
        return null;
    }

    public boolean removePreviewCreatedWidget(String id) {
        if (editorSession.editing() == null || !editorSession.editing().isCreatedWidget(id) || !isCustomWidget(id)) {
            return false;
        }
        HudLayoutOffsets candidate = editorSession.editing().copy();
        candidate.removeCreatedWidget(id);
        return applyCreatedWidgets(candidate, null);
    }

    private boolean applyCreatedWidgets(HudLayoutOffsets candidate, String expectedId) {
        HudLayoutOffsets previous = editorSession.editing();
        editorSession.setEditing(candidate);
        rebuild(Minecraft.getInstance(), builtWidth, builtHeight, builtRevision);
        try {
            if (expectedId != null && widgetManager.registry().widget(expectedId).isEmpty()) {
                throw new IllegalArgumentException("New widget could not be created");
            }
            resolveLayout(candidate, null);
            editorSession.error(null);
            return true;
        } catch (RuntimeException exception) {
            editorSession.error(exception.getMessage());
            editorSession.setEditing(previous);
            rebuild(Minecraft.getInstance(), builtWidth, builtHeight, builtRevision);
            return false;
        }
    }

    public boolean saveEditing() {
        boolean saved = editorSession.editing() == null || editorSession.save(documents::owner, documents.getAvailableHuds());
        if (saved) {
            clearListPreview();
        }
        return saved;
    }

    public JsonObject editorListConfig(String id) {
        for (HudWidget placed : widgetManager.placed()) {
            if (placed.id().equals(id) && placed.widget() instanceof DataListWidget) {
                return widgetManager.registry().definition(id).map(definition -> definition.settings.deepCopy()).orElse(null);
            }
        }
        return null;
    }

    public JsonArray editorListPreview(String id) {
        return isEditing() ? listPreview.get(id) : null;
    }

    public JsonArray editorLiveListRows(String id) {
        for (HudWidget placed : widgetManager.placed()) {
            if (placed.id().equals(id) && placed.widget() instanceof DataListWidget list) {
                return list.liveItems();
            }
        }
        return new JsonArray();
    }

    public boolean editorSetListPreview(String id, JsonArray rows) {
        if (!isEditing() || editorListConfig(id) == null) {
            editorSession.error("Select a data list widget");
            return false;
        }
        try {
            listPreview.set(id, rows);
            applyListPreviews();
            editorSession.error(null);
            return true;
        } catch (RuntimeException exception) {
            editorSession.error(exception.getMessage());
            return false;
        }
    }

    private void applyListPreviews() {
        for (HudWidget placed : widgetManager.placed()) {
            if (placed.widget() instanceof DataListWidget list) {
                list.setPreviewItems(editorListPreview(placed.id()));
            }
        }
    }

    private void clearListPreview() {
        if (listPreview.clear()) {
            applyListPreviews();
        }
    }

    public String getLastSaveError() {
        return editorSession.error();
    }

    public String getLayoutError() {
        return layoutError;
    }

    public String getPreviewLayoutFailure() {
        return previewLayoutFailure == null || previewLayoutFailure.isBlank() ? "Invalid layout value or constraints" : previewLayoutFailure;
    }

    public List<String> getLayoutWarnings() {
        return layoutWarnings;
    }

    public void cancelEditing() {
        clearListPreview();
        if (editorSession.editing() != null) {
            if (editorSession.cancel()) {
                rebuild(Minecraft.getInstance(), builtWidth, builtHeight, builtRevision);
            } else {
                relayout(null);
            }
        }
    }

    public JsonObject getCurrentWidgetSettings(String id) {
        for (HudWidget placed : widgetManager.placed()) {
            if (placed.id().equals(id)) {
                return EditorCurrentJson.export(placed, widgetManager.placed(), widgetManager.registry(), currentOffsets());
            }
        }
        return getWidgetSettings(id);
    }

    public JsonObject getWidgetSettings(String id) {
        return widgetManager.registry().definition(id).map(element -> element.settings.deepCopy()).orElse(null);
    }

    public List<LayoutInspectorControls.Control> getLayoutControls(String id) {
        HudLayoutOffsets offsets = currentOffsets();
        String parentId = layout.parent(id);
        boolean gridChild = false;
        for (HudWidget placed : widgetManager.placed()) {
            if (placed.id().equals(parentId)) {
                JsonObject settings = offsets.hasSettingOverrides(parentId)
                        ? offsets.effectiveSettings(parentId, placed.style().resolvedSettings)
                        : placed.style().resolvedSettings;
                gridChild = ContainerAutoLayout.parse(settings) instanceof GridLayout.Config;
                break;
            }
        }
        for (HudWidget placed : widgetManager.placed()) {
            if (placed.id().equals(id)) {
                return LayoutInspectorControls.describe(id, widgetManager.sourceSettings(id, placed.style().resolvedSettings), offsets, parentId != null, gridChild);
            }
        }
        return List.of();
    }

    public List<AppearanceInspectorControls.Control> getAppearanceControls(String id) {
        for (HudWidget placed : widgetManager.placed()) {
            if (placed.id().equals(id)) {
                UiDocument.WidgetDefinition definition = widgetManager.registry().definition(id).orElse(null);
                if (definition == null) {
                    return List.of();
                }
                JsonObject settings = widgetManager.sourceSettings(id, placed.style().resolvedSettings).deepCopy();
                return AppearanceInspectorControls.describe(id, definition.type, settings, currentOffsets());
            }
        }
        return List.of();
    }

    public JsonArray getAnimations(String id) {
        JsonArray changed = currentOffsets().animationOverride(id);
        return changed == null ? getDefaultAnimations(id) : changed;
    }

    public JsonArray getDefaultAnimations(String id) {
        for (HudWidget placed : widgetManager.placed()) {
            if (placed.id().equals(id)) {
                UiDocument.WidgetDefinition definition = widgetManager.registry().definition(id).orElse(null);
                JsonObject settings = widgetManager.sourceSettings(id, placed.style().resolvedSettings);
                if (settings.has("animations")) {
                    return UiAnimationSpec.array(settings);
                }
                return definition == null ? new JsonArray() : sourceAnimations(id);
            }
        }
        return new JsonArray();
    }

    private JsonArray sourceAnimations(String id) {
        return UiResourceManager.INSTANCE.getHudAnimationsForWidget(id);
    }

    public boolean setPreviewAnimations(String id, JsonArray tracks) {
        if (editorSession.editing() == null || !isCustomWidget(id)) {
            return false;
        }
        try {
            WidgetAnimation.parse(animationDocument(tracks), null, widgetManager.placed().stream().filter(p -> p.id().equals(id)).findFirst().orElseThrow().context());
            HudLayoutOffsets candidate = editorSession.editing().copy();
            if (AnimationInspectorControls.sameTracks(tracks, getDefaultAnimations(id))) {
                candidate.clearAnimationOverride(id);
            } else {
                candidate.setAnimationOverride(id, tracks);
            }
            return previewAppearance(id, candidate);
        } catch (RuntimeException exception) {
            editorSession.error(exception.getMessage());
            return false;
        }
    }

    private static JsonObject animationDocument(JsonArray tracks) {
        JsonObject json = new JsonObject();
        json.add("animations", tracks);
        return json;
    }

    public boolean setPreviewAppearance(String id, AppearanceInspectorControls.Control control, String value) {
        if (control.field().path().startsWith("animations.")) {
            try {
                return setPreviewAnimations(id, AnimationInspectorControls.set(getAnimations(id), control, value));
            } catch (RuntimeException exception) {
                editorSession.error(exception.getMessage());
                return false;
            }
        }
        if (editorSession.editing() == null || !isCustomWidget(id)) {
            return false;
        }
        JsonElement parsed;
        try {
            parsed = AppearanceInspectorControls.parseEditorInput(control, value);
            if (control.field().kind() == WidgetEditorRegistry.Kind.TEXTURE
                    && !EditorTextureCatalog.available(Minecraft.getInstance().getResourceManager(), parsed.getAsString())) {
                throw new IllegalArgumentException("Texture is not available in loaded resource packs: " + parsed.getAsString());
            }
            if (control.field().kind() == WidgetEditorRegistry.Kind.TEXTURE) {
                TextureImageFormats.ensureRegistered(Minecraft.getInstance(), ResourceLocation.parse(parsed.getAsString()));
            }
        } catch (RuntimeException | IOException exception) {
            editorSession.error(exception.getMessage());
            return false;
        }
        HudLayoutOffsets candidate = editorSession.editing().copy();
        if (AppearanceInspectorControls.matchesSource(control, parsed)) {
            candidate.clearSettingOverride(id, "appearance", control.field().path());
        } else {
            candidate.setSettingOverride(id, "appearance", control.field().path(), parsed);
        }
        return previewAppearance(id, candidate);
    }

    public boolean resetPreviewAppearance(String id, AppearanceInspectorControls.Control control) {
        if (control.field().path().startsWith("animations.")) {
            try {
                return setPreviewAnimations(id, AnimationInspectorControls.reset(getAnimations(id), control, getDefaultAnimations(id)));
            } catch (RuntimeException exception) {
                editorSession.error(exception.getMessage());
                return false;
            }
        }
        if (editorSession.editing() == null || !isCustomWidget(id)) {
            return false;
        }
        HudLayoutOffsets candidate = editorSession.editing().copy();
        candidate.clearSettingOverride(id, "appearance", control.field().path());
        return previewAppearance(id, candidate);
    }

    private boolean previewAppearance(String id, HudLayoutOffsets candidate) {
        if (builtWidth <= 0 || builtHeight <= 0) {
            return false;
        }
        HudLayoutOffsets previous = editorSession.editing();
        editorSession.setEditing(candidate);
        rebuild(Minecraft.getInstance(), builtWidth, builtHeight, builtRevision);
        try {
            if (widgetManager.registry().widget(id).isEmpty()) {
                throw new IllegalArgumentException("Edited widget could not be created");
            }
            resolveLayout(candidate, null);
        } catch (RuntimeException exception) {
            editorSession.setEditing(previous);
            rebuild(Minecraft.getInstance(), builtWidth, builtHeight, builtRevision);
            editorSession.error("Invalid widget appearance: " + exception.getMessage());
            return false;
        }
        editorSession.error(null);
        return true;
    }

    public boolean adjustPreviewLayout(String id, LayoutInspectorControls.Control control, int direction) {
        if (editorSession.editing() == null || !isCustomWidget(id)) {
            return false;
        }
        HudLayoutOffsets candidate = editorSession.editing().copy();
        JsonElement next = LayoutInspectorControls.stepped(control, direction);
        if (LayoutInspectorControls.sameValue(next.getAsString(), control.sourceValue())) {
            candidate.clearSettingOverride(id, control.section(), control.field());
        } else {
            candidate.setSettingOverride(id, control.section(), control.field(), next);
        }
        return usePreviewLayout(candidate);
    }

    public boolean setPreviewLayout(String id, LayoutInspectorControls.Control control, String value) {
        if (editorSession.editing() == null || !isCustomWidget(id) || !LayoutInspectorControls.choices(control).contains(value)) {
            return false;
        }
        HudLayoutOffsets candidate = editorSession.editing().copy();
        if (LayoutInspectorControls.sameValue(value, control.sourceValue())) {
            candidate.clearSettingOverride(id, control.section(), control.field());
        } else {
            candidate.setSettingOverride(id, control.section(), control.field(), new JsonPrimitive(value));
        }
        return usePreviewLayout(candidate);
    }

    public boolean resetPreviewLayout(String id, LayoutInspectorControls.Control control) {
        if (editorSession.editing() == null || !isCustomWidget(id)) {
            return false;
        }
        HudLayoutOffsets candidate = editorSession.editing().copy();
        candidate.clearSettingOverride(id, control.section(), control.field());
        return usePreviewLayout(candidate);
    }

    private boolean usePreviewLayout(HudLayoutOffsets candidate) {
        previewLayoutFailure = null;
        try {
            resolveLayout(candidate, null);
        } catch (IllegalArgumentException exception) {
            previewLayoutFailure = exception.getMessage();
            return false;
        }
        editorSession.setEditing(candidate);
        relayout(null);
        return true;
    }

    public double dragScale(String id) {
        for (HudWidget placed : widgetManager.placed()) {
            if (placed.id().equals(id)) {
                String parent = layout.parent(id);
                return parent == null ? 1.0 : layout.transform(parent).scale();
            }
        }
        return 1.0;
    }

    public List<WidgetListPanel.Entry> getWidgetEntries() {
        List<WidgetListPanel.Entry> entries = new ArrayList<>();
        for (HudWidget placed : widgetManager.placed()) {
            String type = widgetManager.registry().definition(placed.id())
                    .map(definition -> definition.type.toString()).orElse("");
            entries.add(new WidgetListPanel.Entry(placed.id(), placed.widget().visible, false, type, currentOffsets().containerParent(placed.id(), placed.containerParent())));
        }
        return List.copyOf(entries);
    }

    public boolean setPreviewAnchorConstraints(String id, List<PositionElement.Constraint> anchors) {
        if (editorSession.editing() == null || !isCustomWidget(id)) {
            return false;
        }
        try {
            HudLayoutOffsets candidate = editorSession.editing().copy();
            HudLayoutOffsets.Offset offset = candidate.get(id);
            for (HudWidget placed : widgetManager.placed()) {
                if (placed.id().equals(id)) {
                    candidate.setAnchorConstraints(id, new PositionElement(anchors).translated(-offset.x(), -offset.y()).anchors, placed.position());
                    break;
                }
            }
            return usePreviewLayout(candidate);
        } catch (RuntimeException exception) {
            previewLayoutFailure = exception.getMessage();
            return false;
        }
    }

    public boolean resetPreviewAnchorConstraints(String id) {
        if (editorSession.editing() == null || !isCustomWidget(id)) {
            return false;
        }
        HudLayoutOffsets candidate = editorSession.editing().copy();
        candidate.clearAnchor(id);
        return usePreviewLayout(candidate);
    }

    public List<PositionElement.Constraint> getAnchorConstraints(String id) {
        for (HudWidget placed : widgetManager.placed()) {
            if (placed.id().equals(id)) {
                return placed.effectivePosition(currentOffsets()).anchors;
            }
        }
        return List.of();
    }

    public String getVisibilityReason(String id) {
        for (HudWidget placed : widgetManager.placed()) {
            if (placed.id().equals(id)) {
                return WidgetVisibility.reason(placed, currentOffsets());
            }
        }
        return "Widget unavailable";
    }

    public List<HudHandle> getHandles() {
        List<HudHandle> result = new ArrayList<>();
        HudLayoutOffsets offsets = currentOffsets();
        for (HudWidget placed : widgetManager.placed()) {
            AnchorLayout.Bounds bounds = layout.bounds().get(placed.id());
            if (bounds != null && !renderer.failed(placed.id())) {
                PositionElement effective = placed.effectivePosition(offsets);
                WidgetTransforms.Transform transform = layout.transform(placed.id());
                result.add(new HudHandle(placed.id(), transform.physical(bounds), effective.relativeTo, effective.point, effective.anchor, offsets.get(placed.id()), placed.widget().visible, offsets.visibility(placed.id()), placed.position().relativeTo, placed.position().point, placed.position().anchor, placed.baseVisible()));
            }
        }
        return List.copyOf(result);
    }

    public void render(GuiGraphics graphics, DeltaTracker delta) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.level == null) {
            clear();
            return;
        }
        if (!HudVisibilityPolicy.shouldRender(true, minecraft.options.hideGui, minecraft.screen instanceof AnchorHudEditorScreen)) {
            return;
        }
        prepare(minecraft, graphics.guiWidth(), graphics.guiHeight());
        renderWidgets(graphics, delta.getGameTimeDeltaPartialTick(false), false);
    }

    public void renderEditorPreview(GuiGraphics graphics, float partialTick) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.level == null || editorSession.editing() == null) {
            return;
        }
        prepare(minecraft, graphics.guiWidth(), graphics.guiHeight());
        renderWidgets(graphics, partialTick, true);
    }

    private void prepare(Minecraft minecraft, int width, int height) {
        editorSession.load();
        boolean geometryChanged = layout.updateVanilla(minecraft, width, height, builtWidth != width || builtHeight != height);
        long revision = UiResourceManager.INSTANCE.getRevision();
        if (builtRevision != revision || builtWidth != width || builtHeight != height || builtLevel != minecraft.level || !documents.matchesGroups(builtTestGroups)) {
            rebuild(minecraft, width, height, revision);
        } else if (geometryChanged) {
            relayout(null);
        }
    }

    private HudLayoutOffsets currentOffsets() {
        return editorSession.current();
    }

    private void renderWidgets(GuiGraphics graphics, float partialTick, boolean editorPreview) {
        layout.applyVisibility(widgetManager.placed(), currentOffsets());
        if (layout.needsVisibilityRelayout(widgetManager.placed(), currentOffsets())) {
            relayout(null);
        }
        renderer.render(graphics, partialTick, editorPreview, widgetManager.placed(), layout, animations);
    }

    private void rebuild(Minecraft minecraft, int width, int height, long revision) {
        builtRevision = revision;
        builtWidth = width;
        builtHeight = height;
        builtLevel = minecraft.level;
        builtTestGroups = documents.enabledGroups();
        layout.clearPlaced();
        renderer.clear();
        animations.clear();
        List<String> warnings = new ArrayList<>();
        widgetManager.rebuild(minecraft, documents, currentOffsets(), animations, warnings);
        applyListPreviews();
        relayout(warnings);
        layoutWarnings = List.copyOf(warnings);
        for (String warning : warnings) {
            AnchorUI.LOGGER.warn("Anchor UI HUD: {}", warning);
        }
    }

    private void relayout(List<String> warnings) {
        if (builtWidth <= 0 || builtHeight <= 0) {
            return;
        }
        try {
            layout.apply(widgetManager.placed(), currentOffsets(), builtWidth, builtHeight, warnings);
            layoutError = null;
        } catch (IllegalArgumentException exception) {
            layoutError = exception.getMessage();
            AnchorUI.LOGGER.error("Anchor UI HUD layout rejected ({}x{}, {} widgets): {}", builtWidth, builtHeight, widgetManager.placed().size(), exception.getMessage());
            layout.clearPlaced();
            widgetManager.discardPlaced();
            if (warnings != null) {
                warnings.add("HUD layout rejected: " + exception.getMessage());
            }
        }
    }

    private void clear() {
        listPreview.clear();
        builtRevision = -1;
        builtLevel = null;
        builtWidth = -1;
        builtHeight = -1;
        widgetManager.clear();
        layout.clear();
        renderer.clear();
        animations.clear();
        layoutError = null;
        layoutWarnings = List.of();
        previewLayoutFailure = null;
    }
}
