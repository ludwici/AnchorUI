package com.ludwici.anchorui.client.gui.editor;

import com.google.gson.JsonArray;
import com.ludwici.anchorui.api.layout.AnchorLayout;
import com.ludwici.anchorui.api.style.ElementAnchor;
import com.ludwici.anchorui.api.style.PositionElement;
import com.ludwici.anchorui.client.gui.editor.EditorInspector.AnchorAction;
import com.ludwici.anchorui.client.gui.editor.EditorInspector.AnimationAction;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class SharedEditorComponentsTest {
    @Test
    public void collapsedPanelCanReachEdgesAndExpansionClampsIt() {
        assertEquals(new EditorPanel.Position(-130, 73), EditorPanel.clamp(-400, 120, 320, 100, 234, 27, true));
        assertEquals(new EditorPanel.Position(0, 0), EditorPanel.clamp(-130, 73, 320, 100, 234, 168, false));
        EditorPanel panel = new EditorPanel();
        panel.start(20, 30, 60, 70);
        assertEquals(new EditorPanel.Position(65, 63), panel.drag(25, 23));
    }

    @Test
    public void hitTestingUsesReverseDrawOrderAndFiltersParents() {
        var first = new AnchorLayout.Bounds(0, 0, 20, 20);
        var second = new AnchorLayout.Bounds(4, 4, 10, 10);
        var zero = new AnchorLayout.Bounds(4, 4, 0, 0);
        var all = List.of(first, second, zero);
        assertEquals(second, EditorSelection.hit(all, value -> value, value -> true, 5, 5));
        assertEquals(first, EditorSelection.hit(all, value -> value, value -> value != second, 5, 5));
        assertNull(EditorSelection.hit(all, value -> value, value -> true, 20, 20));
    }

    @Test
    public void inspectorRowsAndClippingFollowScrollOffset() {
        assertEquals(30, EditorInspector.maximumScroll(5, 35));
        assertEquals(0, EditorInspector.maximumScroll(2, 35));
        assertEquals(2, EditorInspector.rowAt(20, 20, 26));
        assertEquals(-1, EditorInspector.rowAt(19, 20, 0));
        assertTrue(EditorInspector.fullyVisible(20, 11, 20, 31));
        assertFalse(EditorInspector.fullyVisible(21, 11, 20, 31));
    }

    @Test
    public void anchorChoicesRetainCurrentAndExcludeSelf() {
        var anchor = new PositionElement.Constraint(ElementAnchor.TOPLEFT, ElementAnchor.TOPLEFT, "demo:missing", 0, 0);
        var choice = EditorAnchorController.choices(new AnchorAction(0, "relativeTo"), "demo:self", List.of(anchor), List.of("screen", "demo:self", "demo:parent", "demo:parent"));
        assertEquals(List.of("screen", "demo:parent", "demo:missing"), choice.options());
        assertEquals("demo:missing", choice.current());
    }

    @Test
    public void animationActionsUseSameOperationsInBothEditors() {
        JsonArray tracks = new JsonArray();
        JsonArray added = EditorAnimationController.apply(tracks, new AnimationAction("add", -1));
        assertEquals(0, tracks.size());
        assertEquals(1, added.size());
        JsonArray duplicated = EditorAnimationController.apply(added, new AnimationAction("duplicate", 0));
        assertEquals(2, duplicated.size());
        assertEquals(1, EditorAnimationController.apply(duplicated, new AnimationAction("delete", 0)).size());
    }
}
