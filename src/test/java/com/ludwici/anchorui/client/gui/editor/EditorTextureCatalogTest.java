package com.ludwici.anchorui.client.gui.editor;

import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.HashSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class EditorTextureCatalogTest {
    private static ResourceLocation id(String value) {
        return ResourceLocation.parse(value);
    }

    @Test
    public void groupsOnlyEffectivePngFilesByActivePackNamespaceAndFolders() {
        ResourceLocation button = id("example:anchorui/ui/buttons/normal.png");
        ResourceLocation panel = id("example:anchorui/ui/panels/frame.png");
        ResourceLocation vanilla = id("minecraft:textures/gui/widgets.png");
        EditorTextureCatalog catalog = EditorTextureCatalog.fromEntries(List.of("vanilla", "example_pack"), Map.of(button, "example_pack", panel, "example_pack", vanilla, "vanilla", id("example:anchorui/ui/panels/frame.png.mcmeta"), "example_pack", id("example:anchorui/ui/panels/readme.txt"), "example_pack"));
        assertEquals(3, catalog.textureCount());
        assertTrue(catalog.contains(button));
        assertFalse(catalog.contains(id("example:anchorui/ui/buttons/missing.png")));

        List<EditorTextureCatalog.Row> collapsed = catalog.visible(Set.of());
        assertEquals(List.of("vanilla", "example_pack"), collapsed.stream().map(EditorTextureCatalog.Row::label).toList());
        assertTrue(collapsed.stream().allMatch(EditorTextureCatalog.Row::directory));

        Set<EditorTextureCatalog.PathKey> expanded = catalog.expandedFor(panel);
        assertTrue(expanded.contains(new EditorTextureCatalog.PathKey("example_pack", "", "")));
        assertTrue(expanded.contains(new EditorTextureCatalog.PathKey("example_pack", "example", "")));
        assertTrue(expanded.contains(new EditorTextureCatalog.PathKey("example_pack", "example", "anchorui/ui/panels")));
        List<EditorTextureCatalog.Row> tree = catalog.visible(expanded);
        assertTrue(tree.stream().anyMatch(row -> row.texture() != null && row.texture().equals(panel)));
        assertFalse(tree.stream().anyMatch(row -> row.texture() != null && row.texture().equals(button)));
        assertTrue(tree.stream().anyMatch(row -> row.label().equals("panels") && row.depth() == 4));

        expanded.add(new EditorTextureCatalog.PathKey("example_pack", "example", "anchorui/ui/buttons"));
        assertTrue(catalog.visible(expanded).stream().anyMatch(row -> button.equals(row.texture())));
    }

    @Test
    public void discoversModJarTexturesAndAnchorUIImagesWithoutScanningInvalidRoot() {
        ResourceLocation spellIcon = id("irons_spellbooks:textures/gui/spell_wheel.png");
        ResourceLocation modItem = id("irons_spellbooks:textures/item/fire_staff.png");
        ResourceLocation customHud = id("anchorui:anchorui/gui/health_frame.png");
        ResourceLocation normalGui = id("other_mod:gui/custom_screen.jpg");
        Set<String> scanned = new HashSet<>();
        EditorTextureCatalog catalog = EditorTextureCatalog.collectFromRoots(List.of("vanilla", "mod/irons_spellbooks", "mod/anchorui", "mod/other_mod"), root -> {
            assertFalse(root.isBlank(), "ResourceManager rejects an empty starting path");
            scanned.add(root);
            return switch (root) {
                case "textures" -> Map.of(spellIcon, "mod/irons_spellbooks", modItem, "mod/irons_spellbooks");
                case "anchorui" -> Map.of(customHud, "mod/anchorui");
                case "gui" -> Map.of(normalGui, "mod/other_mod");
                default -> Map.of();
            };
        });
        assertTrue(scanned.contains("textures"));
        assertTrue(scanned.contains("anchorui"));
        assertEquals(4, catalog.textureCount());
        assertTrue(catalog.contains(spellIcon));
        assertTrue(catalog.contains(modItem));
        assertTrue(catalog.contains(customHud));
        assertTrue(catalog.contains(normalGui));
        List<EditorTextureCatalog.Row> entries = catalog.visible(catalog.expandedFor(spellIcon));
        assertTrue(entries.stream().anyMatch(row -> spellIcon.equals(row.texture())));
        assertTrue(entries.stream().anyMatch(row -> row.directory() && row.label().equals("irons_spellbooks")));
    }

    @Test
    public void selectedTextureUsesThePackSupplyingItsEffectiveResource() {
        ResourceLocation overridden = id("minecraft:textures/gui/icons.png");
        EditorTextureCatalog catalog = EditorTextureCatalog.fromEntries(List.of("vanilla", "resource_pack.zip"), Map.of(overridden, "resource_pack.zip"));
        assertEquals(1, catalog.textureCount());
        assertEquals(Set.of(new EditorTextureCatalog.PathKey("resource_pack.zip", "", ""), new EditorTextureCatalog.PathKey("resource_pack.zip", "minecraft", ""), new EditorTextureCatalog.PathKey("resource_pack.zip", "minecraft", "textures"), new EditorTextureCatalog.PathKey("resource_pack.zip", "minecraft", "textures/gui")), catalog.expandedFor(overridden));
        assertTrue(catalog.visible(catalog.expandedFor(overridden)).stream().anyMatch(row -> overridden.equals(row.texture())));
        assertTrue(catalog.visible(Set.of(new EditorTextureCatalog.PathKey("vanilla", "", ""))).stream().noneMatch(row -> overridden.equals(row.texture())));
    }

    @Test
    public void acceptsOnlyPngAndJpegResourcesAndIgnoresUnknownPacks() {
        for (String extension : List.of("png", "jpg", "jpeg")) {
            assertTrue(EditorTextureCatalog.isSupportedImage(id("mod:custom/character." + extension)), extension);
        }
        for (String extension : List.of("bmp", "tga", "psd", "gif", "hdr", "pic", "pnm", "ppm", "pgm", "svg", "webp", "dds", "txt", "png.mcmeta")) {
            assertFalse(EditorTextureCatalog.isSupportedImage(id("mod:custom/character." + extension)), extension);
        }
        assertFalse(EditorTextureCatalog.isSupportedImage(null));
        EditorTextureCatalog catalog = EditorTextureCatalog.fromEntries(List.of("loaded"), Map.of(id("mod:textures/widget.png"), "loaded"));
        assertEquals(Set.of(), catalog.expandedFor(id("mod:textures/nonexistent.png")));
        assertEquals(1, catalog.textureCount());
    }

    @Test
    public void listsPngAndJpegInTheTreeWithoutListingOtherImages() {
        EditorTextureCatalog catalog = EditorTextureCatalog.fromEntries(List.of("resource_pack.zip"), Map.of(id("demo:ui/a.png"), "resource_pack.zip", id("demo:ui/b.jpg"), "resource_pack.zip", id("demo:ui/c.jpeg"), "resource_pack.zip", id("demo:ui/d.gif"), "resource_pack.zip", id("demo:ui/e.svg"), "resource_pack.zip"));
        assertEquals(3, catalog.textureCount());
        Set<EditorTextureCatalog.PathKey> expanded = catalog.expandedFor(id("demo:ui/b.jpg"));
        List<EditorTextureCatalog.Row> rows = catalog.visible(expanded);
        assertTrue(rows.stream().anyMatch(row -> id("demo:ui/a.png").equals(row.texture())));
        assertTrue(rows.stream().anyMatch(row -> id("demo:ui/b.jpg").equals(row.texture())));
        assertTrue(rows.stream().anyMatch(row -> id("demo:ui/c.jpeg").equals(row.texture())));
        assertFalse(rows.stream().anyMatch(row -> row.label().equals("d.gif")));
        assertFalse(rows.stream().anyMatch(row -> row.label().equals("e.svg")));
    }
}
