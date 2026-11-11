package garden.hestia.hoofprintpaper;

import garden.hestia.hoofprintpaper.surveyor.landmark.Landmark;
import garden.hestia.hoofprintpaper.surveyor.landmark.LandmarkWire;
import garden.hestia.hoofprintpaper.wire.Id;
import garden.hestia.hoofprintpaper.wire.Nbt;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * One server marker: a Surveyor landmark in storage form.
 *
 * <p>{@code owner} is {@link Landmark#GLOBAL} for server-wide markers, or
 * a player's UUID for a player waypoint. {@code world} is a dimension id
 * such as {@code minecraft:overworld}. {@code color} is an RGB int
 * (0xRRGGBB); {@code icon} is an optional item id
 * ({@code minecraft:compass}) which renders as an item instead of a
 * coloured banner in Hoofprint.
 */
public record Marker(
    Id id,
    UUID owner,
    String world,
    int x,
    int y,
    int z,
    String name,
    int color,
    String icon,
    List<String> lore
) {
    public boolean isGlobal() {
        return owner.equals(Landmark.GLOBAL);
    }

    /** Convert to the Surveyor landmark the client renders. */
    public Landmark toLandmark() {
        Map<String, Nbt.Tag> components = new LinkedHashMap<>();
        components.put(Landmark.POS, LandmarkWire.posTag(x, y, z));
        components.put(Landmark.NAME, LandmarkWire.nameTag(name));
        if (icon != null && !icon.isBlank()) {
            components.put(Landmark.STACK, LandmarkWire.stackTag(icon));
        } else {
            components.put(Landmark.COLOR, LandmarkWire.colorTag(color));
        }
        if (lore != null && !lore.isEmpty()) {
            components.put(Landmark.LORE, LandmarkWire.loreTag(lore));
        }
        return new Landmark(owner, id, components);
    }

    /** Rebuild a marker from a landmark received from a client. */
    public static Marker fromLandmark(Landmark landmark, String world) {
        String icon = landmark.stackItem();
        int color = landmark.color() != null ? landmark.color() : 0xFFFFFF;
        int[] pos = landmark.pos();
        String name = landmark.name() != null ? landmark.name() : landmark.id().path();
        return new Marker(
            landmark.id(),
            landmark.owner(),
            world,
            pos == null ? 0 : pos[0],
            pos == null ? 0 : pos[1],
            pos == null ? 0 : pos[2],
            name,
            color,
            icon,
            landmark.lore()
        );
    }
}
