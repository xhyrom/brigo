package dev.xhyrom.brigo.command.serialization.serializers;

import com.mojang.brigadier.arguments.ArgumentType;
import dev.xhyrom.brigo.command.serialization.ArgumentSerializer;
import dev.xhyrom.brigo.glyph.io.BinaryBuffer;

import java.util.function.Supplier;

public class EmptyArgumentSerializer<T extends ArgumentType<?>> implements ArgumentSerializer<T> {
    private final Supplier<T> constructor;

    public EmptyArgumentSerializer(Supplier<T> pConstructor) {
        this.constructor = pConstructor;
    }

    @Override
    public void serializeToNetwork(T pArgument, BinaryBuffer pBuffer) {
    }

    @Override
    public T deserializeFromNetwork(BinaryBuffer pBuffer) {
        return this.constructor.get();
    }
}
