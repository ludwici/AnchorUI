package com.ludwici.anchorui.client.gui;

import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.ludwici.anchorui.client.gui.editor.EditorCurrentJson;
import com.google.gson.JsonArray;
import com.ludwici.anchorui.api.WidgetTypeIds;
import com.ludwici.anchorui.api.binding.BoundData;
import com.ludwici.anchorui.api.binding.DataBindingSpec;
import com.ludwici.anchorui.client.gui.editor.EditorListPreview;
import com.ludwici.anchorui.client.gui.editor.AnimationInspectorControls;
import com.ludwici.anchorui.api.action.UiEventBindings;
import com.ludwici.anchorui.api.animation.UiAnimationSpec;
import com.ludwici.anchorui.api.state.UiLocalState;
import com.ludwici.anchorui.api.state.UiStateHost;
import com.ludwici.anchorui.AnchorUI;
import com.ludwici.anchorui.client.layout.WidgetVisibility;
import com.ludwici.anchorui.KeyRegistry;
import com.ludwici.anchorui.api.UiDocument;
import com.ludwici.anchorui.api.layout.AnchorLayout;
import com.ludwici.anchorui.api.layout.ContainerAutoLayout;
import com.ludwici.anchorui.client.gui.editor.LayoutInspectorControls;
import com.ludwici.anchorui.client.gui.editor.AppearanceInspectorControls;
import com.ludwici.anchorui.client.gui.editor.EditorWidgetCreation;
import com.google.gson.JsonElement;
import com.ludwici.anchorui.client.gui.editor.WidgetListPanel;
import com.ludwici.anchorui.api.layout.ContainerScroll;
import com.ludwici.anchorui.api.layout.WidgetTransforms;
import com.ludwici.anchorui.api.style.ElementAnchor;
import com.ludwici.anchorui.api.style.PositionElement;
import com.ludwici.anchorui.api.widget.WidgetInstanceRegistry;
import com.ludwici.anchorui.client.UiResourceManager;
import com.ludwici.anchorui.client.hud.AnchorHudManager;
import com.ludwici.anchorui.client.hud.HudLayoutOffsets;
import com.mojang.blaze3d.platform.InputConstants;
import org.lwjgl.glfw.GLFW;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import com.google.gson.JsonPrimitive;
import com.ludwici.anchorui.api.layout.GridLayout;
import com.ludwici.anchorui.api.widget.WidgetEditorRegistry;
import com.ludwici.anchorui.client.gui.editor.EditorStateValues;
import com.ludwici.anchorui.client.gui.editor.EditorTextureCatalog;
import net.minecraft.client.Minecraft;

public class AnchorScreen extends Screen implements UiStateHost {
    private final ScreenWidgetManager widgets = new ScreenWidgetManager();
    private final ScreenLayout layout = new ScreenLayout();
    private final ScreenAnimations animations = new ScreenAnimations();
    private final ScreenHitTesting hitTesting = new ScreenHitTesting(widgets, layout, animations);
    private final ScreenRenderer renderer = new ScreenRenderer(widgets, layout, animations, hitTesting);
    private final ScreenInputHandler input = new ScreenInputHandler(this, widgets, layout, animations, hitTesting);
    private final ScreenEditorSession editorSession;
    private final EditorListPreview listPreview = new EditorListPreview();
    private final Screen previous;
    private UiDocument document;
    private final ResourceLocation documentId;
    private UiLocalState uiState;
    private long resourceRevision;
    private boolean closingWithAnimation;
    private long animationCloseDeadline;
    private UiEventBindings screenEventBindings;
    private boolean lifecycleActive;
    private boolean transitioningToEditor;
    private String focusedWidgetId;
    private final WidgetVisibility visibility = new WidgetVisibility();
    private String lastLayoutFailure;
    private String layoutError;
    private List<String> layoutWarnings = List.of();

    public AnchorScreen(Screen previous, UiDocument entity) {
        this(previous, entity, null);
    }

    public AnchorScreen(Screen previous, UiDocument entity, ResourceLocation documentId) {
        super(Component.empty());
        this.previous = previous;
        this.document = entity;
        this.documentId = documentId;
        this.editorSession = new ScreenEditorSession(documentId);
        this.uiState = new UiLocalState(entity.initialState);
        resourceRevision = UiResourceManager.INSTANCE.getRevision();
    }

    @Override
    public UiLocalState uiState() {
        return uiState;
    }

    public record EditorHandle(String id, AnchorLayout.Bounds bounds, String relativeTo, ElementAnchor point, ElementAnchor anchor, HudLayoutOffsets.Offset offset, boolean visible, HudLayoutOffsets.Visibility visibilityOverride, String defaultParent, ElementAnchor defaultPoint, ElementAnchor defaultAnchor) {
        public boolean isModified(AnchorHudManager.EditableProperty property) {
            return switch (property) {
                case OFFSET -> !offset.equals(HudLayoutOffsets.Offset.ZERO);
                case PARENT -> !relativeTo.equals(defaultParent);
                case POINT -> point != defaultPoint;
                case ANCHOR -> anchor != defaultAnchor;
                case VISIBILITY -> visibilityOverride != HudLayoutOffsets.Visibility.DEFAULT;
            };
        }
    }

    private HudLayoutOffsets currentScreenOffsets() {
        return editorSession.current();
    }

    public void beginScreenEditing() {
        uiState = editorSession.begin(uiState);
    }

    void endEditorStatePreview() {
        uiState = editorSession.endPreview(uiState);
        if (listPreview.clear()) {
            if (isScreenEditing()) {
                editorSession.setEditing(EditorListPreview.permanentOffsets(editorSession.editing()));
            }
            buildWidgets(false);
        }
    }

    JsonArray editorListPreview(String id) {
        return isScreenEditing() ? listPreview.get(id) : null;
    }

    boolean editorIsPreviewWidget(String id) {
        return listPreview.generatedRow(id);
    }

    String editorPreviewListId(String id) {
        return editorIsPreviewWidget(id) ? id.substring(0, id.indexOf("/preview_entry_")) : null;
    }

    String editorPreviewRowWidget(String listId, int index) {
        for (ScreenWidget placed : widgets.placed()) {
            if (placed.id().startsWith(listId + "/preview_entry_") && listId.equals(placed.containerParent()) && placed.context().itemContext() != null && placed.context().itemContext().index() == index) {
                return placed.id();
            }
        }
        return null;
    }

    JsonObject editorListConfig(String id) {
        var definition = widgets.registry().definition(id).orElse(null);
        if (definition == null || (!WidgetTypeIds.DATA_LIST.equals(definition.type) && !WidgetTypeIds.TEMPLATE_LIST.equals(definition.type))) {
            return null;
        }
        return definition.settings.deepCopy();
    }

    JsonArray editorLiveListRows(String id) {
        JsonObject config = editorListConfig(id);
        if (config == null) {
            return new JsonArray();
        }
        for (ScreenWidget placed : widgets.placed()) {
            if (placed.id().equals(id)) {
                if (placed.widget() instanceof DataListWidget list) {
                    return list.liveItems();
                }
                return BoundData.parse(config, "items", new JsonArray(), DataBindingSpec.Kind.LIST).get(placed.context()).getAsJsonArray();
            }
        }
        return new JsonArray();
    }

    boolean editorSetListPreview(String id, JsonArray rows) {
        if (!isScreenEditing() || editorListConfig(id) == null) {
            editorSession.error("Select a list widget");
            return false;
        }
        JsonArray previous = listPreview.get(id);
        HudLayoutOffsets previousOffsets = editorSession.editing();
        Map<String, ContainerScroll.Offset> scroll = layout.scroll().snapshot();
        try {
            listPreview.set(id, rows);
            if (rows == null) {
                HudLayoutOffsets candidate = previousOffsets.copy();
                for (String widgetId : previousOffsets.allWidgetIds()) {
                    if (widgetId.startsWith(id + "/preview_entry_")) {
                        candidate.reset(widgetId);
                    }
                }
                editorSession.setEditing(candidate);
            }
            buildWidgets(true);
            if (layoutError != null) {
                throw new IllegalArgumentException(layoutError);
            }
            HudLayoutOffsets candidate = editorSession.editing().copy();
            for (String widgetId : candidate.allWidgetIds()) {
                if (widgetId.startsWith(id + "/preview_entry_") && widgets.registry().definition(widgetId).isEmpty()) {
                    candidate.reset(widgetId);
                }
            }
            editorSession.setEditing(candidate);
            layout.scroll().restore(scroll);
            updateScrolledTransforms();
            editorSession.error("");
            return true;
        } catch (RuntimeException exception) {
            listPreview.set(id, previous);
            editorSession.setEditing(previousOffsets);
            buildWidgets(true);
            layout.scroll().restore(scroll);
            updateScrolledTransforms();
            editorSession.error(exception.getMessage());
            return false;
        }
    }

    List<String> editorStateChoices(String key) {
        return EditorStateValues.choices(key, uiState.get(key), document.initialState.get(key), widgets.sourceSettings());
    }

    void editorRefreshPreview() {
        refreshTemplateLists();
        updateConditionStates();
    }

    public boolean isScreenEditing() {
        return editorSession.editing() != null;
    }

    public boolean hasUnsavedScreenChanges() {
        return editorSession.dirty();
    }

    public boolean editorIsCreatedWidget(String id) {
        return currentScreenOffsets().isCreatedWidget(id);
    }

    public String editorCreateWidget(String type) {
        if (editorSession.editing() == null) {
            editorSession.error("Screen editor is not initialized");
            return null;
        }
        for (int index = 1; index <= 10000; index++) {
            String id = "anchorui:editor_" + ResourceLocation.parse(type).getPath().replace('/', '_') + "_" + index;
            if (widgets.registry().definition(id).isPresent() || editorSession.editing().isCreatedWidget(id)) {
                continue;
            }
            HudLayoutOffsets candidate = editorSession.editing().copy();
            int delta = ((index - 1) % 7) * 12;
            candidate.addCreatedWidget(id, EditorWidgetCreation.newWidget(type, id, delta, delta));
            return applyCreatedWidgets(candidate, id) ? id : null;
        }
        editorSession.error("Too many editor-created widgets");
        return null;
    }

    public boolean editorDeleteCreatedWidget(String id) {
        if (editorSession.editing() == null || !editorSession.editing().isCreatedWidget(id)) {
            return false;
        }
        HudLayoutOffsets candidate = editorSession.editing().copy();
        candidate.removeCreatedWidget(id);
        return applyCreatedWidgets(candidate, null);
    }

    private boolean applyCreatedWidgets(HudLayoutOffsets candidate, String expectedId) {
        HudLayoutOffsets previous = editorSession.editing();
        editorSession.setEditing(candidate);
        buildWidgets(true);
        try {
            if (expectedId != null && widgets.registry().widget(expectedId).isEmpty()) {
                throw new IllegalArgumentException("Created widget could not be rendered");
            }
            if (layoutError != null) {
                throw new IllegalArgumentException(layoutError);
            }
            editorSession.error("");
            return true;
        } catch (RuntimeException exception) {
            editorSession.error(exception.getMessage());
            editorSession.setEditing(previous);
            buildWidgets(true);
            return false;
        }
    }

    public String editorNamespace() {
        return documentId == null ? document.namespace : documentId.getNamespace();
    }

    ResourceLocation editorResourceId() {
        return documentId;
    }

    public String screenSaveError() {
        return editorSession.error();
    }

    String editorLayoutFailure() {
        return lastLayoutFailure == null || lastLayoutFailure.isBlank() ? "Invalid layout value or constraints" : lastLayoutFailure;
    }

    public boolean saveScreenEditing() {
        boolean wasEditing = editorSession.editing() != null;
        boolean saved = editorSession.save();
        if (saved && wasEditing) {
            endEditorStatePreview();
        }
        return saved;
    }

    public void cancelScreenEditing() {
        if (editorSession.editing() != null) {
            boolean definitionsChanged = editorSession.cancel();
            endEditorStatePreview();
            if (definitionsChanged) {
                buildWidgets(true);
            } else if (!applyScreenOffsets(editorSession.current())) {
                buildWidgets(false);
            }
        }
    }

    public boolean editorSetAnchorConstraints(String id, List<PositionElement.Constraint> anchors) {
        if (editorSession.editing() == null || widgets.registry().widget(id).isEmpty() || anchors.stream().anyMatch(anchor -> !EditorListPreview.referenceAllowed(id, anchor.relativeTo()))) {
            return false;
        }
        try {
            HudLayoutOffsets candidate = editorSession.editing().copy();
            HudLayoutOffsets.Offset offset = candidate.get(id);
            for (ScreenWidget placed : widgets.placed()) {
                if (placed.id().equals(id)) {
                    candidate.setAnchorConstraints(id, new PositionElement(anchors).translated(-offset.x(), -offset.y()).anchors, placed.position());
                    break;
                }
            }
            return useCandidate(candidate);
        } catch (RuntimeException exception) {
            lastLayoutFailure = exception.getMessage();
            return false;
        }
    }

    public boolean editorResetAnchorConstraints(String id) {
        if (editorSession.editing() == null || widgets.registry().widget(id).isEmpty()) {
            return false;
        }
        HudLayoutOffsets candidate = editorSession.editing().copy();
        candidate.clearAnchor(id);
        return useCandidate(candidate);
    }

    public List<PositionElement.Constraint> editorAnchorConstraints(String id) {
        for (ScreenWidget placed : widgets.placed()) {
            if (placed.id().equals(id)) {
                return placed.frame(currentScreenOffsets()).position().anchors;
            }
        }
        return List.of();
    }

    public String editorVisibilityReason(String id) {
        for (ScreenWidget placed : widgets.placed()) {
            if (placed.id().equals(id)) {
                return WidgetVisibility.reason(placed, currentScreenOffsets());
            }
        }
        return "Widget unavailable";
    }

    public List<EditorHandle> editorHandles() {
        List<EditorHandle> handles = new ArrayList<>();
        HudLayoutOffsets offsets = currentScreenOffsets();
        for (ScreenWidget placed : widgets.placed()) {
            AnchorLayout.Bounds bounds = layout.bounds().get(placed.id());
            if (bounds == null) {
                if (layoutError == null || editorSession.editing() == null) {
                    continue;
                }
                bounds = new AnchorLayout.Bounds(12, 48 + handles.size() * 26, Math.max(24, Math.min(placed.preferredWidth(), Math.max(24, width / 2 - 20))), Math.max(16, Math.min(placed.preferredHeight(), 24)));
            }
            HudLayoutOffsets.AnchorOverride override = offsets.anchor(placed.id());
            PositionElement p = placed.position();
            String parent = override == null ? p.relativeTo : override.relativeTo();
            ElementAnchor point = override == null ? p.point : override.point();
            ElementAnchor anchor = override == null ? p.anchor : override.anchor();
            WidgetTransforms.Transform transform = layout.transform(placed.id());
            handles.add(new EditorHandle(placed.id(), transform.physical(bounds), parent, point, anchor, offsets.get(placed.id()), placed.widget().visible, offsets.visibility(placed.id()), p.relativeTo, p.point, p.anchor));
        }
        return List.copyOf(handles);
    }

    public List<WidgetListPanel.Entry> editorWidgetEntries() {
        List<WidgetListPanel.Entry> entries = new ArrayList<>();
        for (ScreenWidget placed : widgets.placed()) {
            String type = widgets.registry().definition(placed.id())
                    .map(definition -> definition.type.toString()).orElse("");
            String displayName = null;
            if (editorIsPreviewWidget(placed.id()) && editorPreviewListId(placed.id()).equals(placed.containerParent()) && placed.context().itemContext() != null) {
                displayName = "Row " + (placed.context().itemContext().index() + 1) + " (preview)";
            }
            entries.add(new WidgetListPanel.Entry(placed.id(), placed.widget().visible, false, type, currentScreenOffsets().containerParent(placed.id(), placed.containerParent()), displayName));
        }
        return List.copyOf(entries);
    }

    public double editorDragScale(String id) {
        for (ScreenWidget placed : widgets.placed()) {
            if (placed.id().equals(id)) {
                String parent = layout.parent(id);
                return parent == null ? 1.0 : layout.transform(parent).scale();
            }
        }
        return 1.0;
    }

    public boolean editorOffset(String id, int x, int y) {
        if (editorSession.editing() == null || !layout.bounds().containsKey(id)) {
            return false;
        }
        HudLayoutOffsets candidate = editorSession.editing().copy();
        candidate.set(id, x, y);
        return useCandidate(candidate);
    }

    public boolean editorVisibility(String id, HudLayoutOffsets.Visibility visibility) {
        if (editorSession.editing() == null || !layout.bounds().containsKey(id)) {
            return false;
        }
        HudLayoutOffsets candidate = editorSession.editing().copy();
        candidate.setVisibility(id, visibility);
        return useCandidate(candidate);
    }

    public boolean editorAnchor(String id, String parent, ElementAnchor point, ElementAnchor anchor) {
        if (editorSession.editing() == null || widgets.registry().widget(id).isEmpty() || id.equals(parent)
                || !EditorListPreview.referenceAllowed(id, parent) || (!"screen".equals(parent) && widgets.registry().widget(parent).isEmpty())) {
            return false;
        }
        HudLayoutOffsets candidate = editorSession.editing().copy();
        ScreenWidget original = null;
        for (ScreenWidget placed : widgets.placed()) {
            if (placed.id().equals(id)) {
                original = placed;
                break;
            }
        }
        if (original == null) {
            return false;
        }
        PositionElement p = original.position();
        if (candidate.anchorConstraints(id) == null && p.relativeTo.equals(parent) && p.point == point && p.anchor == anchor) {
            candidate.clearAnchor(id);
        } else {
            candidate.setAnchor(id, new HudLayoutOffsets.AnchorOverride(parent, point, anchor));
        }
        return useCandidate(candidate);
    }

    public String editorStructuralParent(String id) {
        HudLayoutOffsets offsets = currentScreenOffsets();
        for (ScreenWidget placed : widgets.placed()) {
            if (placed.id().equals(id)) {
                String parent = offsets.containerParent(id, placed.containerParent());
                return parent == null ? "(none)" : parent;
            }
        }
        return "(none)";
    }

    boolean editorHitInsideClip(String id, double x, double y) {
        for (ScreenWidget placed : widgets.placed()) {
            if (placed.id().equals(id)) {
                return hitTesting.insideClip(placed, x, y);
            }
        }
        return false;
    }

    public boolean editorIsContainer(String id) {
        for (ScreenWidget placed : widgets.placed()) {
            if (placed.id().equals(id)) {
                return placed.widget() instanceof PanelWidget;
            }
        }
        return false;
    }

    public boolean editorMoveIntoContainer(String id, String containerId) {
        if (editorSession.editing() == null || id.equals(containerId) || !editorIsContainer(containerId) || !EditorListPreview.referenceAllowed(id, containerId)) {
            return false;
        }
        ScreenWidget widget = null;
        for (ScreenWidget placed : widgets.placed()) {
            if (placed.id().equals(id)) {
                widget = placed;
                break;
            }
        }
        if (widget == null) {
            return false;
        }
        HudLayoutOffsets candidate = editorSession.editing().copy();
        candidate.setContainerParent(id, containerId);
        boolean grid = false;
        for (ScreenWidget placed : widgets.placed()) {
            if (placed.id().equals(containerId)) {
                JsonObject settings = candidate.effectiveSettings(containerId, placed.style().resolvedSettings);
                grid = ContainerAutoLayout.parse(settings) instanceof GridLayout.Config;
                break;
            }
        }
        if (grid) {
            candidate.clearAnchor(id);
            candidate.set(id, 0, 0);
        } else {
            candidate.setAnchor(id, new HudLayoutOffsets.AnchorOverride(containerId, ElementAnchor.TOPLEFT, ElementAnchor.TOPLEFT));
            candidate.set(id, -widget.position().x, -widget.position().y);
            candidate.setSettingOverride(id, "layoutItem", "enabled", new JsonPrimitive(true));
        }
        return useCandidate(candidate);
    }

    public boolean editorMoveToRoot(String id) {
        if (editorSession.editing() == null || widgets.registry().widget(id).isEmpty()) {
            return false;
        }
        HudLayoutOffsets candidate = editorSession.editing().copy();
        candidate.setContainerParent(id, "screen");
        candidate.setAnchor(id, new HudLayoutOffsets.AnchorOverride("screen", ElementAnchor.TOPLEFT, ElementAnchor.TOPLEFT));
        candidate.set(id, 0, 0);
        candidate.clearSettingOverride(id, "layoutItem", "enabled");
        return useCandidate(candidate);
    }

    public JsonObject editorCurrentSettings(String id) {
        for (ScreenWidget placed : widgets.placed()) {
            if (placed.id().equals(id)) {
                return EditorCurrentJson.export(placed, widgets.placed(), widgets.registry(), currentScreenOffsets());
            }
        }
        return editorSourceSettings(id);
    }

    public JsonObject editorSourceSettings(String id) {
        return widgets.registry().definition(id).map(definition -> definition.settings.deepCopy()).orElse(null);
    }

    public List<LayoutInspectorControls.Control> editorLayoutControls(String id) {
        HudLayoutOffsets offsets = currentScreenOffsets();
        String parentId = layout.parent(id);
        boolean gridChild = false;
        for (ScreenWidget placed : widgets.placed()) {
            if (placed.id().equals(parentId)) {
                JsonObject settings = offsets.hasSettingOverrides(parentId)
                        ? offsets.effectiveSettings(parentId, placed.style().resolvedSettings)
                        : placed.style().resolvedSettings;
                gridChild = ContainerAutoLayout.parse(settings) instanceof GridLayout.Config;
                break;
            }
        }
        for (ScreenWidget placed : widgets.placed()) {
            if (placed.id().equals(id)) {
                return LayoutInspectorControls.describe(id, widgets.sourceSettings(id, placed.style().resolvedSettings), offsets, parentId != null, gridChild);
            }
        }
        return List.of();
    }

    public boolean editorAdjustLayout(String id, LayoutInspectorControls.Control control, int direction) {
        if (editorSession.editing() == null || !layout.bounds().containsKey(id)) {
            return false;
        }
        HudLayoutOffsets candidate = editorSession.editing().copy();
        JsonElement next = LayoutInspectorControls.stepped(control, direction);
        if (LayoutInspectorControls.sameValue(next.getAsString(), control.sourceValue())) {
            candidate.clearSettingOverride(id, control.section(), control.field());
        } else {
            candidate.setSettingOverride(id, control.section(), control.field(), next);
        }
        return useCandidate(candidate);
    }

    public boolean editorSetLayout(String id, LayoutInspectorControls.Control control, String value) {
        if (editorSession.editing() == null || !layout.bounds().containsKey(id)
                || !LayoutInspectorControls.choices(control).contains(value)) {
            return false;
        }
        HudLayoutOffsets candidate = editorSession.editing().copy();
        if (LayoutInspectorControls.sameValue(value, control.sourceValue())) {
            candidate.clearSettingOverride(id, control.section(), control.field());
        } else {
            candidate.setSettingOverride(id, control.section(), control.field(), new JsonPrimitive(value));
        }
        return useCandidate(candidate);
    }

    public boolean editorResetLayout(String id, LayoutInspectorControls.Control control) {
        if (editorSession.editing() == null || !layout.bounds().containsKey(id)) {
            return false;
        }
        HudLayoutOffsets candidate = editorSession.editing().copy();
        candidate.clearSettingOverride(id, control.section(), control.field());
        return useCandidate(candidate);
    }

    public List<AppearanceInspectorControls.Control> editorAppearanceControls(String id) {
        HudLayoutOffsets offsets = currentScreenOffsets();
        for (ScreenWidget placed : widgets.placed()) {
            if (placed.id().equals(id)) {
                UiDocument.WidgetDefinition definition = widgets.registry().definition(id).orElse(null);
                if (definition == null) {
                    return List.of();
                }
                JsonObject settings = widgets.sourceSettings(id, placed.style().resolvedSettings).deepCopy();
                return AppearanceInspectorControls.describe(id, definition.type, settings, offsets);
            }
        }
        return List.of();
    }

    public JsonArray editorAnimations(String id) {
        JsonArray edited = currentScreenOffsets().animationOverride(id);
        return edited == null ? editorDefaultAnimations(id) : edited;
    }

    public JsonArray editorDefaultAnimations(String id) {
        for (ScreenWidget placed : widgets.placed()) {
            if (placed.id().equals(id)) {
                JsonObject settings = widgets.sourceSettings(id, placed.style().resolvedSettings);
                return settings.has("animations") ? UiAnimationSpec.array(settings) : document.animations.deepCopy();
            }
        }
        return new JsonArray();
    }

    public boolean editorSetAnimations(String id, JsonArray tracks) {
        if (editorSession.editing() == null || widgets.registry().widget(id).isEmpty()) {
            return false;
        }
        HudLayoutOffsets previous = editorSession.editing();
        HudLayoutOffsets candidate = previous.copy();
        try {
            if (AnimationInspectorControls.sameTracks(tracks, editorDefaultAnimations(id))) {
                candidate.clearAnimationOverride(id);
            } else {
                candidate.setAnimationOverride(id, tracks);
            }
            JsonObject settings = new JsonObject();
            settings.add("animations", tracks);
            WidgetAnimation.parse(settings, null, widgets.placed().stream().filter(p -> p.id().equals(id)).findFirst().orElseThrow().context());
        } catch (RuntimeException exception) {
            editorSession.error(exception.getMessage());
            return false;
        }
        editorSession.setEditing(candidate);
        buildWidgets(false);
        if (layoutError != null || widgets.registry().widget(id).isEmpty()) {
            editorSession.setEditing(previous);
            buildWidgets(false);
            editorSession.error("Invalid animation settings");
            return false;
        }
        editorSession.error("");
        return true;
    }

    public boolean editorSetAppearance(String id, AppearanceInspectorControls.Control control, String value) {
        if (control.field().path().startsWith("animations.")) {
            try {
                return editorSetAnimations(id, AnimationInspectorControls.set(editorAnimations(id), control, value));
            } catch (RuntimeException exception) {
                editorSession.error(exception.getMessage());
                return false;
            }
        }
        if (editorSession.editing() == null || widgets.registry().widget(id).isEmpty()) {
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
        HudLayoutOffsets previous = editorSession.editing();
        HudLayoutOffsets candidate = previous.copy();
        if (AppearanceInspectorControls.matchesSource(control, parsed)) {
            candidate.clearSettingOverride(id, "appearance", control.field().path());
        } else {
            candidate.setSettingOverride(id, "appearance", control.field().path(), parsed);
        }
        editorSession.setEditing(candidate);
        buildWidgets(false);
        if (layoutError != null || widgets.registry().widget(id).isEmpty()) {
            editorSession.setEditing(previous);
            buildWidgets(false);
            editorSession.error("Invalid widget appearance value");
            return false;
        }
        editorSession.error("");
        return true;
    }

    public boolean editorResetAppearance(String id, AppearanceInspectorControls.Control control) {
        if (control.field().path().startsWith("animations.")) {
            try {
                return editorSetAnimations(id, AnimationInspectorControls.reset(editorAnimations(id), control, editorDefaultAnimations(id)));
            } catch (RuntimeException exception) {
                editorSession.error(exception.getMessage());
                return false;
            }
        }
        if (editorSession.editing() == null) {
            return false;
        }
        HudLayoutOffsets previous = editorSession.editing();
        HudLayoutOffsets candidate = previous.copy();
        candidate.clearSettingOverride(id, "appearance", control.field().path());
        editorSession.setEditing(candidate);
        buildWidgets(false);
        if (layoutError != null || widgets.registry().widget(id).isEmpty()) {
            editorSession.setEditing(previous);
            buildWidgets(false);
            editorSession.error("Invalid widget appearance reset");
            return false;
        }
        editorSession.error("");
        return true;
    }

    public boolean resetEditorProperty(String id, AnchorHudManager.EditableProperty property) {
        if (editorSession.editing() == null) {
            return false;
        }
        EditorHandle current = null;
        for (EditorHandle handle : editorHandles()) {
            if (handle.id().equals(id)) {
                current = handle;
                break;
            }
        }
        if (current == null) {
            return false;
        }
        return switch (property) {
            case OFFSET -> editorOffset(id, 0, 0);
            case VISIBILITY -> editorVisibility(id, HudLayoutOffsets.Visibility.DEFAULT);
            case PARENT -> editorRestoreParent(id, current);
            case POINT -> editorAnchor(id, current.relativeTo(), current.defaultPoint(), current.anchor());
            case ANCHOR -> editorAnchor(id, current.relativeTo(), current.point(), current.defaultAnchor());
        };
    }

    private boolean editorRestoreParent(String id, EditorHandle current) {
        if (editorSession.editing() == null) {
            return false;
        }
        HudLayoutOffsets candidate = editorSession.editing().copy();
        candidate.clearContainerParent(id);
        candidate.setAnchor(id, new HudLayoutOffsets.AnchorOverride(current.defaultParent(), current.point(), current.anchor()));
        candidate.set(id, 0, 0);
        candidate.clearSettingOverride(id, "layoutItem", "enabled");
        return useCandidate(candidate);
    }

    public boolean resetEditorWidget(String id) {
        if (editorSession.editing() == null) {
            return false;
        }
        HudLayoutOffsets candidate = editorSession.editing().copy();
        candidate.reset(id);
        return applyCreatedWidgets(candidate, id);
    }

    public boolean resetAllEditorWidgets() {
        if (editorSession.editing() == null) {
            return false;
        }
        HudLayoutOffsets candidate = editorSession.editing().copy();
        candidate.resetAll();
        return candidate.createdWidgets().equals(editorSession.editing().createdWidgets()) ? useCandidate(candidate) : applyCreatedWidgets(candidate, null);
    }

    private boolean useCandidate(HudLayoutOffsets candidate) {
        if (!applyScreenOffsets(candidate)) {
            return false;
        }
        editorSession.setEditing(candidate);
        if (layoutError != null) {
            buildWidgets(false);
        }
        return true;
    }

    private boolean applyScreenOffsets(HudLayoutOffsets offsets) {
        return applyScreenOffsets(offsets, null);
    }

    private boolean applyScreenOffsets(HudLayoutOffsets offsets, List<String> warnings) {
        if (widgets.placed().isEmpty()) {
            lastLayoutFailure = "No widgets available";
            return false;
        }
        try {
            layout.apply(minecraft, width, height, widgets.placed(), offsets, warnings);
            lastLayoutFailure = null;
            return true;
        } catch (IllegalArgumentException exception) {
            lastLayoutFailure = exception.getMessage();
            AnchorUI.LOGGER.warn("Invalid Anchor UI layout for {}: {}", documentId, lastLayoutFailure);
            return false;
        }
    }

    private void updateScrolledTransforms() {
        layout.refresh(minecraft, widgets.placed());
    }

    public boolean mouseClickedScrollBar(double mouseX, double mouseY, int button) {
        return layout.scroll().mouseClicked(widgets.placed(), entry -> entry.widget().visible && visibility.enabled(entry.id()), mouseX, mouseY, button);
    }

    public boolean mouseDraggedScrollBar(double mouseX, double mouseY, int button, double dragX, double dragY) {
        return layout.scroll().mouseDragged(mouseX, mouseY, button, dragX, dragY, this::scrollChanged);
    }

    public boolean mouseReleasedScrollBar(double mouseX, double mouseY, int button) {
        return layout.scroll().mouseReleased(mouseX, mouseY, button);
    }

    public boolean scrollContentsAt(double mouseX, double mouseY, double scrollX, double scrollY) {
        return layout.scroll().scroll(widgets.placed(), entry -> entry.widget().visible && visibility.enabled(entry.id()), mouseX, mouseY, scrollX, scrollY, this::scrollChanged);
    }

    private void scrollChanged(String id, ContainerScroll.Offset next) {
        updateScrolledTransforms();
        fireScrollChanged(id, next);
    }

    private void fireScrollChanged(String id, ContainerScroll.Offset next) {
        if (minecraft.screen != this) {
            return;
        }
        UiEventBindings events = widgets.events(id);
        if (events == null || !events.has("onChange")) {
            return;
        }
        JsonObject value = new JsonObject();
        value.addProperty("x", next.x());
        value.addProperty("y", next.y());
        events.fire("onChange", id, value, itemPayload(id));
    }

    @Override
    protected void init() {
        buildWidgets(false);
    }

    private void buildWidgets(boolean incremental) {
        rememberFocusedWidget();
        ScreenWidgetManager.BuildResult result = widgets.build(incremental, this::clearWidgets, this::resetForBuild, this::currentScreenOffsets, minecraft, this, document);
        if (result.error() != null) {
            layoutError = result.error();
            return;
        }
        screenEventBindings = result.screenEvents();
        List<String> warnings = result.warnings();
        animations.rebuild(widgets.placed(), document, warnings);
        if (!applyScreenOffsets(currentScreenOffsets(), warnings)) {
            if (currentScreenOffsets().sameAs(new HudLayoutOffsets()) || !applyScreenOffsets(new HudLayoutOffsets(), warnings)) {
                layoutError = lastLayoutFailure;
                AnchorUI.LOGGER.error("Anchor UI screen layout rejected ({}x{}): {}", width, height, layoutError);
            } else {
                AnchorUI.LOGGER.warn("Ignoring invalid saved screen layout for {}", documentId);
            }
        }
        layoutWarnings = List.copyOf(warnings);
        for (String warning : warnings) {
            AnchorUI.LOGGER.warn("Anchor UI layout: {}", warning);
        }
        if (layoutError != null) {
            return;
        }
        for (ScreenWidget placed : widgets.placed()) {
            addWidget(placed.widget());
        }
        updateConditionStates();
        restoreFocusedWidget();
        if (!lifecycleActive && minecraft.screen == this) {
            lifecycleActive = true;
            screenEventBindings.fire("onOpen", screenEventTarget(), JsonNull.INSTANCE);
        }
    }

    private void resetForBuild() {
        editorSession.load();
        layout.clear();
        visibility.clear();
        input.reset();
        layoutError = null;
        layoutWarnings = List.of();
    }

    boolean isCurrentScreen() {
        return minecraft.screen == this;
    }

    boolean isClosingWithAnimation() {
        return closingWithAnimation;
    }

    private String screenEventTarget() {
        return documentId == null ? document.namespace + ":screen" : documentId.toString();
    }

    void updateConditionStates() {
        if (layoutError != null) {
            return;
        }
        visibility.apply(layout.visibilityOrder(), currentScreenOffsets());
        relayoutCollapsedChildrenIfNeeded();
    }

    private void relayoutCollapsedChildrenIfNeeded() {
        if (layout.needsVisibilityRelayout(widgets.placed())) {
            applyScreenOffsets(currentScreenOffsets());
        }
    }

    private JsonElement itemPayload(String id) {
        return widgets.itemPayload(id);
    }

    @Override
    public void setFocused(GuiEventListener focused) {
        super.setFocused(focused);
        for (ScreenWidget placed : widgets.placed()) {
            if (placed.widget() == focused) {
                focusedWidgetId = placed.id();
                return;
            }
        }
    }

    private void rememberFocusedWidget() {
        if (getFocused() == null) {
            return;
        }
        for (ScreenWidget placed : widgets.placed()) {
            if (placed.widget() == getFocused()) {
                focusedWidgetId = placed.id();
                return;
            }
        }
    }

    private void restoreFocusedWidget() {
        if (focusedWidgetId == null) {
            return;
        }
        for (ScreenWidget placed : widgets.placed()) {
            if (!placed.id().equals(focusedWidgetId)) {
                continue;
            }
            if (placed.widget().visible && placed.widget().active) {
                setFocused(placed.widget());
                return;
            }
            break;
        }
        focusedWidgetId = null;
        setFocused(null);
    }

    private void refreshTemplateLists() {
        if (minecraft.screen != this && !(minecraft.screen instanceof AnchorScreenEditorScreen editor && editor.edits(this))) {
            return;
        }
        if (widgets.templatesChanged()) {
            Map<String, ContainerScroll.Offset> previousScroll = layout.scroll().snapshot();
            buildWidgets(true);
            layout.scroll().restore(previousScroll);
            updateScrolledTransforms();
        }
    }

    private void refreshResourceDocument() {
        if (documentId == null || resourceRevision == UiResourceManager.INSTANCE.getRevision()) {
            return;
        }
        resourceRevision = UiResourceManager.INSTANCE.getRevision();
        UiDocument updated = UiResourceManager.INSTANCE.getScreen(documentId);
        if (updated == null) {
            AnchorUI.LOGGER.warn("Screen '{}' is missing or invalid after resource reload; keeping previous UI", documentId);
            return;
        }
        UiDocument previousDocument = document;
        UiLocalState previousState = uiState;
        try {
            uiState = UiLocalState.rebased(updated.initialState, previousState);
            document = updated;
            buildWidgets(false);
            if (layoutError != null) {
                String problem = layoutError;
                document = previousDocument;
                uiState = previousState;
                buildWidgets(false);
                AnchorUI.LOGGER.warn("Failed to apply reloaded screen '{}': {}; restored previous UI", documentId, problem);
            }
        } catch (RuntimeException exception) {
            document = previousDocument;
            uiState = previousState;
            buildWidgets(false);
            AnchorUI.LOGGER.warn("Failed to apply reloaded screen '{}'; restored previous UI", documentId, exception);
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        refreshResourceDocument();
        refreshTemplateLists();
        if (!closingWithAnimation) {
            updateConditionStates();
        }
        long animationNow = System.nanoTime();
        if (closingWithAnimation && animationNow >= animationCloseDeadline) {
            minecraft.setScreen(previous);
            return;
        }
        if (!closingWithAnimation) {
            animations.update(animationNow);
            input.updateHover(mouseX, mouseY);
        }
        if (minecraft.screen != this) {
            return;
        }

        super.render(graphics, mouseX, mouseY, partialTick);
        renderInterfaceWidgets(graphics, mouseX, mouseY, partialTick);
    }

    void renderEditorPreview(GuiGraphics graphics, float partialTick) {
        if (!(minecraft.screen instanceof AnchorScreenEditorScreen editor) || !editor.edits(this)) {
            return;
        }
        editorRefreshPreview();
        renderInterfaceWidgets(graphics, -1, -1, partialTick);
    }

    private void renderInterfaceWidgets(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        if (layoutError == null) {
            renderer.render(graphics, mouseX, mouseY, partialTick, closingWithAnimation, minecraft);
        }
    }

    void queueRichTextTooltip(Style hoveredStyle) {
        renderer.queueRichTextTooltip(hoveredStyle);
    }

    void closeOtherWidgetPopups(AbstractWidget owner) {
        renderer.closeOtherWidgetPopups(owner);
    }

    void dispatchWidgetClick(AbstractWidget widget) {
        input.dispatchWidgetClick(widget);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        return input.mouseClicked(mouseX, mouseY, button, () -> super.mouseClicked(mouseX, mouseY, button));
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        return input.mouseDragged(mouseX, mouseY, button, dragX, dragY, () -> super.mouseDragged(mouseX, mouseY, button, dragX, dragY));
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        return input.mouseReleased(mouseX, mouseY, button, () -> super.mouseReleased(mouseX, mouseY, button));
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        return input.mouseScrolled(mouseX, mouseY, scrollX, scrollY, () -> super.mouseScrolled(mouseX, mouseY, scrollX, scrollY));
    }

    protected final WidgetInstanceRegistry getWidgetRegistry() {
        return widgets.registry();
    }

    protected final Map<String, AnchorLayout.Bounds> getLayoutBounds() {
        return layout.bounds();
    }

    protected final String getLayoutError() {
        return layoutError;
    }

    protected final List<String> getLayoutWarnings() {
        return layoutWarnings;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void removed() {
        rememberFocusedWidget();
        if (!transitioningToEditor && lifecycleActive) {
            lifecycleActive = false;
            if (screenEventBindings != null) {
                screenEventBindings.fire("onClose", screenEventTarget(), JsonNull.INSTANCE);
            }
        }
        transitioningToEditor = false;
        input.reset();
        layout.scroll().cancelDrag();
        super.removed();
    }

    @Override
    public void onClose() {
        if (closingWithAnimation) {
            return;
        }
        long now = System.nanoTime();
        long duration = 0L;
        for (ScreenWidget placed : widgets.placed()) {
            if (!placed.widget().visible) {
                continue;
            }
            WidgetAnimation animation = animations.animation(placed.id());
            if (animation != null) {
                duration = Math.max(duration, animation.closeDurationMillis());
            }
        }
        if (duration == 0L) {
            minecraft.setScreen(previous);
            return;
        }
        closingWithAnimation = true;
        animationCloseDeadline = now + duration * 1000000L;
        for (ScreenWidget placed : widgets.placed()) {
            WidgetAnimation animation = animations.animation(placed.id());
            if (animation != null && placed.widget().visible) {
                animation.beginClose(now);
            }
        }
        input.resetHover();
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (closingWithAnimation) {
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_TAB) {
            updateConditionStates();
            return input.focusNextInteractiveWidget(keyCode, scanCode, modifiers);
        }
        if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
            for (int index = widgets.placed().size() - 1; index >= 0; index--) {
                if (widgets.placed().get(index).widget() instanceof UiPopupWidget popup && popup.isPopupOpen()) {
                    popup.closePopup();
                    return true;
                }
            }
        }
        if (KeyRegistry.EDIT_HUD.isActiveAndMatches(InputConstants.getKey(keyCode, scanCode))) {
            transitioningToEditor = true;
            minecraft.setScreen(new AnchorScreenEditorScreen(this));
            return true;
        }
        if (minecraft.options.keyInventory.isActiveAndMatches(InputConstants.getKey(keyCode, scanCode))) {
            onClose();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }
}
