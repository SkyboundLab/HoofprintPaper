package garden.hestia.hoofprintpaper.wire;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

/**
 * The Minecraft protocol primitives Mojang's {@code FriendlyByteBuf} /
 * {@code StreamCodec} layer used to provide, reimplemented in plain Java
 * so the build needs no NMS: VarInts, VarLongs, length-prefixed UTF-8
 * strings, UUIDs (two big-endian longs), and the fixed-width primitives.
 *
 * <p>Byte shapes were verified against golden captures of the old
 * NMS-encoded packets (see {@code src/test/resources/golden/}):
 * identifiers and {@code writeUtf} strings are a VarInt byte-length
 * followed by UTF-8 bytes; a UUID is 16 raw bytes; doubles and floats
 * are big-endian IEEE 754; maps and lists are a VarInt count followed by
 * their entries.
 */
public final class Wire {
    private Wire() {
    }

    /** Reads primitives sequentially from a byte array. */
    public static final class Reader {
        private final byte[] data;
        private int pos;

        public Reader(byte[] data) {
            this(data, 0);
        }

        public Reader(byte[] data, int offset) {
            this.data = data;
            this.pos = offset;
        }

        public int position() {
            return pos;
        }

        public int remaining() {
            return data.length - pos;
        }

        public byte readByte() {
            require(1);
            return data[pos++];
        }

        public int readUnsignedByte() {
            return readByte() & 0xFF;
        }

        public boolean readBoolean() {
            return readByte() != 0;
        }

        public int readInt() {
            require(4);
            int value = ((data[pos] & 0xFF) << 24) | ((data[pos + 1] & 0xFF) << 16)
                | ((data[pos + 2] & 0xFF) << 8) | (data[pos + 3] & 0xFF);
            pos += 4;
            return value;
        }

        public long readLong() {
            require(8);
            long value = 0;
            for (int i = 0; i < 8; i++) value = (value << 8) | (data[pos++] & 0xFFL);
            return value;
        }

        public float readFloat() {
            return Float.intBitsToFloat(readInt());
        }

        public double readDouble() {
            return Double.longBitsToDouble(readLong());
        }

        public int readVarInt() {
            int value = 0;
            int shift = 0;
            for (int i = 0; i < 5; i++) {
                byte b = readByte();
                value |= (b & 0x7F) << shift;
                if ((b & 0x80) == 0) return value;
                shift += 7;
            }
            throw new IllegalArgumentException("VarInt is too long");
        }

        public long readVarLong() {
            long value = 0;
            int shift = 0;
            for (int i = 0; i < 10; i++) {
                byte b = readByte();
                value |= (long) (b & 0x7F) << shift;
                if ((b & 0x80) == 0) return value;
                shift += 7;
            }
            throw new IllegalArgumentException("VarLong is too long");
        }

        /** VarInt byte-length + UTF-8, as {@code FriendlyByteBuf.writeUtf}. */
        public String readString() {
            int length = readVarInt();
            if (length < 0 || length > 32767 * 4) {
                throw new IllegalArgumentException("String byte length out of range: " + length);
            }
            require(length);
            String value = new String(data, pos, length, StandardCharsets.UTF_8);
            pos += length;
            return value;
        }

        public Id readId() {
            return Id.parse(readString());
        }

        public UUID readUuid() {
            return new UUID(readLong(), readLong());
        }

        public byte[] readBytes(int length) {
            require(length);
            byte[] value = new byte[length];
            System.arraycopy(data, pos, value, 0, length);
            pos += length;
            return value;
        }

        private void require(int bytes) {
            if (remaining() < bytes) {
                throw new IllegalArgumentException(
                    "Truncated packet: need " + bytes + " byte(s), have " + remaining());
            }
        }
    }

    /** Writes primitives into a growable byte array. */
    public static final class Writer {
        private final ByteArrayOutputStream out = new ByteArrayOutputStream();

        public Writer writeByte(int value) {
            out.write(value);
            return this;
        }

        public Writer writeBoolean(boolean value) {
            out.write(value ? 1 : 0);
            return this;
        }

        public Writer writeInt(int value) {
            out.write((value >>> 24) & 0xFF);
            out.write((value >>> 16) & 0xFF);
            out.write((value >>> 8) & 0xFF);
            out.write(value & 0xFF);
            return this;
        }

        public Writer writeLong(long value) {
            for (int i = 7; i >= 0; i--) out.write((int) ((value >>> (i * 8)) & 0xFF));
            return this;
        }

        public Writer writeFloat(float value) {
            return writeInt(Float.floatToIntBits(value));
        }

        public Writer writeDouble(double value) {
            return writeLong(Double.doubleToLongBits(value));
        }

        public Writer writeVarInt(int value) {
            while (true) {
                if ((value & ~0x7F) == 0) {
                    out.write(value);
                    return this;
                }
                out.write((value & 0x7F) | 0x80);
                value >>>= 7;
            }
        }

        public Writer writeVarLong(long value) {
            while (true) {
                if ((value & ~0x7FL) == 0) {
                    out.write((int) value);
                    return this;
                }
                out.write((int) ((value & 0x7F) | 0x80));
                value >>>= 7;
            }
        }

        /** VarInt byte-length + UTF-8, as {@code FriendlyByteBuf.writeUtf}. */
        public Writer writeString(String value) {
            byte[] bytes = value.getBytes(StandardCharsets.UTF_8);
            writeVarInt(bytes.length);
            out.writeBytes(bytes);
            return this;
        }

        public Writer writeId(Id id) {
            return writeString(id.toString());
        }

        public Writer writeUuid(UUID uuid) {
            writeLong(uuid.getMostSignificantBits());
            writeLong(uuid.getLeastSignificantBits());
            return this;
        }

        public Writer writeBytes(byte[] bytes) {
            out.writeBytes(bytes);
            return this;
        }

        public byte[] bytes() {
            return out.toByteArray();
        }
    }
}
