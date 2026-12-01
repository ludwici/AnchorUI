package com.ludwici.anchorui.client.layout;

import com.google.gson.JsonObject;
import com.ludwici.anchorui.api.layout.AnchorLayout;
import com.ludwici.anchorui.api.layout.ContainerAutoLayout;
import com.ludwici.anchorui.api.layout.ContainerLayout;
import com.ludwici.anchorui.api.layout.ContainerScroll;
import com.ludwici.anchorui.api.layout.StackLayout;
import com.ludwici.anchorui.api.layout.WidgetContainers;
import com.ludwici.anchorui.api.layout.WidgetTransforms;
import com.ludwici.anchorui.api.style.PaddingElement;
import com.ludwici.anchorui.api.style.UiStyle;
import com.ludwici.anchorui.client.gui.PanelWidget;
import com.ludwici.anchorui.client.hud.HudLayoutOffsets;
import net.minecraft.client.gui.components.AbstractWidget;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;

public final class WidgetLayoutRuntime {
    public interface Entry {
        String id();

        AbstractWidget widget();

        UiStyle.Element style();

        String containerParent();

        boolean clipChildren();

        WidgetTransforms.Group group();

        ContainerLayout.AutoSize autoSize();

        ContainerScroll.Config scroll();

        AnchorLayout.Frame frame(HudLayoutOffsets offsets);
    }

    public record Prepared(List<AnchorLayout.Frame> frames, Map<String, PaddingElement> paddings, Map<String, ContainerLayout.AutoSize> autoSizes, Map<String, ContainerAutoLayout> layouts, Map<String, StackLayout.Rules> itemRules, Map<String, String> parents, Set<String> hidden, Set<String> manual, Map<String, WidgetTransforms.Group> groups, Map<String, ContainerScroll.Config> scrollConfigs, Set<String> clipping, Set<String> collapsingParents, Set<String> collapsedChildren) {
        public ContainerLayout.Result resolve(int width, int height, ContainerLayout.Cache cache, List<String> warnings) {
            return ContainerLayout.resolve(width, height, frames, paddings, autoSizes, parents, layouts, itemRules, hidden, manual, cache, warning -> {
                if (warnings != null) {
                    warnings.add(warning);
                }
            });
        }

        public Map<String, ContainerScroll.Limits> scrollLimits(Map<String, AnchorLayout.Bounds> bounds) {
            return ContainerScroll.measure(bounds, parents, scrollConfigs, paddings, collapsedChildren);
        }
    }

    private WidgetLayoutRuntime() {
    }

    public static Prepared prepare(List<? extends Entry> entries, HudLayoutOffsets offsets, List<AnchorLayout.Frame> extraFrames) {
        List<AnchorLayout.Frame> frames = new ArrayList<>(extraFrames);
        Map<String, PaddingElement> paddings = new LinkedHashMap<>();
        Map<String, ContainerLayout.AutoSize> autoSizes = new LinkedHashMap<>();
        Map<String, ContainerAutoLayout> layouts = new LinkedHashMap<>();
        Map<String, StackLayout.Rules> itemRules = new LinkedHashMap<>();
        Map<String, String> parents = new LinkedHashMap<>();
        Set<String> hidden = new HashSet<>();
        Set<String> manual = new HashSet<>();
        Map<String, WidgetTransforms.Group> groups = new LinkedHashMap<>();
        Map<String, ContainerScroll.Config> scrollConfigs = new LinkedHashMap<>();
        Set<String> clipping = new HashSet<>();
        Set<String> collapsing = new HashSet<>();
        for (Entry entry : entries) {
            String id = entry.id();
            frames.add(entry.frame(offsets));
            JsonObject settings = offsets.hasSettingOverrides(id) ? offsets.effectiveSettings(id, entry.style().resolvedSettings) : entry.style().resolvedSettings;
            if (entry.widget() instanceof PanelWidget) {
                paddings.put(id, entry.style().padding);
                ContainerAutoLayout layout = settings.has("type") && WidgetContainers.supportsChildren(settings.get("type").getAsString()) ? ContainerAutoLayout.parse(settings) : null;
                if (layout != null) {
                    layouts.put(id, layout);
                    if (layout.collapseHidden()) {
                        collapsing.add(id);
                    }
                }
                if (entry.autoSize().enabled()) {
                    autoSizes.put(id, entry.autoSize());
                }
                if (entry.scroll().enabled()) {
                    scrollConfigs.put(id, entry.scroll());
                }
            }
            String parent = offsets.containerParent(id, entry.containerParent());
            if (parent != null) {
                parents.put(id, parent);
            }
            StackLayout.Rules rules = StackLayout.Rules.parse(settings);
            itemRules.put(id, rules);
            if (!rules.managed()) {
                manual.add(id);
            }
            if (!entry.widget().visible) {
                hidden.add(id);
            }
            if (entry.clipChildren()) {
                clipping.add(id);
            }
            if (entry.group() != null) {
                groups.put(id, entry.group());
            }
        }
        return new Prepared(List.copyOf(frames), Collections.unmodifiableMap(paddings), Collections.unmodifiableMap(autoSizes), Collections.unmodifiableMap(layouts), Collections.unmodifiableMap(itemRules), Collections.unmodifiableMap(parents), Set.copyOf(hidden), Set.copyOf(manual), Collections.unmodifiableMap(groups), Collections.unmodifiableMap(scrollConfigs), Set.copyOf(clipping), Set.copyOf(collapsing), collapsedChildren(hidden, parents, collapsing));
    }

    public static Set<String> collapsedChildren(Set<String> hidden, Map<String, String> parents, Set<String> collapsingParents) {
        Set<String> result = new HashSet<>();
        for (var entry : parents.entrySet()) {
            if (collapsingParents.contains(entry.getValue()) && hidden.contains(entry.getKey())) {
                result.add(entry.getKey());
            }
        }
        return Set.copyOf(result);
    }


    public static <T> boolean collapsedVisibilityChanged(List<T> entries, Function<T, String> id, Function<T, String> parent, Predicate<T> hidden, Set<String> collapsingParents, Set<String> previous) {
        if (collapsingParents.isEmpty()) {
            return !previous.isEmpty();
        }
        int count = 0;
        for (T entry : entries) {
            String parentId = parent.apply(entry);
            if (parentId != null && collapsingParents.contains(parentId) && hidden.test(entry)) {
                if (!previous.contains(id.apply(entry))) {
                    return true;
                }
                count++;
            }
        }
        return count != previous.size();
    }

    public static void applyBounds(List<? extends Entry> entries, Map<String, AnchorLayout.Bounds> bounds) {
        for (Entry entry : entries) {
            AnchorLayout.Bounds frame = bounds.get(entry.id());
            entry.widget().setWidth(frame.width());
            entry.widget().setHeight(frame.height());
            entry.widget().setPosition(frame.x(), frame.y());
        }
    }
}
