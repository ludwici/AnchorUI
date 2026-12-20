package com.ludwici.anchorui.client.gui;

import com.ludwici.anchorui.KeyRegistry;
import com.ludwici.anchorui.api.layout.AnchorLayout;
import com.ludwici.anchorui.api.layout.WidgetContainers;
import com.ludwici.anchorui.api.style.ElementAnchor;
import com.ludwici.anchorui.api.style.PositionElement;
import com.ludwici.anchorui.client.hud.AnchorHudManager;
import com.ludwici.anchorui.client.UiResourceManager;
import com.ludwici.anchorui.client.hud.HudLayoutOffsets;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonElement;
import com.ludwici.anchorui.client.gui.editor.EditorStateValues;
import com.ludwici.anchorui.client.gui.editor.EditorTheme;
import com.ludwici.anchorui.client.gui.editor.EditorButton;
import com.google.gson.JsonArray;
import com.ludwici.anchorui.client.gui.editor.AnimationInspectorControls;
import com.ludwici.anchorui.client.hud.HudSnap;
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
import com.ludwici.anchorui.client.gui.editor.AppearanceInspectorControls;
import com.ludwici.anchorui.client.gui.editor.InspectorSections;
import com.ludwici.anchorui.client.gui.editor.EditorInspectorTabs;
import com.ludwici.anchorui.client.gui.editor.EditorDiagnostics;
import com.ludwici.anchorui.client.gui.editor.AnchorInspectorRows;
import com.ludwici.anchorui.client.gui.editor.AnchorInspectorControls;
import com.ludwici.anchorui.client.gui.editor.EditorAnchorGuide;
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
import java.util.Objects;

public final class AnchorScreenEditorScreen extends Screen {
    private static final int WIDTH = EditorInspectorChrome.WIDTH;
    private static final int OUTLINE = EditorTheme.CANVAS_BOUNDS;
    private static final int SELECTED = EditorTheme.CANVAS_SELECTION;
    private static final int GUIDES = EditorTheme.CANVAS_GUIDE;
    private static final int INSPECTOR_LINE_HEIGHT = EditorInspector.LINE_HEIGHT;
    private static final int RESET_SIZE = 11;
    private static EditorPanel.Placement savedPlacement;
    private static final float INSPECTOR_SCALE = EditorInspector.SCALE;

    private final Map<Integer, AnimationAction> animationActions = new HashMap<>();
    private final Map<Integer, AnchorAction> anchorActions = new HashMap<>();

    private final AnchorScreen target;
    private final WidgetListPanel widgetList;
    private List<AnchorScreen.EditorHandle> frameHandles = List.of();
    private List<WidgetListPanel.Entry> frameEntries = List.of();
    private final List<Button> controls = new ArrayList<>();
    private final EditorDropdown editorDropdown = new EditorDropdown();
    private final EditorInspector inspector = new EditorInspector();
    private final EditorTarget editorTarget = new EditorTarget() {
        @Override
        public List<PositionElement.Constraint> anchors(String id) {
            return target.editorAnchorConstraints(id);
        }

        @Override
        public boolean setAnchors(String id, List<PositionElement.Constraint> values) {
            return target.editorSetAnchorConstraints(id, values);
        }

        @Override
        public boolean resetAnchors(String id) {
            return target.editorResetAnchorConstraints(id);
        }

        @Override
        public JsonArray animations(String id) {
            return target.editorAnimations(id);
        }

        @Override
        public boolean setAnimations(String id, JsonArray tracks) {
            return target.editorSetAnimations(id, tracks);
        }

        @Override
        public boolean setAppearance(String id, AppearanceInspectorControls.Control control, String value) {
            return target.editorSetAppearance(id, control, value);
        }

        @Override
        public boolean resetAppearance(String id, AppearanceInspectorControls.Control control) {
            return target.editorResetAppearance(id, control);
        }

        @Override
        public boolean setLayout(String id, LayoutInspectorControls.Control control, String value) {
            return target.editorSetLayout(id, control, value);
        }

        @Override
        public boolean resetLayout(String id, LayoutInspectorControls.Control control) {
            return target.editorResetLayout(id, control);
        }

        @Override
        public boolean adjustLayout(String id, LayoutInspectorControls.Control control, int direction) {
            return target.editorAdjustLayout(id, control, direction);
        }

        @Override
        public String layoutError() {
            return target.editorLayoutFailure();
        }

        @Override
        public String saveError() {
            return target.screenSaveError();
        }

        @Override
        public void refresh() {
            refreshSelection();
        }
    };
    private final EditorAnchorController anchorController = new EditorAnchorController(editorTarget, value -> this.status = value);
    private final EditorPropertyController propertyController = new EditorPropertyController(editorTarget, value -> this.status = value);
    private final EditorPanel panelDrag = new EditorPanel();
    private final EditorValueDialog valueDialog = new EditorValueDialog(() -> {
        if (this.hide != null) {
            updateControls();
        }
    }, () -> this.status, value -> this.status = value);
    private final InspectorSections inspectorSections = new InspectorSections();
    private final EditorListPreviewControls listPreviewControls = new EditorListPreviewControls();
    private final EditorInspectorTabs inspectorTabs = new EditorInspectorTabs();
    private String sourceJson = "{}";
    private String sourceJsonId;
    private int inspectorMouseX;
    private int inspectorMouseY;
    private AnchorScreen.EditorHandle selected;
    private int focusedAnchorIndex = -1;
    private Button hide;
    private Button parent;
    private Button reset;
    private Button deleteWidget;
    private Button stateButton;
    private static final String EDIT_STATE_VALUE = "Edit value...";
    private boolean pickingParent;
    private boolean compact;
    private boolean inspectorCollapsed;
    private boolean layoutInitialized;
    private int inspectorWidth = WIDTH;
    private boolean draggingPanel;
    private int panelLeft = -1;
    private int panelTop = 12;
    private boolean dragging;
    private HudSnap.Widget dragOrigin;
    private HudSnap.Result snapped;
    private double startX;
    private double startY;
    private HudLayoutOffsets.Offset startOffset;
    private String status = "";
    private EditorExitConfirmation exitConfirmation;

    public AnchorScreenEditorScreen(AnchorScreen target) {
        super(Component.literal("Anchor UI Screen Editor"));
        this.target = target;
        this.widgetList = new WidgetListPanel(target.editorNamespace());
    }

    @Override
    protected void init() {
        if (!target.isScreenEditing()) {
            target.beginScreenEditing();
        }
        controls.clear();
        editorDropdown.close();
        exitConfirmation = new EditorExitConfirmation(width, height, this::discardAndClose, this::save);
        widgetList.resize(width, height);
        inspectorWidth = Math.min(WIDTH, Math.max(150, width - 116));
        if (!layoutInitialized) {
            if (savedPlacement == null) {
                panelLeft = Math.max(2, width - inspectorWidth - 8);
            } else {
                panelLeft = savedPlacement.x();
                panelTop = savedPlacement.y();
                inspectorCollapsed = savedPlacement.collapsed();
            }
            layoutInitialized = true;
        }
        clampPanel();
        if (!inspectorCollapsed && widgetList.overlaps(panelX(), panelTop, panelX() + inspectorWidth, panelTop + expandedPanelHeight())) {
            inspectorCollapsed = true;
            clampPanel();
        }
        rememberPanel();
        int x = panelX();
        int y = panelTop;
        add(x + 7, y + 27, 100, "+ Add widget", EditorButton.Role.PRIMARY, button -> openCreateWidgetMenu());
        deleteWidget = add(x + 114, y + 27, 100, "Delete", EditorButton.Role.DANGER, button -> deleteCreatedWidget());
        hide = add(x + 7, y + 47, 65, "Hide", button -> openVisibility(button.getX(), button.getY(), button.getWidth(), button.getHeight()));
        parent = add(x + 77, y + 47, 65, "Parent", button -> pickParent());
        reset = add(x + 147, y + 47, 65, "Reset", button -> reset());
        add(x + 7, y + 100, 100, "Save", EditorButton.Role.PRIMARY, button -> save());
        add(x + 114, y + 100, 100, "Cancel", button -> requestClose());
        stateButton = EditorButton.control(Component.literal("State"), button -> openStateKeys()).bounds(0, 0, 44, 17).build();
        addRenderableWidget(stateButton);
        positionControls();
        createAppearanceInput();
        updateControls();
    }

    private Button add(int x, int y, int width, String label, Button.OnPress action) {
        return add(x, y, width, label, EditorButton.Role.NORMAL, action);
    }

    private Button add(int x, int y, int width, String label, EditorButton.Role role, Button.OnPress action) {
        Button button = EditorButton.control(Component.literal(label), action).role(role).bounds(x, y, width, 17).build();
        controls.add(button);
        addRenderableWidget(button);
        return button;
    }

    private int panelX() {
        return panelLeft;
    }

    private void clampPanel() {
        EditorPanel.Position position = EditorPanel.clamp(panelLeft, panelTop, width, height, inspectorWidth, inspectorCollapsed ? EditorInspectorChrome.HEADER_HEIGHT : EditorInspectorChrome.MIN_HEIGHT, inspectorCollapsed);
        panelLeft = position.x();
        panelTop = position.y();
    }

    private void rememberPanel() {
        savedPlacement = new EditorPanel.Placement(panelLeft, panelTop, inspectorCollapsed);
    }

    private int expandedPanelHeight() {
        return EditorInspectorChrome.expandedHeight(height, panelTop);
    }

    private int inspectorTop() {
        return panelTop + EditorInspectorChrome.CONTENT_TOP;
    }

    private int inspectorBottom() {
        return EditorInspectorChrome.contentBottom(panelTop, expandedPanelHeight());
    }

    private boolean insideInspector(double x, double y) {
        return !compact && !inspectorCollapsed && x >= panelX() && x < panelX() + inspectorWidth
                && y >= inspectorTop() && y < inspectorBottom();
    }

    private int visiblePanelX() {
        return EditorInspectorChrome.visibleX(panelX(), inspectorWidth, inspectorCollapsed);
    }

    private int visiblePanelWidth() {
        return EditorInspectorChrome.visibleWidth(inspectorWidth, inspectorCollapsed);
    }

    private void toggleInspector() {
        inspectorCollapsed = !inspectorCollapsed;
        clampPanel();
        if (!inspectorCollapsed && widgetList.overlaps(panelX(), panelTop, panelX() + inspectorWidth, panelTop + expandedPanelHeight())) {
            widgetList.setCollapsed(true);
        }
        editorDropdown.close();
        draggingPanel = false;
        positionControls();
        updateControls();
        rememberPanel();
    }

    private void positionControls() {
        EditorInspectorChrome.positionControls(controls, stateButton, panelX(), panelTop, inspectorWidth, expandedPanelHeight());
    }

    private void updateControls() {
        boolean hasSelection = selected != null;
        hide.active = hasSelection;
        reset.active = hasSelection;
        parent.active = hasSelection;
        deleteWidget.active = hasSelection && target.editorIsCreatedWidget(selected.id());
        hide.setMessage(Component.literal(hasSelection ? selected.visibilityOverride().label() : "Visibility"));
        parent.setMessage(Component.literal(pickingParent ? "Pick target..." : "Parent"));
        for (Button button : controls) {
            button.visible = !compact && !inspectorCollapsed;
        }
        stateButton.visible = !compact && !inspectorCollapsed && !target.uiState().snapshot().isEmpty();
    }

    private void select(String id) {
        String previousId = selected == null ? null : selected.id();
        if (!Objects.equals(id, previousId)) {
            editorDropdown.close();
            sourceJsonId = null;
            focusedAnchorIndex = -1;
            resetInspectorScroll();
        }
        selected = null;
        if (id != null) {
            for (AnchorScreen.EditorHandle handle : target.editorHandles()) {
                if (handle.id().equals(id)) {
                    selected = handle;
                    break;
                }
            }
        }
        updateControls();
    }

    private void refreshFrameHandles() {
        List<AnchorScreen.EditorHandle> allHandles = target.editorHandles();
        frameHandles = allHandles.stream().filter(AnchorScreen.EditorHandle::visible).toList();
        frameEntries = target.editorWidgetEntries();
        if (selected != null) {
            AnchorScreen.EditorHandle current = null;
            for (AnchorScreen.EditorHandle handle : allHandles) {
                if (handle.id().equals(selected.id())) {
                    current = handle;
                    break;
                }
            }
            if (current == null) {
                select(null);
                pickingParent = false;
                updateControls();
            } else {
                selected = current;
            }
            if (selected == null || !selected.visible()) {
                dragging = false;
                dragOrigin = null;
                snapped = null;
            }
        }
    }

    private void openStateKeys() {
        List<String> keys = new ArrayList<>(target.uiState().snapshot().keySet());
        if (!keys.isEmpty()) {
            editorDropdown.open(stateButton.getX(), stateButton.getY(), 130, stateButton.getHeight(), width, height, keys, keys.getFirst(), this::openStateValues);
        }
    }

    private void openStateValues(String key) {
        JsonElement current = target.uiState().get(key);
        List<String> values = new ArrayList<>(target.editorStateChoices(key));
        values.add(EDIT_STATE_VALUE);
        editorDropdown.open(stateButton.getX(), stateButton.getY(), 130, stateButton.getHeight(), width, height, values, current.toString(), value -> {
            if (EDIT_STATE_VALUE.equals(value)) {
                status = "";
                valueDialog.openText("State: " + key, EditorStateValues.inputValue(current), input -> {
                    applyStateValue(key, EditorStateValues.parseInput(target.uiState().get(key), input));
                    return true;
                });
            } else {
                applyStateValue(key, JsonParser.parseString(value));
            }
        });
    }

    private void applyStateValue(String key, JsonElement value) {
        target.uiState().set(key, value);
        target.editorRefreshPreview();
        select(null);
        pickingParent = false;
        dragging = false;
        dragOrigin = null;
        snapped = null;
        status = "";
        refreshFrameHandles();
        updateControls();
    }

    private void selectFromList(WidgetListPanel.Entry entry) {
        if (pickingParent && selected != null) {
            chooseParentTarget(entry.id());
            return;
        }
        select(entry.id());
        status = "";
        dragging = false;
        dragOrigin = null;
        snapped = null;
    }

    private AnchorScreen.EditorHandle hit(double x, double y) {
        return EditorSelection.hit(frameHandles, AnchorScreen.EditorHandle::bounds, handle -> target.editorHitInsideClip(handle.id(), x, y), x, y);
    }

    private AnchorScreen.EditorHandle hitParentPanel(double x, double y) {
        return EditorSelection.hit(frameHandles, AnchorScreen.EditorHandle::bounds, handle -> target.editorIsContainer(handle.id()) && target.editorHitInsideClip(handle.id(), x, y) && (selected == null || !selected.id().equals(handle.id())), x, y);
    }

    private void refreshSelection() {
        if (selected != null) {
            select(selected.id());
        }
    }

    private void save() {
        if (target.saveScreenEditing()) {
            minecraft.setScreen(target);
        } else {
            status = target.screenSaveError();
        }
    }

    private void requestClose() {
        if (target.hasUnsavedScreenChanges()) {
            exitConfirmation.show();
        } else {
            discardAndClose();
        }
    }

    private void discardAndClose() {
        target.cancelScreenEditing();
        minecraft.setScreen(target);
    }

    private void openVisibility(int x, int y, int buttonWidth, int buttonHeight) {
        if (selected == null) {
            return;
        }
        String id = selected.id();
        editorDropdown.open(x, y, buttonWidth, buttonHeight, width, height, HudLayoutOffsets.Visibility.labels(), selected.visibilityOverride().label(), value -> {
            target.editorVisibility(id, HudLayoutOffsets.Visibility.fromLabel(value));
            refreshSelection();
        });
    }

    private void reset() {
        if (selected != null && target.resetEditorWidget(selected.id())) {
            refreshSelection();
        }
    }

    private void resetAll() {
        target.resetAllEditorWidgets();
        refreshSelection();
    }

    private void openCreateWidgetMenu() {
        if (selected != null && target.editorIsPreviewWidget(selected.id())) {
            status = "Edit the template to add permanent children";
            return;
        }
        String parentId = selected != null && target.editorIsContainer(selected.id()) ? selected.id() : null;
        editorDropdown.open(panelX() + 7, panelTop + EditorInspectorChrome.ADD_TOP, inspectorWidth - 14, EditorInspectorChrome.BUTTON_HEIGHT, width, height,
                EditorWidgetCreation.types(), "", type -> {
                    String id = target.editorCreateWidget(type);
                    if (id == null) {
                        status = target.screenSaveError();
                        return;
                    }
                    boolean moved = parentId == null || target.editorMoveIntoContainer(id, parentId);
                    select(id);
                    refreshFrameHandles();
                    status = moved ? "Created " + id : "Created at root; could not add to " + parentId;
                });
    }

    private void deleteCreatedWidget() {
        if (selected == null || !target.editorIsCreatedWidget(selected.id())) {
            return;
        }
        String id = selected.id();
        if (target.editorDeleteCreatedWidget(id)) {
            select(null);
            refreshFrameHandles();
            status = "Deleted " + id;
        } else {
            status = target.screenSaveError();
        }
    }

    private boolean updateAnchor(String id, List<PositionElement.Constraint> values) {
        return anchorController.update(id, values);
    }

    private boolean clickAnchorAction(double mouseX, double mouseY) {
        int row = EditorInspector.rowAt(mouseY, inspectorTop(), inspector.offset());
        return anchorController.click(anchorActions.get(row), row, selected == null ? null : selected.id(), mouseX, panelX() + inspectorWidth, hasShiftDown(), inspectorSections, index -> focusedAnchorIndex = index, this::openAnchorChoice, this::openAnchorInput);
    }

    private void openAnchorChoice(AnchorAction action, int row, String id, List<PositionElement.Constraint> values) {
        List<String> parents = target.editorHandles().stream().map(AnchorScreen.EditorHandle::id).toList();
        EditorAnchorController.Choice choice = EditorAnchorController.choices(action, id, values, parents);
        int y = inspectorTop() - inspector.offset() + row * INSPECTOR_LINE_HEIGHT;
        editorDropdown.open(panelX() + 7, y, inspectorWidth - 24, INSPECTOR_LINE_HEIGHT, width, height, choice.options(), choice.current(), value -> anchorController.select(action, id, value, () -> selected == null ? null : selected.id()));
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
        String id = selected.id();
        LayoutInspectorControls.Control control = hitbox.control();
        editorDropdown.open(hitbox.x() - 106, hitbox.y(), EditorInspectorButton.SIZE, RESET_SIZE, width, height, LayoutInspectorControls.choices(control), control.value().replace("anchorui:", ""), value -> propertyController.setLayout(id, control, value));
    }

    private void openAppearanceDropdown(AppearanceHitbox hitbox) {
        if (selected == null) {
            return;
        }
        String id = selected.id();
        AppearanceInspectorControls.Control control = hitbox.control();
        editorDropdown.open(hitbox.x() - 106, hitbox.y(), EditorInspectorButton.SIZE, RESET_SIZE, width, height, control.field().choices(), control.value(), value -> propertyController.setAppearance(id, control, value));
    }

    private void pickParent() {
        editorDropdown.close();
        pickingParent = !pickingParent;
        status = pickingParent ? "Pick a container to add the widget, or empty space for screen" : "";
        updateControls();
    }

    private void chooseParentTarget(String id) {
        if (selected == null || selected.id().equals(id)) {
            status = "Choose a different widget";
            return;
        }
        boolean success;
        if ("screen".equals(id)) {
            success = target.editorMoveToRoot(selected.id());
        } else if (target.editorIsContainer(id)) {
            success = target.editorMoveIntoContainer(selected.id(), id);
        } else {
            success = target.editorAnchor(selected.id(), id, selected.point(), selected.anchor());
        }
        status = success ? ("screen".equals(id) ? "Moved to screen root"
                : target.editorIsContainer(id) ? "Moved into " + id
                : "Anchor target: " + id)
                : "Invalid parent or circular container relationship";
        if (success) {
            pickingParent = false;
        }
        refreshSelection();
        updateControls();
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
    }

    @Override
    protected void renderBlurredBackground(float partialTick) {
    }

    boolean edits(AnchorScreen screen) {
        return target == screen;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        boolean inspectorInteractive = !valueDialog.active() && !exitConfirmation.isOpen()
                && !editorDropdown.isOpen();
        inspectorMouseX = inspectorInteractive ? mouseX : Integer.MIN_VALUE;
        inspectorMouseY = inspectorInteractive ? mouseY : Integer.MIN_VALUE;
        target.renderEditorPreview(graphics, partialTick);
        refreshFrameHandles();
        for (AnchorScreen.EditorHandle handle : frameHandles) {
            AnchorLayout.Bounds b = handle.bounds();
            int color = selected != null && selected.id().equals(handle.id()) ? SELECTED : OUTLINE;
            outline(graphics, b.x(), b.y(), b.width(), b.height(), color);
            if (selected != null && selected.id().equals(handle.id())) {
                graphics.drawString(font, handle.id(), b.x(), b.y() - 10, color, false);
            }
        }
        if (selected != null && !selected.visible()) {
            AnchorLayout.Bounds b = selected.bounds();
            outline(graphics, b.x(), b.y(), Math.max(1, b.width()), Math.max(1, b.height()), SELECTED);
            graphics.drawString(font, selected.id() + " (hidden)", b.x(), Math.max(0, b.y() - 10), SELECTED, false);
        }
        renderAnchorGuide(graphics);
        if (dragging && snapped != null) {
            if (snapped.guideX() != null) {
                graphics.fill(snapped.guideX(), 0, snapped.guideX() + 1, height, GUIDES);
            }
            if (snapped.guideY() != null) {
                graphics.fill(0, snapped.guideY(), width, snapped.guideY() + 1, GUIDES);
            }
        }
        if (compact) {
            graphics.drawString(font, "Screen Editor (Tab: show panel, F8: exit)", 8, 7, SELECTED, false);
            exitConfirmation.render(graphics, font, mouseX, mouseY, partialTick);
            return;
        }
        graphics.pose().pushPose();
        graphics.pose().translate(0.0F, 0.0F, 300.0F);
        try {
            int x = visiblePanelX();
            int y = panelTop;
            EditorInspectorChrome.renderPanel(graphics, font, x, y, visiblePanelWidth(), expandedPanelHeight(), inspectorCollapsed, inspectorMouseX, inspectorMouseY);
            if (!inspectorCollapsed) {
                EditorInspectorChrome.renderTabs(inspectorTabs, graphics, font, x, y, inspectorWidth, inspectorMouseX, inspectorMouseY);
                renderInspector(graphics);
                EditorInspectorChrome.renderStatus(graphics, font, status, x, y, inspectorWidth, expandedPanelHeight());
            }
            int backgroundMouseX = !valueDialog.active() && !exitConfirmation.isOpen() ? mouseX : Integer.MIN_VALUE;
            int backgroundMouseY = !valueDialog.active() && !exitConfirmation.isOpen() ? mouseY : Integer.MIN_VALUE;
            super.render(graphics, backgroundMouseX, backgroundMouseY, partialTick);
            graphics.flush();
            graphics.pose().pushPose();
            try {
                graphics.pose().translate(0, 0, 100);
                widgetList.render(graphics, font, backgroundMouseX, backgroundMouseY, frameEntries, selected == null ? null : selected.id(), pickingParent);
                graphics.flush();
            } finally {
                graphics.pose().popPose();
            }
            editorDropdown.render(graphics, font, mouseX, mouseY);
            valueDialog.render(graphics, font, mouseX, mouseY, partialTick, width, height, EditorTheme.ACCENT_TEXT);
            exitConfirmation.render(graphics, font, mouseX, mouseY, partialTick);
        } finally {
            graphics.pose().popPose();
        }
    }

    private void renderAnchorGuide(GuiGraphics graphics) {
        if (compact || inspectorCollapsed || selected == null || focusedAnchorIndex < 0 || !inspectorSections.expanded("anchors")) {
            return;
        }
        List<PositionElement.Constraint> anchors = target.editorAnchorConstraints(selected.id());
        if (focusedAnchorIndex >= anchors.size()) {
            focusedAnchorIndex = -1;
            return;
        }
        PositionElement.Constraint constraint = anchors.get(focusedAnchorIndex);
        AnchorLayout.Bounds targetBounds = "screen".equals(constraint.relativeTo()) ? new AnchorLayout.Bounds(0, 0, width, height) : null;
        if (targetBounds == null) {
            for (AnchorScreen.EditorHandle handle : target.editorHandles()) {
                if (handle.id().equals(constraint.relativeTo())) {
                    targetBounds = handle.bounds();
                    if (!handle.visible()) {
                        outline(graphics, targetBounds.x(), targetBounds.y(), targetBounds.width(), targetBounds.height(), EditorTheme.CANVAS_TARGET);
                    }
                    break;
                }
            }
        }
        if (targetBounds != null) {
            EditorAnchorGuide.draw(graphics, font, EditorAnchorGuide.connect(selected.bounds(), targetBounds, constraint), width, height);
        }
    }

    private void renderInspector(GuiGraphics graphics) {
        inspector.render(graphics, font, minecraft, panelX(), inspectorWidth, inspectorTop(), inspectorBottom(), inspectorMouseX, inspectorMouseY, inspectorLines(), inspectorSections, anchorActions, false);
    }

    private void createAppearanceInput() {
        valueDialog.init(font, width, height, this::addRenderableWidget, this::setFocused);
    }

    private void openAppearanceInput(String id, AppearanceInspectorControls.Control control) {
        status = "";
        editorDropdown.close();
        valueDialog.openAppearance(this, minecraft, control, width, height, value -> propertyController.setAppearance(id, control, value));
    }

    private List<Row> inspectorLines() {
        List<Row> lines = new ArrayList<>();
        inspectorSections.clearHeaders();
        listPreviewControls.clearActions();
        animationActions.clear();
        anchorActions.clear();
        EditorDiagnostics.Summary diagnostics = EditorDiagnostics.summarize(target.getLayoutError(), target.getLayoutWarnings(), UiResourceManager.INSTANCE.getResourceIssues().stream().filter(issue -> issue.appliesToScreen(target.editorResourceId())).toList());
        if (inspectorTabs.active(EditorInspectorTabs.Page.MORE) && !diagnostics.empty()) {
            appendSection(lines, "diagnostics", diagnostics.title());
            if (inspectorSections.expanded("diagnostics")) {
                EditorInspectorRows.diagnostics(lines, font, inspectorWidth, inspectorSections, diagnostics);
            }
        }
        if (selected == null) {
            return lines;
        }

        if (target.editorIsPreviewWidget(selected.id())) {
            EditorInspectorRows.append(lines, font, inspectorWidth, "PREVIEW WIDGET - changes are temporary", EditorTheme.WARNING, null, false);
            EditorInspectorRows.action(lines, font, inspectorWidth, inspectorSections, "preview_parent_list", "< Return to list");
        }
        if (inspectorTabs.active(EditorInspectorTabs.Page.POSITION)) {
            appendSection(lines, "widget", "POSITION & VISIBILITY");
            if (inspectorSections.expanded("widget")) {
                appendInspectorLine(lines, "id: " + selected.id(), EditorTheme.TEXT, null, false);
                appendInspectorLine(lines, "container: " + target.editorStructuralParent(selected.id()), EditorTheme.TEXT, null, false);
                AnchorLayout.Bounds bounds = selected.bounds();
                appendInspectorLine(lines, "screen: " + bounds.x() + ", " + bounds.y(), EditorTheme.TEXT, null, false);
                appendInspectorLine(lines, "size: " + bounds.width() + " x " + bounds.height(), EditorTheme.TEXT, null, false);
                appendProperty(lines, "user offset: " + selected.offset().x() + ", " + selected.offset().y(), AnchorHudManager.EditableProperty.OFFSET);
                EditorInspectorRows.action(lines, font, inspectorWidth, inspectorSections, "toggle_visibility", "Visibility: " + selected.visibilityOverride().label() + " ▼");
                if (!selected.visible()) {
                    appendInspectorLine(lines, target.editorVisibilityReason(selected.id()), EditorTheme.MUTED, null, false);
                    appendInspectorLine(lines, "Details: More > SOURCE JSON; parent in Widgets.", EditorTheme.MUTED, null, false);
                }
                if (selected.visibilityOverride() != HudLayoutOffsets.Visibility.DEFAULT) {
                    appendProperty(lines, "Reset visibility override", AnchorHudManager.EditableProperty.VISIBILITY);
                }
            }
            List<PositionElement.Constraint> anchors = target.editorAnchorConstraints(selected.id());
            if (!anchors.isEmpty()) {
                appendSection(lines, "anchors", "ANCHORS (" + anchors.size() + ")");
                if (inspectorSections.expanded("anchors")) {
                    appendAnchorAction(lines, "[+] Add anchor", -1, "add");
                    appendAnchorAction(lines, "Reset anchors to resource defaults", -1, "reset");
                    for (int index = 0; index < anchors.size(); index++) {
                        PositionElement.Constraint entry = anchors.get(index);
                        String section = "constraint:" + selected.id() + ":" + index;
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
            List<LayoutInspectorControls.Control> layoutControls = target.editorLayoutControls(selected.id());
            if (layoutControls.isEmpty()) {
                appendInspectorLine(lines, "No automatic layout properties. Select a container or a child of a container.", EditorTheme.MUTED, null, false);
            } else {
                appendSection(lines, "layout", "COMPONENT / LAYOUT");
                if (inspectorSections.expanded("layout")) {
                    for (LayoutInspectorControls.Control control : layoutControls) {
                        String label = control.booleanField() ? control.label() : control.label() + ": " + control.value();
                        int width = Math.max(38, (int) ((inspectorWidth - 98) / INSPECTOR_SCALE));
                        String clipped = font.plainSubstrByWidth(label, width);
                        lines.add(new Row(Component.literal(clipped).getVisualOrderText(), control.modified() ? EditorTheme.ACCENT : EditorTheme.TEXT, null, control.modified(), null, control));
                    }
                }
            }
        }
        if (inspectorTabs.active(EditorInspectorTabs.Page.STYLE)) {
            String listId = selected.id();
            listPreviewControls.append(lines, font, inspectorWidth, inspectorSections, listId, target.editorListConfig(listId), target.editorListPreview(listId), () -> target.editorLiveListRows(listId), rows -> {
                boolean changed = target.editorSetListPreview(listId, rows);
                status = changed ? "" : target.screenSaveError();
                return changed;
            }, valueDialog, value -> status = value,
            (choices, choice) -> editorDropdown.open(panelX() + 7, inspectorTop(), inspectorWidth - 14, INSPECTOR_LINE_HEIGHT, width, height, choices, "", choice), index -> {
                String widgetId = target.editorPreviewRowWidget(listId, index);
                if (widgetId == null) {
                    status = "Row is outside maxEntries or could not be rendered";
                } else {
                    select(widgetId);
                    inspectorTabs.select(EditorInspectorTabs.Page.STYLE);
                    status = "Preview widget (not saved)";
                }
            });
            List<AppearanceInspectorControls.Control> appearanceControls = target.editorAppearanceControls(selected.id());
            if (!appearanceControls.isEmpty()) {
                appendSection(lines, "visual", "VISUAL / CONTENT");
                if (inspectorSections.expanded("visual")) {
                    for (AppearanceInspectorControls.Control control : appearanceControls) {
                        String label = control.booleanField() ? control.field().label() : control.field().label() + ": " + control.value();
                        String clipped = font.plainSubstrByWidth(label, Math.max(38, (int) ((inspectorWidth - 98) / INSPECTOR_SCALE)));
                        lines.add(new Row(Component.literal(clipped).getVisualOrderText(), control.modified() ? EditorTheme.ACCENT : EditorTheme.TEXT, null, control.modified(), null, null, control));
                    }
                }
            }
        }
        if (inspectorTabs.active(EditorInspectorTabs.Page.MOTION)) {
            appendSection(lines, "animation", "ANIMATIONS");
            if (inspectorSections.expanded("animation")) {
                appendAnimationAction(lines, "[+] Add animation", "add", -1);
                JsonArray tracks = target.editorAnimations(selected.id());
                List<AppearanceInspectorControls.Control> controls = AnimationInspectorControls.describe(tracks, target.editorDefaultAnimations(selected.id()));
                for (int index = 0; index < tracks.size(); index++) {
                    JsonObject track = tracks.get(index).getAsJsonObject();
                    String trackId = track.get("id").getAsString();
                    String trigger = track.has("trigger") ? track.get("trigger").getAsString() : "open";
                    String key = "track:" + selected.id() + ":" + trackId;
                    appendSection(lines, key, "  " + trackId + " (" + trigger + ")");
                    if (!inspectorSections.expanded(key)) {
                        continue;
                    }
                    String prefix = "animations.t" + index + ".";
                    for (AppearanceInspectorControls.Control control : controls) {
                        if (control.field().path().startsWith(prefix)) {
                            String label = control.booleanField() ? control.field().label() : control.field().label() + ": " + control.value();
                            String clipped = font.plainSubstrByWidth(label, Math.max(38, (int) ((inspectorWidth - 98) / INSPECTOR_SCALE)));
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
                if (!selected.id().equals(sourceJsonId)) {
                    sourceJson = EditorInspectorRows.sourceJson(target.editorSourceSettings(selected.id()));
                    sourceJsonId = selected.id();
                }
                EditorInspectorRows.source(lines, font, inspectorWidth, inspectorSections, sourceJson);
            }
            appendSection(lines, "current_json", "CURRENT JSON (read only)");
            if (inspectorSections.expanded("current_json")) {
                String parent = target.editorStructuralParent(selected.id());
                if (!"(none)".equals(parent)) {
                    EditorInspectorRows.append(lines, font, inspectorWidth, "Paste in children of " + parent, EditorTheme.MUTED, null, false);
                }
                EditorInspectorRows.json(lines, font, inspectorWidth, inspectorSections, "copy_current_json", EditorInspectorRows.sourceJson(target.editorCurrentSettings(selected.id())));
            }
        }
        return lines;
    }

    private void appendAnchorAction(List<Row> lines, String text, int index, String field) {
        EditorInspectorRows.anchor(lines, font, inspectorWidth, anchorActions, text, index, field);
    }

    private void appendAnimationAction(List<Row> lines, String title, String action, int index) {
        animationActions.put(lines.size(), new AnimationAction(action, index));
        appendInspectorLine(lines, title, action.equals("delete") ? EditorTheme.ERROR : EditorTheme.ACCENT, null, false);
    }

    private boolean clickAnimationAction(double mouseY) {
        int row = EditorInspector.rowAt(mouseY, inspectorTop(), inspector.offset());
        return EditorAnimationController.click(editorTarget, animationActions.get(row), selected == null ? null : selected.id(), value -> this.status = value);
    }

    private void appendSection(List<Row> lines, String id, String title) {
        EditorInspectorRows.section(lines, font, inspectorWidth, inspectorSections, id, title, EditorTheme.ACCENT_TEXT);
    }

    private void appendProperty(List<Row> lines, String label, AnchorHudManager.EditableProperty property) {
        appendInspectorLine(lines, label, selected.isModified(property) ? EditorTheme.ACCENT : EditorTheme.TEXT, property, selected.isModified(property));
    }

    private void appendInspectorLine(List<Row> lines, String label, int color, AnchorHudManager.EditableProperty property, boolean modified) {
        EditorInspectorRows.append(lines, font, inspectorWidth, label, color, property, modified);
    }

    private void resetInspectorScroll() {
        inspector.resetScroll();
    }

    private static void outline(GuiGraphics graphics, int x, int y, int width, int height, int color) {
        if (width <= 0 || height <= 0) {
            return;
        }
        graphics.fill(x, y, x + width, y + 1, color);
        graphics.fill(x, y + height - 1, x + width, y + height, color);
        graphics.fill(x, y, x + 1, y + height, color);
        graphics.fill(x + width - 1, y, x + width, y + height, color);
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
                && EditorInspectorChrome.collapseHit(mouseX, mouseY, visiblePanelX(), panelTop, visiblePanelWidth())) {
            toggleInspector();
            return true;
        }
        if (!compact && !inspectorCollapsed && !widgetList.contains(mouseX, mouseY) && button == GLFW.GLFW_MOUSE_BUTTON_LEFT
                && EditorInspectorChrome.clickTabs(inspectorTabs, mouseX, mouseY, panelX(), panelTop, inspectorWidth)) {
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
                    && widgetList.overlaps(panelX(), panelTop, panelX() + inspectorWidth, panelTop + expandedPanelHeight())) {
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
        if (!compact && mouseX >= visiblePanelX()
                && mouseX < visiblePanelX() + visiblePanelWidth()
                && mouseY >= panelTop && mouseY < panelTop + (inspectorCollapsed ? EditorInspectorChrome.HEADER_HEIGHT : expandedPanelHeight())) {
            if (insideInspector(mouseX, mouseY)) {
                String section = inspectorSections.headerAt(mouseY, inspectorTop(), inspectorBottom(), inspector.offset(), INSPECTOR_LINE_HEIGHT);
                if ("preview_parent_list".equals(section) && selected != null) {
                    select(target.editorPreviewListId(selected.id()));
                    inspectorTabs.select(EditorInspectorTabs.Page.STYLE);
                    status = "";
                    return true;
                }
                if (listPreviewControls.click(section)) {
                    return true;
                }
                if ("copy_current_json".equals(section) && selected != null) {
                    minecraft.keyboardHandler.setClipboard(EditorInspectorRows.sourceJson(target.editorCurrentSettings(selected.id())));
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
                    String prefix = selected == null ? "" : "constraint:" + selected.id() + ":";
                    if (!prefix.isEmpty() && section.startsWith(prefix)) {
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
                        propertyController.appearance(selected == null ? null : selected.id(), hitbox, action -> openAppearanceInput(selected == null ? null : selected.id(), action.control()), this::openAppearanceDropdown);
                        return true;
                    }
                }
                for (LayoutHitbox hitbox : inspector.layoutHitboxes()) {
                    if (hitbox.contains(mouseX, mouseY)) {
                        propertyController.layout(selected == null ? null : selected.id(), hitbox, this::openLayoutDropdown);
                        return true;
                    }
                }
                for (ResetHitbox hitbox : inspector.resetHitboxes()) {
                    if (hitbox.contains(mouseX, mouseY)) {
                        if (selected != null && target.resetEditorProperty(selected.id(), hitbox.property())) {
                            status = "Restored " + hitbox.property().name().toLowerCase(Locale.ROOT);
                            refreshSelection();
                        }
                        return true;
                    }
                }
            } else if (mouseY < panelTop + EditorInspectorChrome.HEADER_HEIGHT) {
                draggingPanel = true;
                panelDrag.start(mouseX, mouseY, panelLeft, panelTop);
            }
            return true;
        }
        target.editorRefreshPreview();
        refreshFrameHandles();
        if (target.mouseClickedScrollBar(mouseX, mouseY, button)) {
            dragging = false;
            dragOrigin = null;
            snapped = null;
            return true;
        }
        AnchorScreen.EditorHandle hit = hit(mouseX, mouseY);
        if (pickingParent && selected != null) {
            AnchorScreen.EditorHandle panel = hitParentPanel(mouseX, mouseY);
            chooseParentTarget(panel == null ? "screen" : panel.id());
            return true;
        }
        select(hit == null ? null : hit.id());
        if (selected != null) {
            AnchorLayout.Bounds bounds = selected.bounds();
            dragOrigin = new HudSnap.Widget(selected.id(), selected.relativeTo(), bounds.x(), bounds.y(), bounds.width(), bounds.height(), selected.visible());
            startX = mouseX;
            startY = mouseY;
            startOffset = selected.offset();
            dragging = true;
            snapped = null;
        }
        return true;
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
        if (target.mouseDraggedScrollBar(mouseX, mouseY, button, dragX, dragY)) {
            return true;
        }
        if (widgetList.dragged(mouseX, mouseY, button)) {
            if (!inspectorCollapsed && widgetList.overlaps(panelX(), panelTop, panelX() + inspectorWidth, panelTop + expandedPanelHeight())) {
                toggleInspector();
            }
            return true;
        }
        if (draggingPanel && button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            EditorPanel.Position position = panelDrag.drag(mouseX, mouseY);
            panelLeft = position.x();
            panelTop = position.y();
            clampPanel();
            if (!inspectorCollapsed && !widgetList.isCollapsed() && widgetList.overlaps(panelX(), panelTop, panelX() + inspectorWidth, panelTop + expandedPanelHeight())) {
                widgetList.setCollapsed(true);
            }
            positionControls();
            rememberPanel();
            return true;
        }
        if (!dragging || button != GLFW.GLFW_MOUSE_BUTTON_LEFT || selected == null || !selected.visible() || dragOrigin == null) {
            return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
        }
        int desiredX = dragOrigin.x() + (int) Math.round(mouseX - startX);
        int desiredY = dragOrigin.y() + (int) Math.round(mouseY - startY);
        if (hasAltDown()) {
            snapped = new HudSnap.Result(desiredX, desiredY, null, null);
        } else {
            List<HudSnap.Widget> targets = new ArrayList<>();
            for (AnchorScreen.EditorHandle handle : frameHandles) {
                AnchorLayout.Bounds b = handle.bounds();
                targets.add(new HudSnap.Widget(handle.id(), handle.relativeTo(), b.x(), b.y(), b.width(), b.height(), handle.visible()));
            }
            snapped = HudSnap.snap(dragOrigin, desiredX, desiredY, targets, width, height);
        }
        double scale = target.editorDragScale(selected.id());
        int nextX = startOffset.x() + (int) Math.round((snapped.x() - dragOrigin.x()) / scale);
        int nextY = startOffset.y() + (int) Math.round((snapped.y() - dragOrigin.y()) / scale);
        target.editorOffset(selected.id(), nextX, nextY);
        return true;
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
        if (target.mouseReleasedScrollBar(mouseX, mouseY, button)) {
            return true;
        }
        if (widgetList.released(button)) {
            return true;
        }
        if (draggingPanel && button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            draggingPanel = false;
            return true;
        }
        if (dragging && button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            dragging = false;
            snapped = null;
            dragOrigin = null;
            refreshSelection();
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
        if (insideInspector(mouseX, mouseY)) {
            inspector.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
            return true;
        }
        if (target.scrollContentsAt(mouseX, mouseY, scrollX, scrollY)) {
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
        if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
            if (pickingParent) {
                pickingParent = false;
                status = "";
                updateControls();
                return true;
            }
            requestClose();
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_TAB) {
            editorDropdown.close();
            compact = !compact;
            draggingPanel = false;
            updateControls();
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_S && (modifiers & GLFW.GLFW_MOD_CONTROL) != 0) {
            save();
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_R && selected != null) {
            reset();
            return true;
        }
        if (selected != null) {
            int amount = hasShiftDown() ? 10 : 1;
            int dx = 0;
            int dy = 0;
            switch (keyCode) {
                case GLFW.GLFW_KEY_LEFT -> dx = -amount;
                case GLFW.GLFW_KEY_RIGHT -> dx = amount;
                case GLFW.GLFW_KEY_UP -> dy = -amount;
                case GLFW.GLFW_KEY_DOWN -> dy = amount;
                default -> {
                    return super.keyPressed(keyCode, scanCode, modifiers);
                }
            }
            target.editorOffset(selected.id(), selected.offset().x() + dx, selected.offset().y() + dy);
            refreshSelection();
            return true;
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
    public void removed() {
        target.endEditorStatePreview();
        super.removed();
    }

    @Override
    public void onClose() {
        requestClose();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
