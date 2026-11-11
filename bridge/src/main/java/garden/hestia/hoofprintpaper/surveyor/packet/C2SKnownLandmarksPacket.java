package garden.hestia.hoofprintpaper.surveyor.packet;

import com.google.common.collect.Multimap;
import garden.hestia.hoofprintpaper.wire.Id;
import garden.hestia.hoofprintpaper.wire.Wire;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/** From Surveyor (folk.sisby.surveyor, LGPL-3.0-or-later). */
public record C2SKnownLandmarksPacket(Map<Id, Multimap<UUID, Id>> landmarks) implements SurveyorPacket {
    public static final String CHANNEL = "surveyor:c2s_known_landmarks";

    @Override
    public String channel() {
        return CHANNEL;
    }

    @Override
    public byte[] encode() {
        Wire.Writer out = new Wire.Writer();
        out.writeVarInt(landmarks.size());
        for (Map.Entry<Id, Multimap<UUID, Id>> entry : landmarks.entrySet()) {
            out.writeId(entry.getKey());
            SyncLandmarksRemovedPacket.writeKeys(out, entry.getValue());
        }
        return out.bytes();
    }

    public static C2SKnownLandmarksPacket decode(byte[] bytes) {
        Wire.Reader in = new Wire.Reader(bytes);
        int dimensions = in.readVarInt();
        Map<Id, Multimap<UUID, Id>> landmarks = new LinkedHashMap<>();
        for (int i = 0; i < dimensions; i++) {
            landmarks.put(in.readId(), SyncLandmarksRemovedPacket.readKeys(in));
        }
        return new C2SKnownLandmarksPacket(landmarks);
    }
}
