package dev.xhyrom.brigo;

import dev.xhyrom.brigo.config.BrigoConfig;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BrigoConfigTest {
    @TempDir
    Path tempDir;

    private Path file() {
        return tempDir.resolve("config").resolve("brigo.properties");
    }

    private void write(String content) throws IOException {
        Path path = file();
        Files.createDirectories(path.getParent());
        Files.write(path, content.getBytes(StandardCharsets.UTF_8));
    }

    @Test
    void createsDefaultFileAndUsesDefaults() throws Exception {
        Path path = file();
        assertFalse(Files.exists(path));

        BrigoConfig.load(path);

        assertTrue(Files.exists(path));
        String content = new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
        assertTrue(content.contains("enabled=true"));
        assertTrue(content.contains("suggestions.line-limit=10"));

        assertTrue(BrigoConfig.isEnabled());
        assertTrue(BrigoConfig.isAutoOpen());
        assertEquals(10, BrigoConfig.getLineLimit());
        assertTrue(BrigoConfig.isAnchorToBottom());
        assertEquals(-805306368, BrigoConfig.getFillColor());
        assertTrue(BrigoConfig.isGhostPreview());
        assertTrue(BrigoConfig.isShowUsage());
        assertTrue(BrigoConfig.isAskServer());
    }

    @Test
    void appliesOverrides() throws Exception {
        write(""
                + "enabled=false\n"
                + "suggestions.auto-open=false\n"
                + "suggestions.line-limit=5\n"
                + "suggestions.anchor-bottom=false\n"
                + "suggestions.fill-color=#112233\n"
                + "suggestions.ghost-preview=false\n"
                + "suggestions.show-usage=false\n"
                + "suggestions.ask-server=false\n");

        BrigoConfig.load(file());

        assertFalse(BrigoConfig.isEnabled());
        assertFalse(BrigoConfig.isAutoOpen());
        assertEquals(5, BrigoConfig.getLineLimit());
        assertFalse(BrigoConfig.isAnchorToBottom());
        assertEquals(0xFF112233, BrigoConfig.getFillColor());
        assertFalse(BrigoConfig.isGhostPreview());
        assertFalse(BrigoConfig.isShowUsage());
        assertFalse(BrigoConfig.isAskServer());
    }

    @Test
    void parsesColorFormats() throws Exception {
        write("suggestions.fill-color=#112233\n");
        BrigoConfig.load(file());
        assertEquals(0xFF112233, BrigoConfig.getFillColor());

        write("suggestions.fill-color=0x80112233\n");
        BrigoConfig.load(file());
        assertEquals(0x80112233, BrigoConfig.getFillColor());

        write("suggestions.fill-color=-805306368\n");
        BrigoConfig.load(file());
        assertEquals(-805306368, BrigoConfig.getFillColor());

        write("suggestions.fill-color=not-a-color\n");
        BrigoConfig.load(file());
        assertEquals(-805306368, BrigoConfig.getFillColor());
    }

    @Test
    void clampsLineLimit() throws Exception {
        write("suggestions.line-limit=0\n");
        BrigoConfig.load(file());
        assertEquals(1, BrigoConfig.getLineLimit());

        write("suggestions.line-limit=31\n");
        BrigoConfig.load(file());
        assertEquals(30, BrigoConfig.getLineLimit());

        write("suggestions.line-limit=abc\n");
        BrigoConfig.load(file());
        assertEquals(10, BrigoConfig.getLineLimit());
    }
}
