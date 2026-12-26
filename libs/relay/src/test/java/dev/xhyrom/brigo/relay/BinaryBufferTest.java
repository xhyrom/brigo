package dev.xhyrom.brigo.relay;

import dev.xhyrom.brigo.glyph.io.BinaryBuffer;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Focused roundtrip and error-case coverage for {@link BinaryBuffer}, the
 * buffer abstraction the relay codec depends on.
 */
class BinaryBufferTest {
    @Test
    void roundTripsVarInts() {
        int[] values = {0, 1, 127, 128, 300, 16383, 16384, Integer.MAX_VALUE, -1, Integer.MIN_VALUE};

        BinaryBuffer buffer = new BinaryBuffer();
        for (int value : values) {
            buffer.writeVarInt(value);
        }

        BinaryBuffer read = new BinaryBuffer(buffer.toByteArray());
        for (int value : values) {
            assertEquals(value, read.readVarInt());
        }
        assertEquals(0, read.readableBytes());
    }

    @Test
    void roundTripsPrimitivesBitExact() {
        BinaryBuffer buffer = new BinaryBuffer();
        buffer.writeInt(0x01020304);
        buffer.writeInt(-123456789);
        buffer.writeLong(Long.MAX_VALUE);
        buffer.writeLong(-9876543210L);
        buffer.writeFloat(1.5f);
        buffer.writeFloat(-0.25f);
        buffer.writeDouble(3.141592653589793d);
        buffer.writeDouble(-2.0d);

        BinaryBuffer read = new BinaryBuffer(buffer.toByteArray());
        assertEquals(0x01020304, read.readInt());
        assertEquals(-123456789, read.readInt());
        assertEquals(Long.MAX_VALUE, read.readLong());
        assertEquals(-9876543210L, read.readLong());
        assertEquals(Float.floatToIntBits(1.5f), Float.floatToIntBits(read.readFloat()));
        assertEquals(Float.floatToIntBits(-0.25f), Float.floatToIntBits(read.readFloat()));
        assertEquals(Double.doubleToLongBits(3.141592653589793d), Double.doubleToLongBits(read.readDouble()));
        assertEquals(Double.doubleToLongBits(-2.0d), Double.doubleToLongBits(read.readDouble()));
    }

    @Test
    void roundTripsStringsIncludingUtf8() {
        String[] values = {"", "ping", "brigo:commands", "héllo", "世界✨", "\uD83D\uDC7B"};

        BinaryBuffer buffer = new BinaryBuffer();
        for (String value : values) {
            buffer.writeString(value);
        }

        BinaryBuffer read = new BinaryBuffer(buffer.toByteArray());
        for (String value : values) {
            assertEquals(value, read.readString(32767));
        }
    }

    @Test
    void roundTripsVarIntArraysAndRawBytes() {
        BinaryBuffer buffer = new BinaryBuffer();
        buffer.writeVarIntArray(new int[]{0, 1, 127, 128, 65535});
        buffer.writeVarIntArray(new int[0]);
        byte[] raw = {0x42, 0x52, 0x47, 0x4F, 0x01};
        buffer.writeBytes(raw);

        BinaryBuffer read = new BinaryBuffer(buffer.toByteArray());
        assertArrayEquals(new int[]{0, 1, 127, 128, 65535}, read.readVarIntArray());
        assertEquals(0, read.readVarIntArray().length);
        assertArrayEquals(raw, read.readBytes(raw.length));
    }

    @Test
    void rejectsTruncatedReads() {
        BinaryBuffer buffer = new BinaryBuffer(new byte[]{0x01, 0x02, 0x03});
        assertThrows(IllegalArgumentException.class, buffer::readInt);
        assertThrows(IllegalArgumentException.class, () -> buffer.readBytes(4));

        BinaryBuffer shortArray = new BinaryBuffer(new byte[]{0x02, 0x03});
        assertThrows(IllegalArgumentException.class, shortArray::readVarIntArray);
    }

    @Test
    void rejectsOversizedAndNegativeLengths() {
        // A varint that never terminates within five bytes.
        BinaryBuffer bigVarInt = new BinaryBuffer(new byte[]{(byte) 0x80, (byte) 0x80, (byte) 0x80, (byte) 0x80, (byte) 0x80, 0x01});
        assertThrows(IllegalArgumentException.class, bigVarInt::readVarInt);

        // A string whose declared length exceeds the readable bytes.
        BinaryBuffer longString = new BinaryBuffer();
        longString.writeVarInt(16);
        longString.writeBytes(new byte[8]);
        assertThrows(IllegalArgumentException.class, () -> longString.readString(32767));

        // A varint array whose length is negative on the wire.
        BinaryBuffer negativeArray = new BinaryBuffer();
        negativeArray.writeVarInt(-1);
        assertThrows(IllegalArgumentException.class, negativeArray::readVarIntArray);
    }

    @Test
    void rejectsNullWritesAndNegativeArguments() {
        BinaryBuffer buffer = new BinaryBuffer();
        assertThrows(NullPointerException.class, () -> buffer.writeString(null));
        assertThrows(NullPointerException.class, () -> buffer.writeBytes(null));
        assertThrows(NullPointerException.class, () -> buffer.writeVarIntArray(null));
        assertThrows(IllegalArgumentException.class, () -> buffer.readString(-1));
        assertThrows(IllegalArgumentException.class, () -> buffer.readBytes(-1));
    }

    @Test
    void writeVarIntEncodesSingleByteForSmallValues() {
        BinaryBuffer buffer = new BinaryBuffer();
        buffer.writeVarInt(1);
        assertArrayEquals(new byte[]{0x01}, buffer.toByteArray());

        BinaryBuffer large = new BinaryBuffer();
        large.writeVarInt(127);
        assertArrayEquals(new byte[]{0x7F}, large.toByteArray());

        BinaryBuffer overflow = new BinaryBuffer();
        overflow.writeVarInt(128);
        assertArrayEquals(new byte[]{(byte) 0x80, 0x01}, overflow.toByteArray());
    }

    @Test
    void stringBytesAreUtf8() {
        BinaryBuffer buffer = new BinaryBuffer();
        buffer.writeString("é"); // two UTF-8 bytes plus a one-byte varint length

        byte[] encoded = buffer.toByteArray();
        assertEquals(3, encoded.length);
        assertEquals(2, encoded[0]);
        assertArrayEquals("é".getBytes(StandardCharsets.UTF_8), new byte[]{encoded[1], encoded[2]});
    }
}
