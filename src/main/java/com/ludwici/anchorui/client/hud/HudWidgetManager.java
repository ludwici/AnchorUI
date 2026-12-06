package com.ludwici.anchorui.client.hud;

import com.google.gson.JsonObject;
import com.ludwici.anchorui.AnchorUI;
import com.ludwici.anchorui.api.UiDocument;
import com.ludwici.anchorui.api.condition.BoundCondition;
import com.ludwici.anchorui.api.layout.ContainerLayout;
import com.ludwici.anchorui.api.layout.ContainerScroll;
import com.ludwici.anchorui.api.layout.WidgetContainers;
import com.ludwici.anchorui.api.style.UiStyle;
import com.ludwici.anchorui.api.style.PositionElement;
import com.ludwici.anchorui.api.widget.AnchorWidgetRegistry;
import com.ludwici.anchorui.api.widget.WidgetConfigException;
import com.ludwici.anchorui.api.widget.WidgetContext;
import com.ludwici.anchorui.api.widget.WidgetIds;
import com.ludwici.anchorui.api.widget.WidgetInstanceRegistry;
import com.ludwici.anchorui.client.UiResourceManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import com.ludwici.anchorui.client.gui.PanelWidget;

final class HudWidgetManager {
    private WidgetInstanceRegistry registry = new WidgetInstanceRegistry();
    private List<HudWidget> widgets = List.of();
    private final Map<String, JsonObject> sourceSettingsById = new HashMap<>();

    void rebuild(Minecraft minecraft, HudDocumentManager documents, HudLayoutOffsets offsets, HudAnimations animations, List<String> warnings) {
        clear();
        List<HudDocumentManager.Description> declared = documents.declare(registry, offsets, warnings);
        List<HudWidget> created = new ArrayList<>();
        for (HudDocumentManager.Description definition : declared) {
            UiDocument entity = definition.entity();
            UiDocument.WidgetDefinition element = definition.element();
            var factory = AnchorWidgetRegistry.find(element.type).orElse(null);
            if (factory == null) {
                warnings.add("Unknown HUD widget type '" + element.type + "' on element '" + definition.id() + "'");
                continue;
            }
            try {
                JsonObject effectiveSettings = offsets.hasAppearanceOverrides(definition.id())
                        ? offsets.widgetSettings(definition.id(), element.settings) : element.settings;
                UiDocument.WidgetDefinition visualElement = effectiveSettings == element.settings
                        ? element : new UiDocument.WidgetDefinition(effectiveSettings);
                UiStyle theme = UiResourceManager.INSTANCE.getStyle(effectiveSettings.has("style") ? effectiveSettings.get("style").getAsString() : entity.style);
                UiStyle.Element style = theme.get(element.type, effectiveSettings);
                UiStyle.Element sourceStyle = effectiveSettings == element.settings ? style
                        : UiResourceManager.INSTANCE.getStyle(element.settings.has("style") ? element.settings.get("style").getAsString() : entity.style).get(element.type, element.settings);
                WidgetContext context = new WidgetContext(minecraft, null, entity, registry);
                AbstractWidget widget = factory.create(context, visualElement, style);
                if (widget == null) {
                    warnings.add("HUD factory returned null for widget '" + definition.id() + "'");
                    continue;
                }
                if (style.size.width > 0) {
                    widget.setWidth(style.size.width);
                }
                if (style.size.height > 0) {
                    widget.setHeight(style.size.height);
                }
                widget.visible = widget.visible && !style.hidden;
                PositionElement position = style.position;
                PositionElement anchored = position.withReferences(relativeTo -> WidgetIds.reference(relativeTo, entity.namespace));
                BoundCondition visibleWhen = BoundCondition.parse(element.settings, "visibleWhen", true);
                BoundCondition enabledWhen = BoundCondition.parse(element.settings, "enabledWhen", true, false);
                registry.attach(definition.id(), widget);
                JsonObject originalSettings = sourceStyle.resolvedSettings.deepCopy();
                if (element.settings.has("text")) {
                    originalSettings.add("text", element.settings.get("text").deepCopy());
                }
                sourceSettingsById.put(definition.id(), originalSettings);
                boolean panel = widget instanceof PanelWidget;
                created.add(new HudWidget(definition.id(), widget, style, anchored, widget.visible, widget.active, context, visibleWhen, enabledWhen, entity.widgetParents.get(definition.id()), panel && (WidgetContainers.clipChildren(element.settings) || style.scroll.enabled()), panel ? WidgetContainers.group(element.settings) : null, panel ? style.autoSize : ContainerLayout.AutoSize.NONE, panel ? style.scroll : ContainerScroll.Config.NONE, widget.getWidth(), widget.getHeight()));
                animations.register(definition.id(), widget, style, entity, context, warnings);
            } catch (WidgetConfigException exception) {
                warnings.add(exception.getMessage());
            } catch (RuntimeException exception) {
                AnchorUI.LOGGER.error("Failed to create Anchor UI HUD widget '{}' (type '{}')", definition.id(), element.type, exception);
                warnings.add("Failed to create HUD widget '" + definition.id() + "': " + exception.getClass().getSimpleName());
            }
        }

        widgets = List.copyOf(created);
    }

    void clear() {
        registry = new WidgetInstanceRegistry();
        widgets = List.of();
        sourceSettingsById.clear();
    }

    void discardPlaced() {
        widgets = List.of();
    }

    WidgetInstanceRegistry registry() {
        return registry;
    }

    List<HudWidget> placed() {
        return widgets;
    }

    JsonObject sourceSettings(String id, JsonObject fallback) {
        return sourceSettingsById.getOrDefault(id, fallback);
    }
}
