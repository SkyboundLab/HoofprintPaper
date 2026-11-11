package garden.hestia.hoofprintpaper;

import garden.hestia.hoofprintpaper.surveyor.landmark.Landmark;
import garden.hestia.hoofprintpaper.surveyor.landmark.WorldLandmarksCodec;
import garden.hestia.hoofprintpaper.surveyor.landmark.component.LandmarkComponentTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.UUID;

/**
 * One server marker: a Surveyor landmark in storage form.
 *
 * <p>{@code owner} is {@link WorldLandmarksCodec#GLOBAL} for server-wide
 * markers, or a player's UUID for a player waypoint. {@code world} is a
 * dimension id such as {@code minecraft:overworld}. {@code color} is an
 * RGB int (0xRRGGBB); {@code icon} is an optional item id
 * ({@code minecraft:compass}) which renders as an item instead of a
 * coloured banner in Hoofprint.
 */
public record Marker(
    Identifier id,
    UUID owner,
    String world,
    int x,
    int y,
    int z,
    String name,
    int color,
    @Nullable String icon,
    List<String> lore
) {
    public boolean isGlobal() {
        return owner.equals(WorldLandmarksCodec.GLOBAL);
    }

    public BlockPos pos() {
        return new BlockPos(x, y, z);
    }

    /** Convert to the Surveyor landmark the client renders. */
    public Landmark toLandmark() {
        return Landmark.create(owner, id, builder -> {
            builder.add(LandmarkComponentTypes.POS, pos());
            builder.add(LandmarkComponentTypes.NAME, Component.literal(name));
            if (icon != null && !icon.isBlank()) {
                Item item = BuiltInRegistries.ITEM.getOptional(Identifier.parse(icon)).orElse(null);
                if (item != null) {
                    builder.add(LandmarkComponentTypes.STACK, new ItemStack(item));
                } else {
                    builder.add(LandmarkComponentTypes.COLOR, color);
                }
            } else {
                builder.add(LandmarkComponentTypes.COLOR, color);
            }
            if (lore != null && !lore.isEmpty()) {
                builder.add(LandmarkComponentTypes.LORE, lore.stream().map(text -> (Component) Component.literal(text)).toList());
            }
            return builder;
        });
    }

    /** Rebuild a marker from a landmark received from a client. */
    public static Marker fromLandmark(Landmark landmark, String world) {
        String icon = null;
        int color = 0xFFFFFF;
        if (landmark.contains(LandmarkComponentTypes.STACK)) {
            ItemStack stack = landmark.get(LandmarkComponentTypes.STACK);
            if (stack != null && !stack.isEmpty()) {
                icon = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
            }
        }
        if (landmark.contains(LandmarkComponentTypes.COLOR)) {
            Integer c = landmark.get(LandmarkComponentTypes.COLOR);
            if (c != null) color = c;
        }
        BlockPos pos = landmark.get(LandmarkComponentTypes.POS);
        Component nameText = landmark.get(LandmarkComponentTypes.NAME);
        List<String> lore = List.of();
        if (landmark.contains(LandmarkComponentTypes.LORE)) {
            List<Component> loreText = landmark.get(LandmarkComponentTypes.LORE);
            if (loreText != null) lore = loreText.stream().map(Component::getString).toList();
        }
        return new Marker(
            landmark.id(),
            landmark.owner(),
            world,
            pos == null ? 0 : pos.getX(),
            pos == null ? 0 : pos.getY(),
            pos == null ? 0 : pos.getZ(),
            nameText == null ? landmark.id().getPath() : nameText.getString(),
            color,
            icon,
            lore
        );
    }
}
