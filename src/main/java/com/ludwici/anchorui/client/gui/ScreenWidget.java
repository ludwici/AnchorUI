package com.ludwici.anchorui.client.gui;

import com.ludwici.anchorui.api.condition.BoundCondition;
import com.ludwici.anchorui.api.layout.AnchorLayout;
import com.ludwici.anchorui.api.layout.ContainerLayout;
import com.ludwici.anchorui.api.layout.ContainerScroll;
import com.ludwici.anchorui.api.layout.WidgetTransforms;
import com.ludwici.anchorui.client.layout.WidgetLayoutRuntime;
import com.ludwici.anchorui.api.style.UiStyle;
import com.ludwici.anchorui.api.style.PositionElement;
import com.ludwici.anchorui.api.widget.WidgetContext;
import com.ludwici.anchorui.client.hud.HudLayoutOffsets;
import net.minecraft.client.gui.components.AbstractWidget;

record ScreenWidget(String id, AbstractWidget widget, UiStyle.Element style, PositionElement position, WidgetContext context, BoundCondition visibleWhen, BoundCondition enabledWhen, boolean baseVisible, boolean baseActive, String containerParent, boolean clipChildren, WidgetTransforms.Group group, ContainerLayout.AutoSize autoSize, ContainerScroll.Config scroll, int preferredWidth, int preferredHeight) implements WidgetLayoutRuntime.Entry {
    @Override
    public AnchorLayout.Frame frame(HudLayoutOffsets offsets) {
        HudLayoutOffsets.Offset delta = offsets.get(id);
        PositionElement effective = offsets.effectivePosition(id, position).translated(delta.x(), delta.y());
        return new AnchorLayout.Frame(id, effective, preferredWidth, preferredHeight);
    }
}
