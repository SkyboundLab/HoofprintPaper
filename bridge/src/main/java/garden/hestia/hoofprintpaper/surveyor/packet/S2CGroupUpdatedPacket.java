package garden.hestia.hoofprintpaper.surveyor.packet;

import garden.hestia.hoofprintpaper.surveyor.PlayerSummaryData;
import garden.hestia.hoofprintpaper.wire.Wire;

import java.util.Map;
import java.util.UUID;

/** From Surveyor (folk.sisby.surveyor, LGPL-3.0-or-later). */
public record S2CGroupUpdatedPacket(Map<UUID, PlayerSummaryData> players) implements SurveyorPacket {
    public static final String CHANNEL = "surveyor:s2c_group_updated";

    public static S2CGroupUpdatedPacket of(UUID uuid, PlayerSummaryData summary) {
        return new S2CGroupUpdatedPacket(Map.of(uuid, summary));
    }

    @Override
    public String channel() {
        return CHANNEL;
    }

    @Override
    public byte[] encode() {
        Wire.Writer out = new Wire.Writer();
        PlayerSummaryData.writeMap(out, players);
        return out.bytes();
    }

    public static S2CGroupUpdatedPacket decode(byte[] bytes) {
        return new S2CGroupUpdatedPacket(PlayerSummaryData.readMap(new Wire.Reader(bytes)));
    }
}
