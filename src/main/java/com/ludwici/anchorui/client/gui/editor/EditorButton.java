package com.ludwici.anchorui.client.gui.editor;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

public final class EditorButton extends Button {
    public enum Role {
        NORMAL, PRIMARY, DANGER
    }

    private final Role role;

    private EditorButton(int x, int y, int width, int height, Component label, OnPress action, Role role) {
        super(x, y, width, height, label, action, DEFAULT_NARRATION);
        this.role = role;
    }

    public static ControlBuilder control(Component label, OnPress action) {
        return new ControlBuilder(label, action);
    }

    @Override
    protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        boolean highlighted = active && (isMouseOver(mouseX, mouseY) || isFocused());
        int background = !active ? EditorTheme.ROW : switch (role) {
            case NORMAL -> highlighted ? EditorTheme.HOVER : EditorTheme.CONTROL;
            case PRIMARY -> highlighted ? EditorTheme.PRIMARY_HOVER : EditorTheme.PRIMARY;
            case DANGER -> highlighted ? EditorTheme.DANGER_HOVER : EditorTheme.DANGER;
        };
        int border = !active ? EditorTheme.DIVIDER : highlighted ? EditorTheme.ACCENT : switch (role) {
            case NORMAL -> EditorTheme.BORDER;
            case PRIMARY -> EditorTheme.ACCENT;
            case DANGER -> EditorTheme.DANGER_BORDER;
        };
        int textColor = !active ? EditorTheme.DISABLED : role == Role.DANGER ? EditorTheme.ERROR : EditorTheme.TEXT;
        EditorTheme.frame(graphics, getX(), getY(), getWidth(), getHeight(), background, border);
        Font font = Minecraft.getInstance().font;
        EditorTheme.centered(graphics, font, getMessage().getString(), getX(), getY(), getWidth(), getHeight(), textColor);
    }

    public static final class ControlBuilder {
        private final Component label;
        private final OnPress action;
        private Role role = Role.NORMAL;
        private int x;
        private int y;
        private int width;
        private int height;

        private ControlBuilder(Component label, OnPress action) {
            this.label = label;
            this.action = action;
        }

        public ControlBuilder role(Role value) {
            role = value;
            return this;
        }

        public ControlBuilder bounds(int x, int y, int width, int height) {
            this.x = x;
            this.y = y;
            this.width = width;
            this.height = height;
            return this;
        }

        public Button build() {
            return new EditorButton(x, y, width, height, label, action, role);
        }
    }
}
