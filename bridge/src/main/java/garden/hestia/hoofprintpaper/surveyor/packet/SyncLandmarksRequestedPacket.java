package garden.hestia.hoofprintpaper.surveyor.packet;

import com.google.common.collect.HashMultimap;
import com.google.common.collect.Multimap;
import garden.hestia.hoofprintpaper.wire.Id;
import garden.hestia.hoofprintpaper.wire.Wire;

import java.util.UUID;

/** From Surveyor (folk.sisby.surveyor, LGPL-3.0-or-later). */
public record SyncLandmarksRequestedPacket(Id dimension, Multimap<UUID, Id> landmarks) implements SurveyorPacket {
    public static final String CHANNEL = "surveyor:landmarks_requested";

    @Override
    public String channel() {
        return CHANNEL;
    }

    @Override
    public byte[] encode() {
        Wire.Writer out = new Wire.Writer();
        out.writeId(dimension);
        SyncLandmarksRemovedPacket.writeKeys(out, landmarks);
        return out.bytes();
    }

    public static SyncLandmarksRequestedPacket decode(byte[] bytes) {
        Wire.Reader in = new Wire.Reader(bytes);
        Id dimension = in.readId();
        return new SyncLandmarksRequestedPacket(dimension, SyncLandmarksRemovedPacket.readKeys(in));
    }

    public static SyncLandmarksRequestedPacket of(Id dimension, UUID uuid, Id id) {
        Multimap<UUID, Id> keys = HashMultimap.create();
        keys.put(uuid, id);
        return new SyncLandmarksRequestedPacket(dimension, keys);
    }
}
