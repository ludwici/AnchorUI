package com.ludwici.anchorui.api;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.ludwici.anchorui.client.UiResourceCompiler;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class ResourcePackStarterTest {
    private static final Path DEMOS = Path.of("examples", "resourcepack", "AnchorUI-Demos");
    private static final Path STARTER = Path.of("examples", "resourcepack", "AnchorUI-Starter");

    private static JsonObject read(String path) throws IOException {
        return JsonParser.parseString(Files.readString(STARTER.resolve(path), StandardCharsets.UTF_8)).getAsJsonObject();
    }

    @Test
    public void starterPackSupportsMinecraft1211() throws IOException {
        assertEquals(34, read("pack.mcmeta").getAsJsonObject("pack").get("pack_format").getAsInt());
        JsonObject status = read("assets/mypack/anchorui/hud/status.json");
        var widgets = status.getAsJsonArray("entities");
        assertEquals(3, widgets.size());
        assertEquals("anchorui:progress", widgets.get(1).getAsJsonObject().get("type").getAsString());
        assertEquals("anchorui:player.health", widgets.get(1).getAsJsonObject().getAsJsonObject("value").get("bind").getAsString());
        assertEquals("anchorui:player.max_health", widgets.get(1).getAsJsonObject().getAsJsonObject("max").get("bind").getAsString());
        assertEquals("anchorui:player.food", widgets.get(2).getAsJsonObject().getAsJsonObject("value").get("bind").getAsString());
    }

    @Test
    public void sampleDialogueOnlyUsesApprovedNavigationActions() throws IOException {
        JsonObject intro = read("assets/mypack/anchorui/screens/traveler.json");
        JsonObject next = read("assets/mypack/anchorui/screens/traveler_next.json");
        var elements = intro.getAsJsonArray("entities");
        assertEquals("anchorui:open_screen", elements.get(2).getAsJsonObject().getAsJsonObject("onClick").get("type").getAsString());
        assertEquals("mypack:traveler_next", elements.get(2).getAsJsonObject().getAsJsonObject("onClick").get("screen").getAsString());
        assertEquals("anchorui:close_screen", elements.get(3).getAsJsonObject().getAsJsonObject("onClick").get("type").getAsString());
        assertEquals("anchorui:close_screen", next.getAsJsonArray("entities").get(2).getAsJsonObject().getAsJsonObject("onClick").get("type").getAsString());
    }

    @Test
    public void bundledResourcesDoNotUseOldLoreDirectory() throws IOException {
        try (Stream<Path> resources = Files.walk(Path.of("src", "main", "resources", "assets"))) {
            assertFalse(resources.filter(Files::isRegularFile).anyMatch(path -> path.toString().replace('\\', '/').contains("/lore/")));
        }
        assertTrue(Files.isRegularFile(DEMOS.resolve("assets/anchorui/anchorui/hud/hud1.json")));
        assertFalse(Files.exists(Path.of("src/main/resources/assets/anchorui/anchorui/hud")));
        assertTrue(Files.isRegularFile(DEMOS.resolve("assets/anchorui/anchorui/test/scenes/scene15.json")));
        assertTrue(Files.isRegularFile(DEMOS.resolve("assets/anchorui/anchorui/test/scenes/scene16.json")));
        assertTrue(Files.isRegularFile(DEMOS.resolve("assets/anchorui/textures/gui/animation_vertical.png")));
        assertTrue(Files.isRegularFile(DEMOS.resolve("assets/anchorui/textures/gui/animation_horizontal.png")));
        assertFalse(Files.exists(Path.of("src/main/resources/assets/anchorui/anchorui/test")));
        assertFalse(Files.exists(Path.of("src/main/resources/assets/anchorui/anchorui/screens")));
    }

    @Test
    public void animationDemoTexturesHaveExpectedDimensions() throws IOException {
        var vertical = ImageIO.read(DEMOS.resolve("assets/anchorui/textures/gui/animation_vertical.png").toFile());
        var horizontal = ImageIO.read(DEMOS.resolve("assets/anchorui/textures/gui/animation_horizontal.png").toFile());
        assertEquals(48, vertical.getWidth());
        assertEquals(72, vertical.getHeight());
        assertEquals(288, horizontal.getWidth());
        assertEquals(12, horizontal.getHeight());
        assertFalse(vertical.getRGB(30, 5) == vertical.getRGB(30, 65));
        assertFalse(horizontal.getRGB(30, 5) == horizontal.getRGB(270, 5));
    }

    @Test
    public void demoPackCompilesAsExternalResources() throws IOException {
        JsonObject metadata = JsonParser.parseString(Files.readString(DEMOS.resolve("pack.mcmeta"), StandardCharsets.UTF_8)).getAsJsonObject();
        assertEquals(34, metadata.getAsJsonObject("pack").get("pack_format").getAsInt());
        Map<ResourceLocation, JsonElement> resources = new LinkedHashMap<>();
        Path assets = DEMOS.resolve("assets");
        try (Stream<Path> files = Files.walk(assets)) {
            for (Path file : files.filter(Files::isRegularFile).filter(path -> path.toString().endsWith(".json")).toList()) {
                Path relative = assets.relativize(file);
                String namespace = relative.getName(0).toString();
                if (!relative.getName(1).toString().equals("anchorui")) {
                    continue;
                }
                String path = relative.subpath(2, relative.getNameCount()).toString().replace('\\', '/');
                ResourceLocation id = ResourceLocation.fromNamespaceAndPath(namespace, path.substring(0, path.length() - 5));
                JsonObject document = JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8)).getAsJsonObject();
                resources.put(id, document);
                assertFalse(Files.exists(Path.of("src/main/resources/assets").resolve(relative)), "Example resource duplicated in main: " + relative);
                if (path.startsWith("test/")) {
                    assertFalse(document.has("item"), "Obsolete item field: " + relative);
                }
            }
        }
        var compiled = UiResourceCompiler.compile(resources);
        assertEquals(41, compiled.screens().size());
        assertEquals(7, compiled.huds().size());
        assertTrue(compiled.issues().isEmpty(), () -> compiled.issues().toString());
    }
}
