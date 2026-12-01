package com.ludwici.anchorui.api.widget;

import com.ludwici.anchorui.api.UiDocument;
import com.ludwici.anchorui.api.style.UiStyle;
import net.minecraft.client.gui.components.AbstractWidget;

@FunctionalInterface
public interface ConfiguredWidgetFactory<T> {
    AbstractWidget create(WidgetContext context, UiDocument.WidgetDefinition element, UiStyle.Element style, T config);
}
