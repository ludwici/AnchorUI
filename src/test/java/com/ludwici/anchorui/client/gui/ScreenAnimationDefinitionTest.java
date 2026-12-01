package com.ludwici.anchorui.client.gui;

import com.ludwici.anchorui.api.widget.WidgetContext;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class ScreenAnimationDefinitionTest {
    @Test
    public void reuseRequiresSameContextAndDefinitions() {
        WidgetContext context = new WidgetContext(null, null, null);
        WidgetContext recreated = new WidgetContext(null, null, null);
        var old = new ScreenAnimations.Definition("defaults", "local", context);
        assertTrue(new ScreenAnimations.Definition("defaults", "local", context).matches(old));
        assertFalse(new ScreenAnimations.Definition("defaults", "local", recreated).matches(old));
        assertFalse(new ScreenAnimations.Definition("changed", "local", context).matches(old));
        assertFalse(new ScreenAnimations.Definition("defaults", "changed", context).matches(old));
    }
}
