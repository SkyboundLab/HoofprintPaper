package garden.hestia.hoofprintpaper.surveyor.packet;

import com.google.common.collect.HashMultimap;
import com.google.common.collect.Multimap;
import garden.hestia.hoofprintpaper.wire.Id;
import garden.hestia.hoofprintpaper.wire.Wire;

import java.util.Collection;
import java.util.Map;
import java.util.UUID;

/** From Surveyor (folk.sisby.surveyor, LGPL-3.0-or-later). */
public record SyncLandmarksRemovedPacket(Id dimension, Multimap<UUID, Id> landmarks) implements SurveyorPacket {
    public static final String CHANNEL = "surveyor:landmarks_removed";

    @Override
    public String channel() {
        return CHANNEL;
    }

    @Override
    public byte[] encode() {
        Wire.Writer out = new Wire.Writer();
        out.writeId(dimension);
        writeKeys(out, landmarks);
        return out.bytes();
    }

    public static SyncLandmarksRemovedPacket decode(byte[] bytes) {
        Wire.Reader in = new Wire.Reader(bytes);
        Id dimension = in.readId();
        return new SyncLandmarksRemovedPacket(dimension, readKeys(in));
    }

    public static SyncLandmarksRemovedPacket of(Id dimension, UUID uuid, Id id) {
        Multimap<UUID, Id> keys = HashMultimap.create();
        keys.put(uuid, id);
        return new SyncLandmarksRemovedPacket(dimension, keys);
    }

    /** VarInt owner count; per owner a UUID then a VarInt-counted id list. */
    static void writeKeys(Wire.Writer out, Multimap<UUID, Id> keys) {
        Map<UUID, Collection<Id>> asMap = keys.asMap();
        out.writeVarInt(asMap.size());
        for (Map.Entry<UUID, Collection<Id>> entry : asMap.entrySet()) {
            out.writeUuid(entry.getKey());
            out.writeVarInt(entry.getValue().size());
            for (Id id : entry.getValue()) out.writeId(id);
        }
    }

    static Multimap<UUID, Id> readKeys(Wire.Reader in) {
        Multimap<UUID, Id> keys = HashMultimap.create();
        int owners = in.readVarInt();
        for (int i = 0; i < owners; i++) {
            UUID owner = in.readUuid();
            int ids = in.readVarInt();
            for (int j = 0; j < ids; j++) keys.put(owner, in.readId());
        }
        return keys;
    }
}
