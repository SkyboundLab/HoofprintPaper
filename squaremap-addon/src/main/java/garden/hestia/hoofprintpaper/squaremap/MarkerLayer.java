package garden.hestia.hoofprintpaper.squaremap;

import garden.hestia.hoofprintpaper.Marker;
import garden.hestia.hoofprintpaper.MarkerStore;
import garden.hestia.hoofprintpaper.api.HoofprintPaperApi;
import java.awt.Color;
import java.util.Optional;
import org.bukkit.Bukkit;
import org.bukkit.World;
import xyz.jpenilla.squaremap.api.BukkitAdapter;
import xyz.jpenilla.squaremap.api.Key;
import xyz.jpenilla.squaremap.api.MapWorld;
import xyz.jpenilla.squaremap.api.Point;
import xyz.jpenilla.squaremap.api.SimpleLayerProvider;
import xyz.jpenilla.squaremap.api.SquaremapProvider;
import xyz.jpenilla.squaremap.api.marker.MarkerOptions;

/**
 * One Squaremap layer for one Bukkit world, fed from the HoofprintPaper
 * marker store. Global markers always show; player waypoints only when
 * the bridge's {@code share-player-waypoints} is on.
 */
final class MarkerLayer {
    private static final Key LAYER_KEY = Key.of("hoofprintpaper");
    private static final double RADIUS = 2.0;

    private final HoofprintPaperApi api;
    private final String worldId;
    private final MapWorld mapWorld;
    private final SimpleLayerProvider provider;

    private MarkerLayer(HoofprintPaperApi api, String worldId, MapWorld mapWorld, SimpleLayerProvider provider) {
        this.api = api;
        this.worldId = worldId;
        this.mapWorld = mapWorld;
        this.provider = provider;
    }

    static Optional<MarkerLayer> create(HoofprintPaperApi api, World world) {
        Optional<MapWorld> mapWorld = SquaremapProvider.get()
            .getWorldIfEnabled(BukkitAdapter.worldIdentifier(world));
        if (mapWorld.isEmpty()) {
            return Optional.empty();
        }
        SimpleLayerProvider provider = SimpleLayerProvider.builder("Hoofprint Markers")
            .defaultHidden(false)
            .showControls(true)
            .layerPriority(10)
            .zIndex(10)
            .build();
        MapWorld target = mapWorld.get();
        if (target.layerRegistry().hasEntry(LAYER_KEY)) {
            target.layerRegistry().unregister(LAYER_KEY);
        }
        target.layerRegistry().register(LAYER_KEY, provider);
        MarkerLayer layer = new MarkerLayer(api, world.getKey().toString(), target, provider);
        layer.sync();
        return Optional.of(layer);
    }

    String worldId() {
        return worldId;
    }

    void unregister() {
        if (mapWorld.layerRegistry().hasEntry(LAYER_KEY)) {
            mapWorld.layerRegistry().unregister(LAYER_KEY);
        }
    }

    /** Rebuild the whole layer from the store. */
    void sync() {
        provider.clearMarkers();
        for (Marker marker : api.markers(worldId)) {
            upsert(marker);
        }
    }

    /** Add or update one marker in this world's layer. */
    void upsert(Marker marker) {
        if (!marker.world().equals(worldId) || !visible(marker)) {
            return;
        }
        provider.addMarker(markerKey(marker), toSquaremapMarker(marker));
    }

    /** Remove one marker from this world's layer. */
    void remove(Marker marker) {
        provider.removeMarker(markerKey(marker));
    }

    private boolean visible(Marker marker) {
        return marker.isGlobal() || api.sharePlayerWaypoints();
    }

    private static Key markerKey(Marker marker) {
        // Squaremap keys allow only [a-zA-Z0-9._-]: UUIDs are fine, but
        // landmark ids contain ':' and may contain '/', so sanitise.
        String raw = marker.owner() + "_" + marker.id().getNamespace() + "_" + marker.id().getPath();
        return Key.of(raw.replaceAll("[^a-zA-Z0-9._-]", "_"));
    }

    private xyz.jpenilla.squaremap.api.marker.Marker toSquaremapMarker(Marker marker) {
        Color fill = new Color(marker.color());
        String label = label(marker);
        String coords = marker.x() + ", " + marker.y() + ", " + marker.z();
        String details = label + " — " + coords;
        if (!marker.lore().isEmpty()) {
            details += " — " + String.join(" | ", marker.lore());
        }
        MarkerOptions options = MarkerOptions.builder()
            .fill(true)
            .fillColor(fill)
            .fillOpacity(0.55)
            .stroke(true)
            .strokeColor(fill.darker())
            .strokeWeight(2)
            .clickTooltip(details)
            .hoverTooltip(label)
            .build();
        return xyz.jpenilla.squaremap.api.marker.Marker.circle(
                Point.of(marker.x() + 0.5, marker.z() + 0.5), RADIUS)
            .markerOptions(options);
    }

    private String label(Marker marker) {
        if (marker.isGlobal()) {
            return marker.name();
        }
        String ownerName = Bukkit.getOfflinePlayer(marker.owner()).getName();
        return marker.name() + " (" + (ownerName != null ? ownerName : "player") + ")";
    }
}
