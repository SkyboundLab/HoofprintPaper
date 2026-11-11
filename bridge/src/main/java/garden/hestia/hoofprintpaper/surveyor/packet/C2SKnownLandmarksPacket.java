package garden.hestia.hoofprintpaper.surveyor.packet;

import com.google.common.collect.Multimap;
import garden.hestia.hoofprintpaper.surveyor.SurveyorPacketCodecs;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

import java.util.Map;
import java.util.UUID;

/** From Surveyor (folk.sisby.surveyor, LGPL-3.0-or-later). */
public record C2SKnownLandmarksPacket(Map<ResourceKey<Level>, Multimap<UUID, Identifier>> landmarks) implements SurveyorPacket {
    public static final Type<C2SKnownLandmarksPacket> ID = new Type<>(Identifier.fromNamespaceAndPath("surveyor", "c2s_known_landmarks"));
    public static final StreamCodec<RegistryFriendlyByteBuf, C2SKnownLandmarksPacket> CODEC = SurveyorPacketCodecs.LANDMARK_KEYS.map(C2SKnownLandmarksPacket::new, C2SKnownLandmarksPacket::landmarks);

    @Override
    public Type<C2SKnownLandmarksPacket> type() {
        return ID;
    }
}
