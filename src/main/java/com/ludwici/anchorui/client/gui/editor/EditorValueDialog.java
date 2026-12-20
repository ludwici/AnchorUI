package com.ludwici.anchorui.client.gui.editor;

import com.ludwici.anchorui.api.widget.WidgetEditorRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.function.Supplier;

public final class EditorValueDialog {
    private final Runnable changed;
    private final Supplier<String> status;
    private final Consumer<String> setStatus;
    private EditBox input;
    private Button apply;
    private Button cancel;
    private EditorColorPicker colorPicker;
    private EditorTextDialog textDialog;
    private EditorTextureBrowser textureBrowser;
    private Predicate<String> commit;
    private String title;
    private Consumer<AbstractWidget> focus;

    public EditorValueDialog(Runnable changed, Supplier<String> status, Consumer<String> setStatus) {
        this.changed = changed;
        this.status = status;
        this.setStatus = setStatus;
    }

    public void init(Font font, int width, int height, Consumer<AbstractWidget> register, Consumer<AbstractWidget> focus) {
        this.focus = focus;
        int w = Math.min(300, Math.max(100, width - 20));
        int x = (width - w) / 2;
        int y = Math.max(24, height / 2 - 38);
        input = new EditBox(font, x + 8, y + 23, w - 16, 19, Component.literal("Appearance value"));
        input.setMaxLength(4096);
        apply = EditorButton.control(Component.literal("Apply"), button -> submit(input.getValue())).role(EditorButton.Role.PRIMARY).bounds(x + 8, y + 48, (w - 24) / 2, 20).build();
        cancel = EditorButton.control(Component.literal("Cancel"), button -> close()).bounds(x + 16 + (w - 24) / 2, y + 48, (w - 24) / 2, 20).build();
        register.accept(input);
        register.accept(apply);
        register.accept(cancel);
        close();
    }

    public boolean active() {
        return commit != null;
    }

    public boolean colorOpen() {
        return colorPicker != null;
    }

    public boolean textOpen() {
        return textDialog != null;
    }

    public boolean textureOpen() {
        return textureBrowser != null;
    }

    public void openText(String title, String value, Predicate<String> commit) {
        this.title = title;
        this.commit = commit;
        input.setValue(value);
        input.visible = true;
        apply.visible = true;
        cancel.visible = true;
        input.setFocused(true);
        focus.accept(input);
        changed.run();
    }

    public void openAppearance(Screen owner, Minecraft minecraft, AppearanceInspectorControls.Control control, int width, int height, Predicate<String> commit) {
        title = control.field().label();
        this.commit = commit;
        if (control.textValue() != null) {
            textDialog = new EditorTextDialog(minecraft.font, width, height, control, this::submit, this::close);
            hideInput();
            changed.run();
            return;
        }
        input.setValue(control.value());
        if (control.field().kind() == WidgetEditorRegistry.Kind.COLOR) {
            colorPicker = new EditorColorPicker(owner, title, control.value(), width, height, this::submit, this::close);
            hideInput();
            changed.run();
            return;
        }
        if (control.field().kind() == WidgetEditorRegistry.Kind.TEXTURE) {
            textureBrowser = new EditorTextureBrowser(minecraft.getResourceManager(), control.value(), width, height, value -> {
                submit(value);
                if (textureBrowser != null) {
                    textureBrowser.showError(status.get());
                }
            }, this::close);
            hideInput();
            changed.run();
            return;
        }
        openText(title, control.value(), commit);
    }

    private void submit(String value) {
        if (commit == null) {
            return;
        }
        try {
            if (commit.test(value)) {
                close();
            }
        } catch (RuntimeException exception) {
            setStatus.accept(exception.getMessage() == null ? exception.toString() : exception.getMessage());
        }
    }

    private void hideInput() {
        if (input != null) {
            input.visible = false;
            input.setFocused(false);
        }
        if (apply != null) {
            apply.visible = false;
            cancel.visible = false;
        }
    }

    public void close() {
        colorPicker = null;
        textureBrowser = null;
        textDialog = null;
        commit = null;
        title = null;
        hideInput();
        changed.run();
    }

    public void render(GuiGraphics graphics, Font font, int mouseX, int mouseY, float partialTick, int width, int height, int titleColor) {
        if (textDialog != null) {
            textDialog.render(graphics, mouseX, mouseY, partialTick, titleColor, status.get());
        } else if (textureBrowser != null) {
            textureBrowser.render(graphics, font, mouseX, mouseY, partialTick);
        } else if (colorPicker != null) {
            colorPicker.render(graphics, font, mouseX, mouseY, partialTick, width, height, status.get());
        } else if (active()) {
            int modalX = input.getX() - 8;
            int modalY = input.getY() - 23;
            graphics.pose().pushPose();
            graphics.pose().translate(0, 0, 500);
            try {
                graphics.fill(0, 0, width, height, EditorTheme.SCRIM);
                graphics.fill(modalX - 1, modalY - 1, modalX + input.getWidth() + 17, modalY + 86, EditorTheme.BORDER);
                graphics.fill(modalX, modalY, modalX + input.getWidth() + 16, modalY + 85, EditorTheme.PANEL);
                graphics.drawString(font, font.plainSubstrByWidth(title, input.getWidth()), modalX + 8, modalY + 8, titleColor, false);
                String error = status.get();
                if (!error.isEmpty()) {
                    graphics.drawString(font, font.plainSubstrByWidth(error, input.getWidth()), modalX + 8, modalY + 74, EditorTheme.ERROR, false);
                }
                input.render(graphics, mouseX, mouseY, partialTick);
                apply.render(graphics, mouseX, mouseY, partialTick);
                cancel.render(graphics, mouseX, mouseY, partialTick);
            } finally {
                graphics.pose().popPose();
            }
        }
    }

    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (textDialog != null) {
            return textDialog.mouseClicked(mouseX, mouseY, button);
        }
        if (textureBrowser != null) {
            return textureBrowser.mouseClicked(mouseX, mouseY, button);
        }
        if (colorPicker != null) {
            return colorPicker.mouseClicked(mouseX, mouseY, button);
        }
        if (apply.mouseClicked(mouseX, mouseY, button) || cancel.mouseClicked(mouseX, mouseY, button)) {
            return true;
        }
        input.mouseClicked(mouseX, mouseY, button);
        return true;
    }

    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (textDialog != null) {
            return textDialog.mouseDragged(mouseX, mouseY, button, dragX, dragY);
        }
        return textureBrowser != null ? textureBrowser.mouseDragged(mouseX, mouseY, button) : colorPicker != null && colorPicker.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (textDialog != null) {
            return true;
        }
        return textureBrowser != null ? textureBrowser.mouseReleased(mouseX, mouseY, button) : colorPicker != null && colorPicker.mouseReleased(mouseX, mouseY, button);
    }

    public boolean mouseScrolled(double mouseX, double mouseY, double scrollY) {
        return textureBrowser != null ? textureBrowser.mouseScrolled(mouseX, mouseY, scrollY) : true;
    }

    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (textDialog != null) {
            return textDialog.keyPressed(keyCode, scanCode, modifiers);
        }
        if (textureBrowser != null) {
            return textureBrowser.keyPressed(keyCode);
        }
        if (colorPicker != null) {
            return colorPicker.keyPressed(keyCode, scanCode, modifiers);
        }
        if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
            close();
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) {
            submit(input.getValue());
            return true;
        }
        return input.keyPressed(keyCode, scanCode, modifiers);
    }

    public boolean charTyped(char codePoint, int modifiers) {
        if (textDialog != null) {
            return textDialog.charTyped(codePoint, modifiers);
        }
        return textureBrowser != null || (colorPicker != null ? colorPicker.charTyped(codePoint, modifiers) : input.charTyped(codePoint, modifiers));
    }
}
