package com.github.limingzxc.mitenewera.content;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Map;

import javax.imageio.ImageIO;

import org.junit.Test;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

/** Tests the imported payload on the runtime classpath, independently of the external source folders. */
public class LegacyResourceImportTest {

    @Test
    public void everyImportedFileIsAvailableAndMatchesTheFrozenSource() throws Exception {
        JsonObject manifest = manifest();
        assertEquals(
            880,
            manifest.getAsJsonObject("sources")
                .getAsJsonObject("assets")
                .get("file_count")
                .getAsInt());
        assertEquals(
            886,
            manifest.getAsJsonObject("sources")
                .getAsJsonObject("pack")
                .get("file_count")
                .getAsInt());
        JsonObject files = manifest.getAsJsonObject("files");
        assertEquals(
            1760,
            files.entrySet()
                .size());
        int baseFiles = 0;
        int packFiles = 0;
        int aliases = 0;
        for (Map.Entry<String, JsonElement> entry : files.entrySet()) {
            String path = entry.getKey();
            assertFalse(path, path.contains("..") || path.contains("\\") || path.startsWith("/"));
            assertTrue(path, path.startsWith("assets/") || path.equals("pack.png") || path.equals("pack.mcmeta"));
            JsonObject metadata = entry.getValue()
                .getAsJsonObject();
            byte[] content = resource(path);
            assertEquals(
                path,
                metadata.get("size")
                    .getAsInt(),
                content.length);
            assertEquals(
                path,
                metadata.get("sha256")
                    .getAsString(),
                sha256(content));
            String source = metadata.get("source")
                .getAsString();
            if (source.equals("assets")) baseFiles++;
            else if (source.equals("pack")) packFiles++;
            else if (source.equals("alias")) aliases++;
            else throw new AssertionError("Unknown resource source: " + source);
        }
        assertEquals(864, baseFiles);
        assertEquals(886, packFiles);
        assertEquals(10, aliases);
    }

    @Test
    public void mitePackWinsAllSixteenRecordedConflicts() throws Exception {
        JsonObject manifest = manifest();
        assertEquals(
            16,
            manifest.getAsJsonArray("conflicts")
                .size());
        JsonObject files = manifest.getAsJsonObject("files");
        for (JsonElement element : manifest.getAsJsonArray("conflicts")) {
            JsonObject conflict = element.getAsJsonObject();
            String path = conflict.get("path")
                .getAsString();
            assertEquals(
                path,
                "pack",
                conflict.get("winner")
                    .getAsString());
            assertFalse(
                path,
                conflict.get("base_sha256")
                    .equals(conflict.get("pack_sha256")));
            assertEquals(
                path,
                "pack",
                files.getAsJsonObject(path)
                    .get("source")
                    .getAsString());
            assertEquals(
                path,
                conflict.get("pack_sha256")
                    .getAsString(),
                sha256(resource(path)));
        }
    }

    @Test
    public void pngImagesDecodeAndAnimationFramesStayWithinTheirImages() throws Exception {
        int images = 0;
        int metadataFiles = 0;
        for (Map.Entry<String, JsonElement> entry : manifest().getAsJsonObject("files")
            .entrySet()) {
            String path = entry.getKey();
            if (path.endsWith(".png")) {
                BufferedImage image = image(path);
                assertTrue(path, image.getWidth() > 0 && image.getHeight() > 0);
                images++;
            } else if (path.endsWith(".mcmeta")) {
                JsonObject metadata = json(path);
                metadataFiles++;
                if (!metadata.has("animation")) continue;
                BufferedImage image = image(path.substring(0, path.length() - ".mcmeta".length()));
                JsonObject animation = metadata.getAsJsonObject("animation");
                int frameWidth = image.getWidth();
                assertEquals(path, 0, image.getHeight() % frameWidth);
                int frameCount = image.getHeight() / frameWidth;
                assertTrue(path, frameCount > 0);
                if (animation.has("frametime")) assertTrue(
                    path,
                    animation.get("frametime")
                        .getAsInt() > 0);
                if (!animation.has("frames")) continue;
                for (JsonElement frame : animation.getAsJsonArray("frames")) {
                    int index = frame.isJsonObject() ? frame.getAsJsonObject()
                        .get("index")
                        .getAsInt() : frame.getAsInt();
                    assertTrue(path + " frame " + index, index >= 0 && index < frameCount);
                    if (frame.isJsonObject() && frame.getAsJsonObject()
                        .has("time")) {
                        assertTrue(
                            path,
                            frame.getAsJsonObject()
                                .get("time")
                                .getAsInt() > 0);
                    }
                }
            }
        }
        assertEquals(1632, images);
        assertEquals(17, metadataFiles);
        assertEquals(
            1,
            json("pack.mcmeta").getAsJsonObject("pack")
                .get("pack_format")
                .getAsInt());
    }

    @Test
    public void allTenRegisteredMaterialIconsUseTheOriginalMitePixels() throws Exception {
        String[][] expected = { { "copper_ingot", "ingots/copper" }, { "copper_nugget", "nuggets/copper" },
            { "silver_nugget", "nuggets/silver" }, { "mithril_nugget", "nuggets/mithril" },
            { "adamantium_nugget", "nuggets/adamantium" }, { "flint_fragment", "shards/flint" },
            { "obsidian_fragment", "shards/obsidian" }, { "emerald_shard", "shards/emerald" },
            { "diamond_shard", "shards/diamond" }, { "quartz_shard", "shards/quartz" } };
        JsonObject manifest = manifest();
        assertEquals(
            10,
            manifest.getAsJsonObject("item_textures")
                .entrySet()
                .size());
        for (String[] material : expected) {
            String alias = "assets/mitenewera/textures/items/" + material[1] + ".png";
            String original = "assets/minecraft/textures/items/" + material[1] + ".png";
            assertEquals(
                material[0],
                "mitenewera:" + material[1],
                manifest.getAsJsonObject("item_textures")
                    .get(material[0])
                    .getAsString());
            JsonObject metadata = manifest.getAsJsonObject("files")
                .getAsJsonObject(alias);
            assertEquals(
                alias,
                "alias",
                metadata.get("source")
                    .getAsString());
            assertEquals(
                alias,
                original,
                metadata.get("source_path")
                    .getAsString());
            assertArrayEquals(alias, resource(original), resource(alias));
            BufferedImage image = image(alias);
            assertEquals(alias, 16, image.getWidth());
            assertEquals(alias, 16, image.getHeight());
        }
    }

    private static JsonObject manifest() throws IOException {
        return json("mitenewera-resource-import.json");
    }

    private static JsonObject json(String path) throws IOException {
        return new JsonParser()
            .parse(new InputStreamReader(new ByteArrayInputStream(resource(path)), StandardCharsets.UTF_8))
            .getAsJsonObject();
    }

    private static BufferedImage image(String path) throws IOException {
        BufferedImage image = ImageIO.read(new ByteArrayInputStream(resource(path)));
        assertNotNull("PNG could not be decoded: " + path, image);
        return image;
    }

    private static byte[] resource(String path) throws IOException {
        try (InputStream input = LegacyResourceImportTest.class.getClassLoader()
            .getResourceAsStream(path)) {
            assertNotNull("Runtime resource missing: " + path, input);
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            int count;
            while ((count = input.read(buffer)) != -1) output.write(buffer, 0, count);
            return output.toByteArray();
        }
    }

    private static String sha256(byte[] content) throws Exception {
        StringBuilder result = new StringBuilder();
        for (byte value : MessageDigest.getInstance("SHA-256")
            .digest(content)) {
            result.append(String.format("%02x", value & 0xff));
        }
        return result.toString();
    }
}
