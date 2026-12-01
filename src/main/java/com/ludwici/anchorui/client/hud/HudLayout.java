package com.ludwici.anchorui.client.hud;

import com.ludwici.anchorui.api.layout.AnchorLayout;
import com.ludwici.anchorui.api.layout.ContainerLayout;
import com.ludwici.anchorui.api.layout.WidgetContainers;
import com.ludwici.anchorui.api.layout.WidgetTransforms;
import com.ludwici.anchorui.client.layout.WidgetLayoutRuntime;
import com.ludwici.anchorui.client.layout.WidgetScrollController;
import com.ludwici.anchorui.api.style.PaddingElement;
import net.minecraft.client.Minecraft;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

final class HudLayout {
    private List<HudWidget> visibilityOrder = List.of();
    private Map<String, AnchorLayout.Bounds> layoutBounds = Map.of();
    private Set<String> collapsingLayoutParents = Set.of();
    private Set<String> collapsedLayoutHidden = Set.of();
    private Map<String, VanillaHudGeometry.Reference> vanillaReferences = Map.of();
    private List<VanillaHudGeometry.Reference> vanillaHandles = List.of();
    private VanillaHudAnchors.Snapshot vanillaSnapshot;
    private final Map<String, Boolean> visibilityScratch = new HashMap<>();
    private final Map<String, Boolean> enabledScratch = new HashMap<>();
    private Map<String, AnchorLayout.Bounds> clipBounds = Map.of();
    private Map<String, WidgetTransforms.Transform> transforms = Map.of();
    private final WidgetScrollController scrollController = new WidgetScrollController();
    private Map<String, String> containerParents = Map.of();
    private Map<String, PaddingElement> containerPaddings = Map.of();
    private Map<String, WidgetTransforms.Group> containerGroups = Map.of();
    private Set<String> clippingContainers = Set.of();

    boolean updateVanilla(Minecraft minecraft, int width, int height, boolean sizeChanged) {
        VanillaHudAnchors.Snapshot snapshot = VanillaHudAnchors.snapshot(minecraft);
        boolean geometryChanged = vanillaSnapshot == null
                || snapshot.heartRows() != vanillaSnapshot.heartRows()
                || snapshot.effectRows() != vanillaSnapshot.effectRows();
        if (vanillaSnapshot == null || !snapshot.equals(vanillaSnapshot)
                || sizeChanged) {
            vanillaReferences = VanillaHudAnchors.measure(snapshot, width, height);
            List<VanillaHudGeometry.Reference> references = new ArrayList<>(VanillaHudGeometry.IDS.size());
            for (String id : VanillaHudGeometry.IDS) {
                references.add(vanillaReferences.get(id));
            }
            vanillaHandles = List.copyOf(references);
            vanillaSnapshot = snapshot;
        }
        return geometryChanged;
    }

    private WidgetLayoutRuntime.Prepared prepareLayout(List<HudWidget> widgets, HudLayoutOffsets offsets) {
        return WidgetLayoutRuntime.prepare(widgets, offsets, VanillaHudGeometry.frames(vanillaReferences));
    }

    ContainerLayout.Result resolve(List<HudWidget> widgets, HudLayoutOffsets offsets, int width, int height, List<String> warnings) {
        WidgetLayoutRuntime.Prepared prepared = prepareLayout(widgets, offsets);
        collapsingLayoutParents = prepared.collapsingParents();
        collapsedLayoutHidden = prepared.collapsedChildren();
        return prepared.resolve(width, height, null, warnings);
    }

    void apply(List<HudWidget> widgets, HudLayoutOffsets offsets, int width, int height, List<String> warnings) {
        WidgetLayoutRuntime.Prepared prepared = prepareLayout(widgets, offsets);
        Map<String, AnchorLayout.Bounds> bounds = prepared.resolve(width, height, null, warnings).bounds();
        collapsingLayoutParents = prepared.collapsingParents();
        collapsedLayoutHidden = prepared.collapsedChildren();
        WidgetLayoutRuntime.applyBounds(widgets, bounds);
        layoutBounds = bounds;
        scrollController.setLimits(prepared.scrollLimits(bounds));
        containerParents = prepared.parents();
        containerPaddings = prepared.paddings();
        visibilityOrder = WidgetContainers.parentFirst(widgets, HudWidget::id, prepared.parents());
        containerGroups = prepared.groups();
        clippingContainers = prepared.clipping();
        refresh(widgets);
        applyVisibility(widgets, offsets);
    }

    void applyVisibility(List<HudWidget> widgets, HudLayoutOffsets offsets) {
        visibilityScratch.clear();
        enabledScratch.clear();
        for (HudWidget placed : visibilityOrder.isEmpty() ? widgets : visibilityOrder) {
            String parent = offsets.containerParent(placed.id(), placed.containerParent());
            boolean parentVisible = parent == null || visibilityScratch.getOrDefault(parent, false);
            boolean parentEnabled = parent == null || enabledScratch.getOrDefault(parent, false);
            boolean visible = parentVisible && placed.baseVisible() && !offsets.isHidden(placed.id())
                    && placed.visibleWhen().get(placed.context());
            boolean allowed = visible && parentEnabled && placed.enabledWhen().get(placed.context());
            placed.widget().visible = visible;
            placed.widget().active = allowed && placed.baseActive();
            visibilityScratch.put(placed.id(), visible);
            enabledScratch.put(placed.id(), allowed);
        }
    }

    private Set<String> currentLayoutHidden(List<HudWidget> widgets, HudLayoutOffsets offsets) {
        Set<String> hidden = new HashSet<>();
        Map<String, String> parents = new LinkedHashMap<>();
        for (HudWidget placed : widgets) {
            String structuralParent = offsets.containerParent(placed.id(), placed.containerParent());
            if (structuralParent != null) {
                parents.put(placed.id(), structuralParent);
            }
            if (!placed.widget().visible) {
                hidden.add(placed.id());
            }
        }
        return WidgetLayoutRuntime.collapsedChildren(hidden, parents, collapsingLayoutParents);
    }

    boolean needsVisibilityRelayout(List<HudWidget> widgets, HudLayoutOffsets offsets) {
        return !collapsingLayoutParents.isEmpty() && !currentLayoutHidden(widgets, offsets).equals(collapsedLayoutHidden);
    }

    void refresh(List<HudWidget> widgets) {
        WidgetScrollController.Geometry geometry = scrollController.refresh(Minecraft.getInstance(), widgets, layoutBounds, containerParents, containerGroups, clippingContainers, containerPaddings);
        transforms = geometry.transforms();
        clipBounds = geometry.clips();
    }

    void clearPlaced() {
        layoutBounds = Map.of();
        collapsingLayoutParents = Set.of();
        collapsedLayoutHidden = Set.of();
        clipBounds = Map.of();
        transforms = Map.of();
        scrollController.clear();
        visibilityOrder = List.of();
    }

    void clear() {
        clearPlaced();
        containerParents = Map.of();
        containerPaddings = Map.of();
        containerGroups = Map.of();
        clippingContainers = Set.of();
        vanillaReferences = Map.of();
        vanillaHandles = List.of();
        vanillaSnapshot = null;
        visibilityScratch.clear();
        enabledScratch.clear();
    }

    List<VanillaHudGeometry.Reference> vanillaHandles() {
        return vanillaHandles;
    }

    Map<String, AnchorLayout.Bounds> bounds() {
        return layoutBounds;
    }

    AnchorLayout.Bounds clip(String id) {
        return clipBounds.get(id);
    }

    String parent(String id) {
        return containerParents.get(id);
    }

    WidgetTransforms.Transform transform(String id) {
        return transforms.getOrDefault(id, WidgetTransforms.IDENTITY);
    }

    WidgetScrollController scroll() {
        return scrollController;
    }
}
