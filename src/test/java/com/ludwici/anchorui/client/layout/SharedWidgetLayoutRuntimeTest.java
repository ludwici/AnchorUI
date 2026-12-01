package com.ludwici.anchorui.client.layout;

import com.ludwici.anchorui.api.layout.ContainerScroll;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class SharedWidgetLayoutRuntimeTest {
    @Test
    public void onlyHiddenChildrenOfCollapsingParentsAreRemovedFromLayout() {
        Map<String, String> parents = Map.of("hidden", "collapse", "visible", "collapse", "reserved", "reserve", "nested", "hidden");
        assertEquals(Set.of("hidden"), WidgetLayoutRuntime.collapsedChildren(Set.of("hidden", "reserved", "nested"), parents, Set.of("collapse")));
    }

    @Test
    public void offsetsAreClampedAndRemovedWhenLimitsChange() {
        WidgetScrollController controller = new WidgetScrollController();
        controller.setLimits(Map.of("panel", new ContainerScroll.Limits(100, 200), "removed", new ContainerScroll.Limits(50, 50)));
        controller.restore(Map.of("panel", new ContainerScroll.Offset(80, 150), "removed", new ContainerScroll.Offset(40, 40), "missing", new ContainerScroll.Offset(5, 5)));
        Map<String, ContainerScroll.Offset> previous = controller.snapshot();
        controller.setLimits(Map.of("panel", new ContainerScroll.Limits(30, 90)));
        assertEquals(Map.of("panel", new ContainerScroll.Offset(30, 90)), controller.snapshot());
        assertEquals(new ContainerScroll.Offset(80, 150), previous.get("panel"));
        controller.clear();
        assertTrue(controller.snapshot().isEmpty());
    }

    @Test
    public void restoreAfterWidgetRebuildUsesNewLimits() {
        WidgetScrollController controller = new WidgetScrollController();
        controller.setLimits(Map.of("list", new ContainerScroll.Limits(0, 200)));
        controller.restore(Map.of("list", new ContainerScroll.Offset(0, 160)));
        var saved = controller.snapshot();
        controller.clear();
        controller.setLimits(Map.of("list", new ContainerScroll.Limits(0, 120)));
        controller.restore(saved);
        assertEquals(new ContainerScroll.Offset(0, 120), controller.snapshot().get("list"));
    }

    @Test
    public void wheelRespectsConfiguredAxesAndNativeScrollbarPosition() {
        var old = new ContainerScroll.Offset(40, 60);
        var limit = new ContainerScroll.Limits(100, 100);
        var both = new ContainerScroll.Config(true, true, 18);
        assertEquals(new ContainerScroll.Offset(22, 42), WidgetScrollController.wheelOffset(old, limit, both, 1, 1, null));
        assertEquals(new ContainerScroll.Offset(40, 13), WidgetScrollController.wheelOffset(old, limit, both, 0, 1, 13));
        var horizontal = new ContainerScroll.Config(true, false, 18);
        assertEquals(new ContainerScroll.Offset(22, 60), WidgetScrollController.wheelOffset(old, limit, horizontal, 0, 1, null));
        var vertical = new ContainerScroll.Config(false, true, 18);
        assertEquals(new ContainerScroll.Offset(40, 0), WidgetScrollController.wheelOffset(old, limit, vertical, 0, 10, null));
        assertEquals(new ContainerScroll.Offset(40, 60), WidgetScrollController.wheelOffset(old, limit, vertical, 1, 0, null));
    }

    @Test
    public void collapseDetectionDistinguishesUnchangedVisibilityFromNewOrRemovedChildren() {
        var ids = List.of("root", "child", "other");
        Map<String, String> parents = Map.of("child", "root", "other", "reserve");
        Set<String> collapsing = Set.of("root");
        assertFalse(WidgetLayoutRuntime.collapsedVisibilityChanged(ids, id -> id, parents::get, Set.of("child", "other")::contains, collapsing, Set.of("child")));
        assertTrue(WidgetLayoutRuntime.collapsedVisibilityChanged(ids, id -> id, parents::get, Set.of("other")::contains, collapsing, Set.of("child")));
        assertTrue(WidgetLayoutRuntime.collapsedVisibilityChanged(ids, id -> id, parents::get, Set.of("child")::contains, collapsing, Set.of()));
        assertFalse(WidgetLayoutRuntime.collapsedVisibilityChanged(ids, id -> id, parents::get, id -> true, Set.of(), Set.of()));
    }
}
