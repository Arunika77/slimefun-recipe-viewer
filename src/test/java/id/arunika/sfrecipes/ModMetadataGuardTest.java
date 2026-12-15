package id.arunika.sfrecipes;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Static guard verifying fabric.mod.json declares a valid square mod icon
 * so Mod Menu never silently falls back to an empty/broken icon.
 */
class ModMetadataGuardTest {
    private static final String EXPECTED_ICON_PATH = "assets/slimefunrecipeviewer/icon.png";
    private static final byte[] PNG_MAGIC = new byte[] {
            (byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A
    };

    @Test
    void fabricModJsonDeclaresValidSquarePngIcon() throws Exception {
        ClassLoader cl = ModMetadataGuardTest.class.getClassLoader();

        JsonObject root;
        try (InputStream in = cl.getResourceAsStream("fabric.mod.json")) {
            assertNotNull(in, "fabric.mod.json must be present on classpath");
            String raw = new String(in.readAllBytes(), StandardCharsets.UTF_8);
            root = JsonParser.parseString(raw).getAsJsonObject();
        }

        assertTrue(root.has("icon"), "fabric.mod.json must declare 'icon'");
        String iconPath = root.get("icon").getAsString();
        assertEquals(EXPECTED_ICON_PATH, iconPath);

        String modVersion = root.get("version").getAsString();
        assertFalse(modVersion.contains("${"), "version placeholder must be expanded: " + modVersion);
        String mcDep = root.getAsJsonObject("depends").get("minecraft").getAsString();
        assertFalse(mcDep.contains("${"), "minecraft dependency placeholder must be expanded: " + mcDep);

        byte[] pngBytes;
        try (InputStream iconIn = cl.getResourceAsStream(iconPath)) {
            assertNotNull(iconIn, "Declared mod icon resource missing: " + iconPath);
            pngBytes = iconIn.readAllBytes();
        }

        assertTrue(pngBytes.length >= PNG_MAGIC.length, "Icon file is unexpectedly small");
        for (int i = 0; i < PNG_MAGIC.length; i++) {
            assertEquals(PNG_MAGIC[i], pngBytes[i], "Icon must be a valid PNG file (byte " + i + ")");
        }

        BufferedImage img = ImageIO.read(new ByteArrayInputStream(pngBytes));
        assertNotNull(img, "ImageIO failed to decode mod icon PNG");
        assertEquals(img.getWidth(), img.getHeight(), "Mod Menu icon must be square");
        assertTrue(img.getWidth() >= 128, "Mod Menu icon should be at least 128x128, got " + img.getWidth());
    }
}
