package com.ludwici.anchorui.client.gui;

final class TextAlignment {
    private TextAlignment() {
    }

    static int vertical(String alignment, int available, int content) {
        int free = Math.max(0, available - content);
        return switch (alignment) {
            case "top" -> 0;
            case "bottom" -> free;
            default -> free / 2;
        };
    }
}
