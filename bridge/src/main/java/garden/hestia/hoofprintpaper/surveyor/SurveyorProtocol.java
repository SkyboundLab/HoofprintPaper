package garden.hestia.hoofprintpaper.surveyor;

import garden.hestia.hoofprintpaper.surveyor.packet.C2SKnownLandmarksPacket;
import garden.hestia.hoofprintpaper.surveyor.packet.S2CGroupAmendedPacket;
import garden.hestia.hoofprintpaper.surveyor.packet.S2CGroupChangedPacket;
import garden.hestia.hoofprintpaper.surveyor.packet.S2CGroupUpdatedPacket;
import garden.hestia.hoofprintpaper.surveyor.packet.SurveyorPacket;
import garden.hestia.hoofprintpaper.surveyor.packet.SyncLandmarksAddedPacket;
import garden.hestia.hoofprintpaper.surveyor.packet.SyncLandmarksRemovedPacket;
import garden.hestia.hoofprintpaper.surveyor.packet.SyncLandmarksRequestedPacket;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.util.List;

/**
 * Encoding/decoding and transport for Surveyor custom-payload packets.
 *
 * <p>Encoding uses the hand-written codecs in {@code surveyor.packet},
 * which produce the same bytes Surveyor itself produces (verified against
 * golden captures — see {@code src/test/resources/golden/}). Transport
 * goes through Bukkit plugin messaging: the payload bytes are sent on the
 * {@code surveyor:*} channel, which the vanilla client dispatches to
 * Surveyor's registered receiver. No NMS, no registries: the packets
 * carry plain values (block positions, text, item ids, colours).
 */
public final class SurveyorProtocol {
    public static final String CHANNEL_KNOWN_LANDMARKS = C2SKnownLandmarksPacket.CHANNEL;
    public static final String CHANNEL_KNOWN_TERRAIN = "surveyor:c2s_known_terrain";
    public static final String CHANNEL_KNOWN_STRUCTURES = "surveyor:c2s_known_structures";
    public static final String CHANNEL_LANDMARKS_ADDED = SyncLandmarksAddedPacket.CHANNEL;
    public static final String CHANNEL_LANDMARKS_REMOVED = SyncLandmarksRemovedPacket.CHANNEL;
    public static final String CHANNEL_LANDMARKS_REQUESTED = SyncLandmarksRequestedPacket.CHANNEL;
    public static final String CHANNEL_GROUP_CHANGED = S2CGroupChangedPacket.CHANNEL;
    public static final String CHANNEL_GROUP_UPDATED = S2CGroupUpdatedPacket.CHANNEL;
    public static final String CHANNEL_GROUP_AMENDED = S2CGroupAmendedPacket.CHANNEL;

    /** All channels the bridge listens on (C2S) or sends on (S2C). */
    public static final List<String> ALL_CHANNELS = List.of(
        CHANNEL_KNOWN_LANDMARKS,
        CHANNEL_KNOWN_TERRAIN,
        CHANNEL_KNOWN_STRUCTURES,
        CHANNEL_LANDMARKS_ADDED,
        CHANNEL_LANDMARKS_REMOVED,
        CHANNEL_LANDMARKS_REQUESTED,
        CHANNEL_GROUP_CHANGED,
        CHANNEL_GROUP_UPDATED,
        CHANNEL_GROUP_AMENDED
    );

    private SurveyorProtocol() {
    }

    /** Send a packet to one player on its Surveyor channel. */
    public static void send(Plugin plugin, Player player, SurveyorPacket packet) {
        for (SurveyorPacket payload : packet.toPayloads()) {
            player.sendPluginMessage(plugin, payload.channel(), payload.encode());
        }
    }

    public static C2SKnownLandmarksPacket decodeKnownLandmarks(byte[] bytes) {
        return C2SKnownLandmarksPacket.decode(bytes);
    }

    public static SyncLandmarksAddedPacket decodeLandmarksAdded(byte[] bytes) {
        return SyncLandmarksAddedPacket.decode(bytes);
    }

    public static SyncLandmarksRemovedPacket decodeLandmarksRemoved(byte[] bytes) {
        return SyncLandmarksRemovedPacket.decode(bytes);
    }

    public static SyncLandmarksRequestedPacket decodeLandmarksRequested(byte[] bytes) {
        return SyncLandmarksRequestedPacket.decode(bytes);
    }

    public static S2CGroupChangedPacket decodeGroupChanged(byte[] bytes) {
        return S2CGroupChangedPacket.decode(bytes);
    }

    public static S2CGroupUpdatedPacket decodeGroupUpdated(byte[] bytes) {
        return S2CGroupUpdatedPacket.decode(bytes);
    }

    public static S2CGroupAmendedPacket decodeGroupAmended(byte[] bytes) {
        return S2CGroupAmendedPacket.decode(bytes);
    }
}
