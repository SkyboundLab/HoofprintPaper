package garden.hestia.hoofprintpaper.surveyor;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.Dynamic;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.NbtOps;

/**
 * From Surveyor (folk.sisby.surveyor, LGPL-3.0-or-later).
 * A pass-through codec for an arbitrary NBT element, used for landmark
 * component types this build does not know about.
 */
public class SurveyorCodecs {
    public static final Codec<Tag> NBT_ELEMENT = Codec.PASSTHROUGH
        .comapFlatMap(
            dynamic -> {
                Tag nbtElement = dynamic.convert(NbtOps.INSTANCE).getValue();
                return DataResult.success(nbtElement == dynamic.getValue() ? nbtElement.copy() : nbtElement);
            },
            nbt -> new Dynamic<>(NbtOps.INSTANCE, nbt.copy())
        );
}
