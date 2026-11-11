package garden.hestia.hoofprintpaper.surveyor.packet;

import com.google.common.collect.HashBasedTable;
import com.google.common.collect.Table;
import garden.hestia.hoofprintpaper.surveyor.PlayerSummaryData;
import garden.hestia.hoofprintpaper.surveyor.RegionPos;
import garden.hestia.hoofprintpaper.wire.Id;
import garden.hestia.hoofprintpaper.wire.Nbt;
import garden.hestia.hoofprintpaper.wire.Wire;

import java.util.BitSet;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * From Surveyor (folk.sisby.surveyor, LGPL-3.0-or-later).
 *
 * <p>Wire layout: player summaries, then the terrain table (dimension →
 * region → chunk bitset) and the structure table (dimension → structure
 * → chunk longs). Both tables are always empty from this bridge — terrain
 * and structure sync are out of scope — but the codecs handle non-empty
 * tables too: a region is a VarLong, a bitset / long-set is an NBT
 * long-array root tag ({@code 0x0c} + length + longs), matching what
 * Mojang's {@code fromCodecWithRegistries} wrote for them.
 */
public record S2CGroupChangedPacket(
    Map<UUID, PlayerSummaryData> players,
    Table<Id, RegionPos, BitSet> chunks,
    Table<Id, Id, Set<Long>> starts
) implements SurveyorPacket {
    public static final String CHANNEL = "surveyor:s2c_group_changed";

    /** Group-changed with no shared terrain/structures: this bridge never syncs either. */
    public static S2CGroupChangedPacket ofPlayers(Map<UUID, PlayerSummaryData> players) {
        return new S2CGroupChangedPacket(players, HashBasedTable.create(), HashBasedTable.create());
    }

    @Override
    public String channel() {
        return CHANNEL;
    }

    @Override
    public byte[] encode() {
        Wire.Writer out = new Wire.Writer();
        PlayerSummaryData.writeMap(out, players);
        writeTerrain(out, chunks);
        writeStructures(out, starts);
        return out.bytes();
    }

    public static S2CGroupChangedPacket decode(byte[] bytes) {
        Wire.Reader in = new Wire.Reader(bytes);
        Map<UUID, PlayerSummaryData> players = PlayerSummaryData.readMap(in);
        Table<Id, RegionPos, BitSet> chunks = readTerrain(bytes, in);
        Table<Id, Id, Set<Long>> starts = readStructures(bytes, in);
        return new S2CGroupChangedPacket(players, chunks, starts);
    }

    private static void writeTerrain(Wire.Writer out, Table<Id, RegionPos, BitSet> chunks) {
        out.writeVarInt(chunks.rowKeySet().size());
        for (Id dimension : chunks.rowKeySet()) {
            out.writeId(dimension);
            Map<RegionPos, BitSet> regions = chunks.row(dimension);
            out.writeVarInt(regions.size());
            for (Map.Entry<RegionPos, BitSet> entry : regions.entrySet()) {
                out.writeVarLong(entry.getKey().toLong());
                out.writeBytes(Nbt.writeRoot(new Nbt.LongArrayTag(entry.getValue().toLongArray())));
            }
        }
    }

    private static Table<Id, RegionPos, BitSet> readTerrain(byte[] bytes, Wire.Reader in) {
        Table<Id, RegionPos, BitSet> chunks = HashBasedTable.create();
        int dimensions = in.readVarInt();
        for (int i = 0; i < dimensions; i++) {
            Id dimension = in.readId();
            int regions = in.readVarInt();
            for (int j = 0; j < regions; j++) {
                RegionPos region = RegionPos.of(in.readVarLong());
                Nbt.Read<Nbt.Tag> tag = Nbt.readRoot(bytes, in.position());
                in.readBytes(tag.bytesRead());
                if (tag.value() instanceof Nbt.LongArrayTag longs) {
                    chunks.put(dimension, region, BitSet.valueOf(longs.value()));
                }
            }
        }
        return chunks;
    }

    private static void writeStructures(Wire.Writer out, Table<Id, Id, Set<Long>> starts) {
        out.writeVarInt(starts.rowKeySet().size());
        for (Id dimension : starts.rowKeySet()) {
            out.writeId(dimension);
            Map<Id, Set<Long>> structures = starts.row(dimension);
            out.writeVarInt(structures.size());
            for (Map.Entry<Id, Set<Long>> entry : structures.entrySet()) {
                out.writeId(entry.getKey());
                long[] longs = new long[entry.getValue().size()];
                int i = 0;
                for (long value : entry.getValue()) longs[i++] = value;
                out.writeBytes(Nbt.writeRoot(new Nbt.LongArrayTag(longs)));
            }
        }
    }

    private static Table<Id, Id, Set<Long>> readStructures(byte[] bytes, Wire.Reader in) {
        Table<Id, Id, Set<Long>> starts = HashBasedTable.create();
        int dimensions = in.readVarInt();
        for (int i = 0; i < dimensions; i++) {
            Id dimension = in.readId();
            int structures = in.readVarInt();
            for (int j = 0; j < structures; j++) {
                Id structure = in.readId();
                Nbt.Read<Nbt.Tag> tag = Nbt.readRoot(bytes, in.position());
                in.readBytes(tag.bytesRead());
                if (tag.value() instanceof Nbt.LongArrayTag longs) {
                    Set<Long> set = new HashSet<>();
                    for (long value : longs.value()) set.add(value);
                    starts.put(dimension, structure, set);
                }
            }
        }
        return starts;
    }
}
