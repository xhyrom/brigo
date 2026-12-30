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
    void minecraft147DefinitionsMatchVanillaCommandFixture() throws Exception {
        VersionedDefinitions definitions = VersionedDefinitions.load("1.4.7", modId -> false);

        assertEquals("1.4.7", definitions.getMinecraftVersion());
        Set<String> expected = readFixture("/version-commands/1.4.7.txt");
        assertEquals(35, expected.size());
        assertEquals(expected, definitions.getCommandNames());

        // Commands introduced after 1.4.7 (effect, scoreboard and testfor in
        // 1.5.2, and everything from later releases) must stay out.
        String[] absent = {
                "achievement", "blockdata", "clone", "effect", "entitydata",
                "execute", "fill", "locate", "netstat", "particle", "playsound",
                "replaceitem", "scoreboard", "setblock", "setidletimeout",
                "setworldspawn", "spreadplayers", "stats", "stopsound", "summon",
                "teleport", "tellraw", "testfor", "testforblock", "testforblocks",
                "title", "trigger", "worldborder", "advancement", "function",
                "recipe", "reload"
        };
        for (String command : absent) {
            assertFalse(definitions.getCommandNames().contains(command), command);
            assertNull(definitions.getCompatCommand(command), command);
        }

        // Legacy 1.4.7 classes resolve to the corresponding command literals.
        LiteralCommandNode<ISuggestionProvider> tp = definitions.getCompatCommand("tp");
        assertNotNull(tp);
        assertSame(tp, definitions.getCompatCommandForClass("net.minecraft.command.CommandServerTp"));
        assertNotNull(child(tp, "entity", "destination"));

        assertNull(definitions.getCompatCommandForClass("net.minecraft.scoreboard.ServerCommandScoreboard"));
        assertNull(definitions.getCompatCommandForClass("net.minecraft.scoreboard.ServerCommandTestFor"));
        assertNull(definitions.getCompatCommandForClass("net.minecraft.command.CommandEffect"));

        // 1.4.7 /clear and /spawnpoint allow the sender shorthand; /give has
        // no trailing dataTag.
        LiteralCommandNode<ISuggestionProvider> clear = definitions.getCompatCommand("clear");
        assertNotNull(clear);
        assertNotNull(child(clear, "player", "item", "data"));
        assertNull(child(clear, "player", "item", "data", "maxCount"));

        LiteralCommandNode<ISuggestionProvider> give = definitions.getCompatCommand("give");
        assertNotNull(child(give, "player", "item", "amount", "data"));
        assertNull(child(give, "player", "item", "amount", "data", "dataTag"));

        LiteralCommandNode<ISuggestionProvider> spawnpoint = definitions.getCompatCommand("spawnpoint");
        assertNotNull(spawnpoint);
        assertNotNull(child(spawnpoint, "player", "x", "y", "z"));

        LiteralCommandNode<ISuggestionProvider> list = definitions.getCompatCommand("list");
        assertNotNull(list);
        assertNull(list.getChild("uuids"));

        LiteralCommandNode<ISuggestionProvider> publish = definitions.getCompatCommand("publish");
        assertNotNull(publish);
        assertNull(publish.getChild("port"));

        // Aliases remain available with the renamed legacy classes.
        LiteralCommandNode<ISuggestionProvider> tell = definitions.getCompatCommand("tell");
        assertNotNull(tell);
        assertSame(tell, definitions.getCompatCommand("msg"));
        assertSame(tell, definitions.getCompatCommand("w"));
        assertSame(tell, definitions.getCompatCommandForClass("net.minecraft.command.CommandServerMessage"));
        assertSame(definitions.getCompatCommand("help"), definitions.getCompatCommand("?"));

        VersionedDefinitions withMods = VersionedDefinitions.load("1.4.7", modId -> true);
        assertFalse(withMods.getCommandNames().contains("baubles"));
        assertFalse(withMods.getCommandNames().contains("thaumcraft"));
    }

    @Test
    void minecraft152DefinitionsMatchVanillaCommandFixture() throws Exception {
        VersionedDefinitions definitions = VersionedDefinitions.load("1.5.2", modId -> false);

        assertEquals("1.5.2", definitions.getMinecraftVersion());
        Set<String> expected = readFixture("/version-commands/1.5.2.txt");
        assertEquals(38, expected.size());
        assertEquals(expected, definitions.getCommandNames());

        // Commands introduced after 1.5.2 must stay out of the catalog.
        String[] absent = {
                "achievement", "blockdata", "clone", "entitydata", "execute", "fill",
                "locate", "netstat", "particle", "playsound", "replaceitem", "setblock",
                "setidletimeout", "setworldspawn", "spreadplayers", "stats", "stopsound",
                "summon", "teleport", "tellraw", "testforblock", "testforblocks", "title",
                "trigger", "worldborder", "advancement", "function", "recipe", "reload"
        };
        for (String command : absent) {
            assertFalse(definitions.getCommandNames().contains(command), command);
            assertNull(definitions.getCompatCommand(command), command);
        }

        // Legacy 1.5.2 classes resolve to the corresponding command literals.
        LiteralCommandNode<ISuggestionProvider> tp = definitions.getCompatCommand("tp");
        assertNotNull(tp);
        assertSame(tp, definitions.getCompatCommandForClass("net.minecraft.command.CommandServerTp"));
        assertNotNull(child(tp, "entity", "destination"));

        LiteralCommandNode<ISuggestionProvider> scoreboard = definitions.getCompatCommand("scoreboard");
        assertNotNull(scoreboard);
        assertSame(scoreboard, definitions.getCompatCommandForClass("net.minecraft.scoreboard.ServerCommandScoreboard"));
        assertNotNull(scoreboard.getChild("objectives").getChild("setdisplay"));
        assertNull(scoreboard.getChild("players").getChild("enable"));

        LiteralCommandNode<ISuggestionProvider> testfor = definitions.getCompatCommand("testfor");
        assertNotNull(testfor);
        assertSame(testfor, definitions.getCompatCommandForClass("net.minecraft.scoreboard.ServerCommandTestFor"));
        assertNotNull(testfor.getChild("player"));
        assertNull(testfor.getChild("player").getChild("dataTag"));

        // 1.5.2 /clear and /spawnpoint allow the sender shorthand; /give and
        // /effect have older argument sets than 1.7.10.
        LiteralCommandNode<ISuggestionProvider> clear = definitions.getCompatCommand("clear");
        assertNotNull(clear);
        assertNotNull(child(clear, "player", "item", "data"));
        assertNull(child(clear, "player", "item", "data", "maxCount"));

        LiteralCommandNode<ISuggestionProvider> give = definitions.getCompatCommand("give");
        assertNotNull(child(give, "player", "item", "amount", "data"));
        assertNull(child(give, "player", "item", "amount", "data", "dataTag"));

        LiteralCommandNode<ISuggestionProvider> effect = definitions.getCompatCommand("effect");
        assertNotNull(child(effect, "player", "effect", "seconds", "amplifier"));
        assertNull(child(effect, "player", "clear"));

        LiteralCommandNode<ISuggestionProvider> spawnpoint = definitions.getCompatCommand("spawnpoint");
        assertNotNull(spawnpoint);
        assertNotNull(child(spawnpoint, "player", "x", "y", "z"));

        LiteralCommandNode<ISuggestionProvider> list = definitions.getCompatCommand("list");
        assertNotNull(list);
        assertNull(list.getChild("uuids"));

        LiteralCommandNode<ISuggestionProvider> publish = definitions.getCompatCommand("publish");
        assertNotNull(publish);
        assertNull(publish.getChild("port"));

        // Aliases remain available even with the renamed 1.5.2 class.
        LiteralCommandNode<ISuggestionProvider> tell = definitions.getCompatCommand("tell");
        assertNotNull(tell);
        assertSame(tell, definitions.getCompatCommand("msg"));
        assertSame(tell, definitions.getCompatCommand("w"));
        assertSame(tell, definitions.getCompatCommandForClass("net.minecraft.command.CommandServerMessage"));
        assertSame(definitions.getCompatCommand("help"), definitions.getCompatCommand("?"));
    }

    @Test
    void minecraft1710DefinitionsMatchVanillaCommandFixture() throws Exception {
        VersionedDefinitions definitions = VersionedDefinitions.load("1.7.10", modId -> false);

        assertEquals("1.7.10", definitions.getMinecraftVersion());
        Set<String> expected = readFixture("/version-commands/1.7.10.txt");
        assertEquals(48, expected.size());
        assertEquals(expected, definitions.getCommandNames());

        // Commands introduced in 1.8.x or later must stay out of the catalog.
        String[] absent = {
                "blockdata", "clone", "entitydata", "execute", "fill", "particle",
                "replaceitem", "stats", "testforblocks", "title", "trigger", "worldborder",
                "stopsound", "teleport", "locate", "advancement", "function", "recipe", "reload"
        };
        for (String command : absent) {
            assertFalse(definitions.getCommandNames().contains(command), command);
            assertNull(definitions.getCompatCommand(command), command);
        }
        assertNull(definitions.getCompatCommandForClass("net.minecraft.command.CommandBlockData"));
        assertNull(definitions.getCompatCommandForClass("net.minecraft.command.CommandTitle"));
        assertNull(definitions.getCompatCommandForClass("net.minecraft.command.CommandParticle"));

        // /netstat existed only in 1.7.10.
        LiteralCommandNode<ISuggestionProvider> netstat = definitions.getCompatCommand("netstat");
        assertNotNull(netstat);
        assertSame(netstat, definitions.getCompatCommandForClass("net.minecraft.command.server.CommandNetstat"));
        assertNotNull(netstat.getChild("hottest-read"));
        assertNotNull(netstat.getChild("packet-read").getChild("id"));
        // Only output prefixes in CommandNetstat, never accepted as arguments.
        assertNull(netstat.getChild("total-read-count"));
        assertNull(netstat.getChild("total-write-count"));

        // In 1.7.10 /tp is implemented by server.CommandTeleport; it has no
        // rotation arguments yet.
        LiteralCommandNode<ISuggestionProvider> tp = definitions.getCompatCommand("tp");
        assertNotNull(tp);
        assertSame(tp, definitions.getCompatCommandForClass("net.minecraft.command.server.CommandTeleport"));
        assertNull(definitions.getCompatCommandForClass("net.minecraft.command.CommandTP"));
        CommandNode<ISuggestionProvider> tpCoordinates = child(tp, "entity", "x", "y", "z");
        assertNotNull(tpCoordinates);
        assertNull(tpCoordinates.getChild("yRot"));
        assertNotNull(child(tp, "entity", "destination"));

        // 1.7.10 /effect has no hideParticles argument and /clear removes all.
        LiteralCommandNode<ISuggestionProvider> effect = definitions.getCompatCommand("effect");
        assertNotNull(effect);
        CommandNode<ISuggestionProvider> amplifier = child(effect,
                "player", "effect", "seconds", "amplifier");
        assertNotNull(amplifier);
        assertNull(amplifier.getChild("hideParticles"));
        CommandNode<ISuggestionProvider> effectClear = child(effect, "player", "clear");
        assertNotNull(effectClear);
        assertNull(effectClear.getChild("effect"));

        // 1.7.10 /playsound has no sound source category.
        LiteralCommandNode<ISuggestionProvider> playsound = definitions.getCompatCommand("playsound");
        assertNotNull(playsound);
        assertNull(playsound.getChild("sound").getChild("source"));
        assertNotNull(playsound.getChild("sound").getChild("player"));

        // 1.7.10 /scoreboard is the older subset without players
        // enable/test/tag/operation and without trailing score dataTags.
        LiteralCommandNode<ISuggestionProvider> scoreboard = definitions.getCompatCommand("scoreboard");
        assertNotNull(scoreboard);
        CommandNode<ISuggestionProvider> players = scoreboard.getChild("players");
        assertNotNull(players);
        assertNotNull(players.getChild("list"));
        assertNotNull(players.getChild("set"));
        assertNotNull(players.getChild("add"));
        assertNotNull(players.getChild("remove"));
        assertNotNull(players.getChild("reset"));
        assertNull(players.getChild("enable"));
        assertNull(players.getChild("test"));
        assertNull(players.getChild("tag"));
        assertNull(players.getChild("operation"));
        CommandNode<ISuggestionProvider> scoreSet = child(players, "set", "player", "objective", "score");
        assertNotNull(scoreSet);
        assertNull(scoreSet.getChild("dataTag"));
        assertNotNull(child(players, "reset", "player"));
        assertNull(child(players, "reset", "player", "objective"));

        // 1.7.10 /time has no query subcommand.
        LiteralCommandNode<ISuggestionProvider> time = definitions.getCompatCommand("time");
        assertNotNull(time);
        assertNotNull(time.getChild("set"));
        assertNotNull(time.getChild("add"));
        assertNull(time.getChild("query"));

        // 1.7.10 /kill takes no target argument.
        LiteralCommandNode<ISuggestionProvider> kill = definitions.getCompatCommand("kill");
        assertNotNull(kill);
        assertNull(kill.getChild("player"));

        // 1.7.10 has no spectator game mode.
        LiteralCommandNode<ISuggestionProvider> gamemode = definitions.getCompatCommand("gamemode");
        assertNotNull(gamemode);
        assertNotNull(gamemode.getChild("adventure"));
        assertNull(gamemode.getChild("spectator"));
        LiteralCommandNode<ISuggestionProvider> defaultgamemode = definitions.getCompatCommand("defaultgamemode");
        assertNotNull(defaultgamemode);
        assertNotNull(defaultgamemode.getChild("adventure"));
        assertNull(defaultgamemode.getChild("spectator"));

        // 1.7.10 /achievement only has give.
        LiteralCommandNode<ISuggestionProvider> achievement = definitions.getCompatCommand("achievement");
        assertNotNull(achievement);
        assertNotNull(achievement.getChild("give"));
        assertNull(achievement.getChild("take"));

        // 1.7.10 /clear has no maxCount/dataTag arguments.
        LiteralCommandNode<ISuggestionProvider> clear = definitions.getCompatCommand("clear");
        assertNotNull(clear);
        CommandNode<ISuggestionProvider> clearData = child(clear, "player", "item", "data");
        assertNotNull(clearData);
        assertNull(clearData.getChild("maxCount"));

        // 1.7.10 /testfor has no dataTag argument.
        LiteralCommandNode<ISuggestionProvider> testfor = definitions.getCompatCommand("testfor");
        assertNotNull(testfor);
        assertNotNull(testfor.getChild("player"));
        assertNull(testfor.getChild("player").getChild("dataTag"));

        // Shared definitions and aliases remain available.
        assertNotNull(definitions.getCompatCommand("give"));
        assertNotNull(definitions.getCompatCommand("tell"));
        LiteralCommandNode<ISuggestionProvider> tell = definitions.getCompatCommand("tell");
        assertSame(tell, definitions.getCompatCommand("msg"));
        assertSame(tell, definitions.getCompatCommand("w"));
        assertSame(definitions.getCompatCommand("help"), definitions.getCompatCommand("?"));

        VersionedDefinitions withMods = VersionedDefinitions.load("1.7.10", modId -> true);
        assertFalse(withMods.getCommandNames().contains("baubles"));
        assertFalse(withMods.getCommandNames().contains("thaumcraft"));
        assertNull(withMods.getCompatCommandForClass("baubles.common.event.CommandBaubles"));
        assertNull(withMods.getCompatCommandForClass("thaumcraft.common.lib.CommandThaumcraft"));
    }

    @Test
    void minecraft164DefinitionsMatchVanillaCommandFixture() throws Exception {
        VersionedDefinitions definitions = VersionedDefinitions.load("1.6.4", modId -> false);

        assertEquals("1.6.4", definitions.getMinecraftVersion());
        Set<String> expected = readFixture("/version-commands/1.6.4.txt");
        assertEquals(41, expected.size());
        assertEquals(expected, definitions.getCommandNames());

        // Commands introduced in 1.7.10 or later must stay out of the catalog.
        String[] absent = {
                "achievement", "netstat", "setblock", "summon", "tellraw", "setworldspawn",
                "blockdata", "clone", "entitydata", "execute", "fill", "particle",
                "replaceitem", "stats", "testforblocks", "title", "trigger", "worldborder",
                "stopsound", "teleport", "locate", "advancement", "function", "recipe", "reload"
        };
        for (String command : absent) {
            assertFalse(definitions.getCommandNames().contains(command), command);
            assertNull(definitions.getCompatCommand(command), command);
        }

        // 1.6.4-only class names resolve to their command literal and aliases.
        assertNotNull(definitions.getCompatCommandForClass("net.minecraft.command.CommandServerTp"));
        assertNotNull(definitions.getCompatCommandForClass("net.minecraft.command.CommandServerMessage"));
        assertNotNull(definitions.getCompatCommandForClass("net.minecraft.scoreboard.ServerCommandScoreboard"));
        assertNotNull(definitions.getCompatCommandForClass("net.minecraft.scoreboard.ServerCommandTestFor"));
        LiteralCommandNode<ISuggestionProvider> tell = definitions.getCompatCommand("tell");
        assertNotNull(tell);
        assertSame(tell, definitions.getCompatCommand("msg"));
        assertSame(tell, definitions.getCompatCommand("w"));

        // /clear and /give have no trailing dataTag in 1.6.4.
        LiteralCommandNode<ISuggestionProvider> clear = definitions.getCompatCommand("clear");
        CommandNode<ISuggestionProvider> clearData = child(clear, "player", "item", "data");
        assertNotNull(clearData);
        assertNull(clearData.getChild("maxCount"));
        LiteralCommandNode<ISuggestionProvider> give = definitions.getCompatCommand("give");
        CommandNode<ISuggestionProvider> giveData = child(give, "player", "item", "amount", "data");
        assertNotNull(giveData);
        assertNull(giveData.getChild("dataTag"));

        // /playsound in 1.6.4 has no sound source category.
        LiteralCommandNode<ISuggestionProvider> playsound = definitions.getCompatCommand("playsound");
        assertNotNull(playsound);
        assertNull(playsound.getChild("sound").getChild("source"));
        assertNotNull(playsound.getChild("sound").getChild("player"));

        // /time still only has set/add in 1.6.4.
        LiteralCommandNode<ISuggestionProvider> time = definitions.getCompatCommand("time");
        assertNotNull(time);
        assertNull(time.getChild("query"));

        // /tp has no rotation arguments in 1.6.4.
        LiteralCommandNode<ISuggestionProvider> tp = definitions.getCompatCommand("tp");
        assertNotNull(tp);
        CommandNode<ISuggestionProvider> tpCoordinates = child(tp, "target", "x", "y", "z");
        assertNotNull(tpCoordinates);
        assertNull(tpCoordinates.getChild("yRot"));

        VersionedDefinitions withMods = VersionedDefinitions.load("1.6.4", modId -> true);
        assertFalse(withMods.getCommandNames().contains("baubles"));
        assertFalse(withMods.getCommandNames().contains("thaumcraft"));
        assertNull(withMods.getCompatCommandForClass("baubles.common.event.CommandBaubles"));
        assertNull(withMods.getCompatCommandForClass("thaumcraft.common.lib.CommandThaumcraft"));
    }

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
