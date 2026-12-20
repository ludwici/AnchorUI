package com.ludwici.anchorui.client.gui.editor;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

public class EditorThemeTest {
    @Test
    public void importantLabelsHaveReadableContrast() {
        assertContrast(EditorTheme.TEXT, EditorTheme.PANEL, 4.5);
        assertContrast(EditorTheme.TEXT, EditorTheme.CONTROL, 4.5);
        assertContrast(EditorTheme.TEXT, EditorTheme.PRIMARY, 4.5);
        assertContrast(EditorTheme.TEXT, EditorTheme.PRIMARY_HOVER, 4.5);
        assertContrast(EditorTheme.MUTED, EditorTheme.SECTION, 4.5);
        assertContrast(EditorTheme.MUTED, EditorTheme.HOVER, 4.5);
        assertContrast(EditorTheme.ACCENT, EditorTheme.ROW_ALT, 4.5);
        assertContrast(EditorTheme.ACCENT_TEXT, EditorTheme.SELECTED, 4.5);
        assertContrast(EditorTheme.ERROR, EditorTheme.DANGER_HOVER, 4.5);
        assertContrast(EditorTheme.DISABLED, EditorTheme.ROW, 3.0);
    }

    private static void assertContrast(int foreground, int background, double minimum) {
        double first = luminance(foreground);
        double second = luminance(background);
        double ratio = (Math.max(first, second) + 0.05) / (Math.min(first, second) + 0.05);
        assertTrue(ratio >= minimum, "Contrast ratio: " + ratio);
    }

    private static double luminance(int color) {
        return 0.2126 * linear((color >> 16) & 255) + 0.7152 * linear((color >> 8) & 255) + 0.0722 * linear(color & 255);
    }

    private static double linear(int channel) {
        double value = channel / 255.0;
        return value <= 0.04045 ? value / 12.92 : Math.pow((value + 0.055) / 1.055, 2.4);
    }
}
