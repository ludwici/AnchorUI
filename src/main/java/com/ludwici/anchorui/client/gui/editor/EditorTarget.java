package com.ludwici.anchorui.client.gui.editor;

import com.google.gson.JsonArray;
import com.ludwici.anchorui.api.style.PositionElement;

import java.util.List;

public interface EditorTarget {
    List<PositionElement.Constraint> anchors(String id);

    boolean setAnchors(String id, List<PositionElement.Constraint> values);

    boolean resetAnchors(String id);

    JsonArray animations(String id);

    boolean setAnimations(String id, JsonArray tracks);

    boolean setAppearance(String id, AppearanceInspectorControls.Control control, String value);

    boolean resetAppearance(String id, AppearanceInspectorControls.Control control);

    boolean setLayout(String id, LayoutInspectorControls.Control control, String value);

    boolean resetLayout(String id, LayoutInspectorControls.Control control);

    boolean adjustLayout(String id, LayoutInspectorControls.Control control, int direction);

    String layoutError();

    String saveError();

    void refresh();
}
