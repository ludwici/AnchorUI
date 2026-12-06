package com.ludwici.anchorui.client.test;

import com.ludwici.anchorui.api.UiDocument;
import com.ludwici.anchorui.client.gui.AnchorScreen;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import java.util.List;
import org.lwjgl.glfw.GLFW;

public class TestSceneScreen extends AnchorScreen {
    private final TestScene scene;
    private boolean guides;

    public TestSceneScreen(TestScene scene, UiDocument entity) {
        super(null, entity, scene.resource());
        this.scene = scene;
    }

    @Override
    protected void init() {
        super.init();
        int center = width / 2;
        addRenderableWidget(Button.builder(Component.literal("<"), button -> AnchorUICommands.openScene(scene.previous())).bounds(center - 95, height - 26, 28, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Закрыть"), button -> onClose()).bounds(center - 62, height - 26, 124, 20).build());
        addRenderableWidget(Button.builder(Component.literal(">"), button -> AnchorUICommands.openScene(scene.next())).bounds(center + 67, height - 26, 28, 20).build());
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        graphics.fill(0, 0, width, height, 0xDE101722);
        graphics.fill(0, height - 32, width, height, 0xEC0C1019);
        super.render(graphics, mouseX, mouseY, partialTick);
        if (guides) {
            graphics.fill(width / 2, 0, width / 2 + 1, height, 0x6666DDEE);
            graphics.fill(0, height / 2, width, height / 2 + 1, 0x6666DDEE);
            for (var entry : getLayoutBounds().entrySet()) {
                if (entry.getKey().equals("screen")) {
                    continue;
                }
                var bounds = entry.getValue();
                boolean hiddenAnchor = scene == TestScene.SCENE6 && entry.getKey().equals("anchorui:invisible");
                int color = hiddenAnchor ? 0xFFFF8098 : 0xFF52D9E5;
                String label = hiddenAnchor ? "invisible (hidden)" : entry.getKey();
                outline(graphics, bounds.x(), bounds.y(), bounds.width(), bounds.height(), color);
                graphics.drawString(font, label, bounds.x(), bounds.y() - 9, color, false);
            }
        }
        graphics.fill(0, 0, width, 33, 0xEC0C1019);
        graphics.drawString(font, font.plainSubstrByWidth("Anchor UI · " + scene.id() + " · " + scene.title(), Math.max(1, width - 14)), 7, 5, 0xFFFFD37C, false);
        graphics.drawString(font, font.plainSubstrByWidth(scene.description(), Math.max(1, width - 14)), 7, 18, 0xFFD1D8E1, false);
        String error = getLayoutError();
        int y = 37;
        if (error != null) {
            y = renderDiagnostic(graphics, "ERROR: " + error, y, 0xFFFF968C);
        }
        int number = 0;
        if ((scene == TestScene.SCENE12 || scene == TestScene.SCENE13) && !getLayoutWarnings().isEmpty()) {
            renderDiagnostic(graphics, getLayoutWarnings().size() + " expected warnings. F8 > More > Diagnostics for details.", y, 0xFFFFC778);
            number = getLayoutWarnings().size();
        }
        for (String warning : number == 0 ? getLayoutWarnings() : List.<String>of()) {
            if (y + font.lineHeight >= height - 34) {
                break;
            }
            y = renderDiagnostic(graphics, "WARNING " + (++number) + ": " + warning, y, 0xFFFFC778);
        }
        if (number < getLayoutWarnings().size() && y + font.lineHeight < height - 32) {
            renderDiagnostic(graphics, "More warnings in F8 > More > Diagnostics or latest.log", y, 0xFFB7CEDF);
        }
        graphics.drawString(font, "G — контуры | Esc — закрыть", 7, height - 21, 0xFFBAC7D9, false);
    }

    private int renderDiagnostic(GuiGraphics graphics, String message, int y, int color) {
        List<FormattedCharSequence> lines = font.split(Component.literal(message), Math.max(1, width - 24));
        int bottom = Math.min(height - 34, y + lines.size() * (font.lineHeight + 2) + 8);
        if (bottom <= y) {
            return y;
        }
        graphics.fill(8, y, width - 8, bottom, 0xEC101722);
        graphics.enableScissor(8, y, width - 8, bottom);
        try {
            int lineY = y + 4;
            for (FormattedCharSequence line : lines) {
                graphics.drawString(font, line, 12, lineY, color, false);
                lineY += font.lineHeight + 2;
            }
        } finally {
            graphics.disableScissor();
        }
        return bottom + 3;
    }

    private void outline(GuiGraphics graphics, int x, int y, int w, int h, int color) {
        if (w <= 0 || h <= 0) {
            return;
        }
        graphics.fill(x, y, x + w, y + 1, color);
        graphics.fill(x, y + h - 1, x + w, y + h, color);
        graphics.fill(x, y, x + 1, y + h, color);
        graphics.fill(x + w - 1, y, x + w, y + h, color);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_G) {
            guides = !guides;
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }
}
