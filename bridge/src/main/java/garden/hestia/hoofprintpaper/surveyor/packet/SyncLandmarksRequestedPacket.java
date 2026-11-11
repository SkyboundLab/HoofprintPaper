package garden.hestia.hoofprintpaper.surveyor.packet;

import com.google.common.collect.Multimap;
import garden.hestia.hoofprintpaper.surveyor.MapUtil;
import garden.hestia.hoofprintpaper.surveyor.SurveyorPacketCodecs;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** From Surveyor (folk.sisby.surveyor, LGPL-3.0-or-later). */
public record SyncLandmarksRequestedPacket(ResourceKey<Level> dimension, Multimap<UUID, Identifier> landmarks) implements SurveyorPacket {
    public static final Type<SyncLandmarksRequestedPacket> ID = new Type<>(Identifier.fromNamespaceAndPath("surveyor", "landmarks_requested"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SyncLandmarksRequestedPacket> CODEC = StreamCodec.composite(
        SurveyorPacketCodecs.DIMENSION_KEY, SyncLandmarksRequestedPacket::dimension,
        ByteBufCodecs.<RegistryFriendlyByteBuf, UUID, List<Identifier>, Map<UUID, List<Identifier>>>map(HashMap::new, UUIDUtil.STREAM_CODEC, ByteBufCodecs.collection(size -> new java.util.ArrayList<Identifier>(size), Identifier.STREAM_CODEC)).map(MapUtil::asMultiMap, MapUtil::asListMap), SyncLandmarksRequestedPacket::landmarks,
        SyncLandmarksRequestedPacket::new
    );

    public static SyncLandmarksRequestedPacket of(ResourceKey<Level> dimension, UUID uuid, Identifier id) {
        return new SyncLandmarksRequestedPacket(dimension, MapUtil.asMultiMap(Map.of(uuid, List.of(id))));
    }

    @Override
    public Type<SyncLandmarksRequestedPacket> type() {
        return ID;
    }
}
