package garden.hestia.hoofprintpaper.surveyor.packet;

import com.google.common.collect.HashMultimap;
import com.google.common.collect.Multimap;
import com.google.common.collect.Table;
import garden.hestia.hoofprintpaper.surveyor.MapUtil;
import garden.hestia.hoofprintpaper.surveyor.SurveyorLog;
import garden.hestia.hoofprintpaper.surveyor.SurveyorPacketCodecs;
import garden.hestia.hoofprintpaper.surveyor.landmark.Landmark;
import io.netty.buffer.Unpooled;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** From Surveyor (folk.sisby.surveyor, LGPL-3.0-or-later). */
public record SyncLandmarksAddedPacket(ResourceKey<Level> dimension, Table<UUID, Identifier, Landmark> landmarks) implements SurveyorPacket {
    public static final Type<SyncLandmarksAddedPacket> ID = new Type<>(Identifier.fromNamespaceAndPath("surveyor", "landmarks_added"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SyncLandmarksAddedPacket> CODEC = StreamCodec.composite(
        SurveyorPacketCodecs.DIMENSION_KEY, SyncLandmarksAddedPacket::dimension,
        SurveyorPacketCodecs.LANDMARK_SUMMARIES, SyncLandmarksAddedPacket::landmarks,
        SyncLandmarksAddedPacket::new
    );

    @Override
    public List<SurveyorPacket> toPayloads(RegistryAccess registries) {
        List<SurveyorPacket> payloads = new ArrayList<>();
        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(new FriendlyByteBuf(Unpooled.buffer()), registries);
        CODEC.encode(buf, this);
        if (buf.readableBytes() < MAX_PAYLOAD_SIZE) {
            payloads.add(this);
        } else {
            Multimap<UUID, Identifier> keySet = MapUtil.keyMultiMap(landmarks);
            if (keySet.size() == 1) {
                SurveyorLog.LOGGER.error("Couldn't create a landmark update packet for {} at {} - an individual landmark would be too large to send!", keySet.keys().stream().findFirst().orElseThrow(), keySet.values().stream().findFirst().orElseThrow());
                return List.of();
            }
            Multimap<UUID, Identifier> firstHalf = HashMultimap.create();
            Multimap<UUID, Identifier> secondHalf = HashMultimap.create();
            keySet.forEach((key, pos) -> {
                if (firstHalf.size() < keySet.size() / 2) {
                    firstHalf.put(key, pos);
                } else {
                    secondHalf.put(key, pos);
                }
            });
            payloads.addAll(new SyncLandmarksAddedPacket(dimension, MapUtil.splitByKeyMap(landmarks, firstHalf)).toPayloads(registries));
            payloads.addAll(new SyncLandmarksAddedPacket(dimension, MapUtil.splitByKeyMap(landmarks, secondHalf)).toPayloads(registries));
        }
        return payloads;
    }

    @Override
    public Type<SyncLandmarksAddedPacket> type() {
        return ID;
    }
}
