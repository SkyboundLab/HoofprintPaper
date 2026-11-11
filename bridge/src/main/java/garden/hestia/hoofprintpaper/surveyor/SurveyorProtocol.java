package garden.hestia.hoofprintpaper.surveyor;

import garden.hestia.hoofprintpaper.surveyor.packet.C2SKnownLandmarksPacket;
import garden.hestia.hoofprintpaper.surveyor.packet.S2CGroupAmendedPacket;
import garden.hestia.hoofprintpaper.surveyor.packet.S2CGroupChangedPacket;
import garden.hestia.hoofprintpaper.surveyor.packet.S2CGroupUpdatedPacket;
import garden.hestia.hoofprintpaper.surveyor.packet.SurveyorPacket;
import garden.hestia.hoofprintpaper.surveyor.packet.SyncLandmarksAddedPacket;
import garden.hestia.hoofprintpaper.surveyor.packet.SyncLandmarksRemovedPacket;
import garden.hestia.hoofprintpaper.surveyor.packet.SyncLandmarksRequestedPacket;
import io.netty.buffer.Unpooled;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.util.List;

/**
 * Encoding/decoding and transport for Surveyor custom-payload packets.
 *
 * <p>Encoding uses the exact Mojang {@code StreamCodec}s Surveyor itself
 * uses, so the bytes are identical to what a Fabric Surveyor server would
 * produce. Transport goes through Bukkit plugin messaging: the payload
 * bytes are sent on the {@code surveyor:*} channel, which the vanilla
 * client dispatches to Surveyor's registered receiver.
 */
public final class SurveyorProtocol {
    public static final String CHANNEL_KNOWN_LANDMARKS = "surveyor:c2s_known_landmarks";
    public static final String CHANNEL_KNOWN_TERRAIN = "surveyor:c2s_known_terrain";
    public static final String CHANNEL_KNOWN_STRUCTURES = "surveyor:c2s_known_structures";
    public static final String CHANNEL_LANDMARKS_ADDED = "surveyor:landmarks_added";
    public static final String CHANNEL_LANDMARKS_REMOVED = "surveyor:landmarks_removed";
    public static final String CHANNEL_LANDMARKS_REQUESTED = "surveyor:landmarks_requested";
    public static final String CHANNEL_GROUP_CHANGED = "surveyor:s2c_group_changed";
    public static final String CHANNEL_GROUP_UPDATED = "surveyor:s2c_group_updated";
    public static final String CHANNEL_GROUP_AMENDED = "surveyor:s2c_group_amended";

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

    /**
     * The registries used to encode/decode Surveyor packets. Built from the
     * built-in registries only: landmark packets carry plain values (block
     * positions, text, item ids, colours) that resolve without the server's
     * dynamic registries, and this keeps the bridge independent of
     * CraftBukkit internals. Item stacks with data components will not
     * round-trip through this access; such landmarks are skipped on decode.
     */
    public static RegistryAccess registryAccess() {
        return RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);
    }

    /** Encode one packet to raw payload bytes (no channel framing). */
    public static byte[] encode(SurveyorPacket packet, RegistryAccess registries) {
        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(new FriendlyByteBuf(Unpooled.buffer()), registries);
        codecFor(packet).encode(buf, packet);
        byte[] bytes = new byte[buf.readableBytes()];
        buf.readBytes(bytes);
        return bytes;
    }

    /** Encode a packet that may split into several payloads (landmarks_added). */
    public static List<byte[]> encodeSplit(SurveyorPacket packet, RegistryAccess registries) {
        return packet.toPayloads(registries).stream()
            .map(p -> encode(p, registries))
            .toList();
    }

    /** Send a packet to one player on its Surveyor channel. */
    public static void send(Plugin plugin, Player player, SurveyorPacket packet) {
        RegistryAccess registries = registryAccess();
        String channel = packet.type().id().toString();
        for (byte[] bytes : encodeSplit(packet, registries)) {
            player.sendPluginMessage(plugin, channel, bytes);
        }
    }

    public static C2SKnownLandmarksPacket decodeKnownLandmarks(byte[] bytes, RegistryAccess registries) {
        return decode(C2SKnownLandmarksPacket.CODEC, bytes, registries);
    }

    public static SyncLandmarksAddedPacket decodeLandmarksAdded(byte[] bytes, RegistryAccess registries) {
        return decode(SyncLandmarksAddedPacket.CODEC, bytes, registries);
    }

    public static SyncLandmarksRemovedPacket decodeLandmarksRemoved(byte[] bytes, RegistryAccess registries) {
        return decode(SyncLandmarksRemovedPacket.CODEC, bytes, registries);
    }

    public static SyncLandmarksRequestedPacket decodeLandmarksRequested(byte[] bytes, RegistryAccess registries) {
        return decode(SyncLandmarksRequestedPacket.CODEC, bytes, registries);
    }

    public static S2CGroupChangedPacket decodeGroupChanged(byte[] bytes, RegistryAccess registries) {
        return decode(S2CGroupChangedPacket.CODEC, bytes, registries);
    }

    public static S2CGroupUpdatedPacket decodeGroupUpdated(byte[] bytes, RegistryAccess registries) {
        return decode(S2CGroupUpdatedPacket.CODEC, bytes, registries);
    }

    public static S2CGroupAmendedPacket decodeGroupAmended(byte[] bytes) {
        // Amended uses a plain ByteBuf codec (just a UUID), no registries.
        io.netty.buffer.ByteBuf buf = Unpooled.wrappedBuffer(bytes);
        return S2CGroupAmendedPacket.CODEC.decode(buf);
    }

    @SuppressWarnings("unchecked")
    private static <T extends SurveyorPacket> StreamCodec<RegistryFriendlyByteBuf, T> codecFor(SurveyorPacket packet) {
        if (packet instanceof SyncLandmarksAddedPacket) return (StreamCodec<RegistryFriendlyByteBuf, T>) SyncLandmarksAddedPacket.CODEC;
        if (packet instanceof SyncLandmarksRemovedPacket) return (StreamCodec<RegistryFriendlyByteBuf, T>) SyncLandmarksRemovedPacket.CODEC;
        if (packet instanceof SyncLandmarksRequestedPacket) return (StreamCodec<RegistryFriendlyByteBuf, T>) SyncLandmarksRequestedPacket.CODEC;
        if (packet instanceof C2SKnownLandmarksPacket) return (StreamCodec<RegistryFriendlyByteBuf, T>) C2SKnownLandmarksPacket.CODEC;
        if (packet instanceof S2CGroupChangedPacket) return (StreamCodec<RegistryFriendlyByteBuf, T>) S2CGroupChangedPacket.CODEC;
        if (packet instanceof S2CGroupUpdatedPacket) return (StreamCodec<RegistryFriendlyByteBuf, T>) S2CGroupUpdatedPacket.CODEC;
        throw new IllegalArgumentException("No codec for packet " + packet.getClass().getName());
    }

    private static <T extends SurveyorPacket> T decode(StreamCodec<RegistryFriendlyByteBuf, T> codec, byte[] bytes, RegistryAccess registries) {
        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(new FriendlyByteBuf(Unpooled.wrappedBuffer(bytes)), registries);
        return codec.decode(buf);
    }
}
