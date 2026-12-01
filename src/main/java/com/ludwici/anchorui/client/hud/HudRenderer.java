package com.ludwici.anchorui.client.hud;

import com.ludwici.anchorui.AnchorUI;
import com.ludwici.anchorui.api.animation.UiAnimationSpec;
import com.ludwici.anchorui.api.layout.AnchorLayout;
import com.ludwici.anchorui.api.layout.WidgetTransforms;
import com.ludwici.anchorui.client.gui.AnchoredWidget;
import com.ludwici.anchorui.client.gui.WidgetAnimation;
import com.ludwici.anchorui.client.gui.WidgetSizeTransition;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

final class HudRenderer {
    private final Set<String> renderFailures = new HashSet<>();

    boolean failed(String id) {
        return renderFailures.contains(id);
    }

    void clear() {
        renderFailures.clear();
    }

    void render(GuiGraphics graphics, float partialTick, boolean editorPreview, List<HudWidget> widgets, HudDocumentManager documents, HudLayout layout, HudAnimations animations) {
        long now = System.nanoTime();
        for (HudWidget placed : widgets) {
            if (renderFailures.contains(placed.id()) || (editorPreview && !documents.inActiveHud(placed.id()))) {
                continue;
            }
            AbstractWidget widget = placed.widget();
            WidgetAnimation animation = editorPreview ? null : animations.animation(placed.id());
            if (animation != null) {
                animation.update(widget.visible, now);
            }
            boolean hiding = animation != null && !widget.visible && animation.renderWhenHidden(now);
            if (!widget.visible && !hiding) {
                continue;
            }
            UiAnimationSpec.Frame frame = animation == null ? UiAnimationSpec.Frame.IDENTITY : animation.frame(now);
            if (frame.opacity() <= 0.0) {
                continue;
            }
            AnchorLayout.Bounds clip = layout.clip(placed.id());
            if (clip != null && (clip.width() == 0 || clip.height() == 0)) {
                continue;
            }
            WidgetTransforms.Transform transform = layout.transform(placed.id());
            WidgetSizeTransition sizeTransition = editorPreview ? null : animations.sizeTransition(placed.id());
            AnchorLayout.Bounds sizeClip = null;
            if (sizeTransition != null && layout.bounds().containsKey(placed.id())) {
                sizeClip = sizeTransition.clippedBounds(layout.bounds().get(placed.id()), transform, frame, now);
                if (sizeClip.width() == 0 || sizeClip.height() == 0) {
                    continue;
                }
            }
            graphics.pose().pushPose();
            if (clip != null) {
                graphics.enableScissor(clip.x(), clip.y(), clip.x() + clip.width(), clip.y() + clip.height());
            }
            if (sizeClip != null) {
                graphics.enableScissor(sizeClip.x(), sizeClip.y(), sizeClip.x() + sizeClip.width(), sizeClip.y() + sizeClip.height());
            }
            boolean originalVisible = widget.visible;
            try {
                graphics.pose().translate(transform.translateX(), transform.translateY(), 0);
                graphics.pose().scale((float) transform.scale(), (float) transform.scale(), 1.0F);
                WidgetAnimation.applyPose(graphics, widget, frame);
                if (frame.opacity() < 1.0) {
                    graphics.flush();
                    graphics.setColor(1.0F, 1.0F, 1.0F, (float) frame.opacity());
                }
                int color = placed.style().background.color;
                if (!(widget instanceof AnchoredWidget) && (color >>> 24) != 0) {
                    graphics.fill(widget.getX(), widget.getY(), widget.getRight(), widget.getBottom(), color);
                }
                if (hiding) {
                    widget.visible = true;
                }
                widget.render(graphics, -1, -1, partialTick);
            } catch (RuntimeException exception) {
                renderFailures.add(placed.id());
                AnchorUI.LOGGER.error("Anchor UI HUD widget '{}' failed during rendering; disabled until rebuild", placed.id(), exception);
            } finally {
                widget.visible = originalVisible;
                if (frame.opacity() < 1.0) {
                    graphics.flush();
                    graphics.setColor(1.0F, 1.0F, 1.0F, 1.0F);
                }
                if (sizeClip != null) {
                    graphics.disableScissor();
                }
                if (clip != null) {
                    graphics.disableScissor();
                }
                graphics.pose().popPose();
            }
        }
    }
}
