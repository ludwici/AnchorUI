package com.ludwici.anchorui.client.gui;

import com.google.gson.JsonObject;
import com.ludwici.anchorui.AnchorUI;
import com.ludwici.anchorui.api.layout.NineSlice;
import com.ludwici.anchorui.api.widget.WidgetContext;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;

import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.io.IOException;

public final class TextureRegion {
    private static final Set<ResourceLocation> MISSING_WARNED = ConcurrentHashMap.newKeySet();
    private final ResourceLocation texture;
    private final int textureWidth;
    private final int textureHeight;
    private final int u;
    private final int v;
    private final int sourceWidth;
    private final int sourceHeight;
    private final int tint;
    private final NineSlice.Insets nineSlice;
    private final TextureAnimation animation;
    private long animationStart;
    private boolean animationStarted;
    private int cachedWidth = -1;
    private int cachedHeight = -1;
    private List<NineSlice.Tile> cachedTiles = List.of();

    public TextureRegion(WidgetContext context, JsonObject settings) {
        this(context, settings, false);
    }

    TextureRegion(WidgetContext context, JsonObject settings, boolean image) {
        String path = GsonHelper.getAsString(settings, "texture", "");
        if (path.isBlank()) {
            throw new IllegalArgumentException("A textured widget requires texture");
        }
        String qualified = path.contains(":") ? path : context.entity().namespace + ":" + path;
        texture = ResourceLocation.tryParse(qualified);
        if (texture == null) {
            throw new IllegalArgumentException("Invalid texture resource identifier '" + path + "'; expected namespace:path");
        }
        if (context != null && context.minecraft() != null && context.minecraft().getResourceManager() != null
                && context.minecraft().getResourceManager().getResource(texture).isEmpty()
                && MISSING_WARNED.add(texture)) {
            AnchorUI.LOGGER.warn("AnchorUI missing texture resource '{}'. Expected asset path assets/{}/{}. " + "Check the active resource packs and reload with F3+T after fixing the asset.", texture, texture.getNamespace(), texture.getPath());
        }
        if (context != null && context.minecraft() != null && context.minecraft().getResourceManager() != null
                && TextureImageFormats.needsConversion(texture)) {
            try {
                TextureImageFormats.ensureRegistered(context.minecraft(), texture);
            } catch (IOException exception) {
                throw new IllegalArgumentException("Cannot decode image texture '" + texture + "': " + exception.getMessage(), exception);
            }
        }
        textureWidth = GsonHelper.getAsInt(settings, "textureWidth", 256);
        textureHeight = GsonHelper.getAsInt(settings, "textureHeight", 256);
        u = GsonHelper.getAsInt(settings, "u", 0);
        v = GsonHelper.getAsInt(settings, "v", 0);
        animation = image ? TextureAnimation.parse(settings, textureWidth, textureHeight, u, v) : null;
        sourceWidth = image ? animation.width() : GsonHelper.getAsInt(settings, "regionWidth", textureWidth - u);
        sourceHeight = image ? animation.height() : GsonHelper.getAsInt(settings, "regionHeight", textureHeight - v);
        if (textureWidth <= 0 || textureHeight <= 0 || u < 0 || v < 0 || sourceWidth <= 0 || sourceHeight <= 0
                || (long) u + sourceWidth > textureWidth || (long) v + sourceHeight > textureHeight) {
            throw new IllegalArgumentException("Invalid texture region for '" + texture + "' (textureWidth=" + textureWidth + ", textureHeight=" + textureHeight + ", u=" + u + ", v=" + v + ", regionWidth=" + sourceWidth + ", regionHeight=" + sourceHeight + ")");
        }
        tint = WidgetColors.parse(GsonHelper.getAsString(settings, "tint", "#FFFFFFFF"));
        if (settings.has("nineSlice")) {
            JsonObject slice = GsonHelper.getAsJsonObject(settings, "nineSlice");
            nineSlice = new NineSlice.Insets(GsonHelper.getAsInt(slice, "left", 0), GsonHelper.getAsInt(slice, "top", 0), GsonHelper.getAsInt(slice, "right", 0), GsonHelper.getAsInt(slice, "bottom", 0));
            NineSlice.tiles(1, 1, sourceWidth, sourceHeight, nineSlice);
        } else {
            nineSlice = null;
        }
    }

    public static void clearMissingResourceWarnings() {
        MISSING_WARNED.clear();
    }

    private int currentFrame() {
        if (animation == null || animation.frameCount() == 1) {
            return 0;
        }
        long now = System.nanoTime();
        if (!animationStarted) {
            animationStart = now;
            animationStarted = true;
        }
        return animation.frameIndex((now - animationStart) / 1_000_000L);
    }

    public void render(GuiGraphics graphics, int x, int y, int width, int height) {
        if (width <= 0 || height <= 0) {
            return;
        }
        int frame = currentFrame();
        int frameU = animation == null ? u : animation.frameU(frame);
        int frameV = animation == null ? v : animation.frameV(frame);
        float alpha = (tint >>> 24 & 0xFF) / 255f;
        float red = (tint >>> 16 & 0xFF) / 255f;
        float green = (tint >>> 8 & 0xFF) / 255f;
        float blue = (tint & 0xFF) / 255f;
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShaderColor(red, green, blue, alpha);
        try {
            if (nineSlice == null) {
                graphics.blit(texture, x, y, width, height, (float) frameU, (float) frameV, sourceWidth, sourceHeight, textureWidth, textureHeight);
            } else {
                for (NineSlice.Tile tile : tiles(width, height)) {
                    graphics.blit(texture, x + tile.x(), y + tile.y(), tile.width(), tile.height(), (float) (frameU + tile.u()), (float) (frameV + tile.v()), tile.sourceWidth(), tile.sourceHeight(), textureWidth, textureHeight);
                }
            }
        } finally {
            RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
            RenderSystem.disableBlend();
        }
    }
    public void renderClippedWidth(GuiGraphics graphics, int x, int y, int width, int height, int visibleWidth) {
        int drawn = Math.max(0, Math.min(width, visibleWidth));
        if (drawn <= 0 || width <= 0 || height <= 0) {
            return;
        }
        if (drawn == width) {
            render(graphics, x, y, width, height);
            return;
        }
        int frame = currentFrame();
        int frameU = animation == null ? u : animation.frameU(frame);
        int frameV = animation == null ? v : animation.frameV(frame);
        float alpha = (tint >>> 24 & 0xFF) / 255f;
        float red = (tint >>> 16 & 0xFF) / 255f;
        float green = (tint >>> 8 & 0xFF) / 255f;
        float blue = (tint & 0xFF) / 255f;
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShaderColor(red, green, blue, alpha);
        try {
            if (nineSlice == null) {
                int croppedSource = Math.max(1, Math.min(sourceWidth, (int) Math.round(sourceWidth * drawn / (double) width)));
                graphics.blit(texture, x, y, drawn, height, (float) frameU, (float) frameV, croppedSource, sourceHeight, textureWidth, textureHeight);
            } else {
                for (NineSlice.Tile tile : tiles(width, height)) {
                    int tileVisible = Math.max(0, Math.min(tile.width(), drawn - tile.x()));
                    if (tileVisible == 0) {
                        continue;
                    }
                    int croppedSource = Math.max(1, Math.min(tile.sourceWidth(), (int) Math.round(tile.sourceWidth() * tileVisible / (double) tile.width())));
                    graphics.blit(texture, x + tile.x(), y + tile.y(), tileVisible, tile.height(), (float) (frameU + tile.u()), (float) (frameV + tile.v()), croppedSource, tile.sourceHeight(), textureWidth, textureHeight);
                }
            }
        } finally {
            RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
            RenderSystem.disableBlend();
        }
    }

    private List<NineSlice.Tile> tiles(int width, int height) {
        if (cachedWidth != width || cachedHeight != height) {
            cachedTiles = NineSlice.tiles(width, height, sourceWidth, sourceHeight, nineSlice);
            cachedWidth = width;
            cachedHeight = height;
        }
        return cachedTiles;
    }
}
