package com.ludwici.anchorui.client.gui;

import com.ludwici.anchorui.api.animation.UiAnimationSpec;
import com.ludwici.anchorui.api.UiDocument;
import com.ludwici.anchorui.api.widget.WidgetContext;
import net.minecraft.client.gui.components.AbstractWidget;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.HashSet;
import java.util.Set;

final class ScreenAnimations {
    record Definition(String defaults, String local, WidgetContext context) {
        boolean matches(Definition other) {
            return other != null && defaults.equals(other.defaults) && local.equals(other.local) && context == other.context;
        }
    }

    private final Map<String, WidgetAnimation> widgetAnimations = new HashMap<>();
    private final Map<String, WidgetSizeTransition> widgetSizeTransitions = new HashMap<>();
    private final Map<String, AbstractWidget> animatedWidgetTargets = new HashMap<>();
    private final Map<String, Definition> animationDefinitions = new HashMap<>();

    void rebuild(List<ScreenWidget> created, UiDocument document, List<String> warnings) {
        widgetSizeTransitions.clear();
        for (ScreenWidget placed : created) {
            if (placed.widget() instanceof ProgressWidget) {
                continue;
            }
            try {
                WidgetSizeTransition transition = WidgetSizeTransition.parse(placed.style().resolvedSettings, placed.context(), false);
                if (transition != null) {
                    widgetSizeTransitions.put(placed.id(), transition);
                }
            } catch (IllegalArgumentException exception) {
                warnings.add("Invalid sizeTransition for widget '" + placed.id() + "': " + exception.getMessage());
            }
        }
        String defaults = String.valueOf(document.animations);
        Set<String> animationIds = new HashSet<>();
        for (ScreenWidget placed : created) {
            animationIds.add(placed.id());
            String localAnimation = placed.style().resolvedSettings.has("animations") ? placed.style().resolvedSettings.get("animations").toString() : "";
            Definition animationDefinition = new Definition(defaults, localAnimation, placed.context());
            if (!animationDefinition.matches(animationDefinitions.get(placed.id()))) {
                widgetAnimations.remove(placed.id());
                animationDefinitions.put(placed.id(), animationDefinition);
                try {
                    WidgetAnimation animation = WidgetAnimation.parse(placed.style().resolvedSettings, document.animations, placed.context());
                    if (animation != null) {
                        widgetAnimations.put(placed.id(), animation);
                    }
                } catch (IllegalArgumentException exception) {
                    warnings.add("Invalid animation for widget '" + placed.id() + "': " + exception.getMessage());
                }
            }
        }
        widgetAnimations.keySet().retainAll(animationIds);
        animationDefinitions.keySet().retainAll(animationIds);
        animatedWidgetTargets.clear();
        for (ScreenWidget placed : created) {
            if (widgetAnimations.containsKey(placed.id())) {
                animatedWidgetTargets.put(placed.id(), placed.widget());
            }
        }
    }

    WidgetAnimation animation(String id) {
        return widgetAnimations.get(id);
    }

    WidgetSizeTransition sizeTransition(String id) {
        return widgetSizeTransitions.get(id);
    }

    UiAnimationSpec.Frame frame(ScreenWidget placed, long now) {
        WidgetAnimation animation = widgetAnimations.get(placed.id());
        return animation == null ? UiAnimationSpec.Frame.IDENTITY : animation.frame(now);
    }

    void update(long now) {
        for (var entry : widgetAnimations.entrySet()) {
            AbstractWidget widget = animatedWidgetTargets.get(entry.getKey());
            if (widget != null) {
                entry.getValue().update(widget.visible, now);
            }
        }
    }
}
