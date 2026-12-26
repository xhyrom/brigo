package dev.xhyrom.brigo.command.serialization.serializers;

import com.mojang.brigadier.arguments.LongArgumentType;
import dev.xhyrom.brigo.command.serialization.ArgumentSerializer;
import dev.xhyrom.brigo.glyph.io.BinaryBuffer;

public class LongArgumentSerializer implements ArgumentSerializer<LongArgumentType> {
    @Override
    public void serializeToNetwork(LongArgumentType pArgument, BinaryBuffer pBuffer) {
        boolean flag = pArgument.getMinimum() != Long.MIN_VALUE;
        boolean flag1 = pArgument.getMaximum() != Long.MAX_VALUE;
        pBuffer.writeByte(BrigadierArgumentSerializers.createNumberFlags(flag, flag1));

        if (flag) {
            pBuffer.writeLong(pArgument.getMinimum());
        }

        if (flag1) {
            pBuffer.writeLong(pArgument.getMaximum());
        }
    }

    @Override
    public LongArgumentType deserializeFromNetwork(BinaryBuffer pBuffer) {
        byte b0 = (byte) pBuffer.readByte();
        long i = BrigadierArgumentSerializers.numberHasMin(b0) ? pBuffer.readLong() : Long.MIN_VALUE;
        long j = BrigadierArgumentSerializers.numberHasMax(b0) ? pBuffer.readLong() : Long.MAX_VALUE;
        return LongArgumentType.longArg(i, j);
    }
}
