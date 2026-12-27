package dev.xhyrom.brigo.command.serialization;

import com.mojang.brigadier.arguments.ArgumentType;
import dev.xhyrom.brigo.glyph.io.BinaryBuffer;

public interface ArgumentSerializer<T extends ArgumentType<?>> {
    void serializeToNetwork(T pArgument, BinaryBuffer pBuffer);

    T deserializeFromNetwork(BinaryBuffer pBuffer);
}
