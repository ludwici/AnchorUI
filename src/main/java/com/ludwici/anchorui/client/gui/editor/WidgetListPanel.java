package com.ludwici.anchorui.client.gui.editor;

import com.ludwici.anchorui.api.layout.AnchorLayout;
import com.ludwici.anchorui.client.gui.NativeContainerScrollPanel;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.HashSet;
import java.util.Set;

public final class WidgetListPanel {
    public record Entry(String id, boolean visible, boolean readOnly, String type, String containerParent, String displayName) {
        public Entry(String id, boolean visible, boolean readOnly, String type, String containerParent) {
            this(id, visible, readOnly, type, containerParent, null);
        }

        public Entry(String id, boolean visible, boolean readOnly) {
            this(id, visible, readOnly, "", null);
        }
    }

    private record Row(Entry entry, int group, String header, int depth, boolean hasChildren) {
        private boolean heading() {
            return entry == null;
        }
    }

    private static final int HEADER_HEIGHT = 21;
    private static final int MIN_EXPANDED_HEIGHT = 64;
    private static final int SCREEN_MARGIN = 8;
    private static final int COLLAPSED_WIDTH = 100;
    private static final int FOOTER_HEIGHT = 17;
    private static final int ROW_HEIGHT = 17;
    private static final int GROUP_HEIGHT = ROW_HEIGHT;
    private static final int TREE_STEP = 24;
    private static final int TREE_GUIDE_COLOR = EditorTheme.BORDER;
    private record PanelPlacement(int x, int y, boolean collapsed) {
    }
    private static PanelPlacement savedPlacement;

    static void resetSessionPlacementForTests() {
        savedPlacement = null;
    }
    private static final int SELECTED_COLOR = EditorTheme.ACCENT_TEXT;
    private static final int VANILLA_COLOR = EditorTheme.ACCENT;
    private static final int OWN_COLOR = EditorTheme.TEXT;
    private static final int OTHER_COLOR = EditorTheme.MUTED;

    private final String currentNamespace;
    private int x = 8;
    private int y = 8;
    private int width = 214;
    private int height = 300;
    private int preferredHeight = 300;
    private int scroll;
    private NativeContainerScrollPanel scrollBar;
    private double previousScrollMouseY;
    private int viewportWidth;
    private int viewportHeight;
    private int startX;
    private int startY;
    private double dragStartX;
    private double dragStartY;
    private boolean dragging;
    private boolean collapsed = true;
    private boolean placementInitialized;
    private final Set<Integer> collapsedGroups = new HashSet<>();
    private final Set<String> collapsedContainers = new HashSet<>();
    private boolean rowsDirty = true;
    private List<Entry> cachedEntries = List.of();
    private List<Row> cachedRows = List.of();

    public WidgetListPanel(String currentNamespace) {
        this.currentNamespace = currentNamespace;
    }

    public void resize(int guiWidth, int guiHeight) {
        viewportWidth = guiWidth;
        viewportHeight = guiHeight;
        width = Math.min(224, Math.max(120, guiWidth / 3));
        preferredHeight = Math.min(360, Math.max(MIN_EXPANDED_HEIGHT, guiHeight - SCREEN_MARGIN * 2));
        if (!placementInitialized) {
            if (savedPlacement != null) {
                x = savedPlacement.x();
                y = savedPlacement.y();
                collapsed = savedPlacement.collapsed();
            }
            placementInitialized = true;
        }
        clampPosition();
        updateHeight();
        rememberPosition();
    }

    private void updateHeight() {
        height = Math.min(preferredHeight, Math.max(HEADER_HEIGHT + FOOTER_HEIGHT + 1, viewportHeight - y - SCREEN_MARGIN));
    }

    private void clampPosition() {
        int maxX = Math.max(0, viewportWidth - visibleWidth());
        int maxY = Math.max(0, viewportHeight - (collapsed ? HEADER_HEIGHT : MIN_EXPANDED_HEIGHT + SCREEN_MARGIN));
        x = Math.max(0, Math.min(x, maxX));
        y = Math.max(0, Math.min(y, maxY));
    }

    private void rememberPosition() {
        savedPlacement = new PanelPlacement(x, y, collapsed);
    }

    public boolean contains(double mouseX, double mouseY) {
        return mouseX >= x && mouseX < x + visibleWidth() && mouseY >= y && mouseY < y + visibleHeight();
    }

    public boolean isCollapsed() {
        return collapsed;
    }

    public void setCollapsed(boolean value) {
        collapsed = value;
        dragging = false;
        if (collapsed && scrollBar != null && scrollBar.isDraggingBar()) {
            scrollBar.mouseReleased(0, 0, GLFW.GLFW_MOUSE_BUTTON_LEFT);
        }
        clampPosition();
        updateHeight();
        rememberPosition();
    }

    public boolean overlaps(int left, int top, int right, int bottom) {
        return x < right && x + visibleWidth() > left && y < bottom && y + visibleHeight() > top;
    }

    public boolean isGroupCollapsed(int group) {
        return collapsedGroups.contains(group);
    }

    public boolean beginClick(double mouseX, double mouseY, int button, List<Entry> entries) {
        if (!contains(mouseX, mouseY)) {
            return false;
        }
        if (button != GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            return true;
        }
        if (mouseY < y + HEADER_HEIGHT) {
            if (mouseX >= x + visibleWidth() - 27) {
                setCollapsed(!collapsed);
                return true;
            }
            dragging = true;
            startX = x;
            startY = y;
            dragStartX = mouseX;
            dragStartY = mouseY;
            return true;
        }

        if (!collapsed && mouseY < y + height - FOOTER_HEIGHT) {
            ensureScrollBar(rows(entries));
            if (scrollBar != null && scrollBar.mouseClicked(mouseX, mouseY, button)) {
                previousScrollMouseY = mouseY;
                return true;
            }
            Row row = rowAt(mouseY, entries);
            if (row != null && row.heading()) {
                if (!collapsedGroups.add(row.group())) {
                    collapsedGroups.remove(row.group());
                }
                rowsDirty = true;
                ensureScrollBar(rows(entries));
            } else if (row != null && row.hasChildren()
                    && mouseX >= x + 8 + hierarchyIndent(row.depth())
                    && mouseX < x + 24 + hierarchyIndent(row.depth())) {
                if (!collapsedContainers.add(row.entry().id())) {
                    collapsedContainers.remove(row.entry().id());
                }
                rowsDirty = true;
                ensureScrollBar(rows(entries));
            }
        }
        return true;
    }

    public boolean dragged(double mouseX, double mouseY, int button) {
        if (scrollBar != null && scrollBar.isDraggingBar()) {
            boolean moved = scrollBar.mouseDragged(mouseX, mouseY, button, 0, mouseY - previousScrollMouseY);
            previousScrollMouseY = mouseY;
            scroll = scrollBar.logicalOffset();
            return moved;
        }
        if (!dragging || button != GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            return false;
        }
        x = startX + (int) Math.round(mouseX - dragStartX);
        y = startY + (int) Math.round(mouseY - dragStartY);
        clampPosition();
        updateHeight();
        rememberPosition();
        return true;
    }

    public boolean released(int button) {
        if (scrollBar != null && scrollBar.isDraggingBar()) {
            scrollBar.mouseReleased(0, 0, button);
            scroll = scrollBar.logicalOffset();
            return true;
        }
        if (!dragging || button != GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            return false;
        }
        dragging = false;
        return true;
    }

    public boolean scroll(double mouseX, double mouseY, double scrollY, List<Entry> entries) {
        if (collapsed || !contains(mouseX, mouseY)) {
            return false;
        }
        ensureScrollBar(rows(entries));
        if (scrollBar != null) {
            scrollBar.mouseScrolled(mouseX, mouseY, 0, scrollY);
            scroll = scrollBar.logicalOffset();
        }
        return true;
    }

    public Entry entryAt(double mouseX, double mouseY, List<Entry> entries) {
        if (!contains(mouseX, mouseY) || mouseY < y + HEADER_HEIGHT
                || mouseY >= y + height - FOOTER_HEIGHT) {
            return null;
        }
        Row row = rowAt(mouseY, entries);
        if (row == null || row.heading()) {
            return null;
        }
        if (row.hasChildren() && mouseX >= x + 8 + hierarchyIndent(row.depth())
                && mouseX < x + 24 + hierarchyIndent(row.depth())) {
            return null;
        }
        return row.entry();
    }

    private int visibleHeight() {
        return collapsed ? HEADER_HEIGHT : height;
    }

    private int visibleWidth() {
        return collapsed ? Math.min(COLLAPSED_WIDTH, width) : width;
    }

    private Row rowAt(double mouseY, List<Entry> entries) {
        ensureScrollBar(rows(entries));
        int pointerY = (int) mouseY - y - HEADER_HEIGHT + scroll;
        int index = pointerY / ROW_HEIGHT;
        List<Row> visibleRows = rows(entries);
        return pointerY >= 0 && index < visibleRows.size() ? visibleRows.get(index) : null;
    }

    public void render(GuiGraphics graphics, Font font, int mouseX, int mouseY, List<Entry> entries, String selected, boolean choosingParent) {
        List<Row> rows = rows(entries);
        ensureScrollBar(rows);
        EditorTheme.panel(graphics, x, y, visibleWidth(), visibleHeight(), HEADER_HEIGHT);
        String title = collapsed ? "Widgets" : "Widgets (" + entries.size() + ")";
        graphics.drawString(font, Component.literal(title).withStyle(ChatFormatting.BOLD), x + 7, y + 7, EditorTheme.TEXT, false);
        int collapseX = x + visibleWidth() - 25;
        boolean collapseHover = mouseX >= collapseX && mouseX < x + visibleWidth() && mouseY >= y && mouseY < y + HEADER_HEIGHT;
        EditorTheme.frame(graphics, collapseX, y + 3, 19, 15, collapseHover ? EditorTheme.HOVER : EditorTheme.CONTROL, collapseHover ? EditorTheme.ACCENT : EditorTheme.BORDER);
        EditorTheme.centered(graphics, font, collapsed ? "+" : "-", collapseX, y + 3, 19, 15, EditorTheme.MUTED);
        if (collapsed) {
            return;
        }

        int top = y + HEADER_HEIGHT;
        int bottom = y + height - FOOTER_HEIGHT;
        graphics.enableScissor(x + 2, top, x + width - 3, bottom);
        try {
            int first = Math.max(0, scroll / ROW_HEIGHT);
            int last = Math.min(rows.size(), (scroll + bottom - top) / ROW_HEIGHT + 2);
            for (int index = first; index < last; index++) {
                Row row = rows.get(index);
                int lineY = top + index * ROW_HEIGHT - scroll;
                if (lineY + ROW_HEIGHT > top && lineY < bottom) {
                    if (row.heading()) {
                        boolean groupHovered = mouseX >= x + 3 && mouseX < x + width - 4 && mouseY >= Math.max(top, lineY) && mouseY < Math.min(bottom, lineY + ROW_HEIGHT);
                        graphics.fill(x + 3, lineY, x + width - 4, lineY + ROW_HEIGHT - 1, groupHovered ? EditorTheme.HOVER : EditorTheme.SECTION);
                        String groupTitle = (collapsedGroups.contains(row.group()) ? "[+] " : "[-] ") + row.header();
                        graphics.drawString(font, font.plainSubstrByWidth(groupTitle, width - 18), x + 8, lineY + 4, color(row.group()), false);
                    } else {
                        Entry entry = row.entry();
                        boolean chosen = entry.id().equals(selected);
                        boolean hovering = mouseX >= x + 3 && mouseX < x + width - 4
                                && mouseY >= Math.max(top, lineY) && mouseY < Math.min(bottom, lineY + ROW_HEIGHT);
                        if (chosen || hovering) {
                            if (chosen) {
                                EditorTheme.frame(graphics, x + 3, lineY, width - 8, ROW_HEIGHT - 1, EditorTheme.SELECTED, EditorTheme.ACCENT);
                            } else {
                                graphics.fill(x + 3, lineY, x + width - 5, lineY + ROW_HEIGHT - 1, EditorTheme.HOVER);
                            }
                        }
                        int tint = chosen ? SELECTED_COLOR : entry.visible() ? color(row.group()) : EditorTheme.DISABLED;
                        renderHierarchyGuides(graphics, rows, index, lineY);
                        int indentation = hierarchyIndent(row.depth());
                        int textX = x + 15 + indentation + (row.hasChildren() ? 10 : 0);
                        if (row.hasChildren()) {
                            graphics.drawString(font, collapsedContainers.contains(entry.id()) ? ">" : "v", x + 11 + indentation, lineY + 4, tint, false);
                        }
                        graphics.fill(textX - 3, lineY + 5, textX, lineY + 12, tint);
                        String local = entry.id().substring(entry.id().indexOf(':') + 1);
                        String label = entry.displayName() == null ? local.substring(local.lastIndexOf('/') + 1) : entry.displayName();
                        String prefix = widgetPrefix(entry.type());
                        label = font.plainSubstrByWidth(prefix + label, width - (textX - x) - 16);
                        graphics.drawString(font, label, textX + 4, lineY + 4, tint, false);
                    }
                }
            }
        } finally {
            graphics.disableScissor();
        }
        graphics.fill(x + 1, bottom, x + width - 1, y + height - 1, EditorTheme.HEADER);
        graphics.fill(x + 1, bottom, x + width - 1, bottom + 1, EditorTheme.DIVIDER);
        graphics.drawString(font, choosingParent ? "Click a parent ID" : "Click to select | Scroll", x + 6, bottom + 5, EditorTheme.MUTED, false);

        if (scrollBar != null) {
            scrollBar.render(graphics, mouseX, mouseY, 0);
        }

        Entry hovered = entryAt(mouseX, mouseY, entries);
        if (hovered != null) {
            graphics.renderTooltip(font, Component.literal(hovered.id() + (hovered.type().isEmpty() ? "" : " [" + hovered.type() + "]") + (hovered.readOnly() ? " (read-only)" : "")), mouseX, mouseY);
        }
    }

    static int hierarchyIndent(int depth) {
        return Math.min(120, Math.max(0, depth) * TREE_STEP);
    }

    private boolean hasFollowingSibling(List<Row> rows, int index, int depth) {
        int group = rows.get(index).group();
        for (int nextIndex = index + 1; nextIndex < rows.size(); nextIndex++) {
            Row next = rows.get(nextIndex);
            if (next.heading() || next.group() != group || next.depth() < depth) {
                return false;
            }
            if (next.depth() == depth) {
                return true;
            }
        }
        return false;
    }

    private void renderHierarchyGuides(GuiGraphics graphics, List<Row> rows, int index, int lineY) {
        Row row = rows.get(index);
        if (row.depth() > 0) {
            int middleY = lineY + ROW_HEIGHT / 2;
            for (int level = 1; level <= row.depth(); level++) {
                int guideX = x + 14 + hierarchyIndent(level - 1);
                boolean hasNext = hasFollowingSibling(rows, index, level);
                if (level < row.depth()) {
                    if (hasNext) {
                        graphics.fill(guideX, lineY, guideX + 1, lineY + ROW_HEIGHT, TREE_GUIDE_COLOR);
                    }
                    continue;
                }
                graphics.fill(guideX, lineY, guideX + 1, hasNext ? lineY + ROW_HEIGHT : middleY + 1, TREE_GUIDE_COLOR);
                graphics.fill(guideX, middleY, x + 12 + hierarchyIndent(row.depth()), middleY + 1, TREE_GUIDE_COLOR);
            }
        }
        if (row.hasChildren() && index + 1 < rows.size()) {
            Row next = rows.get(index + 1);
            if (!next.heading() && next.group() == row.group() && next.depth() > row.depth()) {
                int guideX = x + 14 + hierarchyIndent(row.depth());
                graphics.fill(guideX, lineY + ROW_HEIGHT / 2, guideX + 1, lineY + ROW_HEIGHT, TREE_GUIDE_COLOR);
            }
        }
    }

    private void ensureScrollBar(List<Row> rows) {
        int top = y + HEADER_HEIGHT;
        int bottom = y + height - FOOTER_HEIGHT;
        int max = maxScroll(rows);
        if (max <= 0 || bottom - top < 34 || width <= 16) {
            scrollBar = null;
            scroll = 0;
            return;
        }
        AnchorLayout.Bounds viewport = new AnchorLayout.Bounds(x + 3, top, width - 6, bottom - top);
        if (scrollBar == null || !scrollBar.matches(viewport, max, ROW_HEIGHT * 2, 1.0, NativeContainerScrollPanel.WIDGET_LIST)) {
            scrollBar = new NativeContainerScrollPanel(Minecraft.getInstance(), viewport, max, ROW_HEIGHT * 2, 1.0, scroll, NativeContainerScrollPanel.WIDGET_LIST);
        }
        scroll = scrollBar.logicalOffset();
    }

    private List<Row> rows(List<Entry> entries) {
        if (!rowsDirty && entries.equals(cachedEntries)) {
            return cachedRows;
        }
        Map<String, Entry> byId = new LinkedHashMap<>();
        Map<String, String> parents = new LinkedHashMap<>();
        for (Entry entry : entries) {
            byId.putIfAbsent(entry.id(), entry);
            if (entry.containerParent() != null) {
                parents.put(entry.id(), entry.containerParent());
            }
        }
        List<Row> result = new ArrayList<>();
        int previousGroup = -1;
        for (EditorWidgetOrder.Node node : EditorWidgetOrder.hierarchy(byId.keySet(), currentNamespace, parents, collapsedContainers)) {
            int group = EditorWidgetOrder.group(node.id(), currentNamespace);
            if (group != previousGroup) {
                String heading = switch (group) {
                    case 0 -> "VANILLA";
                    case 1 -> currentNamespace == null ? "HUD WIDGETS" : "CURRENT: " + currentNamespace;
                    default -> "OTHER MODS";
                };
                result.add(new Row(null, group, heading, 0, false));
                previousGroup = group;
            }
            if (!collapsedGroups.contains(group)) {
                result.add(new Row(byId.get(node.id()), group, null, node.depth(), node.hasChildren()));
            }
        }
        cachedEntries = List.copyOf(entries);
        cachedRows = List.copyOf(result);
        rowsDirty = false;
        return cachedRows;
    }

    private static String widgetPrefix(String type) {
        if (type.endsWith(":panel") || type.endsWith(":container")) {
            return "[P] ";
        }
        if (type.endsWith(":button")) {
            return "[B] ";
        }
        if (type.endsWith(":text")) {
            return "[T] ";
        }
        if (type.endsWith(":progress")) {
            return "[=] ";
        }
        if (type.endsWith(":image") || type.endsWith(":texture")) {
            return "[I] ";
        }
        if (type.endsWith(":template_list") || type.endsWith(":data_list")) {
            return "[L] ";
        }
        if (type.endsWith(":color_picker")) {
            return "[C] ";
        }
        if (type.endsWith(":checkbox") || type.endsWith(":switch")) {
            return "[C] ";
        }
        if (type.endsWith(":select") || type.endsWith(":tabs")) {
            return "[S] ";
        }
        if (type.endsWith(":item") || type.endsWith(":model")) {
            return "[M] ";
        }
        return "";
    }

    private int contentHeight(List<Row> rows) {
        return rows.size() * ROW_HEIGHT;
    }

    private int maxScroll(List<Row> rows) {
        return Math.max(0, contentHeight(rows) - Math.max(0, height - HEADER_HEIGHT - FOOTER_HEIGHT));
    }

    private static int color(int group) {
        return switch (group) {
            case 0 -> VANILLA_COLOR;
            case 1 -> OWN_COLOR;
            default -> OTHER_COLOR;
        };
    }
}
