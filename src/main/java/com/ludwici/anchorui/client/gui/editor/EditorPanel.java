package com.ludwici.anchorui.client.gui.editor;

public final class EditorPanel {
    public record Placement(int x, int y, boolean collapsed) {
    }

    public record Position(int x, int y) {
    }

    private double mouseX;
    private double mouseY;
    private int startX;
    private int startY;

    public void start(double mouseX, double mouseY, int x, int y) {
        this.mouseX = mouseX;
        this.mouseY = mouseY;
        startX = x;
        startY = y;
    }

    public Position drag(double mouseX, double mouseY) {
        return new Position(startX + (int) Math.round(mouseX - this.mouseX), startY + (int) Math.round(mouseY - this.mouseY));
    }

    public static Position clamp(int x, int y, int width, int height, int panelWidth, int visibleHeight, boolean collapsed) {
        int minX = collapsed ? Math.min(0, 104 - panelWidth) : 0;
        int maxX = Math.max(minX, width - panelWidth);
        return new Position(Math.max(minX, Math.min(maxX, x)), Math.max(0, Math.min(Math.max(0, height - visibleHeight), y)));
    }
}
