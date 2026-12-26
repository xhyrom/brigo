package dev.xhyrom.brigo.command.serialization.serializers;

import com.mojang.brigadier.arguments.FloatArgumentType;
import dev.xhyrom.brigo.command.serialization.ArgumentSerializer;
import dev.xhyrom.brigo.glyph.io.BinaryBuffer;

public class FloatArgumentSerializer implements ArgumentSerializer<FloatArgumentType> {
    @Override
    public void serializeToNetwork(FloatArgumentType pArgument, BinaryBuffer pBuffer) {
        boolean flag = pArgument.getMinimum() != -Float.MAX_VALUE;
        boolean flag1 = pArgument.getMaximum() != Float.MAX_VALUE;
        pBuffer.writeByte(BrigadierArgumentSerializers.createNumberFlags(flag, flag1));

        if (flag) {
            pBuffer.writeFloat(pArgument.getMinimum());
        }

        if (flag1) {
            pBuffer.writeFloat(pArgument.getMaximum());
        }
    }

    @Override
    public FloatArgumentType deserializeFromNetwork(BinaryBuffer pBuffer) {
        byte b0 = (byte) pBuffer.readByte();
        float f = BrigadierArgumentSerializers.numberHasMin(b0) ? pBuffer.readFloat() : -Float.MAX_VALUE;
        float f1 = BrigadierArgumentSerializers.numberHasMax(b0) ? pBuffer.readFloat() : Float.MAX_VALUE;
        return FloatArgumentType.floatArg(f, f1);
    }
}
