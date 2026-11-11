package garden.hestia.hoofprintpaper.api;

import garden.hestia.hoofprintpaper.Marker;
import garden.hestia.hoofprintpaper.MarkerStore;

import java.util.List;
import java.util.function.Consumer;

/**
 * Public API of HoofprintPaper, exposed through Bukkit's ServicesManager
 * for other plugins (e.g. the HoofprintSquaremap addon) to read the
 * marker store and follow changes without touching markers.yml.
 */
public interface HoofprintPaperApi {
    /** All markers, in all dimensions. */
    List<Marker> markers();

    /** Markers in one dimension (e.g. {@code minecraft:overworld}). */
    List<Marker> markers(String world);

    /** Listen for marker additions, removals and changes. */
    void addMarkerChangeListener(Consumer<MarkerStore.MarkerChange> listener);

    /** Stop listening for marker changes. */
    void removeMarkerChangeListener(Consumer<MarkerStore.MarkerChange> listener);

    /** Whether player waypoints are shared at all (config {@code share-player-waypoints}). */
    boolean sharePlayerWaypoints();
}
