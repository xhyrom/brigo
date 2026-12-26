package dev.xhyrom.brigo.relay;

import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.mojang.brigadier.tree.ArgumentCommandNode;
import com.mojang.brigadier.tree.CommandNode;
import com.mojang.brigadier.tree.LiteralCommandNode;
import com.mojang.brigadier.tree.RootCommandNode;
import dev.xhyrom.brigo.command.serialization.ArgumentTypes;
import dev.xhyrom.brigo.glyph.ISuggestionProvider;
import dev.xhyrom.brigo.glyph.io.BinaryBuffer;
import dev.xhyrom.brigo.util.SuggestionProviders;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CommandTreeCodecTest {
    private static final String TEST_PROVIDER_ID = "brigo:test:codec_players";
    private static SuggestionProvider<ISuggestionProvider> testProvider;

    @BeforeAll
    static void initTypes() {
        ArgumentTypes.init();

        SuggestionProvider<ISuggestionProvider> raw = (context, builder) -> builder.buildFuture();
        try {
            testProvider = SuggestionProviders.register(TEST_PROVIDER_ID, raw);
        } catch (IllegalArgumentException alreadyRegistered) {
            testProvider = SuggestionProviders.get(TEST_PROVIDER_ID);
        }
    }

    @Test
    void writesVersionedHeader() {
        byte[] encoded = CommandTreeCodec.encode(literalTree());

        assertTrue(encoded.length >= 5);
        assertEquals(0x42, encoded[0] & 0xFF); // 'B'
        assertEquals(0x52, encoded[1] & 0xFF); // 'R'
        assertEquals(0x47, encoded[2] & 0xFF); // 'G'
        assertEquals(0x4F, encoded[3] & 0xFF); // 'O'
        assertEquals(CommandTreeCodec.PROTOCOL_VERSION, encoded[4] & 0xFF);
    }

    @Test
    void roundTripsLiteralTree() throws ProtocolException {
        RootCommandNode<ISuggestionProvider> decoded = CommandTreeCodec.decode(CommandTreeCodec.encode(literalTree()));

        assertInstanceOf(RootCommandNode.class, decoded);
        assertEquals(1, decoded.getChildren().size());

        CommandNode<ISuggestionProvider> child = decoded.getChildren().iterator().next();
        assertInstanceOf(LiteralCommandNode.class, child);
        assertEquals("ping", child.getName());
        assertNotNull(child.getCommand());
        assertNull(child.getRedirect());
    }

    @Test
    void roundTripsArgumentTreeWithCustomSuggestions() throws ProtocolException {
        RootCommandNode<ISuggestionProvider> root = new RootCommandNode<>();
        RequiredArgumentBuilder<ISuggestionProvider, Integer> target =
                RequiredArgumentBuilder.argument("target", IntegerArgumentType.integer(1, 64));
        target.suggests(testProvider);
        root.addChild(LiteralArgumentBuilder.<ISuggestionProvider>literal("give").then(target.build()).build());

        RootCommandNode<ISuggestionProvider> decoded = CommandTreeCodec.decode(CommandTreeCodec.encode(root));

        CommandNode<ISuggestionProvider> give = findChild(decoded, "give");
        CommandNode<ISuggestionProvider> targetNode = findChild(give, "target");
        ArgumentCommandNode<ISuggestionProvider, ?> argument =
                assertInstanceOf(ArgumentCommandNode.class, targetNode);
        IntegerArgumentType type = assertInstanceOf(IntegerArgumentType.class, argument.getType());
        assertEquals(1, type.getMinimum());
        assertEquals(64, type.getMaximum());
        assertNotNull(argument.getCustomSuggestions());
        assertEquals(TEST_PROVIDER_ID, SuggestionProviders.getId(argument.getCustomSuggestions()));
    }

    @Test
    void resolvesRedirectDeclaredBeforeItsTarget() throws ProtocolException {
        RootCommandNode<ISuggestionProvider> root = new RootCommandNode<>();
        LiteralCommandNode<ISuggestionProvider> warp =
                LiteralArgumentBuilder.<ISuggestionProvider>literal("warp").build();
        // "w" is added (and therefore enumerated) before its redirect target.
        root.addChild(LiteralArgumentBuilder.<ISuggestionProvider>literal("w").redirect(warp).build());
        root.addChild(warp);

        RootCommandNode<ISuggestionProvider> decoded = CommandTreeCodec.decode(CommandTreeCodec.encode(root));

        CommandNode<ISuggestionProvider> decodedWarp = findChild(decoded, "warp");
        CommandNode<ISuggestionProvider> decodedW = findChild(decoded, "w");
        assertSame(decodedWarp, decodedW.getRedirect());
    }

    @Test
    void downgradesUnknownArgumentTypeToGreedyStringWithServerSuggestions() throws ProtocolException {
        RootCommandNode<ISuggestionProvider> root = new RootCommandNode<>();
        root.addChild(RequiredArgumentBuilder.<ISuggestionProvider, String>argument("mystery", new UnknownArgumentType()).build());

        RootCommandNode<ISuggestionProvider> decoded = CommandTreeCodec.decode(CommandTreeCodec.encode(root));

        ArgumentCommandNode<ISuggestionProvider, ?> argument =
                assertInstanceOf(ArgumentCommandNode.class, findChild(decoded, "mystery"));
        StringArgumentType type = assertInstanceOf(StringArgumentType.class, argument.getType());
        assertEquals(StringArgumentType.StringType.GREEDY_PHRASE, type.getType());
        assertSame(SuggestionProviders.ASK_SERVER, argument.getCustomSuggestions());
    }

    @Test
    void rejectsOldUnheaderedPayload() {
        byte[] encoded = CommandTreeCodec.encode(literalTree());
        // Stripping the 5-byte header yields exactly what an old (pre-versioning)
        // peer would have sent: a bare node payload with no magic and no version.
        byte[] legacy = Arrays.copyOfRange(encoded, 5, encoded.length);

        ProtocolException thrown = assertThrows(ProtocolException.class, () -> CommandTreeCodec.decode(legacy));
        assertTrue(thrown.getMessage().contains("magic"));
    }

    @Test
    void rejectsBadMagicAndUnsupportedVersion() {
        byte[] wrongMagic = CommandTreeCodec.encode(literalTree());
        wrongMagic[0] ^= 0x01;
        assertTrue(assertThrows(ProtocolException.class, () -> CommandTreeCodec.decode(wrongMagic))
                .getMessage().contains("magic"));

        byte[] wrongVersion = CommandTreeCodec.encode(literalTree());
        wrongVersion[4] = (byte) (CommandTreeCodec.PROTOCOL_VERSION + 1);
        assertTrue(assertThrows(ProtocolException.class, () -> CommandTreeCodec.decode(wrongVersion))
                .getMessage().contains("version"));
    }

    @Test
    void rejectsMissingAndTruncatedPayloads() {
        assertThrows(ProtocolException.class, () -> CommandTreeCodec.decode(null));
        assertThrows(ProtocolException.class, () -> CommandTreeCodec.decode(new byte[0]));
        assertThrows(ProtocolException.class, () -> CommandTreeCodec.decode(new byte[]{0x42, 0x52}));

        byte[] encoded = CommandTreeCodec.encode(argumentTree());
        for (int cut = 0; cut < encoded.length; cut++) {
            byte[] truncated = Arrays.copyOf(encoded, cut);
            assertThrows(ProtocolException.class, () -> CommandTreeCodec.decode(truncated),
                    "Truncation at byte " + cut + " must be rejected");
        }
    }

    @Test
    void rejectsInvalidEntryCounts() {
        assertThrows(ProtocolException.class, () -> CommandTreeCodec.decode(payloadWithEntryCount(1000)));
        ProtocolException negative = assertThrows(ProtocolException.class,
                () -> CommandTreeCodec.decode(payloadWithEntryCount(-1)));
        assertTrue(negative.getMessage().contains("entry count"));
    }

    @Test
    void rejectsBrokenIndexesAndNodeTypes() {
        // Root index beyond the written entries.
        BinaryBuffer beyond = header();
        beyond.writeVarInt(1);
        beyond.writeByte(0); // root entry
        beyond.writeVarInt(0); // no children
        beyond.writeVarInt(5);
        ProtocolException badRoot = assertThrows(ProtocolException.class, () -> CommandTreeCodec.decode(beyond.toByteArray()));
        assertTrue(badRoot.getMessage().contains("root index"));

        // Root index pointing at a literal node instead of the root node.
        BinaryBuffer wrongRoot = header();
        wrongRoot.writeVarInt(2);
        wrongRoot.writeByte(1); // literal
        wrongRoot.writeVarInt(0); // no children
        wrongRoot.writeString("x");
        wrongRoot.writeByte(0); // root
        wrongRoot.writeVarInt(0); // no children
        wrongRoot.writeVarInt(0);
        assertTrue(assertThrows(ProtocolException.class, () -> CommandTreeCodec.decode(wrongRoot.toByteArray()))
                .getMessage().contains("root"));

        // Unknown node type bits.
        BinaryBuffer unknownType = header();
        unknownType.writeVarInt(1);
        unknownType.writeByte(3); // flags 0/1 bits both set
        unknownType.writeVarInt(0); // no children
        assertTrue(assertThrows(ProtocolException.class, () -> CommandTreeCodec.decode(unknownType.toByteArray()))
                .getMessage().contains("node type"));
    }

    private static BinaryBuffer header() {
        BinaryBuffer buffer = new BinaryBuffer();
        buffer.writeInt(CommandTreeCodec.MAGIC);
        buffer.writeByte(CommandTreeCodec.PROTOCOL_VERSION);
        return buffer;
    }

    private static byte[] payloadWithEntryCount(int entryCount) {
        BinaryBuffer buffer = header();
        buffer.writeVarInt(entryCount);
        return buffer.toByteArray();
    }

    private static RootCommandNode<ISuggestionProvider> literalTree() {
        RootCommandNode<ISuggestionProvider> root = new RootCommandNode<>();
        LiteralArgumentBuilder<ISuggestionProvider> ping = LiteralArgumentBuilder.literal("ping");
        ping.executes(context -> 0);
        root.addChild(ping.build());
        return root;
    }

    private static RootCommandNode<ISuggestionProvider> argumentTree() {
        RootCommandNode<ISuggestionProvider> root = new RootCommandNode<>();
        RequiredArgumentBuilder<ISuggestionProvider, Integer> target =
                RequiredArgumentBuilder.argument("target", IntegerArgumentType.integer(1, 64));
        target.suggests(testProvider);
        root.addChild(LiteralArgumentBuilder.<ISuggestionProvider>literal("give").then(target.build()).build());
        return root;
    }

    private static CommandNode<ISuggestionProvider> findChild(CommandNode<ISuggestionProvider> node, String name) {
        for (CommandNode<ISuggestionProvider> child : node.getChildren()) {
            if (name.equals(child.getName())) return child;
        }
        throw new AssertionError("No child named " + name);
    }

    private static final class UnknownArgumentType implements ArgumentType<String> {
        @Override
        public String parse(StringReader reader) throws CommandSyntaxException {
            return reader.getRemaining();
        }

        @Override
        public Collection<String> getExamples() {
            return Collections.emptyList();
        }
    }
}
