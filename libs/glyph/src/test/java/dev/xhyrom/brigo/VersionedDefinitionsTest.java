package dev.xhyrom.brigo;

import com.mojang.brigadier.tree.CommandNode;
import com.mojang.brigadier.tree.LiteralCommandNode;
import dev.xhyrom.brigo.compat.VersionedDefinitions;
import dev.xhyrom.brigo.glyph.ISuggestionProvider;
import org.junit.jupiter.api.Test;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VersionedDefinitionsTest {
    @Test
    void minecraft189DefinitionsMatchVanillaCommandFixture() throws Exception {
        VersionedDefinitions definitions = VersionedDefinitions.load("1.8.9", modId -> false);

        assertEquals("1.8.9", definitions.getMinecraftVersion());
        Set<String> expected = readFixture("/version-commands/1.8.9.txt");
        assertEquals(expected, definitions.getCommandNames());

        // Commands introduced after 1.8.9 must stay out of the catalog.
        assertFalse(definitions.getCommandNames().contains("stopsound"));
        assertFalse(definitions.getCommandNames().contains("teleport"));
        assertFalse(definitions.getCommandNames().contains("locate"));
        assertFalse(definitions.getCommandNames().contains("advancement"));
        assertFalse(definitions.getCommandNames().contains("function"));
        assertFalse(definitions.getCommandNames().contains("recipe"));
        assertFalse(definitions.getCommandNames().contains("reload"));
        assertNull(definitions.getCompatCommand("stopsound"));
        assertNull(definitions.getCompatCommand("teleport"));
        assertNull(definitions.getCompatCommand("locate"));
        assertNull(definitions.getCompatCommand("advancement"));
        assertNull(definitions.getCompatCommand("function"));
        assertNull(definitions.getCompatCommand("recipe"));
        assertNull(definitions.getCompatCommand("reload"));

        // In 1.8.9 /tp is implemented by server.CommandTeleport (CommandTP and
        // /teleport arrived in 1.10.2).
        LiteralCommandNode<ISuggestionProvider> tp = definitions.getCompatCommand("tp");
        assertNotNull(tp);
        assertSame(tp, definitions.getCompatCommandForClass("net.minecraft.command.server.CommandTeleport"));
        assertNull(definitions.getCompatCommandForClass("net.minecraft.command.CommandTP"));

        // /title has clear/reset in 1.8.9 but no actionbar action.
        LiteralCommandNode<ISuggestionProvider> title = definitions.getCompatCommand("title");
        assertNotNull(title.getChild("player"));
        assertNotNull(title.getChild("player").getChild("clear"));
        assertNotNull(title.getChild("player").getChild("reset"));
        assertNull(title.getChild("player").getChild("actionbar"));

        // 1.8.9 /playsound has no sound source category.
        LiteralCommandNode<ISuggestionProvider> playsound = definitions.getCompatCommand("playsound");
        assertNotNull(playsound.getChild("sound"));
        assertNull(playsound.getChild("sound").getChild("source"));
        assertNotNull(playsound.getChild("sound").getChild("player"));

        // 1.8.9 /particle stops at mode (no player/params arguments).
        LiteralCommandNode<ISuggestionProvider> particle = definitions.getCompatCommand("particle");
        CommandNode<ISuggestionProvider> mode = child(particle,
                "name", "x", "y", "z", "xd", "yd", "zd", "speed", "count", "mode");
        assertNotNull(mode);
        assertNull(mode.getChild("player"));

        // 1.8.9 /scoreboard has no players tag subcommand.
        LiteralCommandNode<ISuggestionProvider> scoreboard = definitions.getCompatCommand("scoreboard");
        assertNotNull(scoreboard.getChild("players"));
        assertNotNull(scoreboard.getChild("players").getChild("operation"));
        assertNull(scoreboard.getChild("players").getChild("tag"));

        // Vanilla commands shared with 1.9.4 remain available.
        assertNotNull(definitions.getCompatCommand("achievement"));
        assertNotNull(definitions.getCompatCommand("give"));
        assertNotNull(definitions.getCompatCommand("tell"));
        LiteralCommandNode<ISuggestionProvider> tell = definitions.getCompatCommand("tell");
        assertSame(tell, definitions.getCompatCommand("msg"));
        assertSame(tell, definitions.getCompatCommand("w"));
        assertSame(definitions.getCompatCommand("help"), definitions.getCompatCommand("?"));
    }

    @Test
    void minecraft194DefinitionsMatchVanillaCommandFixture() throws Exception {
        VersionedDefinitions definitions = VersionedDefinitions.load("1.9.4", modId -> false);

        assertEquals("1.9.4", definitions.getMinecraftVersion());
        Set<String> expected = readFixture("/version-commands/1.9.4.txt");
        assertEquals(expected, definitions.getCommandNames());

        // Commands introduced after 1.9.4 must stay out of the catalog.
        assertFalse(definitions.getCommandNames().contains("teleport"));
        assertFalse(definitions.getCommandNames().contains("locate"));
        assertFalse(definitions.getCommandNames().contains("advancement"));
        assertFalse(definitions.getCommandNames().contains("function"));
        assertFalse(definitions.getCommandNames().contains("recipe"));
        assertFalse(definitions.getCommandNames().contains("reload"));
        assertNull(definitions.getCompatCommand("teleport"));
        assertNull(definitions.getCompatCommand("locate"));
        assertNull(definitions.getCompatCommand("advancement"));
        assertNull(definitions.getCompatCommand("function"));
        assertNull(definitions.getCompatCommand("recipe"));
        assertNull(definitions.getCompatCommand("reload"));

        // In 1.9.4 /tp is implemented by server.CommandTeleport (CommandTP and
        // /teleport arrived in 1.10.2).
        LiteralCommandNode<ISuggestionProvider> tp = definitions.getCompatCommand("tp");
        assertNotNull(tp);
        assertSame(tp, definitions.getCompatCommandForClass("net.minecraft.command.server.CommandTeleport"));
        assertNull(definitions.getCompatCommandForClass("net.minecraft.command.CommandTP"));

        // Vanilla commands shared with 1.10.2 remain available.
        assertNotNull(definitions.getCompatCommand("achievement"));
        assertNotNull(definitions.getCompatCommand("stopsound"));
        assertNotNull(definitions.getCompatCommandForClass("net.minecraft.command.server.CommandAchievement"));
        assertNotNull(definitions.getCompatCommand("give"));
        assertNotNull(definitions.getCompatCommand("tell"));
        LiteralCommandNode<ISuggestionProvider> tell = definitions.getCompatCommand("tell");
        assertSame(tell, definitions.getCompatCommand("msg"));
        assertSame(tell, definitions.getCompatCommand("w"));
        assertSame(definitions.getCompatCommand("help"), definitions.getCompatCommand("?"));

        // /title actionbar was added in 1.11.2; 1.9.4 uses its scoped variant.
        LiteralCommandNode<ISuggestionProvider> title = definitions.getCompatCommand("title");
        assertNotNull(title.getChild("player"));
        assertNull(title.getChild("player").getChild("actionbar"));
        assertNotNull(title.getChild("player").getChild("title"));
        assertNotNull(title.getChild("player").getChild("subtitle"));
        assertNotNull(title.getChild("player").getChild("times"));
    }

    @Test
    void minecraft1102DefinitionsMatchVanillaCommandFixture() throws Exception {
        VersionedDefinitions definitions = VersionedDefinitions.load("1.10.2", modId -> false);

        assertEquals("1.10.2", definitions.getMinecraftVersion());
        Set<String> expected = readFixture("/version-commands/1.10.2.txt");
        assertEquals(expected, definitions.getCommandNames());

        // Commands introduced in 1.10.2 remain available alongside /teleport.
        assertNotNull(definitions.getCompatCommandForClass("net.minecraft.command.CommandTP"));
        assertNotNull(definitions.getCompatCommand("teleport"));

        // Commands introduced after 1.10.2 must stay out of the catalog.
        assertFalse(definitions.getCommandNames().contains("locate"));
        assertFalse(definitions.getCommandNames().contains("advancement"));
        assertFalse(definitions.getCommandNames().contains("function"));
        assertFalse(definitions.getCommandNames().contains("recipe"));
        assertFalse(definitions.getCommandNames().contains("reload"));
        assertNull(definitions.getCompatCommand("locate"));
        assertNull(definitions.getCompatCommand("advancement"));
        assertNull(definitions.getCompatCommand("function"));
        assertNull(definitions.getCompatCommand("recipe"));
        assertNull(definitions.getCompatCommand("reload"));

        // Vanilla commands shared with 1.11.2 remain available.
        assertNotNull(definitions.getCompatCommand("achievement"));
        assertNotNull(definitions.getCompatCommand("title"));
        assertNotNull(definitions.getCompatCommandForClass("net.minecraft.command.server.CommandAchievement"));
        assertNotNull(definitions.getCompatCommand("give"));
        assertNotNull(definitions.getCompatCommand("tell"));
        LiteralCommandNode<ISuggestionProvider> tell = definitions.getCompatCommand("tell");
        assertSame(tell, definitions.getCompatCommand("msg"));
        assertSame(tell, definitions.getCompatCommand("w"));
        assertSame(definitions.getCompatCommand("help"), definitions.getCompatCommand("?"));

        // /title actionbar was added in 1.11.2; 1.10.2 uses its scoped variant.
        LiteralCommandNode<ISuggestionProvider> title = definitions.getCompatCommand("title");
        assertNotNull(title.getChild("player"));
        assertNull(title.getChild("player").getChild("actionbar"));
        assertNotNull(title.getChild("player").getChild("title"));
        assertNotNull(title.getChild("player").getChild("subtitle"));
        assertNotNull(title.getChild("player").getChild("times"));
    }

    @Test
    void minecraft1112DefinitionsMatchVanillaCommandFixture() throws Exception {
        VersionedDefinitions definitions = VersionedDefinitions.load("1.11.2", modId -> false);

        assertEquals("1.11.2", definitions.getMinecraftVersion());
        Set<String> expected = readFixture("/version-commands/1.11.2.txt");
        assertEquals(expected, definitions.getCommandNames());

        // Commands introduced in 1.12.2 must stay out of the 1.11.2 catalog.
        assertFalse(definitions.getCommandNames().contains("advancement"));
        assertFalse(definitions.getCommandNames().contains("function"));
        assertFalse(definitions.getCommandNames().contains("recipe"));
        assertFalse(definitions.getCommandNames().contains("reload"));
        assertNull(definitions.getCompatCommand("advancement"));
        assertNull(definitions.getCompatCommand("function"));
        assertNull(definitions.getCompatCommand("recipe"));
        assertNull(definitions.getCompatCommand("reload"));

        // 1.11.2-only vanilla commands are available.
        assertNotNull(definitions.getCompatCommand("achievement"));
        assertNotNull(definitions.getCompatCommand("locate"));
        assertNotNull(definitions.getCompatCommandForClass("net.minecraft.command.server.CommandAchievement"));

        // /title actionbar is available from 1.11.2 onward.
        LiteralCommandNode<ISuggestionProvider> title = definitions.getCompatCommand("title");
        assertNotNull(title.getChild("player"));
        assertNotNull(title.getChild("player").getChild("actionbar"));

        // Shared definitions remain available and aliases still resolve.
        assertNotNull(definitions.getCompatCommand("give"));
        assertNotNull(definitions.getCompatCommand("tell"));
        LiteralCommandNode<ISuggestionProvider> tell = definitions.getCompatCommand("tell");
        assertSame(tell, definitions.getCompatCommand("msg"));
        assertSame(tell, definitions.getCompatCommand("w"));
        assertSame(definitions.getCompatCommand("help"), definitions.getCompatCommand("?"));
    }

    @Test
    void minecraft189DoesNotLoad1122ModDefinitions() {
        VersionedDefinitions definitions = VersionedDefinitions.load("1.8.9", modId -> true);

        assertFalse(definitions.getCommandNames().contains("baubles"));
        assertFalse(definitions.getCommandNames().contains("thaumcraft"));
        assertNull(definitions.getCompatCommandForClass("baubles.common.event.CommandBaubles"));
        assertNull(definitions.getCompatCommandForClass("thaumcraft.common.lib.CommandThaumcraft"));
    }

    @Test
    void minecraft194DoesNotLoad1122ModDefinitions() {
        VersionedDefinitions definitions = VersionedDefinitions.load("1.9.4", modId -> true);

        assertFalse(definitions.getCommandNames().contains("baubles"));
        assertFalse(definitions.getCommandNames().contains("thaumcraft"));
        assertNull(definitions.getCompatCommandForClass("baubles.common.event.CommandBaubles"));
        assertNull(definitions.getCompatCommandForClass("thaumcraft.common.lib.CommandThaumcraft"));
    }

    @Test
    void minecraft1102DoesNotLoad1122ModDefinitions() {
        VersionedDefinitions definitions = VersionedDefinitions.load("1.10.2", modId -> true);

        assertFalse(definitions.getCommandNames().contains("baubles"));
        assertFalse(definitions.getCommandNames().contains("thaumcraft"));
        assertNull(definitions.getCompatCommandForClass("baubles.common.event.CommandBaubles"));
        assertNull(definitions.getCompatCommandForClass("thaumcraft.common.lib.CommandThaumcraft"));
    }

    @Test
    void minecraft1112DoesNotLoad1122ModDefinitions() {
        VersionedDefinitions definitions = VersionedDefinitions.load("1.11.2", modId -> true);

        assertFalse(definitions.getCommandNames().contains("baubles"));
        assertFalse(definitions.getCommandNames().contains("thaumcraft"));
        assertNull(definitions.getCompatCommandForClass("baubles.common.event.CommandBaubles"));
        assertNull(definitions.getCompatCommandForClass("thaumcraft.common.lib.CommandThaumcraft"));
    }

    @Test
    void minecraft1122BaselineCatalogRemainsValid() {
        VersionedDefinitions definitions = VersionedDefinitions.load("1.12.2", modId -> false);

        assertEquals("1.12.2", definitions.getMinecraftVersion());
        assertEquals(65, definitions.getCommandNames().size());
        assertTrue(definitions.getCommandNames().contains("advancement"));
        assertTrue(definitions.getCommandNames().contains("function"));
        assertTrue(definitions.getCommandNames().contains("recipe"));
        assertTrue(definitions.getCommandNames().contains("reload"));
        assertFalse(definitions.getCommandNames().contains("achievement"));
        assertNotNull(definitions.getCompatCommand("advancement"));
        assertNotNull(definitions.getCompatCommand("recipe"));
        assertNotNull(definitions.getCompatCommand("give"));
        assertNotNull(definitions.getCompatCommandForClass("net.minecraft.command.CommandGive"));
        assertSame(
                definitions.<ISuggestionProvider>getCompatCommand("tell"),
                definitions.<ISuggestionProvider>getCompatCommand("msg")
        );
        assertNull(definitions.getCompatCommandForClass("net.minecraft.command.server.CommandAchievement"));

        VersionedDefinitions withMods = VersionedDefinitions.load("1.12.2", modId -> true);
        assertTrue(withMods.getCommandNames().contains("baubles"));
        assertTrue(withMods.getCommandNames().contains("thaumcraft"));
        assertNotNull(withMods.getCompatCommandForClass("baubles.common.event.CommandBaubles"));
        assertNotNull(withMods.getCompatCommandForClass("thaumcraft.common.lib.CommandThaumcraft"));
    }

    private static Set<String> readFixture(String resource) throws IOException {
        InputStream stream = VersionedDefinitionsTest.class.getResourceAsStream(resource);
        assertNotNull(stream, "Missing fixture " + resource);

        Set<String> names = new TreeSet<>();
        try (InputStream in = stream;
             BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                String trimmed = line.trim();
                if (trimmed.isEmpty() || trimmed.startsWith("#")) continue;
                names.add(trimmed);
            }
        }
        return names;
    }

    private static CommandNode<ISuggestionProvider> child(CommandNode<ISuggestionProvider> root,
                                                          String... path) {
        CommandNode<ISuggestionProvider> current = root;
        for (String segment : path) {
            if (current == null) return null;
            current = current.getChild(segment);
        }
        return current;
    }
}
