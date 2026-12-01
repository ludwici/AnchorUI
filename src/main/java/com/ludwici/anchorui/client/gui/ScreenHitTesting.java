package com.ludwici.anchorui.client.gui;

import com.ludwici.anchorui.api.animation.UiAnimationSpec;
import com.ludwici.anchorui.api.layout.AnchorLayout;
import com.ludwici.anchorui.api.layout.WidgetContainers;
import com.ludwici.anchorui.api.layout.WidgetTransforms;

final class ScreenHitTesting {
    private final ScreenWidgetManager widgets;
    private final ScreenLayout layout;
    private final ScreenAnimations animations;

    ScreenHitTesting(ScreenWidgetManager widgets, ScreenLayout layout, ScreenAnimations animations) {
        this.widgets = widgets;
        this.layout = layout;
        this.animations = animations;
    }

    double widgetMouseX(ScreenWidget placed, double mouseX, long now) {
        WidgetTransforms.Transform transform = layout.transform(placed.id());
        return WidgetAnimation.inverseX(placed.widget(), animations.frame(placed, now), transform.inverseX(mouseX));
    }

    double widgetMouseY(ScreenWidget placed, double mouseY, long now) {
        WidgetTransforms.Transform transform = layout.transform(placed.id());
        return WidgetAnimation.inverseY(placed.widget(), animations.frame(placed, now), transform.inverseY(mouseY));
    }

    boolean isInsideOpenPopup(double mouseX, double mouseY) {
        for (int index = widgets.placed().size() - 1; index >= 0; index--) {
            ScreenWidget placed = widgets.placed().get(index);
            if (placed.widget() instanceof UiPopupWidget popup && popup.isPopupOpen()) {
                if (popup.containsPopup(widgetMouseX(placed, mouseX, System.nanoTime()), widgetMouseY(placed, mouseY, System.nanoTime()))) {
                    return true;
                }
            }
        }
        return false;
    }

    boolean insideAnimatedBounds(ScreenWidget placed, double mouseX, double mouseY, long now) {
        if (!insideClip(placed, mouseX, mouseY)) {
            return false;
        }
        AnchorLayout.Bounds frame = layout.bounds().get(placed.id());
        if (frame == null) {
            return false;
        }
        UiAnimationSpec.Frame animation = animations.frame(placed, now);
        if (animation.opacity() <= 0.01) {
            return false;
        }
        WidgetTransforms.Transform transform = layout.transform(placed.id());
        if (!WidgetContainers.contains(WidgetAnimation.physicalBounds(frame, transform, animation), mouseX, mouseY)) {
            return false;
        }
        WidgetSizeTransition transition = animations.sizeTransition(placed.id());
        return transition == null || WidgetContainers.contains(transition.clippedBounds(frame, transform, animation, now), mouseX, mouseY);
    }

    boolean insideClip(ScreenWidget placed, double mouseX, double mouseY) {
        AnchorLayout.Bounds clip = layout.clip(placed.id());
        return clip == null || WidgetContainers.contains(clip, mouseX, mouseY);
    }
}
