package garden.hestia.hoofprintpaper;

import garden.hestia.hoofprintpaper.api.HoofprintPaperApi;
import garden.hestia.hoofprintpaper.commands.HoofprintPaperCommands;
import org.bukkit.plugin.ServicePriority;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.List;
import java.util.function.Consumer;

/**
 * HoofprintPaper: a Paper-side Surveyor landmark bridge.
 *
 * <p>Hoofprint itself is a client-only map screen; the markers it renders are
 * Surveyor landmarks. This plugin stores the server's markers and speaks
 * Surveyor's custom-payload protocol ({@code surveyor:*}) to clients running
 * Surveyor + Hoofprint, so the markers show up in-game, and it exposes the
 * same marker store to the HoofprintSquaremap addon for the web map.
 */
public final class HoofprintPaper extends JavaPlugin {
    private MarkerStore store;
    private SurveyorBridge bridge;
    private HoofprintPaperApi api;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        store = new MarkerStore(this);
        store.load();
        bridge = new SurveyorBridge(this, store);
        bridge.enable();
        api = new HoofprintPaperApi() {
            @Override
            public List<Marker> markers() {
                return List.copyOf(store.all());
            }

            @Override
            public List<Marker> markers(String world) {
                return store.inWorld(world);
            }

            @Override
            public void addMarkerChangeListener(Consumer<MarkerStore.MarkerChange> listener) {
                store.addListener(listener);
            }

            @Override
            public void removeMarkerChangeListener(Consumer<MarkerStore.MarkerChange> listener) {
                store.removeListener(listener);
            }

            @Override
            public boolean sharePlayerWaypoints() {
                return getConfig().getBoolean("share-player-waypoints", true);
            }
        };
        getServer().getServicesManager().register(HoofprintPaperApi.class, api, this, ServicePriority.Normal);
        HoofprintPaperCommands.register(this);
        getLogger().info("HoofprintPaper " + getDescription().getVersion() + " enabled (" + store.all().size() + " marker(s)).");
    }

    @Override
    public void onDisable() {
        if (bridge != null) bridge.disable();
        if (store != null) store.save();
        getServer().getServicesManager().unregister(HoofprintPaperApi.class, api);
        getLogger().info("HoofprintPaper disabled.");
    }

    public MarkerStore store() {
        return store;
    }

    public SurveyorBridge bridge() {
        return bridge;
    }

    public HoofprintPaperApi api() {
        return api;
    }
}
