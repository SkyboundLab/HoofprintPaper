package garden.hestia.hoofprintpaper.surveyor.landmark.component;

import com.mojang.serialization.Codec;
import garden.hestia.hoofprintpaper.surveyor.RegionPos;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

import java.util.Arrays;
import java.util.BitSet;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * Slim copy of Surveyor's component registry (folk.sisby.surveyor,
 * LGPL-3.0-or-later): the nine component types a landmark may carry, with
 * their DFU codecs. The {@code viewer} functions are placeholders (the
 * bridge never renders component text); the codecs are the part that
 * matters, because they define the landmark wire/NBT format.
 */
public class LandmarkComponentTypes {
    /**
     * BitSet codec identical to Surveyor's {@code Codecs.BIT_SET}: a
     * long stream, so chunk-region landmarks encode exactly as upstream.
     * Declared first: CHUNKS below references it.
     */
    public static final Codec<BitSet> BIT_SET = Codec.LONG_STREAM.xmap(
        longs -> BitSet.valueOf(longs.toArray()),
        bits -> Arrays.stream(bits.toLongArray())
    );

    public static final LandmarkComponentType<BlockPos> POS = register("pos", BlockPos.CODEC, p -> Component.literal(p.toShortString()));
    public static final LandmarkComponentType<Component> NAME = register("name", ComponentSerialization.CODEC, t -> t);
    public static final LandmarkComponentType<List<Component>> LORE = register("lore", Codec.list(ComponentSerialization.CODEC), l -> Component.literal(String.join(" | ", l.stream().map(Component::getString).toList())));
    public static final LandmarkComponentType<Integer> COLOR = register("color", Codec.INT, i -> Component.literal("#" + Integer.toHexString(0xFFFFFF & i).toUpperCase()));
    public static final LandmarkComponentType<Long> TIME = register("time", Codec.LONG, tick -> Component.literal(String.valueOf(tick)));
    public static final LandmarkComponentType<Integer> SEED = register("seed", Codec.INT, i -> Component.literal(String.valueOf(i)));
    public static final LandmarkComponentType<BoundingBox> BOX = register("box", BoundingBox.CODEC, b -> Component.literal(b.toString()));
    public static final LandmarkComponentType<ItemStack> STACK = register("stack", ItemStack.CODEC, s -> Component.literal(s.getItem().toString()));
    public static final LandmarkComponentType<Map<RegionPos, BitSet>> CHUNKS = register("chunks", Codec.unboundedMap(RegionPos.CODEC, BIT_SET), m -> Component.literal(m.values().stream().mapToInt(BitSet::cardinality).sum() + " chunks"));

    private static <T> LandmarkComponentType<T> register(String path, Codec<T> codec, Function<T, Component> viewer) {
        return register(Identifier.fromNamespaceAndPath("surveyor", path), codec, viewer);
    }

    public static <T> LandmarkComponentType<T> register(Identifier id, Codec<T> codec, Function<T, Component> viewer) {
        LandmarkComponentType<T> type = new LandmarkComponentType<>(id, codec, viewer);
        LandmarkComponentType.register(type);
        return type;
    }

    public static void touch() {
    }
}
