package dev.xhyrom.brigo.command.serialization.serializers;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType.StringType;
import dev.xhyrom.brigo.command.serialization.ArgumentSerializer;
import dev.xhyrom.brigo.glyph.io.BinaryBuffer;

public class StringArgumentSerializer implements ArgumentSerializer<StringArgumentType> {
    @Override
    public void serializeToNetwork(StringArgumentType pArgument, BinaryBuffer pBuffer) {
        pBuffer.writeVarInt(pArgument.getType().ordinal());
    }

    @Override
    public StringArgumentType deserializeFromNetwork(BinaryBuffer pBuffer) {
        int ordinal = pBuffer.readVarInt();
        StringType[] values = StringType.values();
        if (ordinal < 0 || ordinal >= values.length) {
            throw new IllegalArgumentException("Invalid string argument type: " + ordinal);
        }
        StringType stringtype = values[ordinal];

        switch (stringtype) {
            case SINGLE_WORD:
                return StringArgumentType.word();

            case QUOTABLE_PHRASE:
                return StringArgumentType.string();

            case GREEDY_PHRASE:
            default:
                return StringArgumentType.greedyString();
        }
    }
}
