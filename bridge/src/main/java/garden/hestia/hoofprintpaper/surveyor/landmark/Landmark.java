package garden.hestia.hoofprintpaper.surveyor.landmark;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import garden.hestia.hoofprintpaper.surveyor.SurveyorLog;
import garden.hestia.hoofprintpaper.surveyor.landmark.component.LandmarkComponentHolder;
import garden.hestia.hoofprintpaper.surveyor.landmark.component.LandmarkComponentMap;
import garden.hestia.hoofprintpaper.surveyor.landmark.component.LandmarkComponentType;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.Component;
import net.minecraft.ChatFormatting;
import net.minecraft.resources.Identifier;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.function.UnaryOperator;

public record Landmark(UUID owner, Identifier id, LandmarkComponentMap components) implements LandmarkComponentHolder {
	public static Codec<Landmark> createCodec(UUID uuid, Identifier id) {
		return RecordCodecBuilder.create(instance -> instance.group(
			LandmarkComponentMap.CODEC.fieldOf("components").forGetter(Landmark::components)
		).apply(instance, (components) -> new Landmark(uuid, id, components)));
	}

	public static Landmark create(UUID owner, Identifier id, UnaryOperator<LandmarkComponentMap.Builder> componentChanges) {
		return new Landmark(owner, id, componentChanges.apply(LandmarkComponentMap.builder()).build());
	}

	public static Landmark global(Identifier id, UnaryOperator<LandmarkComponentMap.Builder> componentChanges) {
		return create(WorldLandmarksCodec.GLOBAL, id, componentChanges);
	}

	public List<Component> toText() {
		List<Component> outList = new ArrayList<>();
		for (LandmarkComponentType<?> type : components.keySet().stream().sorted(Comparator.comparing(LandmarkComponentType::id)).toList()) {
			outList.add(Component.literal("").append(Component.literal(type.id().toString().replace("surveyor:", "")).withStyle(ChatFormatting.AQUA)).append(Component.literal(": ").append(getView(type))));
		}
		return outList;
	}

	public Tag toNbt() {
		return createCodec(owner, id).encodeStart(NbtOps.INSTANCE, this).resultOrPartial(SurveyorLog.LOGGER::error).orElseThrow();
	}
}
