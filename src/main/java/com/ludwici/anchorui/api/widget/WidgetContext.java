package com.ludwici.anchorui.api.widget;

import com.ludwici.anchorui.api.UiDocument;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.screens.Screen;

public record WidgetContext(Minecraft minecraft, Screen screen, UiDocument entity,
                            WidgetInstanceRegistry widgets, ItemContext itemContext) {
    public WidgetContext(Minecraft minecraft, Screen screen, UiDocument entity) {
        this(minecraft, screen, entity, new WidgetInstanceRegistry(), null);
    }

    public WidgetContext(Minecraft minecraft, Screen screen, UiDocument entity, WidgetInstanceRegistry widgets) {
        this(minecraft, screen, entity, widgets, null);
    }

    public WidgetContext withItemContext(ItemContext context) {
        return new WidgetContext(minecraft, screen, entity, widgets, context);
    }

    public Font font() {
        return minecraft.font;
    }

}
