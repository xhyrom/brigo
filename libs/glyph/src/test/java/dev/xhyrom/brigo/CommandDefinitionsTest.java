package dev.xhyrom.brigo;

import com.mojang.brigadier.tree.LiteralCommandNode;
import dev.xhyrom.brigo.command.serialization.BrigoArgumentTypeParser;
import dev.xhyrom.brigo.compat.CompatRegistry;
import dev.xhyrom.brigo.compat.VersionedDefinitions;
import dev.xhyrom.brigo.glyph.ISuggestionProvider;
import me.lucko.commodore.file.BrigadierArgumentTypeParser;
import me.lucko.commodore.file.CommodoreFileReader;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CommandDefinitionsTest {
    private static final CommodoreFileReader READER = CommodoreFileReader.builder()
            .withArgumentTypeParser(BrigadierArgumentTypeParser.INSTANCE)
            .withArgumentTypeParser(BrigoArgumentTypeParser.INSTANCE)
            .build();

    @Test
    void parsesAllBundledDefinitions() throws Exception {
        URL url = getClass().getClassLoader().getResource("assets/brigo/commands");
        assertNotNull(url, "Bundled command definitions must be on the classpath");
        Path root = Paths.get(url.toURI());

        List<Path> files;
        try (Stream<Path> stream = Files.walk(root)) {
            files = stream
                    .filter(Files::isRegularFile)
                    .filter(path -> path.getFileName().toString().endsWith(".commodore"))
                    .sorted()
                    .collect(Collectors.toList());
        }

        assertEquals(89, files.size(), "Expected 89 bundled .commodore files");

        int parsed = 0;
        int failed = 0;
        for (Path file : files) {
            try (InputStream in = Files.newInputStream(file)) {
                LiteralCommandNode<ISuggestionProvider> node = READER.parse(in);
                if (node == null) {
                    failed++;
                } else {
                    parsed++;
                }
            } catch (Throwable t) {
                failed++;
                System.err.println("Failed to parse " + root.relativize(file) + ": " + t);
            }
        }

        assertEquals("parsed=89, failed=0", "parsed=" + parsed + ", failed=" + failed);
    }

    @Test
    void versionedCatalogSelectsModsAndResolvesLiteralsAndAliases() {
        VersionedDefinitions vanillaOnly = VersionedDefinitions.load("1.12.2", modId -> false);
        assertTrue(vanillaOnly.getCommandNames().contains("give"));
        assertTrue(vanillaOnly.getCommandNames().contains("tell"));
        assertFalse(vanillaOnly.getCommandNames().contains("baubles"));
        assertFalse(vanillaOnly.getCommandNames().contains("thaumcraft"));
        assertNotNull(vanillaOnly.getCompatCommand("give"));
        assertNotNull(vanillaOnly.getCompatCommand("msg"));
        assertEquals(
                vanillaOnly.<ISuggestionProvider>getCompatCommand("tell"),
                vanillaOnly.<ISuggestionProvider>getCompatCommand("msg")
        );
        assertNotNull(vanillaOnly.getCompatCommandForClass("net.minecraft.command.CommandGive"));

        VersionedDefinitions allMods = VersionedDefinitions.load("1.12.2", modId -> true);
        assertTrue(allMods.getCommandNames().contains("baubles"));
        assertTrue(allMods.getCommandNames().contains("thaumcraft"));
        assertNotNull(allMods.getCompatCommandForClass("baubles.common.event.CommandBaubles"));
        assertNotNull(allMods.getCompatCommandForClass("thaumcraft.common.lib.CommandThaumcraft"));

        CompatRegistry.init(allMods);
        assertNotNull(CompatRegistry.getCompatCommand("give"));
        LiteralCommandNode<ISuggestionProvider> clientGive = CompatRegistry.createClientCommand("give");
        assertNotNull(clientGive);
        assertEquals("give", clientGive.getLiteral());
        LiteralCommandNode<ISuggestionProvider> clientMsgAlias = CompatRegistry.createClientCommand("msg");
        assertNotNull(clientMsgAlias);
        assertEquals("msg", clientMsgAlias.getLiteral());
        assertEquals(clientGive.getChildren().size(), clientMsgAlias.getChildren().size());
    }
}
