package garden.hestia.hoofprintpaper.surveyor.packet;

import garden.hestia.hoofprintpaper.wire.Wire;

import java.util.UUID;

/**
 * From Surveyor (folk.sisby.surveyor, LGPL-3.0-or-later).
 *
 * <p>Just a UUID on the wire. The old NMS version could not even send
 * this packet: {@code SurveyorProtocol} had no codec branch for it, so
 * every join's group-amended broadcast threw
 * {@code IllegalArgumentException}. The hand-written codec fixes that.
 */
public record S2CGroupAmendedPacket(UUID player) implements SurveyorPacket {
    public static final String CHANNEL = "surveyor:s2c_group_amended";

    @Override
    public String channel() {
        return CHANNEL;
    }

    @Override
    public byte[] encode() {
        return new Wire.Writer().writeUuid(player).bytes();
    }

    public static S2CGroupAmendedPacket decode(byte[] bytes) {
        return new S2CGroupAmendedPacket(new Wire.Reader(bytes).readUuid());
    }
}
