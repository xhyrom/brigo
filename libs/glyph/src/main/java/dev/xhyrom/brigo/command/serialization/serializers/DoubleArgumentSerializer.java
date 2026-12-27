package dev.xhyrom.brigo.command.serialization.serializers;

import com.mojang.brigadier.arguments.DoubleArgumentType;
import dev.xhyrom.brigo.command.serialization.ArgumentSerializer;
import dev.xhyrom.brigo.glyph.io.BinaryBuffer;

public class DoubleArgumentSerializer implements ArgumentSerializer<DoubleArgumentType> {
    @Override
    public void serializeToNetwork(DoubleArgumentType pArgument, BinaryBuffer pBuffer) {
        boolean flag = pArgument.getMinimum() != -Double.MAX_VALUE;
        boolean flag1 = pArgument.getMaximum() != Double.MAX_VALUE;
        pBuffer.writeByte(BrigadierArgumentSerializers.createNumberFlags(flag, flag1));

        if (flag) {
            pBuffer.writeDouble(pArgument.getMinimum());
        }

        if (flag1) {
            pBuffer.writeDouble(pArgument.getMaximum());
        }
    }

    @Override
    public DoubleArgumentType deserializeFromNetwork(BinaryBuffer pBuffer) {
        byte b0 = (byte) pBuffer.readByte();
        double d0 = BrigadierArgumentSerializers.numberHasMin(b0) ? pBuffer.readDouble() : -Double.MAX_VALUE;
        double d1 = BrigadierArgumentSerializers.numberHasMax(b0) ? pBuffer.readDouble() : Double.MAX_VALUE;
        return DoubleArgumentType.doubleArg(d0, d1);
    }
}
