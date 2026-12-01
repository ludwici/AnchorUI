package com.ludwici.anchorui.client.gui;

import com.ludwici.anchorui.api.layout.AnchorLayout;
import com.ludwici.anchorui.api.layout.ContainerLayout;
import com.ludwici.anchorui.api.layout.WidgetContainers;
import com.ludwici.anchorui.api.layout.WidgetTransforms;
import com.ludwici.anchorui.client.layout.WidgetLayoutRuntime;
import com.ludwici.anchorui.client.layout.WidgetScrollController;
import com.ludwici.anchorui.api.style.PaddingElement;
import com.ludwici.anchorui.client.hud.HudLayoutOffsets;
import java.util.List;
import java.util.Map;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.client.Minecraft;

final class ScreenLayout {
    private List<ScreenWidget> visibilityOrder = List.of();
    private final ContainerLayout.Cache containerLayoutCache = new ContainerLayout.Cache();
    private Map<String, AnchorLayout.Bounds> layoutBounds = Map.of();
    private Set<String> collapsingLayoutParents = Set.of();
    private Set<String> collapsedLayoutHidden = Set.of();
    private Map<String, AnchorLayout.Bounds> clipBounds = Map.of();
    private Map<String, WidgetTransforms.Transform> transforms = Map.of();
    private final WidgetScrollController scrollController = new WidgetScrollController();
    private Map<String, String> containerParents = Map.of();
    private Map<String, PaddingElement> containerPaddings = Map.of();
    private Map<String, WidgetTransforms.Group> containerGroups = Map.of();
    private Set<String> clippingContainers = Set.of();

    void apply(Minecraft minecraft, int width, int height, List<ScreenWidget> placedWidgets, HudLayoutOffsets offsets, List<String> warnings) {
        WidgetLayoutRuntime.Prepared prepared = WidgetLayoutRuntime.prepare(placedWidgets, offsets, List.of());
        Map<String, AnchorLayout.Bounds> bounds = prepared.resolve(width, height, containerLayoutCache, warnings).bounds();
        scrollController.setLimits(prepared.scrollLimits(bounds));
        WidgetLayoutRuntime.applyBounds(placedWidgets, bounds);
        layoutBounds = bounds;
        visibilityOrder = WidgetContainers.parentFirst(placedWidgets, ScreenWidget::id, prepared.parents());
        containerParents = prepared.parents();
        containerPaddings = prepared.paddings();
        containerGroups = prepared.groups();
        clippingContainers = prepared.clipping();
        collapsingLayoutParents = prepared.collapsingParents();
        collapsedLayoutHidden = prepared.collapsedChildren();
        refresh(minecraft, placedWidgets);
    }

    void refresh(Minecraft minecraft, List<ScreenWidget> placedWidgets) {
        WidgetScrollController.Geometry geometry = scrollController.refresh(minecraft, placedWidgets, layoutBounds, containerParents, containerGroups, clippingContainers, containerPaddings);
        transforms = geometry.transforms();
        clipBounds = geometry.clips();
    }

    void clear() {
        visibilityOrder = List.of();
        layoutBounds = Map.of();
        clipBounds = Map.of();
        transforms = Map.of();
        collapsingLayoutParents = Set.of();
        collapsedLayoutHidden = Set.of();
        scrollController.clear();
    }

    List<ScreenWidget> visibilityOrder() {
        return visibilityOrder;
    }

    Map<String, AnchorLayout.Bounds> bounds() {
        return layoutBounds;
    }

    String parent(String id) {
        return containerParents.get(id);
    }

    AnchorLayout.Bounds clip(String id) {
        return clipBounds.get(id);
    }

    WidgetTransforms.Transform transform(String id) {
        return transforms.getOrDefault(id, WidgetTransforms.IDENTITY);
    }

    WidgetScrollController scroll() {
        return scrollController;
    }

    boolean needsVisibilityRelayout(List<ScreenWidget> placedWidgets) {
        if (collapsingLayoutParents.isEmpty()) {
            return false;
        }
        Set<String> hidden = new HashSet<>();
        for (ScreenWidget placed : placedWidgets) {
            if (!placed.widget().visible) {
                hidden.add(placed.id());
            }
        }
        return !WidgetLayoutRuntime.collapsedChildren(hidden, containerParents, collapsingLayoutParents).equals(collapsedLayoutHidden);
    }
}
