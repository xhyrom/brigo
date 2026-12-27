package dev.xhyrom.brigo.relay;

import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.LongArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.StringReader;
import dev.xhyrom.brigo.command.argument.BlockArgumentType;
import dev.xhyrom.brigo.command.argument.CoordinateArgumentType;
import dev.xhyrom.brigo.command.argument.EntityArgumentType;
import dev.xhyrom.brigo.command.argument.GameRuleArgumentType;
import dev.xhyrom.brigo.command.argument.ItemArgumentType;
import dev.xhyrom.brigo.command.argument.PlayerArgumentType;
import dev.xhyrom.brigo.command.argument.SoundArgumentType;
import dev.xhyrom.brigo.command.serialization.ArgumentTypes;
import dev.xhyrom.brigo.glyph.io.BinaryBuffer;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.Collection;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Roundtrip and error-case coverage for the argument type serializers the
 * command tree codec builds on.
 */
class ArgumentSerializerTest {
    @BeforeAll
    static void initTypes() {
        ArgumentTypes.init();
    }

    @Test
    void roundTripsBrigadierNumberArguments() {
        IntegerArgumentType integer = (IntegerArgumentType) roundtrip(IntegerArgumentType.integer(1, 64));
        assertEquals(1, integer.getMinimum());
        assertEquals(64, integer.getMaximum());

        IntegerArgumentType unboundedInteger = (IntegerArgumentType) roundtrip(IntegerArgumentType.integer());
        assertEquals(Integer.MIN_VALUE, unboundedInteger.getMinimum());
        assertEquals(Integer.MAX_VALUE, unboundedInteger.getMaximum());

        LongArgumentType longArg = (LongArgumentType) roundtrip(LongArgumentType.longArg(-10L, 10L));
        assertEquals(-10L, longArg.getMinimum());
        assertEquals(10L, longArg.getMaximum());

        FloatArgumentType floatArg = (FloatArgumentType) roundtrip(FloatArgumentType.floatArg(0.5f, 2.5f));
        assertEquals(0.5f, floatArg.getMinimum());
        assertEquals(2.5f, floatArg.getMaximum());

        DoubleArgumentType doubleArg = (DoubleArgumentType) roundtrip(DoubleArgumentType.doubleArg(-1.5d, 1.5d));
        assertEquals(-1.5d, doubleArg.getMinimum());
        assertEquals(1.5d, doubleArg.getMaximum());
    }

    @Test
    void roundTripsBoolAndStringArguments() {
        assertInstanceOf(BoolArgumentType.class, roundtrip(BoolArgumentType.bool()));

        StringArgumentType greedy = (StringArgumentType) roundtrip(StringArgumentType.greedyString());
        assertEquals(StringArgumentType.StringType.GREEDY_PHRASE, greedy.getType());

        StringArgumentType word = (StringArgumentType) roundtrip(StringArgumentType.word());
        assertEquals(StringArgumentType.StringType.SINGLE_WORD, word.getType());

        StringArgumentType quoted = (StringArgumentType) roundtrip(StringArgumentType.string());
        assertEquals(StringArgumentType.StringType.QUOTABLE_PHRASE, quoted.getType());
    }

    @Test
    void roundTripsBrigoArgumentsAsSingletons() {
        assertSame(CoordinateArgumentType.coordinate(), roundtrip(CoordinateArgumentType.coordinate()));
        assertSame(BlockArgumentType.block(), roundtrip(BlockArgumentType.block()));
        assertSame(PlayerArgumentType.player(), roundtrip(PlayerArgumentType.player()));
        assertSame(EntityArgumentType.entity(), roundtrip(EntityArgumentType.entity()));
        assertSame(ItemArgumentType.item(), roundtrip(ItemArgumentType.item()));
        assertSame(GameRuleArgumentType.gameRule(), roundtrip(GameRuleArgumentType.gameRule()));
        assertSame(SoundArgumentType.sound(), roundtrip(SoundArgumentType.sound()));
    }

    @Test
    void registeredTypeNamesAreStable() {
        assertEquals("brigadier:integer", ArgumentTypes.getName(IntegerArgumentType.integer()));
        assertEquals("brigo:coordinate", ArgumentTypes.getName(CoordinateArgumentType.coordinate()));
        assertTrue(ArgumentTypes.isRegistered(StringArgumentType.greedyString()));
        assertFalse(ArgumentTypes.isRegistered(new UnknownArgumentType()));
    }

    @Test
    void unknownTypeNamesDeserializeToNull() {
        BinaryBuffer buffer = new BinaryBuffer();
        buffer.writeString("brigo:not_a_registered_type");

        assertNull(ArgumentTypes.deserialize(buffer));
    }

    @Test
    void unregisteredTypesSerializeAsEmptyNameOnly() {
        BinaryBuffer buffer = new BinaryBuffer();
        ArgumentTypes.serialize(buffer, new UnknownArgumentType());

        // Only the empty type name is written, keeping the payload in sync.
        assertEquals(1, buffer.readableBytes());
        assertNull(ArgumentTypes.deserialize(new BinaryBuffer(buffer.toByteArray())));
    }

    @Test
    void rejectsInvalidStringTypeOrdinal() {
        BinaryBuffer buffer = new BinaryBuffer();
        buffer.writeString("brigadier:string");
        buffer.writeVarInt(99);

        assertThrows(IllegalArgumentException.class, () -> ArgumentTypes.deserialize(buffer));
    }

    @Test
    void rejectsTruncatedSerializerPayloads() {
        BinaryBuffer integer = new BinaryBuffer();
        integer.writeString("brigadier:integer");
        integer.writeByte(3); // min and max flags set, but no payload follows

        assertThrows(IllegalArgumentException.class, () -> ArgumentTypes.deserialize(integer));

        BinaryBuffer string = new BinaryBuffer();
        string.writeString("brigadier:string"); // the string type ordinal itself is missing

        assertThrows(IllegalArgumentException.class, () -> ArgumentTypes.deserialize(string));
    }

    private static ArgumentType<?> roundtrip(ArgumentType<?> type) {
        BinaryBuffer buffer = new BinaryBuffer();
        ArgumentTypes.serialize(buffer, type);
        ArgumentType<?> decoded = ArgumentTypes.deserialize(new BinaryBuffer(buffer.toByteArray()));
        assertNotNull(decoded, "Expected " + type + " to roundtrip");
        return decoded;
    }

    private static void assertInstanceOf(Class<?> expected, Object actual) {
        assertTrue(expected.isInstance(actual), "Expected " + expected.getSimpleName() + " but got " + actual);
    }

    private static final class UnknownArgumentType implements ArgumentType<String> {
        @Override
        public String parse(StringReader reader) {
            return reader.getRemaining();
        }

        @Override
        public Collection<String> getExamples() {
            return Collections.emptyList();
        }
    }
}
