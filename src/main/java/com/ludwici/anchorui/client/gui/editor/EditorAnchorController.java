package com.ludwici.anchorui.client.gui.editor;

import com.ludwici.anchorui.api.style.ElementAnchor;
import com.ludwici.anchorui.api.style.PositionElement;
import com.ludwici.anchorui.client.gui.editor.EditorInspector.AnchorAction;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.Supplier;

public final class EditorAnchorController {
    private static final List<String> CHOICES = Arrays.stream(ElementAnchor.values()).map(ElementAnchor::name).toList();

    public record Choice(List<String> options, String current) {
    }

    @FunctionalInterface
    public interface OpenChoice {
        void open(AnchorAction action, int row, String id, List<PositionElement.Constraint> values);
    }

    @FunctionalInterface
    public interface OpenInput {
        void open(String id, AnchorAction action, List<PositionElement.Constraint> values);
    }

    private final EditorTarget target;
    private final Consumer<String> status;

    public EditorAnchorController(EditorTarget target, Consumer<String> status) {
        this.target = target;
        this.status = status;
    }

    public boolean update(String id, List<PositionElement.Constraint> values) {
        boolean changed = target.setAnchors(id, values);
        status.accept(changed ? "" : target.layoutError());
        target.refresh();
        return changed;
    }

    public static Choice choices(AnchorAction action, String id, List<PositionElement.Constraint> values, List<String> parents) {
        PositionElement.Constraint entry = values.get(action.index());
        if ("point".equals(action.field()) || "anchor".equals(action.field())) {
            return new Choice(CHOICES, ("point".equals(action.field()) ? entry.point() : entry.anchor()).name());
        }
        List<String> options = new ArrayList<>();
        options.add("screen");
        for (String parent : parents) {
            if (!parent.equals(id) && !options.contains(parent)) {
                options.add(parent);
            }
        }
        String current = entry.relativeTo();
        if (!options.contains(current)) {
            options.add(current);
        }
        return new Choice(List.copyOf(options), current);
    }

    public boolean click(AnchorAction action, int row, String id, double mouseX, int panelRight, boolean shift, InspectorSections sections, IntConsumer focus, OpenChoice choice, OpenInput input) {
        if (action == null || id == null) {
            return false;
        }
        List<PositionElement.Constraint> values = target.anchors(id);
        if (action.index() >= 0) {
            focus.accept(action.index());
        }
        try {
            switch (action.field()) {
                case "add" -> {
                    if (update(id, AnchorInspectorControls.add(values))) {
                        focus.accept(values.size());
                        String section = "constraint:" + id + ":" + values.size();
                        if (!sections.expanded(section)) {
                            sections.toggle(section);
                        }
                    }
                }
                case "reset" -> {
                    boolean changed = target.resetAnchors(id);
                    status.accept(changed ? "" : target.layoutError());
                    if (changed) {
                        focus.accept(-1);
                    }
                    target.refresh();
                }
                case "delete" -> {
                    if (update(id, AnchorInspectorControls.remove(values, action.index()))) {
                        focus.accept(Math.min(action.index(), values.size() - 2));
                    }
                }
                case "point", "anchor", "relativeTo" -> choice.open(action, row, id, values);
                case "x", "y" -> {
                    int plus = EditorInspectorButton.anchorPlusX(panelRight);
                    int minus = EditorInspectorButton.anchorMinusX(panelRight);
                    if (mouseX >= minus && mouseX < minus + EditorInspectorButton.HITBOX_WIDTH) {
                        update(id, AnchorInspectorControls.step(values, action.index(), action.field(), shift ? -10 : -1));
                    } else if (mouseX >= plus && mouseX < plus + EditorInspectorButton.HITBOX_WIDTH) {
                        update(id, AnchorInspectorControls.step(values, action.index(), action.field(), shift ? 10 : 1));
                    } else {
                        input.open(id, action, values);
                    }
                }
                default -> {
                    return false;
                }
            }
        } catch (RuntimeException exception) {
            status.accept(exception.getMessage());
        }
        return true;
    }

    public void select(AnchorAction action, String id, String value, Supplier<String> selected) {
        if (id.equals(selected.get())) {
            try {
                update(id, AnchorInspectorControls.change(target.anchors(id), action.index(), action.field(), value));
            } catch (RuntimeException exception) {
                status.accept(exception.getMessage());
            }
        }
    }
}
