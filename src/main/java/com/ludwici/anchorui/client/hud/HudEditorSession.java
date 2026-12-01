package com.ludwici.anchorui.client.hud;

import com.google.gson.JsonObject;
import com.ludwici.anchorui.AnchorUI;
import net.minecraft.resources.ResourceLocation;
import java.io.IOException;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.nio.file.Files;
import java.util.function.Supplier;
import java.util.function.Function;
import java.util.List;

final class HudEditorSession {
    private HudLayoutOffsets savedOffsets = new HudLayoutOffsets();
    private HudLayoutOffsets editingOffsets;
    private boolean storageLoaded;
    private String lastSaveError;
    private final Supplier<Path> configRoot;

    HudEditorSession(Supplier<Path> configRoot) {
        this.configRoot = configRoot;
    }

    void load() {
        if (storageLoaded) {
            return;
        }
        storageLoaded = true;
        try {
            savedOffsets = HudLayoutStorage.load(configPath());
            for (HudLayoutOffsets local : HudScopeStorage.loadAll(configRoot.get()).values()) {
                savedOffsets.mergeFrom(local);
            }
        } catch (IOException | RuntimeException exception) {
            AnchorUI.LOGGER.warn("Could not read Anchor UI HUD layout; using default positions", exception);
            savedOffsets = new HudLayoutOffsets();
        }
    }

    private Path configPath() {
        return configRoot.get().resolve("hud-layout.json");
    }

    HudLayoutOffsets current() {
        load();
        return editingOffsets == null ? savedOffsets : editingOffsets;
    }

    HudLayoutOffsets editing() {
        return editingOffsets;
    }

    void setEditing(HudLayoutOffsets offsets) {
        editingOffsets = offsets;
    }

    boolean begin() {
        load();
        if (editingOffsets != null) {
            return false;
        }
        editingOffsets = savedOffsets.copy();
        return true;
    }

    boolean dirty() {
        return editingOffsets != null && !editingOffsets.sameAs(savedOffsets);
    }

    boolean cancel() {
        boolean changedDefinitions = !editingOffsets.createdWidgets().equals(savedOffsets.createdWidgets());
        editingOffsets = null;
        return changedDefinitions;
    }

    String error() {
        return lastSaveError;
    }

    void error(String value) {
        lastSaveError = value;
    }

    boolean save(Function<String, ResourceLocation> ownerOf, List<ResourceLocation> availableHuds) {
        if (editingOffsets == null) {
            return true;
        }
        try {
            Map<ResourceLocation, Set<String>> perHud = new HashMap<>();
            Set<String> global = new HashSet<>();
            for (String id : editingOffsets.allWidgetIds()) {
                ResourceLocation owner = ownerOf.apply(id);
                if (owner == null) {
                    global.add(id);
                } else {
                    perHud.computeIfAbsent(owner, ignored -> new HashSet<>()).add(id);
                }
            }
            for (ResourceLocation hud : availableHuds) {
                perHud.computeIfAbsent(hud, ignored -> new HashSet<>());
            }
            for (var entry : perHud.entrySet()) {
                HudScopeStorage.save(configRoot.get(), entry.getKey(), editingOffsets.onlyIds(entry.getValue()));
            }
            HudLayoutStorage.save(configPath(), editingOffsets.onlyIds(global));
            savedOffsets = editingOffsets.copy();
            editingOffsets = null;
            lastSaveError = null;
            return true;
        } catch (IOException | RuntimeException exception) {
            lastSaveError = exception.getMessage();
            AnchorUI.LOGGER.error("Failed to save Anchor UI HUD layouts", exception);
            return false;
        }
    }

    void removeUserHudWidgets(ResourceLocation hudId, HudDocumentManager documents) throws IOException {
        if (editingOffsets != null) {
            throw new IllegalStateException("Close the HUD editor before deleting a HUD");
        }
        load();
        HudLayoutOffsets cleaned = savedOffsets.copy();
        Set<String> removed = new HashSet<>();
        for (String id : savedOffsets.allWidgetIds()) {
            if (hudId.equals(documents.owner(id))) {
                removed.add(id);
            }
        }
        for (var entry : savedOffsets.createdWidgets().entrySet()) {
            JsonObject definition = entry.getValue();
            if (hudId.equals(HudDocumentManager.hudOwner(definition))) {
                removed.add(entry.getKey());
            }
        }
        for (String id : removed) {
            if (cleaned.isCreatedWidget(id)) {
                cleaned.removeCreatedWidget(id);
            } else {
                cleaned.reset(id);
            }
        }
        HudLayoutOffsets legacy = HudLayoutStorage.load(configPath());
        for (String id : removed) {
            if (legacy.isCreatedWidget(id)) {
                legacy.removeCreatedWidget(id);
            } else {
                legacy.reset(id);
            }
        }
        HudLayoutStorage.save(configPath(), legacy);
        Files.deleteIfExists(HudScopeStorage.path(configRoot.get(), hudId));
        savedOffsets = cleaned;
    }
}
