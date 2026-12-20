package com.ludwici.anchorui.client.gui.editor;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import com.ludwici.anchorui.api.binding.LocalizedText;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.util.function.Consumer;

public final class EditorTextDialog {
    private enum Mode {
        LITERAL("Literal"), TRANSLATION("Translation"), BINDING("Binding");

        private final String label;

        Mode(String label) {
            this.label = label;
        }
    }

    private final Font font;
    private final int x;
    private final int y;
    private final int width;
    private final boolean supportsBinding;
    private final EditBox value;
    private final EditBox fallback;
    private final Button modeButton;
    private final Button apply;
    private final Button cancel;
    private final Consumer<String> submit;
    private final Runnable close;
    private Mode mode;
    private String literalDraft = "";
    private String keyDraft = "";
    private String bindingDraft = "";
    private EditBox focused;

    public EditorTextDialog(Font font, int screenWidth, int screenHeight, AppearanceInspectorControls.Control control, Consumer<String> submit, Runnable close) {
        this.font = font;
        this.submit = submit;
        this.close = close;
        supportsBinding = control.supportsBinding();
        width = Math.min(320, Math.max(100, screenWidth - 12));
        x = (screenWidth - width) / 2;
        y = Math.max(2, (screenHeight - 154) / 2);
        value = new EditBox(font, x + 8, y + 50, width - 16, 19, Component.literal("Text or key"));
        fallback = new EditBox(font, x + 8, y + 84, width - 16, 19, Component.literal("Fallback"));
        value.setMaxLength(4096);
        fallback.setMaxLength(4096);
        JsonElement initial = control.textValue();
        if (LocalizedText.isTranslation(initial)) {
            JsonObject object = initial.getAsJsonObject();
            mode = Mode.TRANSLATION;
            keyDraft = object.get("key").getAsString();
            fallback.setValue(object.has("fallback") ? object.get("fallback").getAsString() : "");
        } else if (initial.isJsonObject()) {
            mode = Mode.BINDING;
            bindingDraft = initial.toString();
        } else {
            mode = Mode.LITERAL;
            literalDraft = initial.getAsString();
        }
        modeButton = EditorButton.control(Component.literal(""), button -> nextMode()).bounds(x + 8, y + 17, width - 16, 18).build();
        int half = (width - 22) / 2;
        apply = EditorButton.control(Component.literal("Apply"), button -> apply()).role(EditorButton.Role.PRIMARY).bounds(x + 8, y + 130, half, 18).build();
        cancel = EditorButton.control(Component.literal("Cancel"), button -> close.run()).bounds(x + 14 + half, y + 130, half, 18).build();
        loadMode();
    }

    private void nextMode() {
        switch (mode) {
            case LITERAL -> literalDraft = value.getValue();
            case TRANSLATION -> keyDraft = value.getValue();
            case BINDING -> bindingDraft = value.getValue();
        }
        mode = switch (mode) {
            case LITERAL -> Mode.TRANSLATION;
            case TRANSLATION -> supportsBinding ? Mode.BINDING : Mode.LITERAL;
            case BINDING -> Mode.LITERAL;
        };
        loadMode();
    }

    private void loadMode() {
        modeButton.setMessage(Component.literal("Mode: " + mode.label + " >"));
        value.setValue(switch (mode) {
            case LITERAL -> literalDraft;
            case TRANSLATION -> keyDraft;
            case BINDING -> bindingDraft;
        });
        fallback.visible = mode == Mode.TRANSLATION;
        focus(value);
    }

    private void focus(EditBox input) {
        focused = input;
        value.setFocused(input == value);
        fallback.setFocused(input == fallback);
    }

    private void apply() {
        if (mode == Mode.LITERAL) {
            submit.accept(new JsonPrimitive(value.getValue()).toString());
        } else if (mode == Mode.TRANSLATION) {
            JsonObject translated = new JsonObject();
            translated.addProperty("key", value.getValue().trim());
            if (!fallback.getValue().isEmpty()) {
                translated.addProperty("fallback", fallback.getValue());
            }
            submit.accept(translated.toString());
        } else {
            submit.accept(value.getValue());
        }
    }

    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick, int titleColor, String error) {
        graphics.pose().pushPose();
        graphics.pose().translate(0, 0, 500);
        try {
            graphics.fill(0, 0, graphics.guiWidth(), graphics.guiHeight(), EditorTheme.SCRIM);
            graphics.fill(x - 1, y - 1, x + width + 1, y + 155, EditorTheme.BORDER);
            graphics.fill(x, y, x + width, y + 154, EditorTheme.PANEL);
            graphics.drawString(font, "Text", x + 8, y + 5, titleColor, false);
            modeButton.render(graphics, mouseX, mouseY, partialTick);
            String label = switch (mode) {
                case LITERAL -> "Text";
                case TRANSLATION -> "Translation key";
                case BINDING -> "Binding JSON";
            };
            graphics.drawString(font, label, x + 8, y + 39, EditorTheme.TEXT, false);
            value.render(graphics, mouseX, mouseY, partialTick);
            if (mode == Mode.TRANSLATION) {
                graphics.drawString(font, "Fallback (optional)", x + 8, y + 73, EditorTheme.TEXT, false);
                fallback.render(graphics, mouseX, mouseY, partialTick);
                String preview = Language.getInstance().getOrDefault(value.getValue(), fallback.getValue());
                graphics.drawString(font, font.plainSubstrByWidth("Preview: " + preview, width - 16), x + 8, y + 107, EditorTheme.ACCENT_TEXT, false);
            } else if (mode == Mode.BINDING) {
                graphics.drawString(font, font.plainSubstrByWidth("Object with bind, optional path and fallback", width - 16), x + 8, y + 76, EditorTheme.MUTED, false);
            }
            if (!error.isEmpty()) {
                graphics.drawString(font, font.plainSubstrByWidth(error, width - 16), x + 8, y + 119, EditorTheme.ERROR, false);
            }
            apply.render(graphics, mouseX, mouseY, partialTick);
            cancel.render(graphics, mouseX, mouseY, partialTick);
        } finally {
            graphics.pose().popPose();
        }
    }

    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (modeButton.mouseClicked(mouseX, mouseY, button) || apply.mouseClicked(mouseX, mouseY, button) || cancel.mouseClicked(mouseX, mouseY, button)) {
            return true;
        }
        if (fallback.visible && fallback.mouseClicked(mouseX, mouseY, button)) {
            focus(fallback);
        } else if (value.mouseClicked(mouseX, mouseY, button)) {
            focus(value);
        }
        return true;
    }

    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        return focused != null && focused.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
            close.run();
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) {
            apply();
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_TAB && fallback.visible) {
            focus(focused == value ? fallback : value);
            return true;
        }
        return focused != null && focused.keyPressed(keyCode, scanCode, modifiers);
    }

    public boolean charTyped(char codePoint, int modifiers) {
        return focused != null && focused.charTyped(codePoint, modifiers);
    }
}
