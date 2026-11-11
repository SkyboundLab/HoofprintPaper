package garden.hestia.hoofprintpaper;

import net.minecraft.resources.Identifier;
import org.bukkit.DyeColor;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

/**
 * The server's marker store, persisted in {@code markers.yml}.
 *
 * <p>One entry per marker, keyed by world + owner + id. Global markers
 * (owner {@code 99999999-9999-9999-9999-999999999999}) are the server's
 * markers; player-owned markers are waypoints synced from clients.
 */
public final class MarkerStore {
    public enum Kind { ADDED, REMOVED, CHANGED }

    public record MarkerChange(Kind kind, Marker marker) {
    }

    private final JavaPlugin plugin;
    private final File file;
    private final Map<String, Marker> markers = new LinkedHashMap<>();
    private final List<Consumer<MarkerChange>> listeners = new CopyOnWriteArrayList<>();

    public MarkerStore(JavaPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "markers.yml");
    }

    private static String key(String world, UUID owner, Identifier id) {
        return world + "|" + owner + "|" + id;
    }

    private static String key(Marker marker) {
        return key(marker.world(), marker.owner(), marker.id());
    }

    public Collection<Marker> all() {
        return List.copyOf(markers.values());
    }

    public List<Marker> inWorld(String world) {
        return markers.values().stream().filter(m -> m.world().equals(world)).toList();
    }

    public Optional<Marker> get(String world, UUID owner, Identifier id) {
        return Optional.ofNullable(markers.get(key(world, owner, id)));
    }

    /** Add or replace a marker; notifies listeners. Returns the stored marker. */
    public Marker put(Marker marker) {
        boolean existed = markers.containsKey(key(marker));
        markers.put(key(marker), marker);
        fire(new MarkerChange(existed ? Kind.CHANGED : Kind.ADDED, marker));
        return marker;
    }

    /** Remove a marker; notifies listeners. Returns true if one existed. */
    public boolean remove(String world, UUID owner, Identifier id) {
        Marker removed = markers.remove(key(world, owner, id));
        if (removed != null) {
            fire(new MarkerChange(Kind.REMOVED, removed));
            return true;
        }
        return false;
    }

    /** Next free id under {@code hoofprintpaper:<slug>[/n]} in this world+owner. */
    public Identifier nextId(String world, UUID owner, String slug) {
        String base = "hoofprintpaper:" + slugify(slug);
        Identifier id = Identifier.parse(base);
        if (get(world, owner, id).isEmpty()) return id;
        int n = 2;
        while (true) {
            id = Identifier.parse(base + "/" + n);
            if (get(world, owner, id).isEmpty()) return id;
            n++;
        }
    }

    public static String slugify(String name) {
        String slug = name.toLowerCase().replaceAll("[^a-z0-9._-]+", "-").replaceAll("^-+|-+$", "");
        return slug.isEmpty() ? "marker" : slug;
    }

    public void addListener(Consumer<MarkerChange> listener) {
        listeners.add(listener);
    }

    public void removeListener(Consumer<MarkerChange> listener) {
        listeners.remove(listener);
    }

    private void fire(MarkerChange change) {
        for (Consumer<MarkerChange> listener : listeners) {
            try {
                listener.accept(change);
            } catch (Exception e) {
                plugin.getLogger().warning("Marker change listener failed: " + e.getMessage());
            }
        }
    }

    public void load() {
        markers.clear();
        if (!file.exists()) {
            plugin.getLogger().info("No markers.yml yet, starting with no markers.");
            return;
        }
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        ConfigurationSection section = yaml.getConfigurationSection("markers");
        if (section == null) return;
        for (String idString : section.getKeys(false)) {
            ConfigurationSection m = section.getConfigurationSection(idString);
            if (m == null) continue;
            try {
                Identifier id = Identifier.parse(idString);
                UUID owner = UUID.fromString(m.getString("owner", ""));
                String world = m.getString("world", "minecraft:overworld");
                int x = m.getInt("x");
                int y = m.getInt("y");
                int z = m.getInt("z");
                String name = m.getString("name", id.getPath());
                int color = parseColor(m.get("color"), 0xFFFFFF);
                String icon = m.getString("icon", null);
                List<String> lore = m.getStringList("lore");
                markers.put(key(world, owner, id), new Marker(id, owner, world, x, y, z, name, color, icon, lore));
            } catch (Exception e) {
                plugin.getLogger().warning("Skipping bad marker '" + idString + "': " + e.getMessage());
            }
        }
        plugin.getLogger().info("Loaded " + markers.size() + " marker(s) from markers.yml.");
    }

    public void save() {
        YamlConfiguration yaml = new YamlConfiguration();
        for (Marker marker : markers.values()) {
            String path = "markers." + marker.id();
            yaml.set(path + ".owner", marker.owner().toString());
            yaml.set(path + ".world", marker.world());
            yaml.set(path + ".x", marker.x());
            yaml.set(path + ".y", marker.y());
            yaml.set(path + ".z", marker.z());
            yaml.set(path + ".name", marker.name());
            yaml.set(path + ".color", String.format("#%06X", marker.color() & 0xFFFFFF));
            if (marker.icon() != null) yaml.set(path + ".icon", marker.icon());
            if (marker.lore() != null && !marker.lore().isEmpty()) yaml.set(path + ".lore", marker.lore());
        }
        try {
            yaml.save(file);
        } catch (IOException e) {
            plugin.getLogger().severe("Could not save markers.yml: " + e.getMessage());
        }
    }

    /** Parse a colour from an int, "#RRGGBB", "0xRRGGBB" or a dye name. */
    public static int parseColor(Object value, int fallback) {
        if (value instanceof Number number) return number.intValue() & 0xFFFFFF;
        if (value instanceof String text) {
            String s = text.trim();
            try {
                if (s.startsWith("#")) return Integer.parseInt(s.substring(1), 16) & 0xFFFFFF;
                if (s.startsWith("0x") || s.startsWith("0X")) return Integer.parseInt(s.substring(2), 16) & 0xFFFFFF;
            } catch (NumberFormatException ignored) {
            }
            try {
                return DyeColor.valueOf(s.toUpperCase()).getFireworkColor().asRGB();
            } catch (IllegalArgumentException ignored) {
            }
            try {
                return Integer.parseInt(s) & 0xFFFFFF;
            } catch (NumberFormatException ignored) {
            }
        }
        return fallback;
    }

    /** All distinct marker ids (for command suggestions). */
    public List<String> ids() {
        List<String> ids = new ArrayList<>();
        for (Marker marker : markers.values()) ids.add(marker.id().toString());
        return ids;
    }
}
