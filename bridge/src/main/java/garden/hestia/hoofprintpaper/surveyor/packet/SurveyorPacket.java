package garden.hestia.hoofprintpaper.surveyor.packet;

import net.minecraft.core.RegistryAccess;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import java.util.List;

/**
 * Surveyor packet base (folk.sisby.surveyor, LGPL-3.0-or-later), adapted:
 * the Fabric send helpers are replaced by {@link garden.hestia.hoofprintpaper.surveyor.SurveyorProtocol}
 * in the bridge, which encodes via the packet {@code CODEC} and sends the
 * raw bytes with Bukkit plugin messaging.
 */
public interface SurveyorPacket extends CustomPacketPayload {
    int MAX_PAYLOAD_SIZE = 1_048_576;

    default List<SurveyorPacket> toPayloads(RegistryAccess registries) {
        return List.of(this);
    }
}
