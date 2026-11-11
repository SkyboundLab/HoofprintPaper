package garden.hestia.hoofprintpaper.surveyor;

import com.google.common.collect.Multimap;
import com.google.common.collect.Table;
import com.mojang.serialization.Codec;
import garden.hestia.hoofprintpaper.surveyor.landmark.Landmark;
import garden.hestia.hoofprintpaper.surveyor.landmark.WorldLandmarksCodec;
import garden.hestia.hoofprintpaper.surveyor.landmark.component.LandmarkComponentTypes;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Packet codecs from Surveyor (folk.sisby.surveyor, LGPL-3.0-or-later),
 * translated from Yarn to Mojang mappings. Only the codecs this bridge
 * needs are kept: landmark keys/summaries and the group/terrain/structure
 * tables used by {@code s2c_group_changed}. Terrain and structure
 * <em>contents</em> are never synced by this bridge; the tables are only
 * ever sent empty, but their codecs must exist so the group-changed
 * packet encodes exactly like Surveyor's.
 *
 * <p>Surveyor's {@code PacketCodecs.codec(...)} is Mojang's
 * {@code ByteBufCodecs.fromCodecWithRegistries(...)} (registry-aware NBT
 * encoding); {@code PacketCodecs.list(...)} is
 * {@code ByteBufCodecs.collection(ArrayList::new, ...)}.
 */
public interface SurveyorPacketCodecs {
    StreamCodec<RegistryFriendlyByteBuf, ResourceKey<Level>> DIMENSION_KEY =
        StreamCodec.of((buf, key) -> buf.writeResourceKey(key), buf -> buf.readResourceKey(Registries.DIMENSION));

    StreamCodec<RegistryFriendlyByteBuf, ResourceKey<Structure>> STRUCTURE_KEY =
        StreamCodec.of((buf, key) -> buf.writeResourceKey(key), buf -> buf.readResourceKey(Registries.STRUCTURE));

    StreamCodec<RegistryFriendlyByteBuf, Table<ResourceKey<Level>, RegionPos, BitSet>> TERRAIN_KEYS = ByteBufCodecs.<RegistryFriendlyByteBuf, ResourceKey<Level>, Map<RegionPos, BitSet>, Map<ResourceKey<Level>, Map<RegionPos, BitSet>>>map(HashMap::new,
        DIMENSION_KEY,
        ByteBufCodecs.map(HashMap::new,
            RegionPos.PACKET_CODEC,
            ByteBufCodecs.fromCodecWithRegistries(LandmarkComponentTypes.BIT_SET)
        )
    ).map(MapUtil::asTable, Table::rowMap);

    StreamCodec<RegistryFriendlyByteBuf, Table<ResourceKey<Level>, ResourceKey<Structure>, LongSet>> STRUCTURE_KEYS_LONG_SET = ByteBufCodecs.<RegistryFriendlyByteBuf, ResourceKey<Level>, Map<ResourceKey<Structure>, LongSet>, Map<ResourceKey<Level>, Map<ResourceKey<Structure>, LongSet>>>map(HashMap::new,
        DIMENSION_KEY,
        ByteBufCodecs.map(HashMap::new,
            STRUCTURE_KEY,
            ByteBufCodecs.fromCodecWithRegistries(Codec.LONG_STREAM).map(LongOpenHashSet::toSet, LongSet::longStream)
        )
    ).map(MapUtil::asTable, Table::rowMap);

    StreamCodec<RegistryFriendlyByteBuf, Map<ResourceKey<Level>, Multimap<UUID, Identifier>>> LANDMARK_KEYS = ByteBufCodecs.map(HashMap::new,
        DIMENSION_KEY,
        ByteBufCodecs.<RegistryFriendlyByteBuf, UUID, List<Identifier>, Map<UUID, List<Identifier>>>map(HashMap::new,
            UUIDUtil.STREAM_CODEC,
            ByteBufCodecs.collection(size -> new ArrayList<Identifier>(size), Identifier.STREAM_CODEC)
        ).map(MapUtil::asMultiMap, MapUtil::asListMap)
    );

    StreamCodec<RegistryFriendlyByteBuf, Map<UUID, PlayerSummaryData>> GROUP_SUMMARIES = ByteBufCodecs.map(HashMap::new,
        UUIDUtil.STREAM_CODEC,
        StreamCodec.of(PlayerSummaryData::writeBuf, PlayerSummaryData::readBuf)
    );

    StreamCodec<RegistryFriendlyByteBuf, Table<UUID, Identifier, Landmark>> LANDMARK_SUMMARIES = ByteBufCodecs.fromCodecWithRegistries(WorldLandmarksCodec.CODEC);

    // Structure packet codecs are not needed by the bridge (structures are
    // never synced), so STRUCTURE_SUMMARIES / STRUCTURE_TYPES /
    // STRUCTURE_TAGS from Surveyor are intentionally omitted.
    @SuppressWarnings("unused")
    StreamCodec<RegistryFriendlyByteBuf, Map<ResourceKey<Level>, Multimap<ResourceKey<Structure>, ChunkPos>>> STRUCTURE_KEYS = ByteBufCodecs.map(HashMap::new,
        DIMENSION_KEY, ByteBufCodecs.<RegistryFriendlyByteBuf, ResourceKey<Structure>, List<ChunkPos>, Map<ResourceKey<Structure>, List<ChunkPos>>>map(HashMap::new,
            STRUCTURE_KEY,
            ByteBufCodecs.collection(size -> new ArrayList<ChunkPos>(size), ByteBufCodecs.VAR_LONG.map(SurveyorPacketCodecs::chunkPosFromLong, SurveyorPacketCodecs::chunkPosToLong))
        ).map(MapUtil::asMultiMap, MapUtil::asListMap)
    );

    @SuppressWarnings("unused")
    StreamCodec<RegistryFriendlyByteBuf, Multimap<ResourceKey<Structure>, TagKey<Structure>>> STRUCTURE_TAGS = ByteBufCodecs.<RegistryFriendlyByteBuf, ResourceKey<Structure>, List<TagKey<Structure>>, Map<ResourceKey<Structure>, List<TagKey<Structure>>>>map(HashMap::new,
        STRUCTURE_KEY,
        ByteBufCodecs.collection(size -> new ArrayList<TagKey<Structure>>(size), ByteBufCodecs.fromCodecWithRegistries(TagKey.codec(Registries.STRUCTURE)))
    ).map(MapUtil::asMultiMap, MapUtil::asListMap);

    @SuppressWarnings("unused")
    StreamCodec<RegistryFriendlyByteBuf, Map<ResourceKey<Structure>, ResourceKey<StructureType<?>>>> STRUCTURE_TYPES = ByteBufCodecs.map(HashMap::new,
        STRUCTURE_KEY,
        StreamCodec.of((buf, key) -> buf.writeResourceKey(key), buf -> buf.readResourceKey(Registries.STRUCTURE_TYPE))
    );

    /** ChunkPos <-> long, same bit layout as Mojang's ChunkPos.pack() (x low, z high). */
    static ChunkPos chunkPosFromLong(Long value) {
        long l = value;
        return new ChunkPos(ChunkPos.getX(l), ChunkPos.getZ(l));
    }

    static Long chunkPosToLong(ChunkPos pos) {
        return pos.pack();
    }
}
