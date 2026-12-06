package com.ludwici.anchorui.client.gui.editor;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class EditorInspectorChromeTest {
    @Test
    public void sharedHeaderActionsTabsAndContentDoNotOverlap() {
        assertEquals(EditorInspectorChrome.HEADER_HEIGHT, EditorInspectorChrome.ADD_TOP);
        assertTrue(EditorInspectorChrome.ADD_TOP + EditorInspectorChrome.BUTTON_HEIGHT <= EditorInspectorChrome.ACTION_TOP);
        assertTrue(EditorInspectorChrome.ACTION_TOP + EditorInspectorChrome.BUTTON_HEIGHT <= EditorInspectorChrome.TABS_TOP);
        assertTrue(EditorInspectorChrome.TABS_TOP + EditorInspectorTabs.height() <= EditorInspectorChrome.CONTENT_TOP);
        int x = 12;
        int y = 8;
        int width = EditorInspectorChrome.WIDTH;
        var tabs = new EditorInspectorTabs();
        int styleX = x + 7 + 2 * ((width - 14 - 8) / 5 + 2) + 5;
        int styleY = y + EditorInspectorChrome.TABS_TOP + 4;
        assertFalse(EditorInspectorChrome.collapseHit(styleX, styleY, x, y, width));
        assertTrue(EditorInspectorChrome.clickTabs(tabs, styleX, styleY, x, y, width));
        assertEquals(EditorInspectorTabs.Page.STYLE, tabs.selected());
        assertFalse(EditorInspectorChrome.clickTabs(tabs, styleX, y + EditorInspectorChrome.ACTION_TOP + 4, x, y, width));
        assertTrue(EditorInspectorChrome.collapseHit(x + width - 15, y + 10, x, y, width));
    }
}
