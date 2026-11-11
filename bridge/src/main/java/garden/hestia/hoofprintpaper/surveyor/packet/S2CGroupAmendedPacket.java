package garden.hestia.hoofprintpaper.surveyor.packet;

import io.netty.buffer.ByteBuf;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;

import java.util.UUID;

/** From Surveyor (folk.sisby.surveyor, LGPL-3.0-or-later). */
public record S2CGroupAmendedPacket(UUID player) implements SurveyorPacket {
    public static final Type<S2CGroupAmendedPacket> ID = new Type<>(Identifier.fromNamespaceAndPath("surveyor", "s2c_group_amended"));
    public static final StreamCodec<ByteBuf, S2CGroupAmendedPacket> CODEC = UUIDUtil.STREAM_CODEC.map(S2CGroupAmendedPacket::new, S2CGroupAmendedPacket::player);

    @Override
    public Type<S2CGroupAmendedPacket> type() {
        return ID;
    }
}
