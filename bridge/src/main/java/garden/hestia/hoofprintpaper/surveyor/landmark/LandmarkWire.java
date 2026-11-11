package garden.hestia.hoofprintpaper.surveyor.landmark;

import com.google.common.collect.HashBasedTable;
import com.google.common.collect.Table;
import garden.hestia.hoofprintpaper.surveyor.RegionPos;
import garden.hestia.hoofprintpaper.wire.Id;
import garden.hestia.hoofprintpaper.wire.Nbt;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The landmark-table NBT encoding, hand-written to match Surveyor's
 * DFU-codec output exactly (verified against golden captures of the old
 * NMS encoding — see {@code src/test/resources/golden/}):
 *
 * <pre>
 * table    := compound { owner-uuid-string: { landmark-id: landmark } }
 * landmark := compound { "components": compound { component-id: value } }
 * pos      := int-array [x, y, z]
 * name     := string (a plain literal component encodes as a bare string)
 * lore     := list of strings
 * color    := int (0xRRGGBB)
 * time     := long
 * seed     := int
 * box      := int-array [minX, minY, minZ, maxX, maxY, maxZ]
 * stack    := compound { id: string, count: int }
 * chunks   := compound { "x,z": long-array }
 * </pre>
 *
 * A styled name encodes as a compound ({@code {text, bold, ...}}) rather
 * than a string; the reader accepts both and returns the {@code text}.
 * Unknown component ids are never interpreted — they are kept as raw tags
 * and re-emitted verbatim.
 */
public final class LandmarkWire {
    private LandmarkWire() {
    }

    // ------------------------------------------------------------ tables

    /** Encode a landmark table to its NBT compound form. */
    public static Nbt.CompoundTag encodeTable(Table<UUID, Id, Landmark> table) {
        Nbt.CompoundTag root = new Nbt.CompoundTag();
        for (UUID owner : table.rowKeySet()) {
            Nbt.CompoundTag byId = new Nbt.CompoundTag();
            for (Map.Entry<Id, Landmark> entry : table.row(owner).entrySet()) {
                Nbt.CompoundTag landmark = new Nbt.CompoundTag();
                landmark.put("components", new Nbt.CompoundTag(entry.getValue().components()));
                byId.put(entry.getKey().toString(), landmark);
            }
            root.put(owner.toString(), byId);
        }
        return root;
    }

    /** Decode a landmark-table NBT compound. Malformed entries are skipped. */
    public static Table<UUID, Id, Landmark> decodeTable(Nbt.Tag tag) {
        Table<UUID, Id, Landmark> table = HashBasedTable.create();
        if (!(tag instanceof Nbt.CompoundTag root)) return table;
        for (Map.Entry<String, Nbt.Tag> ownerEntry : root.value().entrySet()) {
            UUID owner;
            try {
                owner = UUID.fromString(ownerEntry.getKey());
            } catch (IllegalArgumentException ignored) {
                continue;
            }
            if (!(ownerEntry.getValue() instanceof Nbt.CompoundTag byId)) continue;
            for (Map.Entry<String, Nbt.Tag> idEntry : byId.value().entrySet()) {
                Id id = Id.tryParse(idEntry.getKey());
                if (id == null) continue;
                if (!(idEntry.getValue() instanceof Nbt.CompoundTag landmarkTag)) continue;
                Nbt.Tag components = landmarkTag.get("components");
                if (!(components instanceof Nbt.CompoundTag componentsTag)) continue;
                table.put(owner, id, new Landmark(owner, id, componentsTag.value()));
            }
        }
        return table;
    }

    // ------------------------------------------------------------ builders

    public static Nbt.Tag posTag(int x, int y, int z) {
        return new Nbt.IntArrayTag(new int[]{x, y, z});
    }

    public static Nbt.Tag nameTag(String name) {
        return new Nbt.StringTag(name);
    }

    public static Nbt.Tag loreTag(List<String> lore) {
        List<Nbt.Tag> lines = new ArrayList<>(lore.size());
        for (String line : lore) lines.add(new Nbt.StringTag(line));
        return new Nbt.ListTag(Nbt.TAG_STRING, lines);
    }

    public static Nbt.Tag colorTag(int color) {
        return new Nbt.IntTag(color);
    }

    public static Nbt.Tag timeTag(long time) {
        return new Nbt.LongTag(time);
    }

    public static Nbt.Tag seedTag(int seed) {
        return new Nbt.IntTag(seed);
    }

    public static Nbt.Tag boxTag(int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
        return new Nbt.IntArrayTag(new int[]{minX, minY, minZ, maxX, maxY, maxZ});
    }

    /** A plain one-item stack, no data components. */
    public static Nbt.Tag stackTag(String itemId) {
        Nbt.CompoundTag stack = new Nbt.CompoundTag();
        stack.put("id", new Nbt.StringTag(itemId));
        stack.put("count", new Nbt.IntTag(1));
        return stack;
    }

    public static Nbt.Tag chunksTag(Map<RegionPos, BitSet> chunks) {
        Nbt.CompoundTag tag = new Nbt.CompoundTag();
        for (Map.Entry<RegionPos, BitSet> entry : chunks.entrySet()) {
            tag.put(entry.getKey().toString(), new Nbt.LongArrayTag(entry.getValue().toLongArray()));
        }
        return tag;
    }

    // ------------------------------------------------------------ readers

    /** BlockPos as [x, y, z]; accepts an int array (the DFU shape). */
    public static int[] readPos(Nbt.Tag tag) {
        if (tag instanceof Nbt.IntArrayTag ints && ints.value().length == 3) {
            return ints.value().clone();
        }
        return null;
    }

    /** Plain text of a component: a string tag, or a compound's "text". */
    public static String readText(Nbt.Tag tag) {
        if (tag instanceof Nbt.StringTag s) return s.value();
        if (tag instanceof Nbt.CompoundTag c && c.get("text") instanceof Nbt.StringTag s) return s.value();
        return null;
    }

    public static List<String> readTextList(Nbt.Tag tag) {
        List<String> out = new ArrayList<>();
        if (tag instanceof Nbt.ListTag list) {
            for (Nbt.Tag element : list.value()) {
                String text = readText(element);
                if (text != null) out.add(text);
            }
        }
        return out;
    }

    public static Integer readInt(Nbt.Tag tag) {
        if (tag instanceof Nbt.IntTag i) return i.value();
        if (tag instanceof Nbt.ByteTag b) return (int) b.value();
        if (tag instanceof Nbt.ShortTag s) return (int) s.value();
        return null;
    }

    public static Long readLong(Nbt.Tag tag) {
        if (tag instanceof Nbt.LongTag l) return l.value();
        if (tag instanceof Nbt.IntTag i) return (long) i.value();
        return null;
    }

    public static int[] readBox(Nbt.Tag tag) {
        if (tag instanceof Nbt.IntArrayTag ints && ints.value().length == 6) {
            return ints.value().clone();
        }
        return null;
    }

    /**
     * Item id of a stack compound. Data components (if any) are ignored:
     * only the id matters to the bridge, which makes this more forgiving
     * than the old DFU decode — a stack with components no longer drops
     * the whole landmark.
     */
    public static String readStackItem(Nbt.Tag tag) {
        if (tag instanceof Nbt.CompoundTag stack && stack.get("id") instanceof Nbt.StringTag id) {
            return id.value();
        }
        return null;
    }

    public static Map<RegionPos, BitSet> readChunks(Nbt.Tag tag) {
        Map<RegionPos, BitSet> out = new LinkedHashMap<>();
        if (tag instanceof Nbt.CompoundTag chunks) {
            for (Map.Entry<String, Nbt.Tag> entry : chunks.value().entrySet()) {
                RegionPos region;
                try {
                    region = RegionPos.of(entry.getKey());
                } catch (IllegalArgumentException ignored) {
                    continue;
                }
                if (entry.getValue() instanceof Nbt.LongArrayTag longs) {
                    out.put(region, BitSet.valueOf(longs.value()));
                }
            }
        }
        return out;
    }
}
