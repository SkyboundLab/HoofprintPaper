package garden.hestia.hoofprintpaper.surveyor.landmark;

import com.google.common.collect.Table;
import com.mojang.serialization.Codec;
import garden.hestia.hoofprintpaper.surveyor.DispatchMapCodec;
import garden.hestia.hoofprintpaper.surveyor.MapUtil;
import net.minecraft.resources.Identifier;
import net.minecraft.core.UUIDUtil;

import java.util.UUID;

/**
 * The landmark-table codec from Surveyor's {@code WorldLandmarks}
 * (folk.sisby.surveyor, LGPL-3.0-or-later), extracted without the rest of
 * that class. A landmark table is a map from owner UUID (as a string) to a
 * map from landmark id to the landmark itself; each landmark is a record
 * with a single {@code components} field.
 */
public final class WorldLandmarksCodec {
    /** Owner UUID for server-wide (global) landmarks. */
    public static final UUID GLOBAL = UUID.fromString("99999999-9999-9999-9999-999999999999");

    public static final Codec<Table<UUID, Identifier, Landmark>> CODEC = DispatchMapCodec.of(
        UUIDUtil.STRING_CODEC,
        uuid -> DispatchMapCodec.of(
            Identifier.CODEC,
            id -> Landmark.createCodec(uuid, id)
        )
    ).xmap(MapUtil::asTable, Table::rowMap);

    private WorldLandmarksCodec() {
    }
}
