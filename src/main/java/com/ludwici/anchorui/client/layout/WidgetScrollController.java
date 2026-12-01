package com.ludwici.anchorui.client.layout;

import com.ludwici.anchorui.api.layout.AnchorLayout;
import com.ludwici.anchorui.api.layout.ContainerScroll;
import com.ludwici.anchorui.api.layout.WidgetContainers;
import com.ludwici.anchorui.api.layout.WidgetTransforms;
import com.ludwici.anchorui.api.style.PaddingElement;
import com.ludwici.anchorui.client.gui.NativeContainerScrollPanel;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Predicate;

public final class WidgetScrollController {
    public record Geometry(Map<String, WidgetTransforms.Transform> transforms, Map<String, AnchorLayout.Bounds> clips) {
    }

    private final Map<String, ContainerScroll.Offset> offsets = new HashMap<>();
    private final Map<String, NativeContainerScrollPanel> panels = new LinkedHashMap<>();
    private NativeContainerScrollPanel draggedPanel;
    private Map<String, AnchorLayout.Bounds> bounds = Map.of();
    private Map<String, PaddingElement> paddings = Map.of();
    private Map<String, ContainerScroll.Limits> limits = Map.of();
    private Geometry geometry = new Geometry(Map.of(), Map.of());

    public void setLimits(Map<String, ContainerScroll.Limits> limits) {
        this.limits = Map.copyOf(limits);
        offsets.keySet().retainAll(limits.keySet());
        for (var entry : limits.entrySet()) {
            offsets.put(entry.getKey(), entry.getValue().clamp(offsets.getOrDefault(entry.getKey(), ContainerScroll.Offset.ZERO)));
        }
    }

    public Map<String, ContainerScroll.Offset> snapshot() {
        return Map.copyOf(offsets);
    }

    public void restore(Map<String, ContainerScroll.Offset> previous) {
        for (var entry : previous.entrySet()) {
            ContainerScroll.Limits limit = limits.get(entry.getKey());
            if (limit != null) {
                offsets.put(entry.getKey(), limit.clamp(entry.getValue()));
            }
        }
    }

    public void clear() {
        offsets.clear();
        panels.clear();
        draggedPanel = null;
        bounds = Map.of();
        paddings = Map.of();
        limits = Map.of();
        geometry = new Geometry(Map.of(), Map.of());
    }

    public void cancelDrag() {
        draggedPanel = null;
    }

    public Geometry refresh(Minecraft minecraft, List<? extends WidgetLayoutRuntime.Entry> entries, Map<String, AnchorLayout.Bounds> bounds, Map<String, String> parents, Map<String, WidgetTransforms.Group> groups, Set<String> clipping, Map<String, PaddingElement> paddings) {
        this.bounds = bounds;
        this.paddings = paddings;
        Map<String, WidgetTransforms.Transform> transforms = WidgetTransforms.resolve(bounds, parents, groups, offsets);
        geometry = new Geometry(transforms, WidgetContainers.clips(bounds, parents, clipping, paddings, transforms));
        Map<String, NativeContainerScrollPanel> next = new LinkedHashMap<>();
        for (var entry : entries) {
            if (!entry.scroll().vertical()) {
                continue;
            }
            String id = entry.id();
            ContainerScroll.Limits limit = limits.get(id);
            AnchorLayout.Bounds content = WidgetContainers.contentBounds(bounds.get(id), paddings.get(id));
            if (limit == null || limit.y() == 0 || content == null) {
                continue;
            }
            WidgetTransforms.Transform transform = transforms.getOrDefault(id, WidgetTransforms.IDENTITY);
            AnchorLayout.Bounds viewport = transform.physical(content);
            if (viewport.width() <= 6 || viewport.height() < 34) {
                continue;
            }
            NativeContainerScrollPanel panel = panels.get(id);
            if (panel == null || !panel.matches(viewport, limit.y(), entry.scroll().step(), transform.scale())) {
                panel = new NativeContainerScrollPanel(minecraft, viewport, limit.y(), entry.scroll().step(), transform.scale(), offsets.getOrDefault(id, ContainerScroll.Offset.ZERO).y());
            } else if (panel.logicalOffset() != offsets.getOrDefault(id, ContainerScroll.Offset.ZERO).y()) {
                panel.setLogicalOffset(offsets.getOrDefault(id, ContainerScroll.Offset.ZERO).y());
            }
            next.put(id, panel);
        }
        panels.clear();
        panels.putAll(next);
        return geometry;
    }

    private boolean insideClip(String id, double x, double y) {
        AnchorLayout.Bounds clip = geometry.clips().get(id);
        return clip == null || WidgetContainers.contains(clip, x, y);
    }

    public <T extends WidgetLayoutRuntime.Entry> boolean mouseClicked(List<T> entries, Predicate<T> eligible, double x, double y, int button) {
        for (int index = entries.size() - 1; index >= 0; index--) {
            T entry = entries.get(index);
            NativeContainerScrollPanel panel = panels.get(entry.id());
            if (panel != null && eligible.test(entry) && insideClip(entry.id(), x, y) && panel.mouseClicked(x, y, button)) {
                draggedPanel = panel;
                return true;
            }
        }
        return false;
    }

    public boolean mouseDragged(double x, double y, int button, double dragX, double dragY, BiConsumer<String, ContainerScroll.Offset> changed) {
        NativeContainerScrollPanel panel = draggedPanel;
        if (panel == null || !panel.mouseDragged(x, y, button, dragX, dragY)) {
            return false;
        }
        for (var entry : panels.entrySet()) {
            if (entry.getValue() == panel) {
                String id = entry.getKey();
                ContainerScroll.Offset old = offsets.getOrDefault(id, ContainerScroll.Offset.ZERO);
                apply(id, old, new ContainerScroll.Offset(old.x(), panel.logicalOffset()), changed);
                break;
            }
        }
        return true;
    }

    public boolean mouseReleased(double x, double y, int button) {
        if (draggedPanel == null) {
            return false;
        }
        NativeContainerScrollPanel panel = draggedPanel;
        draggedPanel = null;
        return panel.mouseReleased(x, y, button);
    }

    public static ContainerScroll.Offset wheelOffset(ContainerScroll.Offset old, ContainerScroll.Limits limit, ContainerScroll.Config config, double scrollX, double scrollY, Integer nativeY) {
        int nextX = old.x();
        if (limit.x() > 0 && config.horizontal()) {
            double horizontalWheel = scrollX != 0 ? scrollX : !config.vertical() ? scrollY : 0;
            nextX = Math.max(0, Math.min(limit.x(), old.x() - (int) Math.round(horizontalWheel * config.step())));
        }
        int nextY = nativeY != null ? nativeY : config.vertical() ? ContainerScroll.move(old, limit, config, 0, scrollY).y() : old.y();
        return new ContainerScroll.Offset(nextX, nextY);
    }

    public <T extends WidgetLayoutRuntime.Entry> boolean scroll(List<T> entries, Predicate<T> eligible, double x, double y, double scrollX, double scrollY, BiConsumer<String, ContainerScroll.Offset> changed) {
        for (int index = entries.size() - 1; index >= 0; index--) {
            T entry = entries.get(index);
            String id = entry.id();
            ContainerScroll.Config config = entry.scroll();
            if (!eligible.test(entry) || !config.enabled() || !insideClip(id, x, y)) {
                continue;
            }
            AnchorLayout.Bounds content = WidgetContainers.contentBounds(bounds.get(id), paddings.get(id));
            ContainerScroll.Limits limit = limits.get(id);
            if (content == null || limit == null || !WidgetContainers.contains(geometry.transforms().getOrDefault(id, WidgetTransforms.IDENTITY).physical(content), x, y)) {
                continue;
            }
            ContainerScroll.Offset old = offsets.getOrDefault(id, ContainerScroll.Offset.ZERO);
            NativeContainerScrollPanel panel = panels.get(id);
            Integer nativeY = null;
            if (panel != null) {
                if (scrollY != 0) {
                    panel.mouseScrolled(x, y, 0, scrollY);
                }
                nativeY = panel.logicalOffset();
            }
            if (apply(id, old, wheelOffset(old, limit, config, scrollX, scrollY, nativeY), changed)) {
                return true;
            }
        }
        return false;
    }

    private boolean apply(String id, ContainerScroll.Offset old, ContainerScroll.Offset next, BiConsumer<String, ContainerScroll.Offset> changed) {
        if (next.equals(old)) {
            return false;
        }
        offsets.put(id, next);
        changed.accept(id, next);
        return true;
    }

    public <T extends WidgetLayoutRuntime.Entry> void render(List<T> entries, Predicate<T> eligible, GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        for (T entry : entries) {
            NativeContainerScrollPanel panel = panels.get(entry.id());
            if (panel != null && eligible.test(entry)) {
                panel.render(graphics, mouseX, mouseY, partialTick);
            }
        }
    }
}
