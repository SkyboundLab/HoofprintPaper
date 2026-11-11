package garden.hestia.hoofprintpaper.surveyor.packet;

import com.google.common.collect.HashBasedTable;
import com.google.common.collect.Table;
import garden.hestia.hoofprintpaper.surveyor.PlayerSummaryData;
import garden.hestia.hoofprintpaper.surveyor.RegionPos;
import garden.hestia.hoofprintpaper.surveyor.SurveyorPacketCodecs;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.structure.Structure;

import java.util.BitSet;
import java.util.Map;
import java.util.UUID;

/** From Surveyor (folk.sisby.surveyor, LGPL-3.0-or-later). */
public record S2CGroupChangedPacket(Map<UUID, PlayerSummaryData> players, Table<ResourceKey<Level>, RegionPos, BitSet> chunks, Table<ResourceKey<Level>, ResourceKey<Structure>, LongSet> starts) implements SurveyorPacket {
    public static final Type<S2CGroupChangedPacket> ID = new Type<>(Identifier.fromNamespaceAndPath("surveyor", "s2c_group_changed"));
    public static final StreamCodec<RegistryFriendlyByteBuf, S2CGroupChangedPacket> CODEC = StreamCodec.composite(
        SurveyorPacketCodecs.GROUP_SUMMARIES, S2CGroupChangedPacket::players,
        SurveyorPacketCodecs.TERRAIN_KEYS, S2CGroupChangedPacket::chunks,
        SurveyorPacketCodecs.STRUCTURE_KEYS_LONG_SET, S2CGroupChangedPacket::starts,
        S2CGroupChangedPacket::new
    );

    /** Group-changed with no shared terrain/structures: this bridge never syncs either. */
    public static S2CGroupChangedPacket ofPlayers(Map<UUID, PlayerSummaryData> players) {
        return new S2CGroupChangedPacket(players, HashBasedTable.create(), HashBasedTable.create());
    }

    @Override
    public Type<S2CGroupChangedPacket> type() {
        return ID;
    }
}
