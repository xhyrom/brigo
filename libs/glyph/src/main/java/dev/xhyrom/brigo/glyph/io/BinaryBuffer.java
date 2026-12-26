package dev.xhyrom.brigo.glyph.io;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;

/**
 * Small Minecraft-compatible byte buffer abstraction used by command argument
 * serializers and the command tree codec.
 */
public final class BinaryBuffer {
    private static final int DEFAULT_CAPACITY = 64;
    private static final int MAX_VARINT_BYTES = 5;

    private byte[] bytes;
    private int readIndex;
    private int writeIndex;

    public BinaryBuffer() {
        this(new byte[DEFAULT_CAPACITY], 0, 0);
    }

    public BinaryBuffer(byte[] data) {
        this(data == null ? new byte[0] : data.clone(), 0, data == null ? 0 : data.length);
    }

    private BinaryBuffer(byte[] bytes, int readIndex, int writeIndex) {
        this.bytes = bytes;
        this.readIndex = readIndex;
        this.writeIndex = writeIndex;
    }

    private void ensureWritable(int additional) {
        if (additional < 0) throw new IllegalArgumentException("Negative write length: " + additional);
        int required = writeIndex + additional;
        if (required <= bytes.length) return;

        int newCapacity = Math.max(bytes.length == 0 ? DEFAULT_CAPACITY : bytes.length * 2, required);
        bytes = Arrays.copyOf(bytes, newCapacity);
    }

    private void ensureReadable(int length) {
        if (length < 0) throw new IllegalArgumentException("Negative read length: " + length);
        if (length > readableBytes()) {
            throw new IllegalArgumentException(
                    "Not enough readable bytes: requested " + length + ", available " + readableBytes()
            );
        }
    }

    public int readableBytes() {
        return writeIndex - readIndex;
    }

    public int readVarInt() {
        int result = 0;
        int shift = 0;

        while (shift < MAX_VARINT_BYTES * 7) {
            int b = readUnsignedByte();
            result |= (b & 0x7F) << shift;
            if ((b & 0x80) == 0) return result;
            shift += 7;
        }

        throw new IllegalArgumentException("VarInt is too big");
    }

    public void writeVarInt(int value) {
        int remaining = value;
        do {
            int part = remaining & 0x7F;
            remaining >>>= 7;
            if (remaining != 0) part |= 0x80;
            writeByte(part);
        } while (remaining != 0);
    }

    public int readByte() {
        ensureReadable(1);
        return bytes[readIndex++];
    }

    public void writeByte(int value) {
        ensureWritable(1);
        bytes[writeIndex++] = (byte) value;
    }

    public int readUnsignedByte() {
        return readByte() & 0xFF;
    }

    public String readString(int max) {
        if (max < 0) throw new IllegalArgumentException("Negative max length: " + max);
        int length = readVarInt();
        if (length < 0 || length > max * 4) {
            throw new IllegalArgumentException("String length " + length + " exceeds maximum " + max);
        }
        ensureReadable(length);

        String value = new String(bytes, readIndex, length, StandardCharsets.UTF_8);
        readIndex += length;
        if (value.length() > max) {
            throw new IllegalArgumentException("String length " + value.length() + " exceeds maximum " + max);
        }
        return value;
    }

    public void writeString(String value) {
        if (value == null) throw new NullPointerException("value");
        byte[] encoded = value.getBytes(StandardCharsets.UTF_8);
        writeVarInt(encoded.length);
        writeBytes(encoded);
    }

    public int[] readVarIntArray() {
        int length = readVarInt();
        if (length < 0 || length > readableBytes()) {
            throw new IllegalArgumentException("Invalid varint array length: " + length);
        }
        int[] values = new int[length];
        for (int i = 0; i < length; i++) {
            values[i] = readVarInt();
        }
        return values;
    }

    public void writeVarIntArray(int[] values) {
        if (values == null) throw new NullPointerException("values");
        writeVarInt(values.length);
        for (int value : values) {
            writeVarInt(value);
        }
    }

    public int readInt() {
        ensureReadable(4);
        int result = ((bytes[readIndex] & 0xFF) << 24)
                | ((bytes[readIndex + 1] & 0xFF) << 16)
                | ((bytes[readIndex + 2] & 0xFF) << 8)
                | (bytes[readIndex + 3] & 0xFF);
        readIndex += 4;
        return result;
    }

    public void writeInt(int value) {
        ensureWritable(4);
        bytes[writeIndex++] = (byte) (value >>> 24);
        bytes[writeIndex++] = (byte) (value >>> 16);
        bytes[writeIndex++] = (byte) (value >>> 8);
        bytes[writeIndex++] = (byte) value;
    }

    public long readLong() {
        long high = readInt() & 0xFFFFFFFFL;
        long low = readInt() & 0xFFFFFFFFL;
        return (high << 32) | low;
    }

    public void writeLong(long value) {
        writeInt((int) (value >>> 32));
        writeInt((int) value);
    }

    public float readFloat() {
        return Float.intBitsToFloat(readInt());
    }

    public void writeFloat(float value) {
        writeInt(Float.floatToIntBits(value));
    }

    public double readDouble() {
        return Double.longBitsToDouble(readLong());
    }

    public void writeDouble(double value) {
        writeLong(Double.doubleToLongBits(value));
    }

    public byte[] readBytes(int len) {
        ensureReadable(len);
        byte[] result = Arrays.copyOfRange(bytes, readIndex, readIndex + len);
        readIndex += len;
        return result;
    }

    public void writeBytes(byte[] value) {
        if (value == null) throw new NullPointerException("value");
        ensureWritable(value.length);
        System.arraycopy(value, 0, bytes, writeIndex, value.length);
        writeIndex += value.length;
    }

    public byte[] toByteArray() {
        return Arrays.copyOfRange(bytes, 0, writeIndex);
    }
}
