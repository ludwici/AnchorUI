package com.ludwici.anchorui.client.gui;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

public class TextAlignmentTest {
    @Test
    public void verticalOffsetsRespectContentAndAvailableHeight() {
        assertEquals(0, TextAlignment.vertical("top", 30, 10));
        assertEquals(10, TextAlignment.vertical("middle", 30, 10));
        assertEquals(20, TextAlignment.vertical("bottom", 30, 10));
        assertEquals(0, TextAlignment.vertical("bottom", 8, 10));
    }
}
