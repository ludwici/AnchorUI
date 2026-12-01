package com.ludwici.anchorui.client.hud;

import com.ludwici.anchorui.api.condition.BoundCondition;
import com.ludwici.anchorui.api.layout.AnchorLayout;
import com.ludwici.anchorui.api.layout.ContainerLayout;
import com.ludwici.anchorui.api.layout.ContainerScroll;
import com.ludwici.anchorui.api.layout.WidgetTransforms;
import com.ludwici.anchorui.client.layout.WidgetLayoutRuntime;
import com.ludwici.anchorui.api.style.UiStyle;
import com.ludwici.anchorui.api.style.PositionElement;
import com.ludwici.anchorui.api.widget.WidgetContext;
import net.minecraft.client.gui.components.AbstractWidget;

record HudWidget(String id, AbstractWidget widget, UiStyle.Element style, PositionElement position, boolean baseVisible, boolean baseActive, WidgetContext context, BoundCondition visibleWhen, BoundCondition enabledWhen, String containerParent, boolean clipChildren, WidgetTransforms.Group group, ContainerLayout.AutoSize autoSize, ContainerScroll.Config scroll, int preferredWidth, int preferredHeight) implements WidgetLayoutRuntime.Entry {
    PositionElement effectivePosition(HudLayoutOffsets offsets) {
        HudLayoutOffsets.Offset delta = offsets.get(id);
        return offsets.effectivePosition(id, position).translated(delta.x(), delta.y());
    }

    @Override
    public AnchorLayout.Frame frame(HudLayoutOffsets offsets) {
        return new AnchorLayout.Frame(id, effectivePosition(offsets), preferredWidth, preferredHeight);
    }
}
