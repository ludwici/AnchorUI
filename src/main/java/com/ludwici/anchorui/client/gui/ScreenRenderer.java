package com.ludwici.anchorui.client.gui;

import com.ludwici.anchorui.api.animation.UiAnimationSpec;
import com.ludwici.anchorui.api.layout.AnchorLayout;
import com.ludwici.anchorui.api.layout.WidgetContainers;
import com.ludwici.anchorui.api.layout.WidgetTransforms;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.network.chat.Style;
import net.minecraft.client.Minecraft;

final class ScreenRenderer {
    private final ScreenWidgetManager widgets;
    private final ScreenLayout layout;
    private final ScreenAnimations animations;
    private final ScreenHitTesting hitTesting;
    private Style queuedRichTextTooltip;

    ScreenRenderer(ScreenWidgetManager widgets, ScreenLayout layout, ScreenAnimations animations, ScreenHitTesting hitTesting) {
        this.widgets = widgets;
        this.layout = layout;
        this.animations = animations;
        this.hitTesting = hitTesting;
    }

    void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick, boolean closingWithAnimation, Minecraft minecraft) {
        queuedRichTextTooltip = null;
        long now = System.nanoTime();
        boolean obscuredByPopup = hitTesting.isInsideOpenPopup(mouseX, mouseY);
        boolean editingPreview = mouseX < 0 || mouseY < 0;
        for (ScreenWidget placed : widgets.placed()) {
            AbstractWidget widget = placed.widget();
            WidgetAnimation animation = editingPreview ? null : animations.animation(placed.id());
            boolean hiding = animation != null && !widget.visible && animation.renderWhenHidden(now);
            if (!widget.visible && !hiding) {
                continue;
            }
            UiAnimationSpec.Frame animationState = animation == null
                    ? UiAnimationSpec.Frame.IDENTITY : animation.frame(now);
            if (animationState.opacity() <= 0.0) {
                continue;
            }
            AnchorLayout.Bounds clip = layout.clip(placed.id());
            if (clip != null && (clip.width() == 0 || clip.height() == 0)) {
                continue;
            }
            WidgetTransforms.Transform transform = layout.transform(placed.id());
            WidgetSizeTransition sizeTransition = editingPreview ? null : animations.sizeTransition(placed.id());
            AnchorLayout.Bounds sizeClip = null;
            if (sizeTransition != null && layout.bounds().containsKey(placed.id())) {
                sizeClip = sizeTransition.clippedBounds(layout.bounds().get(placed.id()), transform, animationState, now);
                if (sizeClip.width() == 0 || sizeClip.height() == 0) {
                    continue;
                }
            }
            if (clip != null) {
                graphics.enableScissor(clip.x(), clip.y(), clip.x() + clip.width(), clip.y() + clip.height());
            }
            if (sizeClip != null) {
                graphics.enableScissor(sizeClip.x(), sizeClip.y(), sizeClip.x() + sizeClip.width(), sizeClip.y() + sizeClip.height());
            }
            try {
                boolean mouseInside = !obscuredByPopup && widget.visible && !closingWithAnimation
                        && (clip == null || WidgetContainers.contains(clip, mouseX, mouseY));
                int widgetMouseX = mouseInside ? (int) Math.floor(WidgetAnimation.inverseX(widget, animationState, transform.inverseX(mouseX))) : Integer.MIN_VALUE;
                int widgetMouseY = mouseInside ? (int) Math.floor(WidgetAnimation.inverseY(widget, animationState, transform.inverseY(mouseY))) : Integer.MIN_VALUE;
                graphics.pose().pushPose();
                boolean originalVisible = widget.visible;
                try {
                    graphics.pose().translate(transform.translateX(), transform.translateY(), 0);
                    graphics.pose().scale((float) transform.scale(), (float) transform.scale(), 1.0F);
                    WidgetAnimation.applyPose(graphics, widget, animationState);
                    if (animationState.opacity() < 1.0) {
                        graphics.flush();
                        graphics.setColor(1.0F, 1.0F, 1.0F, (float) animationState.opacity());
                    }
                    int color = placed.style().background.color;
                    if (!(widget instanceof AnchoredWidget) && (color >>> 24) != 0) {
                        graphics.fill(widget.getX(), widget.getY(), widget.getRight(), widget.getBottom(), color);
                    }
                    if (hiding) {
                        widget.visible = true;
                    }
                    widget.render(graphics, widgetMouseX, widgetMouseY, partialTick);
                } finally {
                    widget.visible = originalVisible;
                    if (animationState.opacity() < 1.0) {
                        graphics.flush();
                        graphics.setColor(1.0F, 1.0F, 1.0F, 1.0F);
                    }
                    graphics.pose().popPose();
                }
            } finally {
                if (sizeClip != null) {
                    graphics.disableScissor();
                }
                if (clip != null) {
                    graphics.disableScissor();
                }
            }
        }
        layout.scroll().render(widgets.placed(), entry -> entry.widget().visible, graphics, mouseX, mouseY, partialTick);
        renderWidgetPopups(graphics, mouseX, mouseY);
        renderQueuedRichTextTooltip(graphics, mouseX, mouseY, minecraft);
    }

    void queueRichTextTooltip(Style hoveredStyle) {
        if (hoveredStyle != null && hoveredStyle.getHoverEvent() != null) {
            queuedRichTextTooltip = hoveredStyle;
        }
    }

    private void renderQueuedRichTextTooltip(GuiGraphics graphics, int mouseX, int mouseY, Minecraft minecraft) {
        Style hovered = queuedRichTextTooltip;
        queuedRichTextTooltip = null;
        if (hovered == null || mouseX < 0 || mouseY < 0) {
            return;
        }
        if (hitTesting.isInsideOpenPopup(mouseX, mouseY)) {
            return;
        }
        graphics.pose().pushPose();
        try {
            graphics.pose().translate(0, 0, 600);
            graphics.renderComponentHoverEffect(minecraft.font, hovered, mouseX, mouseY);
        } finally {
            graphics.pose().popPose();
        }
    }

    void closeOtherWidgetPopups(AbstractWidget owner) {
        for (ScreenWidget placed : widgets.placed()) {
            if (placed.widget() != owner && placed.widget() instanceof UiPopupWidget popup && popup.isPopupOpen()) {
                popup.closePopup();
            }
        }
    }

    private void renderWidgetPopups(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.pose().pushPose();
        graphics.pose().translate(0, 0, 400);
        try {
            renderRaisedWidgetPopups(graphics, mouseX, mouseY);
        } finally {
            graphics.pose().popPose();
        }
    }

    private void renderRaisedWidgetPopups(GuiGraphics graphics, int mouseX, int mouseY) {
        for (ScreenWidget placed : widgets.placed()) {
            if (!(placed.widget() instanceof UiPopupWidget popup) || !popup.isPopupOpen()) {
                continue;
            }
            WidgetTransforms.Transform transform = layout.transform(placed.id());
            graphics.pose().pushPose();
            try {
                graphics.pose().translate(transform.translateX(), transform.translateY(), 0);
                graphics.pose().scale((float) transform.scale(), (float) transform.scale(), 1.0F);
                UiAnimationSpec.Frame frame = animations.frame(placed, System.nanoTime());
                WidgetAnimation.applyPose(graphics, placed.widget(), frame);
                popup.renderPopup(graphics, (int) hitTesting.widgetMouseX(placed, mouseX, System.nanoTime()), (int) hitTesting.widgetMouseY(placed, mouseY, System.nanoTime()));
            } finally {
                graphics.pose().popPose();
            }
        }
    }
}
