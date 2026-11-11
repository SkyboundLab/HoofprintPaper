package garden.hestia.hoofprintpaper.surveyor.packet;

import garden.hestia.hoofprintpaper.surveyor.PlayerSummaryData;
import garden.hestia.hoofprintpaper.surveyor.SurveyorPacketCodecs;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;

import java.util.Map;
import java.util.UUID;

/** From Surveyor (folk.sisby.surveyor, LGPL-3.0-or-later). */
public record S2CGroupUpdatedPacket(Map<UUID, PlayerSummaryData> players) implements SurveyorPacket {
    public static final Type<S2CGroupUpdatedPacket> ID = new Type<>(Identifier.fromNamespaceAndPath("surveyor", "s2c_group_updated"));
    public static final StreamCodec<RegistryFriendlyByteBuf, S2CGroupUpdatedPacket> CODEC = SurveyorPacketCodecs.GROUP_SUMMARIES.map(S2CGroupUpdatedPacket::new, S2CGroupUpdatedPacket::players);

    public static S2CGroupUpdatedPacket of(UUID uuid, PlayerSummaryData summary) {
        return new S2CGroupUpdatedPacket(Map.of(uuid, summary));
    }

    @Override
    public Type<S2CGroupUpdatedPacket> type() {
        return ID;
    }
}
