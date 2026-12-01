package com.ludwici.anchorui.client.hud;

import com.ludwici.anchorui.api.UiDocument;
import com.ludwici.anchorui.api.style.UiStyle;
import com.ludwici.anchorui.api.widget.WidgetContext;
import com.ludwici.anchorui.client.gui.WidgetAnimation;
import com.ludwici.anchorui.client.gui.WidgetSizeTransition;
import com.ludwici.anchorui.client.gui.ProgressWidget;
import net.minecraft.client.gui.components.AbstractWidget;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

final class HudAnimations {
    private final Map<String, WidgetAnimation> widgetAnimations = new HashMap<>();
    private final Map<String, WidgetSizeTransition> widgetSizeTransitions = new HashMap<>();

    void clear() {
        widgetAnimations.clear();
        widgetSizeTransitions.clear();
    }

    void register(String id, AbstractWidget widget, UiStyle.Element style, UiDocument document, WidgetContext context, List<String> warnings) {
        if (!(widget instanceof ProgressWidget)) {
            try {
                WidgetSizeTransition sizeTransition = WidgetSizeTransition.parse(style.resolvedSettings, context, false);
                if (sizeTransition != null) {
                    widgetSizeTransitions.put(id, sizeTransition);
                }
            } catch (IllegalArgumentException exception) {
                warnings.add("Invalid sizeTransition for HUD widget '" + id + "': " + exception.getMessage());
            }
        }
        try {
            WidgetAnimation animation = WidgetAnimation.parse(style.resolvedSettings, document.animations, context);
            if (animation != null) {
                widgetAnimations.put(id, animation);
            }
        } catch (IllegalArgumentException exception) {
            warnings.add("Invalid animation for HUD widget '" + id + "': " + exception.getMessage());
        }
    }

    WidgetAnimation animation(String id) {
        return widgetAnimations.get(id);
    }

    WidgetSizeTransition sizeTransition(String id) {
        return widgetSizeTransitions.get(id);
    }
}
