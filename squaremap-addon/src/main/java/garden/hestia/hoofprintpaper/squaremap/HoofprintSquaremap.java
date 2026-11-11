package garden.hestia.hoofprintpaper.squaremap;

import garden.hestia.hoofprintpaper.MarkerStore;
import garden.hestia.hoofprintpaper.api.HoofprintPaperApi;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.world.WorldLoadEvent;
import org.bukkit.event.world.WorldUnloadEvent;
import org.bukkit.plugin.RegisteredServiceProvider;
import org.bukkit.plugin.java.JavaPlugin;
import xyz.jpenilla.squaremap.api.SquaremapProvider;

/**
 * HoofprintSquaremap: shows HoofprintPaper's server markers as a layer on
 * the Squaremap web map, one layer per world, kept in sync live as
 * markers are added, changed or removed.
 */
public final class HoofprintSquaremap extends JavaPlugin implements Listener {
    private HoofprintPaperApi api;
    private Consumer<MarkerStore.MarkerChange> changeListener;
    private final Map<String, MarkerLayer> layers = new HashMap<>();
    private boolean retryScheduled;

    @Override
    public void onEnable() {
        RegisteredServiceProvider<HoofprintPaperApi> provider =
            getServer().getServicesManager().getRegistration(HoofprintPaperApi.class);
        if (provider == null) {
            getLogger().severe("HoofprintPaper API not found; disabling. Make sure HoofprintPaper is installed.");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        api = provider.getProvider();
        getServer().getPluginManager().registerEvents(this, this);
        changeListener = change -> {
            MarkerLayer layer = layers.get(change.marker().world());
            if (layer == null) {
                return;
            }
            if (change.kind() == MarkerStore.Kind.REMOVED) {
                layer.remove(change.marker());
            } else {
                layer.upsert(change.marker());
            }
        };
        api.addMarkerChangeListener(changeListener);
        try {
            syncAllWorlds();
        } catch (IllegalStateException e) {
            // Squaremap API not loaded yet despite load: BEFORE; retry once.
            if (!retryScheduled) {
                retryScheduled = true;
                getLogger().warning("Squaremap API not ready yet; retrying in 5 seconds.");
                Bukkit.getScheduler().runTaskLater(this, this::syncAllWorlds, 100L);
            }
        }
        getLogger().info("HoofprintSquaremap enabled.");
    }

    @Override
    public void onDisable() {
        if (api != null && changeListener != null) {
            api.removeMarkerChangeListener(changeListener);
        }
        for (MarkerLayer layer : layers.values()) {
            try {
                layer.unregister();
            } catch (IllegalStateException ignored) {
                // Squaremap already gone; nothing to unregister.
            }
        }
        layers.clear();
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        registerWorld(event.getWorld());
    }

    @EventHandler
    public void onWorldUnload(WorldUnloadEvent event) {
        MarkerLayer layer = layers.remove(event.getWorld().getKey().toString());
        if (layer != null) {
            layer.unregister();
        }
    }

    private void syncAllWorlds() {
        for (World world : Bukkit.getWorlds()) {
            registerWorld(world);
        }
        getLogger().info("HoofprintSquaremap tracking " + layers.size() + " world(s).");
    }

    private void registerWorld(World world) {
        String worldId = world.getKey().toString();
        if (layers.containsKey(worldId)) {
            return;
        }
        Optional<MarkerLayer> layer = MarkerLayer.create(api, world);
        if (layer.isPresent()) {
            layers.put(worldId, layer.get());
        } else {
            getLogger().fine("World " + worldId + " is not enabled in Squaremap; no layer registered.");
        }
    }
}
