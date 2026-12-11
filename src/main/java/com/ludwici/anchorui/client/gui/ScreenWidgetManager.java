package com.ludwici.anchorui.client.gui;

import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.ludwici.anchorui.api.action.UiEventBindings;
import com.ludwici.anchorui.AnchorUI;
import com.ludwici.anchorui.api.UiDocument;
import com.ludwici.anchorui.api.condition.BoundCondition;
import com.ludwici.anchorui.api.WidgetTypeIds;
import com.ludwici.anchorui.api.layout.ContainerLayout;
import com.google.gson.JsonElement;
import com.ludwici.anchorui.api.layout.ContainerScroll;
import com.ludwici.anchorui.api.layout.WidgetContainers;
import com.ludwici.anchorui.api.style.UiStyle;
import com.ludwici.anchorui.api.style.PositionElement;
import com.ludwici.anchorui.api.widget.AnchorWidgetRegistry;
import com.ludwici.anchorui.api.widget.WidgetConfigException;
import com.ludwici.anchorui.api.widget.WidgetContext;
import com.ludwici.anchorui.api.widget.ItemContext;
import com.ludwici.anchorui.api.widget.TemplateListReuse;
import com.ludwici.anchorui.api.widget.UiChangeSource;
import com.ludwici.anchorui.api.widget.WidgetIds;
import com.ludwici.anchorui.api.widget.WidgetInstanceRegistry;
import com.ludwici.anchorui.client.UiResourceManager;
import com.ludwici.anchorui.client.hud.HudLayoutOffsets;
import net.minecraft.client.gui.components.AbstractWidget;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.HashSet;
import java.util.Set;
import java.util.Collections;
import java.util.IdentityHashMap;
import net.minecraft.client.Minecraft;
import java.util.function.Supplier;
import java.util.Collection;

final class ScreenWidgetManager {
    private record DeclaredWidget(String id, UiDocument.WidgetDefinition element) {
    }

    private record RetainedWidget(UiDocument.WidgetDefinition definition, ScreenWidget placed, ItemContext itemContext, UiEventBindings events, boolean selfDispatching) {
    }

    record BuildResult(UiEventBindings screenEvents, List<String> warnings, String error) {
    }

    private WidgetInstanceRegistry widgetRegistry = new WidgetInstanceRegistry();
    private List<ScreenWidget> placedWidgets = List.of();
    private final Map<String, JsonObject> sourceSettingsById = new HashMap<>();
    private final Map<String, UiEventBindings> widgetEventBindings = new HashMap<>();
    private final Map<String, ItemContext> widgetItemContexts = new HashMap<>();
    private final Map<String, String> resolvedWidgetParents = new HashMap<>();
    private final Set<String> selfDispatchingClicks = new HashSet<>();
    private final TemplateListController templateLists = new TemplateListController();

    BuildResult build(boolean incremental, Runnable clearWidgets, Runnable resetHost, Supplier<HudLayoutOffsets> currentOffsets, Minecraft minecraft, AnchorScreen screen, UiDocument document) {
        Map<String, RetainedWidget> retained = new HashMap<>();
        if (incremental) {
            for (ScreenWidget placed : placedWidgets) {
                UiDocument.WidgetDefinition definition = widgetRegistry.definition(placed.id()).orElse(null);
                UiEventBindings events = widgetEventBindings.get(placed.id());
                if (definition != null && events != null) {
                    retained.put(placed.id(), new RetainedWidget(definition, placed, widgetItemContexts.get(placed.id()), events, selfDispatchingClicks.contains(placed.id())));
                }
            }
            clearWidgets.run();
            widgetRegistry.clear();
        } else {
            clearWidgets.run();
            widgetRegistry = new WidgetInstanceRegistry();
        }
        placedWidgets = List.of();
        sourceSettingsById.clear();
        widgetEventBindings.clear();
        widgetItemContexts.clear();
        resolvedWidgetParents.clear();
        resolvedWidgetParents.putAll(document.widgetParents);
        templateLists.clear();
        selfDispatchingClicks.clear();
        resetHost.run();
        HudLayoutOffsets offsets = currentOffsets.get();
        UiStyle theme = UiResourceManager.INSTANCE.getStyle(document.style);
        List<DeclaredWidget> definitions = new ArrayList<>();
        WidgetContext context = new WidgetContext(minecraft, screen, document, widgetRegistry);
        try {
            templateLists.declare(document, context, widgetItemContexts, resolvedWidgetParents, (element, id) -> declare(definitions, element, id, document.namespace));
        } catch (IllegalArgumentException exception) {
            String layoutError = exception.getMessage();
            AnchorUI.LOGGER.error("Anchor UI widget declaration rejected: {}", layoutError);
            return new BuildResult(null, List.of(), layoutError);
        }

        for (var entry : offsets.createdWidgets().entrySet()) {
            try {
                if (widgetRegistry.definition(entry.getKey()).isPresent()) {
                    throw new IllegalArgumentException("Created widget conflicts with resource ID: " + entry.getKey());
                }
                declare(definitions, new UiDocument.WidgetDefinition(entry.getValue()), entry.getKey(), document.namespace);
            } catch (RuntimeException exception) {
                templateLists.clear();
                String layoutError = "Invalid editor-created widget '" + entry.getKey() + "': " + exception.getMessage();
                AnchorUI.LOGGER.error("Anchor UI created widget declaration rejected: {}", layoutError);
                return new BuildResult(null, List.of(), layoutError);
            }
        }

        JsonObject screenSettings = new JsonObject();
        if (document.onOpen != null) {
            screenSettings.add("onOpen", document.onOpen);
        }
        if (document.onClose != null) {
            screenSettings.add("onClose", document.onClose);
        }
        UiEventBindings screenEventBindings;
        try {
            screenEventBindings = UiEventBindings.compile(context, screenSettings, "onOpen", "onClose");
        } catch (IllegalArgumentException exception) {
            String layoutError = "Invalid screen event: " + exception.getMessage();
            AnchorUI.LOGGER.error("Anchor UI screen events rejected: {}", layoutError);
            return new BuildResult(null, List.of(), layoutError);
        }
        Set<ItemContext> movedItems = Collections.newSetFromMap(new IdentityHashMap<>());
        for (DeclaredWidget definition : definitions) {
            RetainedWidget previous = retained.get(definition.id());
            ItemContext current = widgetItemContexts.get(definition.id());
            if (previous != null && previous.itemContext() != null && current != null
                    && previous.itemContext().index() != current.index()) {
                movedItems.add(previous.itemContext());
            }
        }
        List<ScreenWidget> created = new ArrayList<>();
        List<String> warnings = new ArrayList<>();
        HudLayoutOffsets appearance = offsets;
        for (DeclaredWidget definition : definitions) {
            UiDocument.WidgetDefinition element = appearance.hasAppearanceOverrides(definition.id())
                    ? new UiDocument.WidgetDefinition(appearance.widgetSettings(definition.id(), definition.element().settings))
                    : definition.element();
            try {
                UiStyle styleSource = element.settings.has("style") ? UiResourceManager.INSTANCE.getStyle(element.settings.get("style").getAsString()) : theme;
                UiStyle.Element style = styleSource.get(element.type, element.settings);
                UiDocument.WidgetDefinition original = definition.element();
                UiStyle.Element originalStyle = style;
                if (element != original) {
                    UiStyle originalTheme = original.settings.has("style") ? UiResourceManager.INSTANCE.getStyle(original.settings.get("style").getAsString()) : theme;
                    originalStyle = originalTheme.get(original.type, original.settings);
                }
                JsonObject originalSettings = originalStyle.resolvedSettings.deepCopy();
                if (original.settings.has("text")) {
                    originalSettings.add("text", original.settings.get("text").deepCopy());
                }
                sourceSettingsById.put(definition.id(), originalSettings);
                ItemContext rowContext = widgetItemContexts.get(definition.id());
                RetainedWidget previous = retained.get(definition.id());
                if (previous != null && TemplateListReuse.canReuse(previous.definition().settings, element.settings, previous.itemContext(), rowContext)) {
                    ScreenWidget retainedWidget = previous.placed();
                    boolean moved = previous.itemContext() != null && movedItems.contains(previous.itemContext());
                    if (rowContext != null) {
                        previous.itemContext().moveToIndex(rowContext.index());
                        widgetItemContexts.put(definition.id(), previous.itemContext());
                    }
                    UiEventBindings events = moved
                            ? UiEventBindings.compile(retainedWidget.context(), element.settings, "onClick", "onHoverEnter", "onHoverLeave", "onChange")
                            : previous.events();
                    bindChangeListener(retainedWidget.widget(), events, definition.id(), screen);
                    widgetRegistry.attach(definition.id(), retainedWidget.widget());
                    widgetEventBindings.put(definition.id(), events);
                    if (previous.selfDispatching()) {
                        selfDispatchingClicks.add(definition.id());
                    }
                    PositionElement p = style.position;
                    PositionElement position = p.withReferences(relativeTo -> WidgetIds.reference(relativeTo, document.namespace));
                    created.add(new ScreenWidget(definition.id(), retainedWidget.widget(), style, position, retainedWidget.context(), retainedWidget.visibleWhen(), retainedWidget.enabledWhen(), retainedWidget.baseVisible(), retainedWidget.baseActive(), resolvedWidgetParents.getOrDefault(definition.id(), retainedWidget.containerParent()), retainedWidget.clipChildren(), retainedWidget.group(), retainedWidget.autoSize(), retainedWidget.scroll(), retainedWidget.preferredWidth(), retainedWidget.preferredHeight()));
                } else {
                    WidgetContext widgetContext = rowContext == null ? context : context.withItemContext(rowContext);
                    createWidget(widgetContext, definition.id(), element, style, created, warnings, document.namespace, screen);
                }
            } catch (RuntimeException exception) {
                AnchorUI.LOGGER.error("Failed to configure Anchor UI widget '{}'", definition.id(), exception);
                warnings.add("Invalid settings for widget '" + definition.id() + "': " + exception.getMessage());
            }
        }

        for (ScreenWidget placed : created) {
            if (placed.widget() instanceof DataListWidget list) {
                list.setPreviewItems(screen.editorListPreview(placed.id()));
            }
        }
        placedWidgets = List.copyOf(created);
        return new BuildResult(screenEventBindings, warnings, null);
    }

    List<ScreenWidget> placed() {
        return placedWidgets;
    }

    WidgetInstanceRegistry registry() {
        return widgetRegistry;
    }

    JsonObject sourceSettings(String id, JsonObject fallback) {
        return sourceSettingsById.getOrDefault(id, fallback);
    }

    Collection<JsonObject> sourceSettings() {
        return Collections.unmodifiableCollection(sourceSettingsById.values());
    }

    UiEventBindings events(String id) {
        return widgetEventBindings.get(id);
    }

    boolean selfDispatching(String id) {
        return selfDispatchingClicks.contains(id);
    }

    boolean templatesChanged() {
        return templateLists.changed();
    }

    private void declare(List<DeclaredWidget> definitions, UiDocument.WidgetDefinition element, String id, String namespace) {
        String qualified = WidgetIds.id(id, namespace);
        widgetRegistry.declare(qualified, element);
        definitions.add(new DeclaredWidget(qualified, element));
    }

    private void createWidget(WidgetContext context, String id, UiDocument.WidgetDefinition element, UiStyle.Element settings, List<ScreenWidget> created, List<String> warnings, String namespace, AnchorScreen screen) {
        var factory = AnchorWidgetRegistry.find(element.type).orElse(null);
        if (factory == null) {
            warnings.add("Unknown widget type '" + element.type + "' on element '" + id + "'; widget skipped");
            return;
        }

        AbstractWidget widget;
        try {
            widget = factory.create(context, element, settings);
        } catch (WidgetConfigException exception) {
            AnchorUI.LOGGER.warn("Invalid AnchorUI widget '{}' (type '{}'): {}", id, element.type, exception.getMessage());
            warnings.add("Invalid widget '" + id + "' (" + element.type + "): " + exception.getMessage());
            return;
        } catch (RuntimeException exception) {
            AnchorUI.LOGGER.error("Anchor UI widget factory failed: type='{}', id='{}'", element.type, id, exception);
            warnings.add("Widget factory failed for '" + id + "' (" + element.type + "): " + (exception.getMessage() == null || exception.getMessage().isBlank() ? exception.getClass().getSimpleName() : exception.getMessage()));
            return;
        }
        if (widget == null) {
            warnings.add("Widget factory returned null: type='" + element.type + "', id='" + id + "'");
            return;
        }

        if (settings.size.width > 0) {
            widget.setWidth(settings.size.width);
        }
        if (settings.size.height > 0) {
            widget.setHeight(settings.size.height);
        }
        widget.visible = widget.visible && !settings.hidden;
        PositionElement p = settings.position;
        PositionElement position = p.withReferences(relativeTo -> WidgetIds.reference(relativeTo, namespace));
        BoundCondition visibleWhen = BoundCondition.parse(element.settings, "visibleWhen", true);
        BoundCondition enabledWhen = BoundCondition.parse(element.settings, "enabledWhen", true, false);
        UiEventBindings events = UiEventBindings.compile(context, element.settings, "onClick", "onHoverEnter", "onHoverLeave", "onChange");
        bindChangeListener(widget, events, id, screen);
        widgetEventBindings.put(id, events);
        if (element.type.equals(WidgetTypeIds.BUTTON) || widget instanceof StateControlWidget) {
            selfDispatchingClicks.add(id);
        }
        widgetRegistry.attach(id, widget);
        boolean panel = widget instanceof PanelWidget;
        created.add(new ScreenWidget(id, widget, settings, position, context, visibleWhen, enabledWhen, widget.visible, widget.active, resolvedWidgetParents.get(id), panel && (WidgetContainers.clipChildren(element.settings) || settings.scroll.enabled()), panel ? WidgetContainers.group(element.settings) : null, panel ? settings.autoSize : ContainerLayout.AutoSize.NONE, panel ? settings.scroll : ContainerScroll.Config.NONE, widget.getWidth(), widget.getHeight()));
    }

    private void bindChangeListener(AbstractWidget widget, UiEventBindings events, String id, AnchorScreen screen) {
        if (widget instanceof UiChangeSource source) {
            source.setChangeListener(value -> {
                if (screen.isCurrentScreen() && widget.visible && widget.active) {
                    events.fire("onChange", id, value, itemPayload(id));
                }
            });
        }
    }

    JsonElement itemPayload(String id) {
        ItemContext context = widgetItemContexts.get(id);
        return context == null ? JsonNull.INSTANCE : context.value();
    }
}
