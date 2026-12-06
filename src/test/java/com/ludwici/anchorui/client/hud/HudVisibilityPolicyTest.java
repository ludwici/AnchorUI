package com.ludwici.anchorui.client.hud;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class HudVisibilityPolicyTest {
    @Test
    public void keepsHudVisibleInGameAndOrdinaryMenus() {
        assertTrue(HudVisibilityPolicy.shouldRender(true, false, false));
    }

    @Test
    public void hidesRuntimeHudForEditorF1AndMissingWorld() {
        assertFalse(HudVisibilityPolicy.shouldRender(true, false, true));
        assertFalse(HudVisibilityPolicy.shouldRender(true, true, false));
        assertFalse(HudVisibilityPolicy.shouldRender(true, true, true));
        assertFalse(HudVisibilityPolicy.shouldRender(false, false, false));
    }
}
