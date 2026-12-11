package com.ludwici.anchorui.client.gui;

import com.google.gson.JsonObject;
import com.google.gson.JsonArray;
import com.ludwici.anchorui.api.UiDocument;
import com.ludwici.anchorui.api.binding.BoundData;
import com.ludwici.anchorui.api.binding.DataBindingSpec;
import com.ludwici.anchorui.api.WidgetTypeIds;
import com.ludwici.anchorui.api.widget.WidgetContext;
import com.ludwici.anchorui.api.widget.ItemContext;
import com.ludwici.anchorui.api.widget.TemplateListExpander;
import com.ludwici.anchorui.api.widget.WidgetIds;
import com.ludwici.anchorui.client.UiResourceManager;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;

final class TemplateListController {
    private record State(BoundData items, WidgetContext context, JsonArray snapshot) {
    }

    private List<State> states = List.of();

    void clear() {
        states = List.of();
    }

    void declare(UiDocument document, WidgetContext context, Map<String, ItemContext> widgetItemContexts, Map<String, String> resolvedWidgetParents, BiConsumer<UiDocument.WidgetDefinition, String> declare) {
        List<State> listStates = new ArrayList<>();
        Map<String, JsonObject> resourceTemplates = null;
        int index = 0;
        for (UiDocument.WidgetDefinition element : document.entities) {
            String defaultId = element.type.getPath().replace('/', '_') + "_" + index;
            String id = element.id.isBlank() ? defaultId : element.id;
            declare.accept(element, id);
            if (element.type.equals(WidgetTypeIds.TEMPLATE_LIST)) {
                String listId = WidgetIds.id(id, document.namespace);
                JsonArray preview = context.screen() instanceof AnchorScreen screen ? screen.editorListPreview(listId) : null;
                JsonArray rows = preview;
                if (rows == null) {
                    BoundData items = BoundData.parse(element.settings, "items", new JsonArray(), DataBindingSpec.Kind.LIST);
                    rows = items.get(context).getAsJsonArray();
                    if (items.isBound()) {
                        listStates.add(new State(items, context, rows.deepCopy()));
                    }
                }
                if (resourceTemplates == null) {
                    resourceTemplates = UiResourceManager.INSTANCE.getDefinitions().exportForResolution();
                }
                for (TemplateListExpander.Entry row : TemplateListExpander.expand(element.settings, rows, listId, resourceTemplates, preview != null)) {
                    JsonObject settings = row.settings();
                    if (preview != null) {
                        for (String event : List.of("onClick", "onChange", "onHoverEnter", "onHoverLeave")) {
                            settings.remove(event);
                        }
                    }
                    UiDocument.WidgetDefinition rowElement = new UiDocument.WidgetDefinition(settings);
                    String rowId = WidgetIds.id(rowElement.id, document.namespace);
                    widgetItemContexts.put(rowId, row.itemContext());
                    if (row.parentId() != null) {
                        resolvedWidgetParents.put(rowId, row.parentId());
                    }
                    declare.accept(rowElement, rowId);
                }
            }
            index++;
        }
        states = List.copyOf(listStates);
    }

    boolean changed() {
        for (State state : states) {
            if (!state.items().get(state.context()).getAsJsonArray().equals(state.snapshot())) {
                return true;
            }
        }
        return false;
    }
}
