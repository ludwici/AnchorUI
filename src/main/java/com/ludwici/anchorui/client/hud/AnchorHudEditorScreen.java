package com.ludwici.anchorui.client.hud;

import com.google.gson.JsonObject;
import com.google.gson.JsonArray;
import com.ludwici.anchorui.client.gui.editor.AnimationInspectorControls;
import com.ludwici.anchorui.client.gui.editor.EditorTheme;
import com.ludwici.anchorui.client.gui.editor.EditorButton;
import com.ludwici.anchorui.api.layout.AnchorLayout;
import com.ludwici.anchorui.api.layout.WidgetContainers;
import com.ludwici.anchorui.KeyRegistry;
import com.ludwici.anchorui.client.gui.editor.WidgetListPanel;
import com.ludwici.anchorui.client.gui.editor.LayoutInspectorControls;
import com.ludwici.anchorui.client.gui.editor.EditorDropdown;
import com.ludwici.anchorui.client.gui.editor.EditorInspector;
import com.ludwici.anchorui.client.gui.editor.EditorSelection;
import com.ludwici.anchorui.client.gui.editor.EditorInspectorRows;
import com.ludwici.anchorui.client.gui.editor.EditorTarget;
import com.ludwici.anchorui.client.gui.editor.EditorPanel;
import com.ludwici.anchorui.client.gui.editor.EditorInspectorChrome;
import com.ludwici.anchorui.client.gui.editor.EditorAnchorController;
import com.ludwici.anchorui.client.gui.editor.EditorAnimationController;
import com.ludwici.anchorui.client.gui.editor.EditorPropertyController;
import com.ludwici.anchorui.client.gui.editor.EditorInspector.Row;
import com.ludwici.anchorui.client.gui.editor.EditorInspector.AppearanceHitbox;
import com.ludwici.anchorui.client.gui.editor.EditorInspector.LayoutHitbox;
import com.ludwici.anchorui.client.gui.editor.EditorInspector.ResetHitbox;
import com.ludwici.anchorui.client.gui.editor.EditorInspector.AnchorAction;
import com.ludwici.anchorui.client.gui.editor.EditorInspector.AnimationAction;
import com.ludwici.anchorui.client.gui.editor.EditorInspector.VanillaParentHitbox;
import com.ludwici.anchorui.api.style.ElementAnchor;
import com.ludwici.anchorui.api.style.PositionElement;
import com.ludwici.anchorui.client.gui.editor.AppearanceInspectorControls;
import com.ludwici.anchorui.client.gui.editor.InspectorSections;
import com.ludwici.anchorui.client.gui.editor.EditorInspectorTabs;
import com.ludwici.anchorui.client.gui.editor.EditorDiagnostics;
import com.ludwici.anchorui.client.gui.editor.AnchorInspectorRows;
import com.ludwici.anchorui.client.gui.editor.AnchorInspectorControls;
import com.ludwici.anchorui.client.gui.editor.EditorAnchorGuide;
import com.ludwici.anchorui.client.UiResourceManager;
import com.ludwici.anchorui.client.gui.editor.EditorInspectorButton;
import com.ludwici.anchorui.client.gui.editor.EditorExitConfirmation;
import com.ludwici.anchorui.client.gui.editor.EditorValueDialog;
import com.ludwici.anchorui.client.gui.editor.EditorListPreviewControls;
import com.ludwici.anchorui.client.gui.editor.EditorWidgetCreation;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.HashMap;
import java.util.Map;
import java.util.Locale;

public final class AnchorHudEditorScreen extends Screen {
    private static final int SELECTED_COLOR = EditorTheme.CANVAS_SELECTION;
    private static final int NORMAL_COLOR = EditorTheme.CANVAS_BOUNDS;
    private static final int HIDDEN_COLOR = EditorTheme.CANVAS_INACTIVE;
    private static final int PARENT_COLOR = EditorTheme.CANVAS_TARGET;
    private static final int SNAP_GUIDE_COLOR = EditorTheme.CANVAS_GUIDE;
    private static final int VANILLA_COLOR = EditorTheme.CANVAS_VANILLA;
    private static final int VANILLA_INACTIVE_COLOR = EditorTheme.CANVAS_INACTIVE;
    private static final int PANEL_WIDTH = EditorInspectorChrome.WIDTH;
    private static final int BUTTON_HEIGHT = EditorInspectorChrome.BUTTON_HEIGHT;
    private static final int INSPECTOR_LINE_HEIGHT = EditorInspector.LINE_HEIGHT;
    private static final float INSPECTOR_SCALE = EditorInspector.SCALE;
    private static final int RESET_SIZE = 11;
    private static EditorPanel.Placement savedPlacement;

    private final Map<Integer, AnimationAction> animationActions = new HashMap<>();
    private final Map<Integer, AnchorAction> anchorActions = new HashMap<>();

    private final AnchorHudManager manager = AnchorHudManager.INSTANCE;
    private final WidgetListPanel widgetList = new WidgetListPanel(null);
    private List<AnchorHudManager.HudHandle> frameHandles = List.of();
    private List<VanillaHudGeometry.Reference> frameVanillaHandles = List.of();
    private List<WidgetListPanel.Entry> frameEntries = List.of();
    private final List<Button> controls = new ArrayList<>();
    private final EditorDropdown editorDropdown = new EditorDropdown();
    private final EditorInspector inspector = new EditorInspector();
    private final EditorTarget editorTarget = new EditorTarget() {
        @Override
        public List<PositionElement.Constraint> anchors(String id) {
            return manager.getAnchorConstraints(id);
        }

        @Override
        public boolean setAnchors(String id, List<PositionElement.Constraint> values) {
            return manager.setPreviewAnchorConstraints(id, values);
        }

        @Override
        public boolean resetAnchors(String id) {
            return manager.resetPreviewAnchorConstraints(id);
        }

        @Override
        public JsonArray animations(String id) {
            return manager.getAnimations(id);
        }

        @Override
        public boolean setAnimations(String id, JsonArray tracks) {
            return manager.setPreviewAnimations(id, tracks);
        }

        @Override
        public boolean setAppearance(String id, AppearanceInspectorControls.Control control, String value) {
            return manager.setPreviewAppearance(id, control, value);
        }

        @Override
        public boolean resetAppearance(String id, AppearanceInspectorControls.Control control) {
            return manager.resetPreviewAppearance(id, control);
        }

        @Override
        public boolean setLayout(String id, LayoutInspectorControls.Control control, String value) {
            return manager.setPreviewLayout(id, control, value);
        }

        @Override
        public boolean resetLayout(String id, LayoutInspectorControls.Control control) {
            return manager.resetPreviewLayout(id, control);
        }

        @Override
        public boolean adjustLayout(String id, LayoutInspectorControls.Control control, int direction) {
            return manager.adjustPreviewLayout(id, control, direction);
        }

        @Override
        public String layoutError() {
            return manager.getPreviewLayoutFailure();
        }

        @Override
        public String saveError() {
            return manager.getLastSaveError();
        }

        @Override
        public void refresh() {
        }
    };
    private final EditorAnchorController anchorController = new EditorAnchorController(editorTarget, value -> this.status = value);
    private final EditorPropertyController propertyController = new EditorPropertyController(editorTarget, value -> this.status = value);
    private final EditorPanel panelDrag = new EditorPanel();
    private final EditorValueDialog valueDialog = new EditorValueDialog(() -> {}, () -> this.status, value -> this.status = value);
    private final InspectorSections inspectorSections = new InspectorSections();
    private final EditorListPreviewControls listPreviewControls = new EditorListPreviewControls();
    private final EditorInspectorTabs inspectorTabs = new EditorInspectorTabs();
    private int vanillaViewMode = 1;
    private String inspectedVanilla;
    private boolean editorStarted;
    private boolean compact;
    private boolean inspectorCollapsed;
    private boolean choosingParent;
    private boolean draggingWidget;
    private boolean draggingPanel;
    private int inspectorMouseX;
    private int inspectorMouseY;
    private int panelX;
    private int panelY;
    private int panelWidth;
    private String selected;
    private int focusedAnchorIndex = -1;
    private String sourceJson = "{}";
    private String sourceJsonId;
    private String status = "";
    private EditorExitConfirmation exitConfirmation;
    private double dragStartX;
    private double dragStartY;
    private int startOffsetX;
    private int startOffsetY;
    private HudSnap.Widget dragOrigin;
    private HudSnap.Result snapResult;
    private Button resetButton;
    private Button deleteWidgetButton;
    private Button hideButton;
    private Button parentButton;
    private Button vanillaButton;

    public AnchorHudEditorScreen() {
        super(Component.literal("Anchor UI HUD Editor"));
    }

    @Override
    protected void init() {
        draggingWidget = false;
        draggingPanel = false;
        inspector.invalidateScrollBar();
        dragOrigin = null;
        snapResult = null;
        controls.clear();
        editorDropdown.close();
        exitConfirmation = new EditorExitConfirmation(width, height, this::discardAndClose, this::saveAndClose);
        widgetList.resize(width, height);
        if (!editorStarted) {
            manager.beginEditing();
            editorStarted = true;
            panelWidth = Math.min(PANEL_WIDTH, Math.max(150, width - 116));
            if (savedPlacement == null) {
                panelX = width - panelWidth - 8;
                panelY = 8;
            } else {
                panelX = savedPlacement.x();
                panelY = savedPlacement.y();
                inspectorCollapsed = savedPlacement.collapsed();
            }
        } else {
            panelWidth = Math.min(PANEL_WIDTH, Math.max(150, width - 116));
        }
        clampPanel();
        if (!inspectorCollapsed && widgetList.overlaps(panelX, panelY, panelX + panelWidth, panelY + expandedPanelHeight())) {
            inspectorCollapsed = true;
            clampPanel();
        }
        rememberPanel();
        int left = panelX + 6;
        int innerWidth = panelWidth - 12;
        int halfWidth = (innerWidth - 4) / 2;
        int right = left + halfWidth + 4;
        int actionsY = panelY + EditorInspectorChrome.ADD_TOP;

        vanillaButton = EditorButton.control(Component.literal("Vanilla"), button -> {
            vanillaViewMode = (vanillaViewMode + 1) % 3;
            status = switch (vanillaViewMode) {
                case 0 -> "Vanilla outlines hidden (references still work)";
                case 1 -> "Vanilla: active HUD elements";
                default -> "Vanilla: all 25 HUD references";
            };
        }).bounds(0, 0, 44, BUTTON_HEIGHT).build();
        addRenderableWidget(vanillaButton);

        addControl(EditorButton.control(Component.literal("+ Add widget"), button -> openCreateWidgetMenu()).role(EditorButton.Role.PRIMARY).bounds(left, actionsY, halfWidth, BUTTON_HEIGHT).build());
        deleteWidgetButton = addControl(EditorButton.control(Component.literal("Delete"), button -> deleteCreatedWidget()).role(EditorButton.Role.DANGER).bounds(right, actionsY, halfWidth, BUTTON_HEIGHT).build());
        hideButton = addControl(EditorButton.control(Component.literal("Visibility"), button -> openVisibility(button.getX(), button.getY(), button.getWidth(), button.getHeight())).bounds(left, panelY + EditorInspectorChrome.ACTION_TOP, halfWidth, BUTTON_HEIGHT).build());
        parentButton = addControl(EditorButton.control(Component.literal("Parent"), button -> {
            if (selected != null) {
                editorDropdown.close();
                choosingParent = !choosingParent;
                draggingWidget = false;
                status = choosingParent ? "Click a widget or empty space (screen)" : "Parent selection cancelled";
            }
        }).bounds(right, panelY + EditorInspectorChrome.ACTION_TOP, halfWidth, BUTTON_HEIGHT).build());
        resetButton = addControl(EditorButton.control(Component.literal("Reset"), button -> {
            if (selected != null) {
                if (manager.resetPreviewWidget(selected)) {
                    status = "Restored widget defaults";
                } else {
                    status = manager.getLastSaveError();
                }
            }
        }).bounds(left, panelY + EditorInspectorChrome.ACTION_TOP, halfWidth, BUTTON_HEIGHT).build());
        addControl(EditorButton.control(Component.literal("Save"), button -> saveAndClose()).role(EditorButton.Role.PRIMARY).bounds(left, panelY + expandedPanelHeight() - 22, halfWidth, BUTTON_HEIGHT).build());
        addControl(EditorButton.control(Component.literal("Cancel"), button -> requestClose()).bounds(right, panelY + expandedPanelHeight() - 22, halfWidth, BUTTON_HEIGHT).build());
        positionControls();
        createAppearanceInput();
    }

    private boolean updateAnchor(String id, List<PositionElement.Constraint> values) {
        return anchorController.update(id, values);
    }

    private boolean clickAnchorAction(double mouseX, double mouseY) {
        int row = EditorInspector.rowAt(mouseY, inspectorTop(), inspector.offset());
        return anchorController.click(anchorActions.get(row), row, selected, mouseX, panelX + panelWidth, hasShiftDown(), inspectorSections, index -> focusedAnchorIndex = index, this::openAnchorChoice, this::openAnchorInput);
    }

    private void openAnchorChoice(AnchorAction action, int row, String id, List<PositionElement.Constraint> values) {
        List<String> parents = new ArrayList<>(frameHandles.stream().map(AnchorHudManager.HudHandle::id).toList());
        parents.addAll(frameVanillaHandles.stream().map(VanillaHudGeometry.Reference::id).toList());
        EditorAnchorController.Choice choice = EditorAnchorController.choices(action, id, values, parents);
        int y = inspectorTop() - inspector.offset() + row * INSPECTOR_LINE_HEIGHT;
        editorDropdown.open(panelX + 7, y, panelWidth - 24, INSPECTOR_LINE_HEIGHT, width, height, choice.options(), choice.current(), value -> anchorController.select(action, id, value, () -> selected));
    }

    private void openAnchorInput(String id, AnchorAction action, List<PositionElement.Constraint> entries) {
        editorDropdown.close();
        PositionElement.Constraint entry = entries.get(action.index());
        String label = "Anchor #" + (action.index() + 1) + " " + action.field().toUpperCase(Locale.ROOT);
        valueDialog.openText(label, Integer.toString("x".equals(action.field()) ? entry.x() : entry.y()), value -> updateAnchor(id, AnchorInspectorControls.change(editorTarget.anchors(id), action.index(), action.field(), value)));
    }

    private void openLayoutDropdown(LayoutHitbox hitbox) {
        if (selected == null) {
            return;
        }
        String id = selected;
        LayoutInspectorControls.Control control = hitbox.control();
        editorDropdown.open(hitbox.x() - 106, hitbox.y(), EditorInspectorButton.SIZE, RESET_SIZE, width, height, LayoutInspectorControls.choices(control), control.value().replace("anchorui:", ""), value -> propertyController.setLayout(id, control, value));
    }

    private void openAppearanceDropdown(AppearanceHitbox hitbox) {
        if (selected == null) {
            return;
        }
        String id = selected;
        AppearanceInspectorControls.Control control = hitbox.control();
        editorDropdown.open(hitbox.x() - 106, hitbox.y(), EditorInspectorButton.SIZE, RESET_SIZE, width, height, control.field().choices(), control.value(), value -> propertyController.setAppearance(id, control, value));
    }

    private void openVisibility(int x, int y, int buttonWidth, int buttonHeight) {
        if (selected == null) {
            return;
        }
        String id = selected;
        editorDropdown.open(x, y, buttonWidth, buttonHeight, width, height, HudLayoutOffsets.Visibility.labels(), manager.getVisibilityOverride(id).label(), value -> {
            manager.setPreviewVisibility(id, HudLayoutOffsets.Visibility.fromLabel(value));
            status = "";
        });
    }

    private void chooseParentTarget(String id) {
        if (selected == null || selected.equals(id)) {
            status = "Choose another widget";
            return;
        }
        boolean success;
        if ("screen".equals(id)) {
            success = manager.movePreviewToRoot(selected);
        } else if (manager.isPreviewContainer(id)) {
            success = manager.movePreviewIntoContainer(selected, id);
        } else {
            success = manager.setPreviewParent(selected, id);
        }
        status = success ? ("screen".equals(id) ? "Moved to screen root"
                : manager.isPreviewContainer(id) ? "Moved into " + id
                : "Anchor target: " + id)
                : "Invalid parent or circular container relationship";
        if (success) {
            choosingParent = false;
        }
        resetInspectorScroll();
    }

    private Button addControl(Button button) {
        controls.add(button);
        return addRenderableWidget(button);
    }

    private int expandedPanelHeight() {
        return EditorInspectorChrome.expandedHeight(height, panelY);
    }

    private int visiblePanelHeight() {
        return inspectorCollapsed ? EditorInspectorChrome.HEADER_HEIGHT : expandedPanelHeight();
    }

    private int visiblePanelX() {
        return EditorInspectorChrome.visibleX(panelX, panelWidth, inspectorCollapsed);
    }

    private int visiblePanelWidth() {
        return EditorInspectorChrome.visibleWidth(panelWidth, inspectorCollapsed);
    }

    private void toggleInspector() {
        inspectorCollapsed = !inspectorCollapsed;
        clampPanel();
        if (!inspectorCollapsed && widgetList.overlaps(panelX, panelY, panelX + panelWidth, panelY + expandedPanelHeight())) {
            widgetList.setCollapsed(true);
        }
        editorDropdown.close();
        draggingPanel = false;
        inspector.invalidateScrollBar();
        positionControls();
        rememberPanel();
    }

    private int inspectorTop() {
        return panelY + EditorInspectorChrome.CONTENT_TOP;
    }

    private int inspectorBottom() {
        return EditorInspectorChrome.contentBottom(panelY, expandedPanelHeight());
    }

    private boolean insidePanel(double x, double y) {
        return x >= visiblePanelX() && x < visiblePanelX() + visiblePanelWidth()
                && y >= panelY && y < panelY + visiblePanelHeight();
    }

    private boolean insideInspector(double x, double y) {
        return insidePanel(x, y) && y >= inspectorTop() && y < inspectorBottom();
    }

    private void clampPanel() {
        EditorPanel.Position position = EditorPanel.clamp(panelX, panelY, width, height, panelWidth, inspectorCollapsed ? EditorInspectorChrome.HEADER_HEIGHT : EditorInspectorChrome.MIN_HEIGHT, inspectorCollapsed);
        panelX = position.x();
        panelY = position.y();
    }

    private void rememberPanel() {
        savedPlacement = new EditorPanel.Placement(panelX, panelY, inspectorCollapsed);
    }

    private void positionControls() {
        EditorInspectorChrome.positionControls(controls, vanillaButton, panelX, panelY, panelWidth, expandedPanelHeight());
    }

    private void refreshFrameHandles() {
        frameHandles = manager.getHandles();
        frameVanillaHandles = manager.getVanillaHandles();
        List<WidgetListPanel.Entry> entries = new ArrayList<>(frameHandles.size() + frameVanillaHandles.size());
        for (VanillaHudGeometry.Reference reference : frameVanillaHandles) {
            entries.add(new WidgetListPanel.Entry(reference.id(), reference.active(), true));
        }
        entries.addAll(manager.getWidgetEntries());
        frameEntries = List.copyOf(entries);
    }

    private void selectFromList(WidgetListPanel.Entry entry) {
        if (choosingParent && selected != null) {
            chooseParentTarget(entry.id());
            return;
        }
        selectWidget(null);
        if (entry.readOnly()) {
            inspectedVanilla = entry.id();
            status = "Vanilla reference (read-only)";
        } else {
            selectWidget(entry.id());
            status = "";
        }
        draggingWidget = false;
        dragOrigin = null;
        snapResult = null;
    }

    private void selectWidget(String id) {
        if (id == null || !id.equals(selected)) {
            editorDropdown.close();
            selected = id;
            inspectedVanilla = null;
            sourceJsonId = null;
            focusedAnchorIndex = -1;
            inspector.resetScroll();
        }
    }

    private void openCreateWidgetMenu() {
        String parentId = selected != null && manager.isPreviewContainer(selected) ? selected : null;
        editorDropdown.open(panelX + 7, panelY + EditorInspectorChrome.ADD_TOP, panelWidth - 14, BUTTON_HEIGHT, width, height,
                EditorWidgetCreation.types(), "", type -> {
                    String id = manager.createPreviewWidget(type, selected);
                    if (id == null) {
                        status = manager.getLastSaveError();
                        return;
                    }
                    boolean moved = parentId == null || manager.movePreviewIntoContainer(id, parentId);
                    selectWidget(id);
                    refreshFrameHandles();
                    status = moved ? "Created " + id : "Created at root; could not add to " + parentId;
                });
    }

    private void deleteCreatedWidget() {
        if (selected == null || !manager.isCreatedWidget(selected)) {
            return;
        }
        String id = selected;
        if (manager.removePreviewCreatedWidget(id)) {
            selectWidget(null);
            refreshFrameHandles();
            status = "Deleted " + id;
        } else {
            status = manager.getLastSaveError();
        }
    }

    private void saveAndClose() {
        if (manager.saveEditing()) {
            minecraft.setScreen(null);
        } else {
            status = "Save failed: " + manager.getLastSaveError();
        }
    }

    private void requestClose() {
        if (manager.hasUnsavedChanges()) {
            exitConfirmation.show();
        } else {
            discardAndClose();
        }
    }

    private void discardAndClose() {
        manager.cancelEditing();
        minecraft.setScreen(null);
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
    }

    @Override
    protected void renderBlurredBackground(float partialTick) {
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        boolean inspectorInteractive = !valueDialog.active() && !exitConfirmation.isOpen()
                && !editorDropdown.isOpen();
        inspectorMouseX = inspectorInteractive ? mouseX : Integer.MIN_VALUE;
        inspectorMouseY = inspectorInteractive ? mouseY : Integer.MIN_VALUE;
        manager.renderEditorPreview(graphics, partialTick);
        manager.renderScrollBars(graphics, mouseX, mouseY, partialTick);
        refreshFrameHandles();
        inspector.clearHitboxes();
        List<AnchorHudManager.HudHandle> handles = frameHandles;
        VanillaHudGeometry.Reference hoveredVanilla = clickedVanillaHandle(mouseX, mouseY);
        if (vanillaViewMode != 0) {
            for (VanillaHudGeometry.Reference reference : frameVanillaHandles) {
                if (vanillaViewMode == 1 && !reference.active()) {
                    continue;
                }
                AnchorLayout.Bounds bounds = reference.bounds();
                if (bounds.width() <= 0 || bounds.height() <= 0) {
                    continue;
                }
                int color = reference.active() ? VANILLA_COLOR : VANILLA_INACTIVE_COLOR;
                outline(graphics, bounds.x(), bounds.y(), bounds.width(), bounds.height(), color, 1);
                if (hoveredVanilla != null && hoveredVanilla.id().equals(reference.id())) {
                    String label = reference.id() + " (vanilla, read-only)";
                    int labelWidth = Math.min(font.width(label) + 8, width - 12);
                    int labelX = Math.max(2, Math.min(bounds.x(), width - labelWidth - 2));
                    int labelY = Math.max(1, Math.min(bounds.y() - 12, height - 13));
                    if (compact || !insidePanel(labelX, labelY)) {
                        graphics.fill(labelX, labelY, labelX + labelWidth, labelY + 11, EditorTheme.CANVAS_LABEL);
                        graphics.drawString(font, font.plainSubstrByWidth(label, labelWidth - 6), labelX + 3, labelY + 1, color, false);
                    }
                }
            }
        }
        AnchorHudManager.HudHandle hovered = clickedHandle(mouseX, mouseY);
        AnchorHudManager.HudHandle active = null;
        for (AnchorHudManager.HudHandle handle : handles) {
            if (handle.id().equals(selected)) {
                active = handle;
            }
            var bounds = handle.bounds();
            if (bounds.width() <= 0 || bounds.height() <= 0) {
                continue;
            }
            boolean chosen = handle.id().equals(selected);
            if (!handle.visible() && !chosen) {
                continue;
            }
            int color = chosen ? SELECTED_COLOR : choosingParent ? PARENT_COLOR : handle.visible() ? NORMAL_COLOR : HIDDEN_COLOR;
            outline(graphics, bounds.x(), bounds.y(), bounds.width(), bounds.height(), color, chosen ? 2 : 1);
            if (chosen) {
                graphics.fill(bounds.x(), bounds.y(), bounds.x() + bounds.width(), bounds.y() + bounds.height(), EditorTheme.CANVAS_SELECTION_FILL);
            }
            if (chosen || (hovered != null && hovered.id().equals(handle.id()))) {
                String label = handle.id() + (handle.visible() ? "" : " (hidden)");
                int labelWidth = Math.min(font.width(label) + 8, width - 12);
                int labelX = Math.max(2, Math.min(bounds.x(), width - labelWidth - 2));
                if (compact || !insidePanel(labelX, bounds.y() - 12)) {
                    graphics.fill(labelX, bounds.y() - 12, labelX + labelWidth, bounds.y(), EditorTheme.CANVAS_LABEL);
                    graphics.drawString(font, font.plainSubstrByWidth(label, labelWidth - 6), labelX + 3, bounds.y() - 11, color, false);
                }
            }
        }

        renderAnchorGuide(graphics, active);
        if (draggingWidget && snapResult != null) {
            Integer guideX = snapResult.guideX();
            Integer guideY = snapResult.guideY();
            if (guideX != null && guideX >= 0 && guideX < width) {
                graphics.fill(guideX, 0, guideX + 1, height, SNAP_GUIDE_COLOR);
            }
            if (guideY != null && guideY >= 0 && guideY < height) {
                graphics.fill(0, guideY, width, guideY + 1, SNAP_GUIDE_COLOR);
            }
        }

        if (selected != null && active == null) {
            selectWidget(null);
            choosingParent = false;
            draggingWidget = false;
        }

        graphics.pose().pushPose();
        graphics.pose().translate(0.0F, 0.0F, 300.0F);
        try {
            if (!compact) {
                EditorInspectorChrome.renderPanel(graphics, font, visiblePanelX(), panelY, visiblePanelWidth(), expandedPanelHeight(), inspectorCollapsed, inspectorMouseX, inspectorMouseY);
                if (!inspectorCollapsed) {
                    EditorInspectorChrome.renderTabs(inspectorTabs, graphics, font, panelX, panelY, panelWidth, inspectorMouseX, inspectorMouseY);
                    renderInspector(graphics, active);
                    EditorInspectorChrome.renderStatus(graphics, font, status, panelX, panelY, panelWidth, expandedPanelHeight());
                }
            }

            resetButton.active = selected != null && !choosingParent;
            deleteWidgetButton.active = selected != null && manager.isCreatedWidget(selected) && !choosingParent;
            hideButton.active = selected != null && !choosingParent;
            parentButton.active = selected != null;
            hideButton.setMessage(Component.literal(active != null ? active.visibilityOverride().label() : "Visibility"));
            parentButton.setMessage(Component.literal(choosingParent ? "Pick target..." : "Parent"));
            vanillaButton.setMessage(Component.literal(switch (vanillaViewMode) {
                case 0 -> "IDs OFF";
                case 1 -> "IDs ON";
                default -> "IDs ALL";
            }));
            for (Button control : controls) {
                control.visible = !compact && !inspectorCollapsed;
            }
            vanillaButton.visible = !compact && !inspectorCollapsed;
            int backgroundMouseX = !valueDialog.active() && !exitConfirmation.isOpen() ? mouseX : Integer.MIN_VALUE;
            int backgroundMouseY = !valueDialog.active() && !exitConfirmation.isOpen() ? mouseY : Integer.MIN_VALUE;
            super.render(graphics, backgroundMouseX, backgroundMouseY, partialTick);
            if (!compact) {
                graphics.flush();
                graphics.pose().pushPose();
                try {
                    graphics.pose().translate(0, 0, 100);
                    widgetList.render(graphics, font, backgroundMouseX, backgroundMouseY, frameEntries, selected != null ? selected : inspectedVanilla, choosingParent);
                    graphics.flush();
                } finally {
                    graphics.pose().popPose();
                }
            }
            editorDropdown.render(graphics, font, mouseX, mouseY);
            valueDialog.render(graphics, font, mouseX, mouseY, partialTick, width, height, EditorTheme.ACCENT_TEXT);
            exitConfirmation.render(graphics, font, mouseX, mouseY, partialTick);
        } finally {
            graphics.pose().popPose();
        }

        if (handles.isEmpty()) {
            graphics.drawCenteredString(font, "This HUD is empty. Use Add widget to create one.", width / 2, height / 2, EditorTheme.ACCENT_TEXT);
        }
    }

    private void renderAnchorGuide(GuiGraphics graphics, AnchorHudManager.HudHandle active) {
        if (compact || inspectorCollapsed || active == null || focusedAnchorIndex < 0 || !inspectorSections.expanded("anchors")) {
            return;
        }
        List<PositionElement.Constraint> anchors = manager.getAnchorConstraints(active.id());
        if (focusedAnchorIndex >= anchors.size()) {
            focusedAnchorIndex = -1;
            return;
        }
        PositionElement.Constraint constraint = anchors.get(focusedAnchorIndex);
        AnchorLayout.Bounds targetBounds = "screen".equals(constraint.relativeTo()) ? new AnchorLayout.Bounds(0, 0, width, height) : null;
        if (targetBounds == null) {
            for (AnchorHudManager.HudHandle handle : frameHandles) {
                if (handle.id().equals(constraint.relativeTo())) {
                    targetBounds = handle.bounds();
                    break;
                }
            }
        }
        if (targetBounds == null) {
            for (VanillaHudGeometry.Reference vanilla : frameVanillaHandles) {
                if (vanilla.id().equals(constraint.relativeTo())) {
                    targetBounds = vanilla.bounds();
                    break;
                }
            }
        }
        if (targetBounds != null) {
            EditorAnchorGuide.draw(graphics, font, EditorAnchorGuide.connect(active.bounds(), targetBounds, constraint), width, height);
        }
    }

    private void renderInspector(GuiGraphics graphics, AnchorHudManager.HudHandle active) {
        inspector.render(graphics, font, minecraft, panelX, panelWidth, inspectorTop(), inspectorBottom(), inspectorMouseX, inspectorMouseY, inspectorLines(active), inspectorSections, anchorActions, true);
    }

    private void createAppearanceInput() {
        valueDialog.init(font, width, height, this::addRenderableWidget, this::setFocused);
    }

    private void openAppearanceInput(String id, AppearanceInspectorControls.Control control) {
        status = "";
        editorDropdown.close();
        valueDialog.openAppearance(this, minecraft, control, width, height, value -> propertyController.setAppearance(id, control, value));
    }

    private List<Row> inspectorLines(AnchorHudManager.HudHandle active) {
        List<Row> lines = new ArrayList<>();
        inspectorSections.clearHeaders();
        listPreviewControls.clearActions();
        animationActions.clear();
        anchorActions.clear();
        if (choosingParent) {
            appendLine(lines, "CHOOSE PARENT", EditorTheme.CANVAS_TARGET);
            appendLine(lines, "Click another widget", EditorTheme.TEXT);
            appendLine(lines, "Click empty world: screen", EditorTheme.TEXT);
            appendLine(lines, "Esc: cancel selection", EditorTheme.TEXT);
            appendLine(lines, "VANILLA ANCHORS (click one):", VANILLA_COLOR);
            for (VanillaHudGeometry.Reference reference : frameVanillaHandles) {
                String suffix = reference.active() ? "" : " [inactive]";
                String label = font.plainSubstrByWidth(reference.id() + suffix, Math.max(40, (int) ((panelWidth - 30) / INSPECTOR_SCALE)));
                lines.add(new Row(Component.literal(label).getVisualOrderText(), reference.active() ? VANILLA_COLOR : VANILLA_INACTIVE_COLOR, null, false, reference.id()));
            }
        }
        EditorDiagnostics.Summary diagnostics = EditorDiagnostics.summarize(manager.getLayoutError(), manager.getLayoutWarnings(), UiResourceManager.INSTANCE.getResourceIssues().stream().filter(issue -> issue.appliesToHud()).toList());
        if (inspectorTabs.active(EditorInspectorTabs.Page.MORE) && !diagnostics.empty()) {
            appendSection(lines, "diagnostics", diagnostics.title());
            if (inspectorSections.expanded("diagnostics")) {
                EditorInspectorRows.diagnostics(lines, font, panelWidth, inspectorSections, diagnostics);
            }
        }
        if (active == null && inspectedVanilla != null) {
            appendLine(lines, "VANILLA HUD (READ ONLY)", VANILLA_COLOR);
            appendLine(lines, "id: " + inspectedVanilla, VANILLA_COLOR);
            for (VanillaHudGeometry.Reference reference : frameVanillaHandles) {
                if (reference.id().equals(inspectedVanilla)) {
                    AnchorLayout.Bounds bounds = reference.bounds();
                    appendLine(lines, "position: " + bounds.x() + ", " + bounds.y(), EditorTheme.TEXT);
                    appendLine(lines, "size: " + bounds.width() + " x " + bounds.height(), EditorTheme.TEXT);
                    appendLine(lines, "active: " + reference.active(), EditorTheme.TEXT);
                    break;
                }
            }
            appendLine(lines, "Use as relativeTo on your widgets", EditorTheme.TEXT);
            appendLine(lines, "Vanilla HUD remains unchanged", EditorTheme.TEXT);
        } else if (active != null) {
            if (inspectorTabs.active(EditorInspectorTabs.Page.POSITION)) {
                appendSection(lines, "widget", "POSITION & VISIBILITY");
                if (inspectorSections.expanded("widget")) {
                    appendLine(lines, "id: " + active.id(), EditorTheme.TEXT);
                    appendLine(lines, "container: " + manager.getStructuralParent(active.id()), EditorTheme.TEXT);
                    var bounds = active.bounds();
                    appendLine(lines, "screen: " + bounds.x() + ", " + bounds.y(), EditorTheme.TEXT);
                    appendLine(lines, "size: " + bounds.width() + " x " + bounds.height(), EditorTheme.TEXT);
                    appendEditableLine(lines, "user offset: " + active.offset().x() + ", " + active.offset().y(), AnchorHudManager.EditableProperty.OFFSET, active);
                    EditorInspectorRows.action(lines, font, panelWidth, inspectorSections, "toggle_visibility", "Visibility: " + active.visibilityOverride().label() + " ▼");
                    if (!active.visible()) {
                        appendLine(lines, manager.getVisibilityReason(active.id()), EditorTheme.MUTED);
                        appendLine(lines, "Details: More > SOURCE JSON; parent in Widgets.", EditorTheme.MUTED);
                    }
                    if (active.visibilityOverride() != HudLayoutOffsets.Visibility.DEFAULT) {
                        appendEditableLine(lines, "Reset visibility override", AnchorHudManager.EditableProperty.VISIBILITY, active);
                    }
                }
                List<PositionElement.Constraint> anchors = manager.getAnchorConstraints(active.id());
                if (!anchors.isEmpty()) {
                    appendSection(lines, "anchors", "ANCHORS (" + anchors.size() + ")");
                    if (inspectorSections.expanded("anchors")) {
                        appendAnchorAction(lines, "[+] Add anchor", -1, "add");
                        appendAnchorAction(lines, "Reset anchors to resource defaults", -1, "reset");
                        for (int index = 0; index < anchors.size(); index++) {
                            PositionElement.Constraint entry = anchors.get(index);
                            String section = "constraint:" + active.id() + ":" + index;
                            appendSection(lines, section, (focusedAnchorIndex == index ? "  > #" : "  #") + (index + 1) + (index == 0 ? " (primary)" : "") + " " + entry.point() + " -> " + entry.anchor());
                            if (!inspectorSections.expanded(section)) {
                                continue;
                            }
                            appendAnchorAction(lines, "    Point: " + entry.point() + " ▼", index, "point");
                            appendAnchorAction(lines, "    Anchor: " + entry.anchor() + " ▼", index, "anchor");
                            appendAnchorAction(lines, "    Relative to: " + entry.relativeTo() + " ▼", index, "relativeTo");
                            appendAnchorAction(lines, "    X: " + entry.x() + " (edit)", index, "x");
                            appendAnchorAction(lines, "    Y: " + entry.y() + " (edit)", index, "y");
                            if (anchors.size() > 1) {
                                appendAnchorAction(lines, "    [-] Delete this anchor", index, "delete");
                            }
                        }
                    }
                }
            }
            if (inspectorTabs.active(EditorInspectorTabs.Page.LAYOUT)) {
                List<LayoutInspectorControls.Control> layoutControls = manager.getLayoutControls(active.id());
                if (layoutControls.isEmpty()) {
                    appendLine(lines, "No automatic layout properties. Select a container or a child of a container.", EditorTheme.MUTED);
                } else {
                    appendSection(lines, "layout", "COMPONENT / LAYOUT");
                    if (inspectorSections.expanded("layout")) {
                        for (LayoutInspectorControls.Control control : layoutControls) {
                            String label = control.booleanField() ? control.label() : control.label() + ": " + control.value();
                            int available = Math.max(38, (int) ((panelWidth - 144) / INSPECTOR_SCALE));
                            String clipped = font.plainSubstrByWidth(label, available);
                            lines.add(new Row(Component.literal(clipped).getVisualOrderText(), control.modified() ? EditorTheme.ACCENT : EditorTheme.TEXT, null, control.modified(), null, control));
                        }
                    }
                }
            }
            if (inspectorTabs.active(EditorInspectorTabs.Page.STYLE)) {
                String listId = active.id();
                listPreviewControls.append(lines, font, panelWidth, inspectorSections, listId, manager.editorListConfig(listId), manager.editorListPreview(listId), () -> manager.editorLiveListRows(listId), rows -> {
                    boolean changed = manager.editorSetListPreview(listId, rows);
                    status = changed ? "" : manager.getLastSaveError();
                    return changed;
                }, valueDialog, value -> status = value,
                    (choices, choice) -> editorDropdown.open(panelX + 7, inspectorTop(), panelWidth - 14, INSPECTOR_LINE_HEIGHT, width, height, choices, "", choice), null);
                List<AppearanceInspectorControls.Control> appearanceControls = manager.getAppearanceControls(active.id());
                if (!appearanceControls.isEmpty()) {
                    appendSection(lines, "visual", "VISUAL / CONTENT");
                    if (inspectorSections.expanded("visual")) {
                        for (AppearanceInspectorControls.Control control : appearanceControls) {
                            String label = control.booleanField() ? control.field().label() : control.field().label() + ": " + control.value();
                            int available = Math.max(38, (int) ((panelWidth - 144) / INSPECTOR_SCALE));
                            String clipped = font.plainSubstrByWidth(label, available);
                            lines.add(new Row(Component.literal(clipped).getVisualOrderText(), control.modified() ? EditorTheme.ACCENT : EditorTheme.TEXT, null, control.modified(), null, null, control));
                        }
                    }
                }
            }
            if (inspectorTabs.active(EditorInspectorTabs.Page.MOTION)) {
                appendSection(lines, "animation", "ANIMATIONS");
                if (inspectorSections.expanded("animation")) {
                    appendAnimationAction(lines, "[+] Add animation", "add", -1);
                    JsonArray tracks = manager.getAnimations(active.id());
                    List<AppearanceInspectorControls.Control> controls = AnimationInspectorControls.describe(tracks, manager.getDefaultAnimations(active.id()));
                    for (int index = 0; index < tracks.size(); index++) {
                        JsonObject track = tracks.get(index).getAsJsonObject();
                        String trackId = track.get("id").getAsString();
                        String trigger = track.has("trigger") ? track.get("trigger").getAsString() : "open";
                        String key = "track:" + active.id() + ":" + trackId;
                        appendSection(lines, key, "  " + trackId + " (" + trigger + ")");
                        if (!inspectorSections.expanded(key)) {
                            continue;
                        }
                        String prefix = "animations.t" + index + ".";
                        for (AppearanceInspectorControls.Control control : controls) {
                            if (control.field().path().startsWith(prefix)) {
                                String label = control.booleanField() ? control.field().label() : control.field().label() + ": " + control.value();
                                int available = Math.max(38, (int) ((panelWidth - 144) / INSPECTOR_SCALE));
                                String clipped = font.plainSubstrByWidth(label, available);
                                lines.add(new Row(Component.literal(clipped).getVisualOrderText(), control.modified() ? EditorTheme.ACCENT : EditorTheme.TEXT, null, control.modified(), null, null, control));
                            }
                        }
                        appendAnimationAction(lines, "    Duplicate " + trackId, "duplicate", index);
                        appendAnimationAction(lines, "    Move up", "up", index);
                        appendAnimationAction(lines, "    Move down", "down", index);
                        appendAnimationAction(lines, "    Delete " + trackId, "delete", index);
                    }
                }
            }
            if (inspectorTabs.active(EditorInspectorTabs.Page.MORE)) {
                appendSection(lines, "source", "SOURCE JSON (read only)");
                if (inspectorSections.expanded("source")) {
                    if (!active.id().equals(sourceJsonId)) {
                        sourceJson = EditorInspectorRows.sourceJson(manager.getWidgetSettings(active.id()));
                        sourceJsonId = active.id();
                    }
                    EditorInspectorRows.source(lines, font, panelWidth, inspectorSections, sourceJson);
                }
                appendSection(lines, "current_json", "CURRENT JSON (read only)");
                if (inspectorSections.expanded("current_json")) {
                    String parent = manager.getStructuralParent(active.id());
                    if (!"(none)".equals(parent)) {
                        EditorInspectorRows.append(lines, font, panelWidth, "Paste in children of " + parent, EditorTheme.MUTED, null, false);
                    }
                    EditorInspectorRows.json(lines, font, panelWidth, inspectorSections, "copy_current_json", EditorInspectorRows.sourceJson(manager.getCurrentWidgetSettings(active.id())));
                }
            }
        }
        return lines;
    }

    private void appendAnchorAction(List<Row> lines, String text, int index, String field) {
        EditorInspectorRows.anchor(lines, font, panelWidth, anchorActions, text, index, field);
    }

    private void appendAnimationAction(List<Row> lines, String title, String action, int index) {
        animationActions.put(lines.size(), new AnimationAction(action, index));
        appendLine(lines, title, action.equals("delete") ? EditorTheme.ERROR : EditorTheme.ACCENT);
    }

    private boolean clickAnimationAction(double mouseY) {
        int row = EditorInspector.rowAt(mouseY, inspectorTop(), inspector.offset());
        return EditorAnimationController.click(editorTarget, animationActions.get(row), selected, value -> this.status = value);
    }

    private void appendSection(List<Row> lines, String id, String title) {
        EditorInspectorRows.section(lines, font, panelWidth, inspectorSections, id, title, EditorTheme.ACCENT_TEXT);
    }

    private void appendLine(List<Row> lines, String value, int color) {
        appendFormattedLine(lines, value, color, null, false);
    }

    private void appendEditableLine(List<Row> lines, String value, AnchorHudManager.EditableProperty property, AnchorHudManager.HudHandle handle) {
        appendFormattedLine(lines, value, handle.isModified(property) ? EditorTheme.ACCENT : EditorTheme.TEXT, property, handle.isModified(property));
    }

    private void appendFormattedLine(List<Row> lines, String value, int color, AnchorHudManager.EditableProperty property, boolean modified) {
        EditorInspectorRows.append(lines, font, panelWidth, value, color, property, modified);
    }

    private void drawScaled(GuiGraphics graphics, String value, int x, int y, int color) {
        graphics.pose().pushPose();
        graphics.pose().translate(x, y, 0);
        graphics.pose().scale(INSPECTOR_SCALE, INSPECTOR_SCALE, 1.0F);
        graphics.drawString(font, font.plainSubstrByWidth(value, (int) ((panelWidth - 12) / INSPECTOR_SCALE)), 0, 0, color, false);
        graphics.pose().popPose();
    }

    private static void outline(GuiGraphics graphics, int x, int y, int width, int height, int color, int thickness) {
        graphics.fill(x, y, x + width, y + thickness, color);
        graphics.fill(x, y + height - thickness, x + width, y + height, color);
        graphics.fill(x, y, x + thickness, y + height, color);
        graphics.fill(x + width - thickness, y, x + width, y + height, color);
    }

    private AnchorHudManager.HudHandle clickedHandle(double x, double y) {
        return EditorSelection.hit(frameHandles, AnchorHudManager.HudHandle::bounds, AnchorHudManager.HudHandle::visible, x, y);
    }

    private AnchorHudManager.HudHandle clickedParentPanel(double x, double y) {
        return EditorSelection.hit(frameHandles, AnchorHudManager.HudHandle::bounds, handle -> manager.isPreviewContainer(handle.id()) && !handle.id().equals(selected), x, y);
    }

    private VanillaHudGeometry.Reference clickedVanillaHandle(double mouseX, double mouseY) {
        if (vanillaViewMode == 0) {
            return null;
        }
        VanillaHudGeometry.Reference closest = null;
        long bestArea = Long.MAX_VALUE;
        for (VanillaHudGeometry.Reference reference : frameVanillaHandles) {
            if (vanillaViewMode == 1 && !reference.active()) {
                continue;
            }
            AnchorLayout.Bounds bounds = reference.bounds();
            long area = (long) bounds.width() * bounds.height();
            if (area == 0 || area > (long) width * height / 2) {
                continue;
            }
            if (mouseX >= bounds.x() && mouseX < bounds.x() + bounds.width()
                    && mouseY >= bounds.y() && mouseY < bounds.y() + bounds.height()
                    && area < bestArea) {
                bestArea = area;
                closest = reference;
            }
        }
        return closest;
    }

    private void resetInspectorScroll() {
        inspector.resetScroll();
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (valueDialog.textureOpen()) {
            return valueDialog.mouseClicked(mouseX, mouseY, button);
        }
        if (exitConfirmation.isOpen()) {
            return exitConfirmation.mouseClicked(mouseX, mouseY, button);
        }
        if (valueDialog.colorOpen() || valueDialog.textOpen()) {
            return valueDialog.mouseClicked(mouseX, mouseY, button);
        }
        if (editorDropdown.isOpen()) {
            return editorDropdown.mouseClicked(mouseX, mouseY, button);
        }
        if (valueDialog.active()) {
            return valueDialog.mouseClicked(mouseX, mouseY, button);
        }
        if (!compact && !inspectorCollapsed && !widgetList.contains(mouseX, mouseY) && inspector.mouseClicked(mouseX, mouseY, button)) {
            return true;
        }
        if (!compact && !widgetList.contains(mouseX, mouseY) && button == GLFW.GLFW_MOUSE_BUTTON_LEFT
                && EditorInspectorChrome.collapseHit(mouseX, mouseY, visiblePanelX(), panelY, visiblePanelWidth())) {
            toggleInspector();
            return true;
        }
        if (!compact && !inspectorCollapsed && !widgetList.contains(mouseX, mouseY) && button == GLFW.GLFW_MOUSE_BUTTON_LEFT
                && EditorInspectorChrome.clickTabs(inspectorTabs, mouseX, mouseY, panelX, panelY, panelWidth)) {
            resetInspectorScroll();
            return true;
        }
        if (!compact && widgetList.contains(mouseX, mouseY)) {
            if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
                WidgetListPanel.Entry entry = widgetList.entryAt(mouseX, mouseY, frameEntries);
                if (entry != null) {
                    selectFromList(entry);
                }
            }
            boolean wasCollapsed = widgetList.isCollapsed();
            widgetList.beginClick(mouseX, mouseY, button, frameEntries);
            if (wasCollapsed && !widgetList.isCollapsed() && !inspectorCollapsed
                    && widgetList.overlaps(panelX, panelY, panelX + panelWidth, panelY + expandedPanelHeight())) {
                toggleInspector();
            }
            return true;
        }
        if (super.mouseClicked(mouseX, mouseY, button)) {
            return true;
        }
        if (button != GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            return false;
        }
        if (!compact && insidePanel(mouseX, mouseY)) {
            if (choosingParent && selected != null && insideInspector(mouseX, mouseY)) {
                for (VanillaParentHitbox hitbox : inspector.vanillaParentHitboxes()) {
                    if (hitbox.contains(mouseX, mouseY)) {
                        if (manager.setPreviewParent(selected, hitbox.id())) {
                            choosingParent = false;
                            status = "Parent set to " + hitbox.id();
                            resetInspectorScroll();
                        } else {
                            status = "Invalid parent: " + hitbox.id();
                        }
                        return true;
                    }
                }
            }
            if (selected != null && insideInspector(mouseX, mouseY)) {
                String section = inspectorSections.headerAt(mouseY, inspectorTop(), inspectorBottom(), inspector.offset(), INSPECTOR_LINE_HEIGHT);
                if (listPreviewControls.click(section)) {
                    return true;
                }
                if ("copy_current_json".equals(section) && selected != null) {
                    minecraft.keyboardHandler.setClipboard(EditorInspectorRows.sourceJson(manager.getCurrentWidgetSettings(selected)));
                    status = "Current JSON copied";
                    return true;
                }
                if ("copy_source".equals(section)) {
                    minecraft.keyboardHandler.setClipboard(sourceJson);
                    status = "JSON copied";
                    return true;
                }
                if ("toggle_visibility".equals(section)) {
                    openVisibility((int) mouseX, (int) mouseY, 130, INSPECTOR_LINE_HEIGHT);
                    return true;
                }
                if (section != null) {
                    String prefix = "constraint:" + selected + ":";
                    if (section.startsWith(prefix)) {
                        focusedAnchorIndex = Integer.parseInt(section.substring(prefix.length()));
                    }
                    inspectorSections.toggle(section);
                    return true;
                }
                if (clickAnchorAction(mouseX, mouseY) || clickAnimationAction(mouseY)) {
                    return true;
                }
                for (AppearanceHitbox hitbox : inspector.appearanceHitboxes()) {
                    if (hitbox.contains(mouseX, mouseY)) {
                        propertyController.appearance(selected, hitbox, action -> openAppearanceInput(selected, action.control()), this::openAppearanceDropdown);
                        return true;
                    }
                }
                for (LayoutHitbox hitbox : inspector.layoutHitboxes()) {
                    if (hitbox.contains(mouseX, mouseY)) {
                        propertyController.layout(selected, hitbox, this::openLayoutDropdown);
                        return true;
                    }
                }
                for (ResetHitbox hitbox : inspector.resetHitboxes()) {
                    if (hitbox.contains(mouseX, mouseY) && manager.resetPreviewProperty(selected, hitbox.property())) {
                        status = "Restored " + hitbox.property().name().toLowerCase(Locale.ROOT) + " to default";
                        return true;
                    }
                }
            }
            if (mouseY < panelY + EditorInspectorChrome.HEADER_HEIGHT) {
                draggingPanel = true;
                panelDrag.start(mouseX, mouseY, panelX, panelY);
            }
            return true;
        }

        if (manager.mouseClickedScrollBar(mouseX, mouseY, button)) {
            draggingWidget = false;
            dragOrigin = null;
            snapResult = null;
            return true;
        }

        AnchorHudManager.HudHandle clicked = clickedHandle(mouseX, mouseY);
        VanillaHudGeometry.Reference vanilla = clicked == null ? clickedVanillaHandle(mouseX, mouseY) : null;
        if (choosingParent && selected != null) {
            AnchorHudManager.HudHandle panel = clickedParentPanel(mouseX, mouseY);
            VanillaHudGeometry.Reference targetReference = panel == null
                    ? clickedVanillaHandle(mouseX, mouseY) : null;
            chooseParentTarget(panel != null ? panel.id() : targetReference != null ? targetReference.id() : "screen");
            return true;
        }
        if (clicked != null) {
            selectWidget(clicked.id());
            dragStartX = mouseX;
            dragStartY = mouseY;
            startOffsetX = clicked.offset().x();
            startOffsetY = clicked.offset().y();
            var bounds = clicked.bounds();
            dragOrigin = new HudSnap.Widget(clicked.id(), clicked.relativeTo(), bounds.x(), bounds.y(), bounds.width(), bounds.height(), clicked.visible());
            snapResult = null;
            draggingWidget = true;
            status = "";
            return true;
        }
        selectWidget(null);
        if (vanilla != null) {
            inspectedVanilla = vanilla.id();
            status = "Vanilla HUD anchor (read-only)";
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (valueDialog.textureOpen()) {
            return valueDialog.mouseDragged(mouseX, mouseY, button, dragX, dragY);
        }
        if (exitConfirmation.isOpen()) {
            return true;
        }
        if (valueDialog.colorOpen() || valueDialog.textOpen()) {
            return valueDialog.mouseDragged(mouseX, mouseY, button, dragX, dragY);
        }
        if (inspector.mouseDragged(mouseX, mouseY, button, dragX, dragY)) {
            return true;
        }
        if (manager.mouseDraggedScrollBar(mouseX, mouseY, button, dragX, dragY)) {
            return true;
        }
        if (widgetList.dragged(mouseX, mouseY, button)) {
            if (!inspectorCollapsed && widgetList.overlaps(panelX, panelY, panelX + panelWidth, panelY + expandedPanelHeight())) {
                toggleInspector();
            }
            return true;
        }
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT && draggingPanel) {
            EditorPanel.Position position = panelDrag.drag(mouseX, mouseY);
            panelX = position.x();
            panelY = position.y();
            clampPanel();
            if (!inspectorCollapsed && !widgetList.isCollapsed() && widgetList.overlaps(panelX, panelY, panelX + panelWidth, panelY + expandedPanelHeight())) {
                widgetList.setCollapsed(true);
            }
            positionControls();
            rememberPanel();
            return true;
        }
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT && draggingWidget && selected != null && dragOrigin != null && !choosingParent) {
            int desiredX = dragOrigin.x() + (int) Math.round(mouseX - dragStartX);
            int desiredY = dragOrigin.y() + (int) Math.round(mouseY - dragStartY);
            if (hasAltDown()) {
                snapResult = new HudSnap.Result(desiredX, desiredY, null, null);
            } else {
                List<HudSnap.Widget> widgets = new ArrayList<>();
                for (AnchorHudManager.HudHandle handle : frameHandles) {
                    var bounds = handle.bounds();
                    widgets.add(new HudSnap.Widget(handle.id(), handle.relativeTo(), bounds.x(), bounds.y(), bounds.width(), bounds.height(), handle.visible()));
                }
                for (VanillaHudGeometry.Reference reference : frameVanillaHandles) {
                    AnchorLayout.Bounds bounds = reference.bounds();
                    widgets.add(new HudSnap.Widget(reference.id(), "screen", bounds.x(), bounds.y(), bounds.width(), bounds.height(), reference.active()));
                }
                snapResult = HudSnap.snap(dragOrigin, desiredX, desiredY, widgets, width, height);
            }
            double parentScale = manager.dragScale(selected);
            manager.setPreviewOffset(selected, startOffsetX + (int) Math.round((snapResult.x() - dragOrigin.x()) / parentScale), startOffsetY + (int) Math.round((snapResult.y() - dragOrigin.y()) / parentScale));
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (valueDialog.textureOpen()) {
            return valueDialog.mouseReleased(mouseX, mouseY, button);
        }
        if (exitConfirmation.isOpen()) {
            return true;
        }
        if (valueDialog.colorOpen() || valueDialog.textOpen()) {
            return valueDialog.mouseReleased(mouseX, mouseY, button);
        }
        if (inspector.mouseReleased(mouseX, mouseY, button)) {
            return true;
        }
        if (manager.mouseReleasedScrollBar(mouseX, mouseY, button)) {
            return true;
        }
        if (widgetList.released(button)) {
            return true;
        }
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT && (draggingWidget || draggingPanel)) {
            draggingWidget = false;
            draggingPanel = false;
            dragOrigin = null;
            snapResult = null;
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (valueDialog.textureOpen()) {
            return valueDialog.mouseScrolled(mouseX, mouseY, scrollY);
        }
        if (exitConfirmation.isOpen()) {
            return true;
        }
        if (valueDialog.colorOpen() || valueDialog.textOpen()) {
            return true;
        }
        if (editorDropdown.mouseScrolled(mouseX, mouseY, scrollY)) {
            return true;
        }
        if (!compact && widgetList.scroll(mouseX, mouseY, scrollY, frameEntries)) {
            return true;
        }
        if (!compact && insideInspector(mouseX, mouseY)) {
            inspector.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
            return true;
        }
        if (manager.scrollContentsAt(mouseX, mouseY, scrollX, scrollY)) {
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (valueDialog.textureOpen()) {
            return valueDialog.keyPressed(keyCode, scanCode, modifiers);
        }
        if (exitConfirmation.isOpen()) {
            return exitConfirmation.keyPressed(keyCode);
        }
        if (valueDialog.colorOpen() || valueDialog.textOpen()) {
            return valueDialog.keyPressed(keyCode, scanCode, modifiers);
        }
        if (editorDropdown.keyPressed(keyCode)) {
            return true;
        }
        if (valueDialog.active()) {
            return valueDialog.keyPressed(keyCode, scanCode, modifiers);
        }
        if (KeyRegistry.EDIT_HUD.isActiveAndMatches(InputConstants.getKey(keyCode, scanCode))) {
            requestClose();
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_ESCAPE && choosingParent) {
            choosingParent = false;
            status = "Parent selection cancelled";
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_TAB) {
            editorDropdown.close();
            compact = !compact;
            draggingPanel = false;
            inspector.invalidateScrollBar();
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_S && (modifiers & GLFW.GLFW_MOD_CONTROL) != 0) {
            saveAndClose();
            return true;
        }
        if (selected != null && !choosingParent) {
            if (keyCode == GLFW.GLFW_KEY_R) {
                manager.resetPreviewWidget(selected);
                return true;
            }
            int amount = (modifiers & GLFW.GLFW_MOD_SHIFT) != 0 ? 10 : 1;
            int dx = 0;
            int dy = 0;
            switch (keyCode) {
                case GLFW.GLFW_KEY_LEFT -> dx = -amount;
                case GLFW.GLFW_KEY_RIGHT -> dx = amount;
                case GLFW.GLFW_KEY_UP -> dy = -amount;
                case GLFW.GLFW_KEY_DOWN -> dy = amount;
                default -> {
                }
            }
            if (dx != 0 || dy != 0) {
                HudLayoutOffsets.Offset current = manager.getOffset(selected);
                manager.setPreviewOffset(selected, current.x() + dx, current.y() + dy);
                return true;
            }
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean charTyped(char codePoint, int modifiers) {
        if (valueDialog.textureOpen()) {
            return true;
        }
        if (exitConfirmation.isOpen()) {
            return true;
        }
        if (valueDialog.active()) {
            return valueDialog.charTyped(codePoint, modifiers);
        }
        return super.charTyped(codePoint, modifiers);
    }

    @Override
    public void onClose() {
        requestClose();
    }

    @Override
    public void removed() {
        manager.cancelEditing();
        super.removed();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
