package garden.hestia.hoofprintpaper.surveyor.landmark;

import garden.hestia.hoofprintpaper.surveyor.RegionPos;
import garden.hestia.hoofprintpaper.wire.Id;
import garden.hestia.hoofprintpaper.wire.Nbt;

import java.util.BitSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * One Surveyor landmark: an owner, an id, and its components.
 *
 * <p>This replaces the old DFU-codec model (which needed NMS): components
 * are stored as their raw {@link Nbt.Tag} values, keyed by component id
 * ({@code surveyor:pos}, {@code surveyor:name}, ...). Known components
 * get typed accessors; unknown ones are kept verbatim and re-emitted
 * unchanged, so a client waypoint carrying a component type this bridge
 * does not know about still round-trips. A styled name
 * (a compound {@code {text, bold, ...}} instead of a plain string) is
 * read via its {@code text} field; the raw tag is what gets re-sent.
 *
 * <p>On the wire a landmark is one NBT compound,
 * {@code {components: {<component id>: <value>}}}, inside the landmark
 * table (see {@link LandmarkWire}).
 */
public record Landmark(UUID owner, Id id, Map<String, Nbt.Tag> components) {
    /** Owner UUID for server-wide (global) landmarks. */
    public static final UUID GLOBAL = UUID.fromString("99999999-9999-9999-9999-999999999999");

    public static final String POS = "surveyor:pos";
    public static final String NAME = "surveyor:name";
    public static final String LORE = "surveyor:lore";
    public static final String COLOR = "surveyor:color";
    public static final String TIME = "surveyor:time";
    public static final String SEED = "surveyor:seed";
    public static final String BOX = "surveyor:box";
    public static final String STACK = "surveyor:stack";
    public static final String CHUNKS = "surveyor:chunks";

    public Landmark {
        components = new LinkedHashMap<>(components);
    }

    public static Landmark of(UUID owner, Id id, Map<String, Nbt.Tag> components) {
        return new Landmark(owner, id, components);
    }

    public static Landmark global(Id id, Map<String, Nbt.Tag> components) {
        return of(GLOBAL, id, components);
    }

    public boolean contains(String component) {
        return components.containsKey(component);
    }

    /** Block position, or null when absent or malformed. */
    public int[] pos() {
        return LandmarkWire.readPos(components.get(POS));
    }

    /** Plain-text name, or null when absent. */
    public String name() {
        return LandmarkWire.readText(components.get(NAME));
    }

    public List<String> lore() {
        return LandmarkWire.readTextList(components.get(LORE));
    }

    public Integer color() {
        return LandmarkWire.readInt(components.get(COLOR));
    }

    public Long time() {
        return LandmarkWire.readLong(components.get(TIME));
    }

    public Integer seed() {
        return LandmarkWire.readInt(components.get(SEED));
    }

    /** Bounding box as [minX, minY, minZ, maxX, maxY, maxZ], or null. */
    public int[] box() {
        return LandmarkWire.readBox(components.get(BOX));
    }

    /** Item id of the icon stack (e.g. {@code minecraft:compass}), or null. */
    public String stackItem() {
        return LandmarkWire.readStackItem(components.get(STACK));
    }

    public Map<RegionPos, BitSet> chunks() {
        return LandmarkWire.readChunks(components.get(CHUNKS));
    }
}
