package garden.hestia.hoofprintpaper.surveyor.packet;

import com.google.common.collect.HashMultimap;
import com.google.common.collect.Multimap;
import com.google.common.collect.Table;
import garden.hestia.hoofprintpaper.surveyor.MapUtil;
import garden.hestia.hoofprintpaper.surveyor.SurveyorLog;
import garden.hestia.hoofprintpaper.surveyor.landmark.Landmark;
import garden.hestia.hoofprintpaper.surveyor.landmark.LandmarkWire;
import garden.hestia.hoofprintpaper.wire.Id;
import garden.hestia.hoofprintpaper.wire.Nbt;
import garden.hestia.hoofprintpaper.wire.Wire;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** From Surveyor (folk.sisby.surveyor, LGPL-3.0-or-later). */
public record SyncLandmarksAddedPacket(Id dimension, Table<UUID, Id, Landmark> landmarks) implements SurveyorPacket {
    public static final String CHANNEL = "surveyor:landmarks_added";

    @Override
    public String channel() {
        return CHANNEL;
    }

    @Override
    public byte[] encode() {
        Wire.Writer out = new Wire.Writer();
        out.writeId(dimension);
        out.writeBytes(Nbt.writeRoot(LandmarkWire.encodeTable(landmarks)));
        return out.bytes();
    }

    public static SyncLandmarksAddedPacket decode(byte[] bytes) {
        Wire.Reader in = new Wire.Reader(bytes);
        Id dimension = in.readId();
        Nbt.Read<Nbt.Tag> root = Nbt.readRoot(bytes, in.position());
        return new SyncLandmarksAddedPacket(dimension, LandmarkWire.decodeTable(root.value()));
    }

    @Override
    public List<SurveyorPacket> toPayloads() {
        List<SurveyorPacket> payloads = new ArrayList<>();
        if (encode().length < MAX_PAYLOAD_SIZE) {
            payloads.add(this);
        } else {
            Multimap<UUID, Id> keySet = MapUtil.keyMultiMap(landmarks);
            if (keySet.size() == 1) {
                SurveyorLog.LOGGER.error("Couldn't create a landmark update packet for {} at {} - an individual landmark would be too large to send!", keySet.keys().stream().findFirst().orElseThrow(), keySet.values().stream().findFirst().orElseThrow());
                return List.of();
            }
            Multimap<UUID, Id> firstHalf = HashMultimap.create();
            Multimap<UUID, Id> secondHalf = HashMultimap.create();
            keySet.forEach((key, pos) -> {
                if (firstHalf.size() < keySet.size() / 2) {
                    firstHalf.put(key, pos);
                } else {
                    secondHalf.put(key, pos);
                }
            });
            payloads.addAll(new SyncLandmarksAddedPacket(dimension, MapUtil.splitByKeyMap(landmarks, firstHalf)).toPayloads());
            payloads.addAll(new SyncLandmarksAddedPacket(dimension, MapUtil.splitByKeyMap(landmarks, secondHalf)).toPayloads());
        }
        return payloads;
    }
}
