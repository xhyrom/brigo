package dev.xhyrom.brigo.lattice;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Source-level contract checks that span all six Minecraft version adapters:
 * the shared library tests cannot otherwise see the per-version mixins and
 * suggestion providers.
 */
class VersionSourceContractTest {
    private static final List<String> VERSIONS = Arrays.asList(
            "1.7.10", "1.8.9", "1.9.4", "1.10.2", "1.11.2", "1.12.2"
    );

    private static Path repoRoot() {
        Path dir = Paths.get("").toAbsolutePath();
        while (dir != null && !Files.exists(dir.resolve("settings.gradle.kts"))) {
            dir = dir.getParent();
        }
        assertNotNull(dir, "Could not locate repository root from " + Paths.get("").toAbsolutePath());
        return dir;
    }

    private static String read(Path path) throws IOException {
        assertTrue(Files.exists(path), "Missing source file: " + path);
        return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
    }

    private static String methodBody(String source, String methodName) {
        Pattern pattern = Pattern.compile(
                "\\b" + Pattern.quote(methodName) + "\\s*\\([^)]*\\)[^{]*\\{([^}]*)\\}");
        Matcher matcher = pattern.matcher(source);
        assertTrue(matcher.find(), "Missing method " + methodName);
        return matcher.group(1);
    }

    @Test
    void everyVersionTriggersFallbackAtLoginAndOnChatOpen() throws IOException {
        Path root = repoRoot();
        for (String version : VERSIONS) {
            Path netHandler = root.resolve("versions").resolve(version)
                    .resolve("shared/src/main/java/dev/xhyrom/brigo/mixin/client/NetHandlerPlayClientMixin.java");
            String netHandlerSource = read(netHandler);
            String loginHook = methodBody(netHandlerSource, "handleJoinGame");
            assertTrue(loginHook.contains("ensureFallbackCommands()"),
                    version + " must trigger fallback commands from handleJoinGame");
            assertTrue(netHandlerSource.contains("@Inject(method = \"handleJoinGame\""),
                    version + " must inject into handleJoinGame");

            Path guiChat = root.resolve("versions").resolve(version)
                    .resolve("shared/src/main/java/dev/xhyrom/brigo/mixin/client/GuiChatMixin.java");
            String guiChatSource = read(guiChat);
            String chatInit = methodBody(guiChatSource, "onInitGui");
            assertTrue(chatInit.contains("ensureFallbackCommands()"),
                    version + " must trigger fallback commands when chat opens");
        }
    }

    @Test
    void selectorSuggestionsAreNarrowedPerVersion() throws IOException {
        Path root = repoRoot();

        for (String version : Arrays.asList("1.9.4", "1.10.2", "1.11.2")) {
            Path provider = root.resolve("versions").resolve(version)
                    .resolve("shared/src/main/java/dev/xhyrom/brigo/version/v" + version.replace('.', '_')
                            + "/SuggestionDataProviderImpl.java");
            String shorthands = methodBody(read(provider), "getEntitySelectorShorthands");
            assertTrue(shorthands.contains("\"@e\""), version + " supports @e");
            assertFalse(shorthands.contains("\"@s\""), version + " must not suggest @s");
        }

        Path modernProvider = root.resolve("versions/1.12.2/shared/src/main/java/dev/xhyrom/brigo/version/v1_12_2/SuggestionDataProviderImpl.java");
        String modernShorthands = methodBody(read(modernProvider), "getEntitySelectorShorthands");
        assertTrue(modernShorthands.contains("\"@s\""), "1.12.2 must suggest @s");

        Path legacyProvider = root.resolve("versions/1.7.10/shared/src/main/java/dev/xhyrom/brigo/version/v1_7_10/SuggestionDataProviderImpl.java");
        String legacyModes = methodBody(read(legacyProvider), "getEntitySelectorGameModes");
        assertTrue(legacyModes.contains("\"creative\""), "1.7.10 suggests known game modes");
        assertFalse(legacyModes.contains("\"spectator\""), "1.7.10 must not suggest spectator");

        for (String version : VERSIONS) {
            Path bridge = root.resolve("versions").resolve(version)
                    .resolve("shared/src/main/java/dev/xhyrom/brigo/version/v" + version.replace('.', '_')
                            + "/ClientBridge.java");
            String bridgeSource = read(bridge);
            assertTrue(methodBody(bridgeSource, "getEntitySelectorShorthands")
                            .contains("dataProvider.getEntitySelectorShorthands()"),
                    version + " ClientBridge must delegate selector shorthands");
            assertTrue(methodBody(bridgeSource, "getEntitySelectorGameModes")
                            .contains("dataProvider.getEntitySelectorGameModes()"),
                    version + " ClientBridge must delegate selector game modes");
        }
    }
}
