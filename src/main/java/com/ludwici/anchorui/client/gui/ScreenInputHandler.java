package com.ludwici.anchorui.client.gui;

import com.ludwici.anchorui.api.action.UiEventBindings;
import com.ludwici.anchorui.api.layout.AnchorLayout;
import com.google.gson.JsonElement;
import com.ludwici.anchorui.api.layout.WidgetTransforms;
import org.lwjgl.glfw.GLFW;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.events.GuiEventListener;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;

final class ScreenInputHandler {
    private final AnchorScreen screen;
    private final ScreenWidgetManager widgets;
    private final ScreenLayout layout;
    private final ScreenAnimations animations;
    private final ScreenHitTesting hitTesting;
    private final UiHoverTracker hoverTracker = new UiHoverTracker();
    private ScreenWidget draggingWidget;

    ScreenInputHandler(AnchorScreen screen, ScreenWidgetManager widgets, ScreenLayout layout, ScreenAnimations animations, ScreenHitTesting hitTesting) {
        this.screen = screen;
        this.widgets = widgets;
        this.layout = layout;
        this.animations = animations;
        this.hitTesting = hitTesting;
    }

    void reset() {
        hoverTracker.reset();
        draggingWidget = null;
    }

    void resetHover() {
        hoverTracker.reset();
    }

    void updateHover(int mouseX, int mouseY) {
        if (!screen.isCurrentScreen()) {
            hoverTracker.reset();
            return;
        }
        String candidate = null;
        for (int index = widgets.placed().size() - 1; index >= 0; index--) {
            ScreenWidget placed = widgets.placed().get(index);
            if (placed.widget() instanceof UiPopupWidget popup && popup.isPopupOpen()) {

                if (popup.containsPopup(hitTesting.widgetMouseX(placed, mouseX, System.nanoTime()), hitTesting.widgetMouseY(placed, mouseY, System.nanoTime()))) {
                    candidate = placed.id();
                    break;
                }
            }
        }
        if (candidate == null) {
            for (int index = widgets.placed().size() - 1; index >= 0; index--) {
                ScreenWidget placed = widgets.placed().get(index);
                if (!placed.widget().visible || !hitTesting.insideClip(placed, mouseX, mouseY)) {
                    continue;
                }
                AnchorLayout.Bounds frame = layout.bounds().get(placed.id());
                if (frame == null) {
                    continue;
                }

                if (hitTesting.insideAnimatedBounds(placed, mouseX, mouseY, System.nanoTime())) {
                    candidate = placed.id();
                    break;
                }
            }
        }
        hoverTracker.update(candidate, (id, entered) -> {
            if (!screen.isCurrentScreen()) {
                return;
            }
            UiEventBindings events = widgets.events(id);
            if (events != null) {
                JsonElement item = widgets.itemPayload(id);
                events.fire(entered ? "onHoverEnter" : "onHoverLeave", id, item, item);
            }
        });
    }

    void dispatchWidgetClick(AbstractWidget widget) {
        if (!screen.isCurrentScreen() || !widget.visible || !widget.active) {
            return;
        }
        for (ScreenWidget placed : widgets.placed()) {
            if (placed.widget() == widget) {
                UiEventBindings events = widgets.events(placed.id());
                if (events != null) {
                    JsonElement item = widgets.itemPayload(placed.id());
                    events.fire("onClick", placed.id(), item, item);
                }
                return;
            }
        }
    }

    boolean mouseClicked(double mouseX, double mouseY, int button, BooleanSupplier fallback) {
        if (screen.isClosingWithAnimation()) {
            return true;
        }
        draggingWidget = null;
        screen.updateConditionStates();
        if (mouseClickedWidgetPopup(mouseX, mouseY, button)) {
            return true;
        }
        if (screen.mouseClickedScrollBar(mouseX, mouseY, button)) {
            return true;
        }
        for (int index = widgets.placed().size() - 1; index >= 0; index--) {
            ScreenWidget placed = widgets.placed().get(index);
            AbstractWidget widget = placed.widget();
            if (!widget.visible || !widget.active || !hitTesting.insideAnimatedBounds(placed, mouseX, mouseY, System.nanoTime())) {
                continue;
            }
            if (widget.mouseClicked(hitTesting.widgetMouseX(placed, mouseX, System.nanoTime()), hitTesting.widgetMouseY(placed, mouseY, System.nanoTime()), button)) {
                if (screen.isCurrentScreen()) {
                    if (screen.getFocused() != widget) {
                        screen.setFocused(widget);
                    }
                    draggingWidget = placed;
                    if (!widgets.selfDispatching(placed.id())) {
                        UiEventBindings events = widgets.events(placed.id());
                        if (events != null) {
                            JsonElement item = widgets.itemPayload(placed.id());
                            events.fire("onClick", placed.id(), item, item);
                        }
                    }
                }
                return true;
            }
        }
        return fallback.getAsBoolean();
    }

    boolean mouseClickedWidgetPopup(double mouseX, double mouseY, int button) {
        for (int index = widgets.placed().size() - 1; index >= 0; index--) {
            ScreenWidget placed = widgets.placed().get(index);
            if (!(placed.widget() instanceof UiPopupWidget popup) || !popup.isPopupOpen()) {
                continue;
            }

            if (popup.mouseClickedPopup(hitTesting.widgetMouseX(placed, mouseX, System.nanoTime()), hitTesting.widgetMouseY(placed, mouseY, System.nanoTime()), button)) {
                if (screen.getFocused() != placed.widget()) {
                    screen.setFocused(placed.widget());
                }
                return true;
            }
            AnchorLayout.Bounds frame = layout.bounds().get(placed.id());
            if (frame == null || !hitTesting.insideAnimatedBounds(placed, mouseX, mouseY, System.nanoTime())) {
                popup.closePopup();
            }
        }
        return false;
    }

    boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY, BooleanSupplier fallback) {
        if (screen.mouseDraggedScrollBar(mouseX, mouseY, button, dragX, dragY)) {
            return true;
        }
        if (draggingWidget == null) {
            return fallback.getAsBoolean();
        }
        long now = System.nanoTime();
        WidgetTransforms.Transform transform = layout.transform(draggingWidget.id());
        double scale = transform.scale() * animations.frame(draggingWidget, now).scale();
        return draggingWidget.widget().mouseDragged(hitTesting.widgetMouseX(draggingWidget, mouseX, now), hitTesting.widgetMouseY(draggingWidget, mouseY, now), button, dragX / scale, dragY / scale);
    }

    boolean mouseReleased(double mouseX, double mouseY, int button, BooleanSupplier fallback) {
        if (screen.mouseReleasedScrollBar(mouseX, mouseY, button)) {
            return true;
        }
        if (draggingWidget == null) {
            return fallback.getAsBoolean();
        }
        ScreenWidget placed = draggingWidget;
        draggingWidget = null;

        return placed.widget().mouseReleased(hitTesting.widgetMouseX(placed, mouseX, System.nanoTime()), hitTesting.widgetMouseY(placed, mouseY, System.nanoTime()), button);
    }

    boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY, BooleanSupplier fallback) {
        for (int index = widgets.placed().size() - 1; index >= 0; index--) {
            ScreenWidget placed = widgets.placed().get(index);
            if (placed.widget() instanceof UiPopupWidget popup && popup.isPopupOpen()) {

                if (popup.mouseScrolledPopup(hitTesting.widgetMouseX(placed, mouseX, System.nanoTime()), hitTesting.widgetMouseY(placed, mouseY, System.nanoTime()), scrollY)) {
                    return true;
                }
            }
        }
        for (int index = widgets.placed().size() - 1; index >= 0; index--) {
            ScreenWidget placed = widgets.placed().get(index);
            if (!placed.widget().visible || !placed.widget().active || !hitTesting.insideAnimatedBounds(placed, mouseX, mouseY, System.nanoTime())) {
                continue;
            }
            if (placed.widget().mouseScrolled(hitTesting.widgetMouseX(placed, mouseX, System.nanoTime()), hitTesting.widgetMouseY(placed, mouseY, System.nanoTime()), scrollX, scrollY)) {
                return true;
            }
        }
        return screen.scrollContentsAt(mouseX, mouseY, scrollX, scrollY)
                || fallback.getAsBoolean();
    }

    boolean focusNextInteractiveWidget(int keyCode, int scanCode, int modifiers) {
        GuiEventListener current = screen.getFocused();
        if (current != null && current.keyPressed(keyCode, scanCode, modifiers)) {
            return true;
        }
        List<UiFocusTraversal.Candidate> candidates = new ArrayList<>();
        for (ScreenWidget placed : widgets.placed()) {
            AbstractWidget widget = placed.widget();
            AnchorLayout.Bounds logical = layout.bounds().get(placed.id());
            AnchorLayout.Bounds physical = logical == null ? null
                    : layout.transform(placed.id()).physical(logical);
            candidates.add(new UiFocusTraversal.Candidate(placed.id(), widget.visible, widget.active, physical, layout.clip(placed.id())));
        }
        String currentId = null;
        for (ScreenWidget placed : widgets.placed()) {
            if (placed.widget() == current) {
                currentId = placed.id();
                break;
            }
        }
        String next = UiFocusTraversal.next(candidates, new AnchorLayout.Bounds(0, 0, screen.width, screen.height), currentId, (modifiers & GLFW.GLFW_MOD_SHIFT) != 0);
        if (next == null) {
            screen.setFocused(null);
        } else {
            widgets.registry().widget(next).ifPresent(screen::setFocused);
        }
        return true;
    }
}
