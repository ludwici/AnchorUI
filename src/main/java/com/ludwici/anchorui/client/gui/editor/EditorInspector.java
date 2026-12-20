package com.ludwici.anchorui.client.gui.editor;

import com.ludwici.anchorui.api.layout.AnchorLayout;
import com.ludwici.anchorui.api.widget.WidgetEditorRegistry;
import com.ludwici.anchorui.client.gui.ColorPickerColor;
import com.ludwici.anchorui.client.gui.NativeContainerScrollPanel;
import com.ludwici.anchorui.client.hud.AnchorHudManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.FormattedCharSequence;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public final class EditorInspector {
    public static final int LINE_HEIGHT = 13;
    public static final float SCALE = 0.83F;

    public record Row(FormattedCharSequence text, int color, AnchorHudManager.EditableProperty property, boolean modified, String vanillaParent, LayoutInspectorControls.Control layoutControl, AppearanceInspectorControls.Control appearanceControl) {
        public Row(FormattedCharSequence text, int color, AnchorHudManager.EditableProperty property, boolean modified, String vanillaParent) {
            this(text, color, property, modified, vanillaParent, null, null);
        }

        public Row(FormattedCharSequence text, int color, AnchorHudManager.EditableProperty property, boolean modified, String vanillaParent, LayoutInspectorControls.Control layoutControl) {
            this(text, color, property, modified, vanillaParent, layoutControl, null);
        }
    }

    public record AppearanceHitbox(AppearanceInspectorControls.Control control, int direction, int x, int y) {
        public boolean contains(double mouseX, double mouseY) {
            return EditorInspectorButton.contains(mouseX, mouseY, x, y);
        }
    }

    public record LayoutHitbox(LayoutInspectorControls.Control control, int direction, int x, int y) {
        public boolean contains(double mouseX, double mouseY) {
            return EditorInspectorButton.contains(mouseX, mouseY, x, y);
        }
    }

    public record ResetHitbox(AnchorHudManager.EditableProperty property, int x, int y) {
        public boolean contains(double mouseX, double mouseY) {
            return mouseX >= x && mouseX < x + EditorInspectorButton.SIZE && mouseY >= y && mouseY < y + EditorInspectorButton.SIZE;
        }
    }

    public record VanillaParentHitbox(String id, int x, int y, int width, int height) {
        public boolean contains(double mouseX, double mouseY) {
            return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
        }
    }

    public record AnchorAction(int index, String field) {
    }

    public record AnimationAction(String operation, int trackIndex) {
    }

    private final List<ResetHitbox> resetHitboxes = new ArrayList<>();
    private final List<LayoutHitbox> layoutHitboxes = new ArrayList<>();
    private final List<AppearanceHitbox> appearanceHitboxes = new ArrayList<>();
    private final List<VanillaParentHitbox> vanillaParentHitboxes = new ArrayList<>();
    private NativeContainerScrollPanel scrollBar;
    private int offset;

    public List<ResetHitbox> resetHitboxes() {
        return resetHitboxes;
    }

    public List<LayoutHitbox> layoutHitboxes() {
        return layoutHitboxes;
    }

    public List<AppearanceHitbox> appearanceHitboxes() {
        return appearanceHitboxes;
    }

    public List<VanillaParentHitbox> vanillaParentHitboxes() {
        return vanillaParentHitboxes;
    }

    public int offset() {
        return offset;
    }

    public void clearHitboxes() {
        resetHitboxes.clear();
        layoutHitboxes.clear();
        appearanceHitboxes.clear();
        vanillaParentHitboxes.clear();
    }

    public void resetScroll() {
        offset = 0;
        if (scrollBar != null) {
            scrollBar.setLogicalOffset(0);
        }
    }

    public void invalidateScrollBar() {
        scrollBar = null;
    }

    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (scrollBar == null || !scrollBar.mouseClicked(mouseX, mouseY, button)) {
            return false;
        }
        offset = scrollBar.logicalOffset();
        return true;
    }

    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (scrollBar == null || !scrollBar.isDraggingBar()) {
            return false;
        }
        scrollBar.mouseDragged(mouseX, mouseY, button, dragX, dragY);
        offset = scrollBar.logicalOffset();
        return true;
    }

    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (scrollBar == null || !scrollBar.isDraggingBar()) {
            return false;
        }
        scrollBar.mouseReleased(mouseX, mouseY, button);
        offset = scrollBar.logicalOffset();
        return true;
    }

    public void mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (scrollBar != null) {
            scrollBar.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
            offset = scrollBar.logicalOffset();
        }
    }

    public static int maximumScroll(int rows, int visibleHeight) {
        return Math.max(0, rows * LINE_HEIGHT - Math.max(1, visibleHeight));
    }

    public static int rowAt(double mouseY, int top, int offset) {
        return (int) Math.floor((mouseY - top + offset) / LINE_HEIGHT);
    }

    public static boolean fullyVisible(int y, int height, int top, int bottom) {
        return y >= top && y + height <= bottom;
    }

    public void render(GuiGraphics graphics, Font font, Minecraft minecraft, int panelX, int panelWidth, int top, int bottom, int mouseX, int mouseY, List<Row> lines, InspectorSections sections, Map<Integer, AnchorAction> anchors, boolean hud) {
        clearHitboxes();
        if (bottom <= top) {
            invalidateScrollBar();
            return;
        }
        int maxScroll = maximumScroll(lines.size(), bottom - top);
        offset = Math.max(0, Math.min(offset, maxScroll));
        updateScrollBar(minecraft, panelX, panelWidth, top, bottom, maxScroll, hud);
        int panelRight = panelX + panelWidth;
        graphics.enableScissor(panelX + 4, top, panelRight - 4, bottom);
        try {
            int y = top - offset;
            for (int index = 0; index < lines.size(); index++) {
                Row line = lines.get(index);
                if (y + LINE_HEIGHT > top && y < bottom) {
                    boolean header = sections.isHeaderRow(index);
                    if (!sections.isPlainRow(index)) {
                        boolean hovered = mouseX >= panelX + 5 && mouseX < panelRight - 7 && mouseY >= Math.max(y, top) && mouseY < Math.min(y + LINE_HEIGHT, bottom);
                        int background = header ? EditorTheme.SECTION : index % 2 == 0 ? EditorTheme.ROW : EditorTheme.ROW_ALT;
                        graphics.fill(panelX + 5, y, panelRight - 7, y + LINE_HEIGHT - 1, hovered && (header || line.property() != null || line.layoutControl() != null || line.appearanceControl() != null || anchors.containsKey(index)) ? EditorTheme.HOVER : background);
                    }
                    graphics.pose().pushPose();
                    graphics.pose().translate(panelX + 7, EditorInspectorButton.centeredTextInRow(y, LINE_HEIGHT, font.lineHeight, SCALE), 0);
                    graphics.pose().scale(SCALE, SCALE, 1.0F);
                    graphics.drawString(font, line.text(), 0, 0, line.color(), false);
                    graphics.pose().popPose();
                    int controlY = EditorInspectorButton.centeredInRow(y, LINE_HEIGHT);
                    AnchorAction anchor = anchors.get(index);
                    if (anchor != null && ("x".equals(anchor.field()) || "y".equals(anchor.field())) && fullyVisible(controlY, EditorInspectorButton.SIZE, top, bottom)) {
                        EditorInspectorButton.draw(graphics, font, "-", EditorInspectorButton.anchorMinusX(panelRight), controlY, EditorTheme.CONTROL, EditorTheme.TEXT, mouseX, mouseY);
                        EditorInspectorButton.draw(graphics, font, "+", EditorInspectorButton.anchorPlusX(panelRight), controlY, EditorTheme.CONTROL, EditorTheme.TEXT, mouseX, mouseY);
                    }
                    if (line.vanillaParent() != null && fullyVisible(y, LINE_HEIGHT, top, bottom)) {
                        vanillaParentHitboxes.add(new VanillaParentHitbox(line.vanillaParent(), panelX + 4, y, panelWidth - 8, LINE_HEIGHT));
                    }
                    if (line.layoutControl() != null) {
                        drawLayoutControl(graphics, line.layoutControl(), y, top, bottom, panelRight, font, mouseX, mouseY);
                    }
                    if (line.appearanceControl() != null) {
                        drawAppearanceControl(graphics, line.appearanceControl(), y, top, bottom, panelRight, font, mouseX, mouseY);
                    }
                    if (line.property() != null) {
                        int x = panelRight - 21;
                        int background = line.modified() ? EditorTheme.SELECTED : EditorTheme.ROW;
                        int foreground = line.modified() ? EditorTheme.ACCENT_TEXT : EditorTheme.DISABLED;
                        EditorInspectorButton.drawSquare(graphics, font, "R", x, controlY, background, foreground, mouseX, mouseY, line.modified());
                        if (line.modified() && fullyVisible(controlY, EditorInspectorButton.SIZE, top, bottom)) {
                            resetHitboxes.add(new ResetHitbox(line.property(), x, controlY));
                        }
                    }
                }
                y += LINE_HEIGHT;
            }
        } finally {
            graphics.disableScissor();
        }
        if (scrollBar != null) {
            scrollBar.render(graphics, 0, 0, 0);
        }
    }

    private void updateScrollBar(Minecraft minecraft, int panelX, int panelWidth, int top, int bottom, int maxScroll, boolean hud) {
        if (maxScroll <= 0 || bottom - top < 34 || panelWidth < 20) {
            scrollBar = null;
            offset = 0;
            return;
        }
        AnchorLayout.Bounds viewport = new AnchorLayout.Bounds(panelX + 4, top, panelWidth - 7, bottom - top);
        var skin = hud ? NativeContainerScrollPanel.HUD_INSPECTOR : NativeContainerScrollPanel.SCREEN_INSPECTOR;
        if (scrollBar == null || !scrollBar.matches(viewport, maxScroll, 23, 1.0, skin)) {
            scrollBar = new NativeContainerScrollPanel(minecraft, viewport, maxScroll, 23, 1.0, offset, skin);
        }
        offset = scrollBar.logicalOffset();
    }

    private void drawLayoutControl(GuiGraphics graphics, LayoutInspectorControls.Control control, int lineY, int top, int bottom, int panelRight, Font font, int inspectorMouseX, int inspectorMouseY) {
        int controlY = EditorInspectorButton.centeredInRow(lineY, LINE_HEIGHT);
        int first = panelRight - 79;
        int next = panelRight - 61;
        int reset = panelRight - 24;
        boolean choice = !LayoutInspectorControls.choices(control).isEmpty();
        boolean checkbox = control.booleanField();
        if (checkbox) {
            EditorInspectorCheckbox.render(graphics, next, controlY, Boolean.parseBoolean(control.value()), inspectorMouseX, inspectorMouseY);
        } else if (choice) {
            EditorInspectorButton.draw(graphics, font, "▼", next, controlY, EditorTheme.CONTROL, EditorTheme.TEXT, inspectorMouseX, inspectorMouseY);
        } else {
            EditorInspectorButton.draw(graphics, font, "-", first, controlY, EditorTheme.CONTROL, EditorTheme.TEXT, inspectorMouseX, inspectorMouseY);
            EditorInspectorButton.draw(graphics, font, "+", next, controlY, EditorTheme.CONTROL, EditorTheme.TEXT, inspectorMouseX, inspectorMouseY);
        }
        EditorInspectorButton.draw(graphics, font, "R", reset, controlY, control.modified() ? EditorTheme.SELECTED : EditorTheme.ROW, control.modified() ? EditorTheme.ACCENT_TEXT : EditorTheme.DISABLED, inspectorMouseX, inspectorMouseY, control.modified());
        if (controlY >= top && controlY + EditorInspectorButton.SIZE <= bottom) {
            if (!choice && !checkbox) {
                layoutHitboxes.add(new LayoutHitbox(control, -1, first, controlY));
            }
            layoutHitboxes.add(new LayoutHitbox(control, choice ? 2 : 1, next, controlY));
            if (control.modified()) {
                layoutHitboxes.add(new LayoutHitbox(control, 0, reset, controlY));
            }
        }
    }

    private void drawAppearanceControl(GuiGraphics graphics, AppearanceInspectorControls.Control control, int lineY, int top, int bottom, int panelRight, Font font, int inspectorMouseX, int inspectorMouseY) {
        int controlY = EditorInspectorButton.centeredInRow(lineY, LINE_HEIGHT);
        int left = panelRight - 79;
        int next = panelRight - 61;
        int reset = panelRight - 24;
        boolean choice = control.field().kind() == WidgetEditorRegistry.Kind.CHOICE;
        boolean checkbox = control.booleanField();
        boolean colorField = control.field().kind() == WidgetEditorRegistry.Kind.COLOR;
        if (checkbox) {
            EditorInspectorCheckbox.render(graphics, next, controlY, Boolean.parseBoolean(control.value()), inspectorMouseX, inspectorMouseY);
        } else if (colorField) {
            try {
                EditorInspectorButton.drawColor(graphics, next, controlY, ColorPickerColor.parse(control.value()));
            } catch (IllegalArgumentException exception) {
                EditorInspectorButton.drawColor(graphics, next, controlY, EditorTheme.INSET);
            }
        } else if (control.textual() || choice) {
            EditorInspectorButton.draw(graphics, font, choice ? "▼" : "E", next, controlY, EditorTheme.CONTROL, EditorTheme.TEXT, inspectorMouseX, inspectorMouseY);
        } else {
            EditorInspectorButton.draw(graphics, font, "-", left, controlY, EditorTheme.CONTROL, EditorTheme.TEXT, inspectorMouseX, inspectorMouseY);
            EditorInspectorButton.draw(graphics, font, "+", next, controlY, EditorTheme.CONTROL, EditorTheme.TEXT, inspectorMouseX, inspectorMouseY);
        }
        EditorInspectorButton.draw(graphics, font, "R", reset, controlY, control.modified() ? EditorTheme.SELECTED : EditorTheme.ROW, control.modified() ? EditorTheme.ACCENT_TEXT : EditorTheme.DISABLED, inspectorMouseX, inspectorMouseY, control.modified());
        if (controlY >= top && controlY + EditorInspectorButton.SIZE <= bottom) {
            if (!control.textual() && !choice && !checkbox) {
                appearanceHitboxes.add(new AppearanceHitbox(control, -1, left, controlY));
            }
            appearanceHitboxes.add(new AppearanceHitbox(control, choice ? 3 : control.textual() ? 2 : 1, next, controlY));
            if (control.modified()) {
                appearanceHitboxes.add(new AppearanceHitbox(control, 0, reset, controlY));
            }
        }
    }
}
