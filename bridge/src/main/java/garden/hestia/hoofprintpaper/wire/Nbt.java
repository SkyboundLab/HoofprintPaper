package garden.hestia.hoofprintpaper.wire;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInput;
import java.io.DataInputStream;
import java.io.DataOutput;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Minimal NBT (Named Binary Tag) reader/writer — the plain-Java
 * replacement for Mojang's {@code net.minecraft.nbt} package, which the
 * bridge used to need NMS for.
 *
 * <p>Only the tag types Surveyor landmarks use are modelled, but the
 * reader/writer handle every standard type so unknown component payloads
 * round-trip verbatim. Two framings exist on the wire:
 * <ul>
 *   <li>{@link #writeRoot(Tag)} / {@link #readRoot(byte[], int)} — the
 *       framing Mojang's {@code FriendlyByteBuf.writeNbt} uses for
 *       {@code ByteBufCodecs.fromCodecWithRegistries}: a single type byte
 *       followed by the payload, with no name. This is what
 *       {@code landmarks_added} carries.</li>
 *   <li>Inside a compound, entries are the classic NBT form: type byte,
 *       u16 name length, name bytes, payload; the compound ends with a
 *       {@code 0x00} byte.</li>
 * </ul>
 * Strings use {@link DataInput#readUTF()} / {@link DataOutput#writeUTF()}
 * semantics (modified UTF-8), exactly as Mojang's NBT I/O does.
 *
 * <p>Compound entry order is insertion order (a {@link LinkedHashMap}).
 * That order is <em>not</em> part of the protocol — the Fabric client
 * decodes compounds into maps — so it need not match the hash order
 * Mojang's DFU encoder happened to produce.
 */
public final class Nbt {
    public static final int TAG_END = 0;
    public static final int TAG_BYTE = 1;
    public static final int TAG_SHORT = 2;
    public static final int TAG_INT = 3;
    public static final int TAG_LONG = 4;
    public static final int TAG_FLOAT = 5;
    public static final int TAG_DOUBLE = 6;
    public static final int TAG_BYTE_ARRAY = 7;
    public static final int TAG_STRING = 8;
    public static final int TAG_LIST = 9;
    public static final int TAG_COMPOUND = 10;
    public static final int TAG_INT_ARRAY = 11;
    public static final int TAG_LONG_ARRAY = 12;

    private Nbt() {
    }

    public sealed interface Tag permits ByteTag, ShortTag, IntTag, LongTag, FloatTag, DoubleTag,
        ByteArrayTag, StringTag, ListTag, CompoundTag, IntArrayTag, LongArrayTag {
        int type();
    }

    public record ByteTag(byte value) implements Tag {
        @Override public int type() { return TAG_BYTE; }
    }

    public record ShortTag(short value) implements Tag {
        @Override public int type() { return TAG_SHORT; }
    }

    public record IntTag(int value) implements Tag {
        @Override public int type() { return TAG_INT; }
    }

    public record LongTag(long value) implements Tag {
        @Override public int type() { return TAG_LONG; }
    }

    public record FloatTag(float value) implements Tag {
        @Override public int type() { return TAG_FLOAT; }
    }

    public record DoubleTag(double value) implements Tag {
        @Override public int type() { return TAG_DOUBLE; }
    }

    public record ByteArrayTag(byte[] value) implements Tag {
        @Override public int type() { return TAG_BYTE_ARRAY; }
    }

    public record StringTag(String value) implements Tag {
        @Override public int type() { return TAG_STRING; }
    }

    public record ListTag(int elementType, List<Tag> value) implements Tag {
        @Override public int type() { return TAG_LIST; }
    }

    /** Entries in insertion order. */
    public record CompoundTag(Map<String, Tag> value) implements Tag {
        public CompoundTag() {
            this(new LinkedHashMap<>());
        }

        public CompoundTag put(String key, Tag tag) {
            value.put(key, tag);
            return this;
        }

        public Tag get(String key) {
            return value.get(key);
        }

        @Override public int type() { return TAG_COMPOUND; }
    }

    public record IntArrayTag(int[] value) implements Tag {
        @Override public int type() { return TAG_INT_ARRAY; }
    }

    public record LongArrayTag(long[] value) implements Tag {
        @Override public int type() { return TAG_LONG_ARRAY; }
    }

    public record Read<T>(T value, int bytesRead) {
    }

    // ------------------------------------------------------------ writing

    /** Type byte + payload, no name — the {@code writeNbt} framing. */
    public static byte[] writeRoot(Tag tag) {
        try {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            DataOutputStream out = new DataOutputStream(bytes);
            out.writeByte(tag.type());
            writePayload(tag, out);
            out.flush();
            return bytes.toByteArray();
        } catch (IOException e) {
            throw new IllegalStateException("Failed to write NBT", e);
        }
    }

    public static void writePayload(Tag tag, DataOutput out) throws IOException {
        switch (tag) {
            case ByteTag t -> out.writeByte(t.value());
            case ShortTag t -> out.writeShort(t.value());
            case IntTag t -> out.writeInt(t.value());
            case LongTag t -> out.writeLong(t.value());
            case FloatTag t -> out.writeFloat(t.value());
            case DoubleTag t -> out.writeDouble(t.value());
            case ByteArrayTag t -> {
                out.writeInt(t.value().length);
                out.write(t.value());
            }
            case StringTag t -> out.writeUTF(t.value());
            case ListTag t -> {
                out.writeByte(t.elementType());
                out.writeInt(t.value().size());
                for (Tag element : t.value()) writePayload(element, out);
            }
            case CompoundTag t -> {
                for (Map.Entry<String, Tag> entry : t.value().entrySet()) {
                    out.writeByte(entry.getValue().type());
                    out.writeUTF(entry.getKey());
                    writePayload(entry.getValue(), out);
                }
                out.writeByte(TAG_END);
            }
            case IntArrayTag t -> {
                out.writeInt(t.value().length);
                for (int v : t.value()) out.writeInt(v);
            }
            case LongArrayTag t -> {
                out.writeInt(t.value().length);
                for (long v : t.value()) out.writeLong(v);
            }
        }
    }

    // ------------------------------------------------------------ reading

    /** Reads a {@link #writeRoot(Tag)} framing starting at {@code offset}. */
    public static Read<Tag> readRoot(byte[] bytes, int offset) {
        try {
            ByteArrayInputStream raw = new ByteArrayInputStream(bytes, offset, bytes.length - offset);
            DataInputStream in = new DataInputStream(raw);
            int type = in.readUnsignedByte();
            Tag tag = readPayload(type, in);
            return new Read<>(tag, bytes.length - offset - raw.available());
        } catch (IOException e) {
            throw new IllegalArgumentException("Failed to read NBT at offset " + offset, e);
        }
    }

    public static Tag readPayload(int type, DataInput in) throws IOException {
        return switch (type) {
            case TAG_END -> null;
            case TAG_BYTE -> new ByteTag(in.readByte());
            case TAG_SHORT -> new ShortTag(in.readShort());
            case TAG_INT -> new IntTag(in.readInt());
            case TAG_LONG -> new LongTag(in.readLong());
            case TAG_FLOAT -> new FloatTag(in.readFloat());
            case TAG_DOUBLE -> new DoubleTag(in.readDouble());
            case TAG_BYTE_ARRAY -> {
                int len = in.readInt();
                byte[] value = new byte[len];
                in.readFully(value);
                yield new ByteArrayTag(value);
            }
            case TAG_STRING -> new StringTag(in.readUTF());
            case TAG_LIST -> {
                int elementType = in.readUnsignedByte();
                int len = in.readInt();
                List<Tag> value = new ArrayList<>(len);
                for (int i = 0; i < len; i++) value.add(readPayload(elementType, in));
                yield new ListTag(elementType, value);
            }
            case TAG_COMPOUND -> {
                Map<String, Tag> value = new LinkedHashMap<>();
                while (true) {
                    int entryType = in.readUnsignedByte();
                    if (entryType == TAG_END) break;
                    String key = in.readUTF();
                    value.put(key, readPayload(entryType, in));
                }
                yield new CompoundTag(value);
            }
            case TAG_INT_ARRAY -> {
                int len = in.readInt();
                int[] value = new int[len];
                for (int i = 0; i < len; i++) value[i] = in.readInt();
                yield new IntArrayTag(value);
            }
            case TAG_LONG_ARRAY -> {
                int len = in.readInt();
                long[] value = new long[len];
                for (int i = 0; i < len; i++) value[i] = in.readLong();
                yield new LongArrayTag(value);
            }
            default -> throw new IllegalArgumentException("Unknown NBT tag type " + type);
        };
    }
}
