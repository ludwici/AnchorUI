package com.ludwici.anchorui.api;

import com.google.gson.JsonObject;
import com.ludwici.anchorui.client.ScreenIds;
import com.ludwici.anchorui.client.UiResourceManager;
import com.ludwici.anchorui.client.gui.AnchorScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;

import java.util.Objects;

/** Client-only entry point for resource-defined screens. */
public final class AnchorUIClient {
    private AnchorUIClient() {
    }

    public static boolean openScreen(ResourceLocation screenId) {
        return openScreen(screenId, new JsonObject());
    }

    /**
     * Opens a fresh screen on the client thread. State overrides must refer to
     * declared keys and match their types. Returns false for a missing screen.
     */
    public static boolean openScreen(ResourceLocation screenId, JsonObject initialState) {
        Objects.requireNonNull(screenId, "Screen ID");
        Objects.requireNonNull(initialState, "Initial state");
        Minecraft minecraft = Minecraft.getInstance();
        if (!minecraft.isSameThread()) {
            throw new IllegalStateException("AnchorUI screens must be opened on the client thread");
        }
        ResourceLocation id = ScreenIds.resolve(screenId.toString());
        if (id == null) {
            throw new IllegalArgumentException("Invalid AnchorUI screen ID: " + screenId);
        }
        UiDocument document = UiResourceManager.INSTANCE.getScreen(id);
        if (document == null) {
            return false;
        }
        AnchorScreen screen = new AnchorScreen(minecraft.screen, document, id);
        for (var entry : initialState.entrySet()) {
            screen.uiState().set(entry.getKey(), entry.getValue());
        }
        minecraft.setScreen(screen);
        return true;
    }
}
