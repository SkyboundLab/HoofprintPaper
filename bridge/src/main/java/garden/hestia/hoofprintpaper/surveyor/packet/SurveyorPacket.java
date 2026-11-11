package garden.hestia.hoofprintpaper.surveyor.packet;

import java.util.List;

/**
 * A Surveyor custom-payload packet (folk.sisby.surveyor, LGPL-3.0-or-later),
 * adapted: the Fabric send helpers are replaced by
 * {@link garden.hestia.hoofprintpaper.surveyor.SurveyorProtocol}, which
 * sends the raw bytes with Bukkit plugin messaging on the packet's
 * channel. Each packet knows how to encode itself — no Mojang
 * {@code StreamCodec} involved.
 */
public interface SurveyorPacket {
    int MAX_PAYLOAD_SIZE = 1_048_576;

    /** The {@code surveyor:*} channel this packet travels on. */
    String channel();

    /** Encode this packet to raw payload bytes (no channel framing). */
    byte[] encode();

    /** Split into several payloads when over the size cap (landmarks_added). */
    default List<SurveyorPacket> toPayloads() {
        return List.of(this);
    }
}
