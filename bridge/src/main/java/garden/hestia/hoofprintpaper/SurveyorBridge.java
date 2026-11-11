package garden.hestia.hoofprintpaper;

import com.google.common.collect.HashBasedTable;
import com.google.common.collect.HashMultimap;
import com.google.common.collect.Multimap;
import com.google.common.collect.Table;
import garden.hestia.hoofprintpaper.surveyor.PlayerSummaryData;
import garden.hestia.hoofprintpaper.surveyor.SurveyorProtocol;
import garden.hestia.hoofprintpaper.surveyor.landmark.Landmark;
import garden.hestia.hoofprintpaper.surveyor.landmark.WorldLandmarksCodec;
import garden.hestia.hoofprintpaper.surveyor.packet.C2SKnownLandmarksPacket;
import garden.hestia.hoofprintpaper.surveyor.packet.S2CGroupAmendedPacket;
import garden.hestia.hoofprintpaper.surveyor.packet.S2CGroupChangedPacket;
import garden.hestia.hoofprintpaper.surveyor.packet.S2CGroupUpdatedPacket;
import garden.hestia.hoofprintpaper.surveyor.packet.SurveyorPacket;
import garden.hestia.hoofprintpaper.surveyor.packet.SyncLandmarksAddedPacket;
import garden.hestia.hoofprintpaper.surveyor.packet.SyncLandmarksRemovedPacket;
import garden.hestia.hoofprintpaper.surveyor.packet.SyncLandmarksRequestedPacket;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRegisterChannelEvent;
import org.bukkit.event.player.PlayerUnregisterChannelEvent;
import org.bukkit.plugin.messaging.PluginMessageListener;
import org.bukkit.plugin.messaging.PluginMessageListenerRegistration;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The Surveyor wire bridge: registers the {@code surveyor:*} plugin
 * channels, answers the client's known-data sync, accepts client-created
 * waypoints, and keeps live player positions flowing so Hoofprint draws
 * player dots.
 *
 * <p>Join flow mirrors Surveyor's server: the client sends
 * {@code c2s_known_landmarks} on connect by itself; the bridge answers
 * with the landmarks the client lacks and removals for keys the server
 * no longer has. {@code s2c_group_changed} is what populates the client's
 * group (friends) — without it, no player dots render — so it is sent on
 * join (and on quit, refreshed for the remaining players).
 */
public final class SurveyorBridge implements PluginMessageListener, Listener {
    public static final String PERM_MARKER_ADMIN = "hoofprintpaper.marker.admin";

    private final HoofprintPaper plugin;
    private final MarkerStore store;
    private final Set<UUID> surveyorClients = ConcurrentHashMap.newKeySet();
    private final Set<UUID> groupChangedSent = ConcurrentHashMap.newKeySet();
    private final List<PluginMessageListenerRegistration> channelRegistrations = new ArrayList<>();
    private Map<UUID, PlayerSummaryData> lastSentPositions = Map.of();
    private int positionTaskId = -1;

    public SurveyorBridge(HoofprintPaper plugin, MarkerStore store) {
        this.plugin = plugin;
        this.store = store;
    }

    public void enable() {
        for (String channel : SurveyorProtocol.ALL_CHANNELS) {
            channelRegistrations.add(Bukkit.getMessenger().registerIncomingPluginChannel(plugin, channel, this));
            Bukkit.getMessenger().registerOutgoingPluginChannel(plugin, channel);
        }
        Bukkit.getPluginManager().registerEvents(this, plugin);
        int ticks = Math.max(1, plugin.getConfig().getInt("position-ticks", 20));
        positionTaskId = Bukkit.getScheduler().runTaskTimer(plugin, this::tickPositions, ticks, ticks).getTaskId();
        plugin.getLogger().info("Surveyor bridge enabled on " + SurveyorProtocol.ALL_CHANNELS.size() + " channels.");
    }

    public void disable() {
        if (positionTaskId != -1) {
            Bukkit.getScheduler().cancelTask(positionTaskId);
            positionTaskId = -1;
        }
        for (String channel : SurveyorProtocol.ALL_CHANNELS) {
            Bukkit.getMessenger().unregisterIncomingPluginChannel(plugin, channel);
        }
        channelRegistrations.clear();
        Bukkit.getMessenger().unregisterOutgoingPluginChannel(plugin);
        surveyorClients.clear();
        groupChangedSent.clear();
    }

    public boolean isSurveyorClient(Player player) {
        return surveyorClients.contains(player.getUniqueId());
    }

    public Collection<Player> surveyorClients() {
        List<Player> out = new ArrayList<>();
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (isSurveyorClient(player)) out.add(player);
        }
        return out;
    }

    public int surveyorClientCount() {
        return surveyorClients.size();
    }

    // ---------------------------------------------------------------- events

    @EventHandler
    public void onRegisterChannel(PlayerRegisterChannelEvent event) {
        if (!event.getChannel().startsWith("surveyor:")) return;
        Player player = event.getPlayer();
        if (surveyorClients.add(player.getUniqueId())) {
            plugin.getLogger().info(player.getName() + " is running Surveyor (registered " + event.getChannel() + ").");
        }
        if (event.getChannel().equals(SurveyorProtocol.CHANNEL_KNOWN_LANDMARKS)
            && !groupChangedSent.contains(player.getUniqueId())) {
            // Give the client a moment to finish registering all channels.
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (player.isOnline() && isSurveyorClient(player)) sendGroupChanged(player);
            }, 10L);
        }
    }

    @EventHandler
    public void onUnregisterChannel(PlayerUnregisterChannelEvent event) {
        if (!event.getChannel().startsWith("surveyor:")) return;
        Player player = event.getPlayer();
        // Only drop the client when no surveyor channel remains registered.
        if (player.getListeningPluginChannels().stream().noneMatch(c -> c.startsWith("surveyor:"))) {
            surveyorClients.remove(player.getUniqueId());
            groupChangedSent.remove(player.getUniqueId());
        }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (!player.isOnline() || !isSurveyorClient(player)) return;
            sendGroupChanged(player);
            broadcastGroupAmended(player);
            sendGroupUpdated();
        }, 20L);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        UUID uuid = event.getPlayer().getUniqueId();
        boolean wasClient = surveyorClients.remove(uuid);
        groupChangedSent.remove(uuid);
        if (!wasClient) return;
        // Refresh the group for everyone still online so the quitter drops out.
        Bukkit.getScheduler().runTaskLater(plugin, this::broadcastGroupChanged, 5L);
    }

    // ------------------------------------------------------- incoming packets

    @Override
    public void onPluginMessageReceived(String channel, Player player, byte[] bytes) {
        surveyorClients.add(player.getUniqueId());
        RegistryAccess registries = SurveyorProtocol.registryAccess();
        try {
            switch (channel) {
                case SurveyorProtocol.CHANNEL_KNOWN_LANDMARKS ->
                    handleKnownLandmarks(player, SurveyorProtocol.decodeKnownLandmarks(bytes, registries));
                case SurveyorProtocol.CHANNEL_LANDMARKS_ADDED ->
                    handleClientAdded(player, SurveyorProtocol.decodeLandmarksAdded(bytes, registries));
                case SurveyorProtocol.CHANNEL_LANDMARKS_REMOVED ->
                    handleClientRemoved(player, SurveyorProtocol.decodeLandmarksRemoved(bytes, registries));
                case SurveyorProtocol.CHANNEL_LANDMARKS_REQUESTED ->
                    handleClientRequested(player, SurveyorProtocol.decodeLandmarksRequested(bytes, registries));
                case SurveyorProtocol.CHANNEL_KNOWN_TERRAIN, SurveyorProtocol.CHANNEL_KNOWN_STRUCTURES -> {
                    // Terrain/structure sync is out of scope; Hoofprint renders
                    // terrain from the client's own local exploration.
                    if (plugin.getConfig().getBoolean("debug-packets", false)) {
                        plugin.getLogger().info("Ignoring " + channel + " from " + player.getName() + " (terrain/structure sync not implemented).");
                    }
                }
                default -> {
                    if (plugin.getConfig().getBoolean("debug-packets", false)) {
                        plugin.getLogger().info("Ignoring unknown surveyor channel " + channel + " from " + player.getName() + ".");
                    }
                }
            }
        } catch (Exception e) {
            plugin.getLogger().warning("Failed to handle " + channel + " from " + player.getName() + ": " + e.getMessage());
        }
        // The client's connect() sends known-data with no server trigger;
        // make sure group state follows so friends/positions render.
        if (!groupChangedSent.contains(player.getUniqueId())) {
            sendGroupChanged(player);
        }
    }

    private void handleKnownLandmarks(Player player, C2SKnownLandmarksPacket packet) {
        for (Map.Entry<ResourceKey<Level>, Multimap<UUID, Identifier>> entry : packet.landmarks().entrySet()) {
            String world = entry.getKey().identifier().toString();
            Table<UUID, Identifier, Landmark> serverTable = landmarkTable(world, player);
            Multimap<UUID, Identifier> known = entry.getValue();

            // Landmarks the server has that the client lacks -> send them.
            Table<UUID, Identifier, Landmark> missing = HashBasedTable.create();
            for (Table.Cell<UUID, Identifier, Landmark> cell : serverTable.cellSet()) {
                if (!known.containsEntry(cell.getRowKey(), cell.getColumnKey())) {
                    missing.put(cell.getRowKey(), cell.getColumnKey(), cell.getValue());
                }
            }
            if (!missing.isEmpty()) {
                SurveyorProtocol.send(plugin, player, new SyncLandmarksAddedPacket(entry.getKey(), missing));
            }

            // Keys the client knows that the server doesn't (or may not see):
            // - the client's own waypoints -> ask for the full data (backup).
            // - anything else -> tell the client to drop it.
            Multimap<UUID, Identifier> stale = HashMultimap.create();
            Multimap<UUID, Identifier> request = HashMultimap.create();
            for (Map.Entry<UUID, Identifier> knownEntry : known.entries()) {
                UUID owner = knownEntry.getKey();
                Identifier id = knownEntry.getValue();
                if (serverTable.contains(owner, id)) continue;
                if (owner.equals(player.getUniqueId())) {
                    request.put(owner, id);
                } else {
                    stale.put(owner, id);
                }
            }
            if (!stale.isEmpty()) {
                SurveyorProtocol.send(plugin, player, new SyncLandmarksRemovedPacket(entry.getKey(), stale));
            }
            if (!request.isEmpty()) {
                SurveyorProtocol.send(plugin, player, new SyncLandmarksRequestedPacket(entry.getKey(), request));
            }
        }
        if (plugin.getConfig().getBoolean("debug-packets", false)) {
            plugin.getLogger().info("Known-landmarks sync from " + player.getName() + " (" + packet.landmarks().size() + " dimension(s)).");
        }
    }

    private void handleClientAdded(Player player, SyncLandmarksAddedPacket packet) {
        String world = packet.dimension().identifier().toString();
        List<Marker> accepted = new ArrayList<>();
        for (Table.Cell<UUID, Identifier, Landmark> cell : packet.landmarks().cellSet()) {
            Landmark landmark = cell.getValue();
            if (!canEditLandmark(player, landmark.owner())) {
                plugin.getLogger().info("Rejected landmark " + landmark.id() + " from " + player.getName() + " (no permission for owner " + landmark.owner() + ").");
                continue;
            }
            Marker marker = Marker.fromLandmark(landmark, world);
            store.put(marker);
            accepted.add(marker);
        }
        if (!accepted.isEmpty()) {
            store.save();
            broadcastLandmarksAdded(packet.dimension(), accepted, player);
        }
    }

    private void handleClientRemoved(Player player, SyncLandmarksRemovedPacket packet) {
        String world = packet.dimension().identifier().toString();
        List<Marker> removed = new ArrayList<>();
        for (Map.Entry<UUID, Identifier> entry : packet.landmarks().entries()) {
            UUID owner = entry.getKey();
            Identifier id = entry.getValue();
            if (!canEditLandmark(player, owner)) {
                plugin.getLogger().info("Rejected landmark removal " + id + " from " + player.getName() + " (no permission for owner " + owner + ").");
                continue;
            }
            store.get(world, owner, id).ifPresent(removed::add);
            store.remove(world, owner, id);
        }
        if (!removed.isEmpty()) {
            store.save();
            broadcastLandmarksRemoved(packet.dimension(), removed, player);
        }
    }

    private void handleClientRequested(Player player, SyncLandmarksRequestedPacket packet) {
        String world = packet.dimension().identifier().toString();
        Table<UUID, Identifier, Landmark> table = HashBasedTable.create();
        for (Map.Entry<UUID, Identifier> entry : packet.landmarks().entries()) {
            store.get(world, entry.getKey(), entry.getValue())
                .filter(marker -> isVisibleTo(marker, player))
                .map(Marker::toLandmark)
                .ifPresent(landmark -> table.put(entry.getKey(), entry.getValue(), landmark));
        }
        if (!table.isEmpty()) {
            SurveyorProtocol.send(plugin, player, new SyncLandmarksAddedPacket(packet.dimension(), table));
        }
    }

    // ------------------------------------------------------------ visibility

    private boolean shareWaypoints() {
        return plugin.getConfig().getBoolean("share-player-waypoints", true);
    }

    private boolean sharePositions() {
        return plugin.getConfig().getBoolean("share-player-positions", true);
    }

    /** Which markers this player may see (Surveyor GROUP semantics). */
    private boolean isVisibleTo(Marker marker, Player viewer) {
        if (marker.isGlobal()) return true;
        if (marker.owner().equals(viewer.getUniqueId())) return true;
        return shareWaypoints();
    }

    private boolean canEditLandmark(Player player, UUID owner) {
        if (owner.equals(WorldLandmarksCodec.GLOBAL)) {
            return player.isOp() || player.hasPermission(PERM_MARKER_ADMIN);
        }
        return owner.equals(player.getUniqueId()) || player.isOp() || player.hasPermission(PERM_MARKER_ADMIN);
    }

    /** The landmark table for one dimension, filtered to what this player may see. */
    private Table<UUID, Identifier, Landmark> landmarkTable(String world, Player viewer) {
        Table<UUID, Identifier, Landmark> table = HashBasedTable.create();
        for (Marker marker : store.inWorld(world)) {
            if (isVisibleTo(marker, viewer)) {
                table.put(marker.owner(), marker.id(), marker.toLandmark());
            }
        }
        return table;
    }

    // ------------------------------------------------------------ outgoing

    /** Broadcast markers an admin added via command, or the bridge reloaded. */
    public void broadcastMarker(Marker marker) {
        ResourceKey<Level> dim = dimKey(marker.world());
        Table<UUID, Identifier, Landmark> table = HashBasedTable.create();
        table.put(marker.owner(), marker.id(), marker.toLandmark());
        SyncLandmarksAddedPacket packet = new SyncLandmarksAddedPacket(dim, table);
        for (Player recipient : surveyorClients()) {
            if (isVisibleTo(marker, recipient)) SurveyorProtocol.send(plugin, recipient, packet);
        }
    }

    /** Broadcast a marker removal (command or client delete). */
    public void broadcastMarkerRemoval(Marker marker) {
        ResourceKey<Level> dim = dimKey(marker.world());
        SyncLandmarksRemovedPacket packet = SyncLandmarksRemovedPacket.of(dim, marker.owner(), marker.id());
        for (Player recipient : surveyorClients()) {
            if (isVisibleTo(marker, recipient)) SurveyorProtocol.send(plugin, recipient, packet);
        }
    }

    private void broadcastLandmarksAdded(ResourceKey<Level> dim, List<Marker> markers, Player sender) {
        Table<UUID, Identifier, Landmark> table = HashBasedTable.create();
        for (Marker marker : markers) table.put(marker.owner(), marker.id(), marker.toLandmark());
        SyncLandmarksAddedPacket packet = new SyncLandmarksAddedPacket(dim, table);
        for (Player recipient : surveyorClients()) {
            if (recipient.equals(sender)) continue;
            // Only send markers this recipient may see.
            Table<UUID, Identifier, Landmark> visible = HashBasedTable.create();
            for (Marker marker : markers) {
                if (isVisibleTo(marker, recipient)) visible.put(marker.owner(), marker.id(), marker.toLandmark());
            }
            if (!visible.isEmpty()) SurveyorProtocol.send(plugin, recipient, new SyncLandmarksAddedPacket(dim, visible));
        }
    }

    private void broadcastLandmarksRemoved(ResourceKey<Level> dim, List<Marker> markers, Player sender) {
        for (Player recipient : surveyorClients()) {
            if (recipient.equals(sender)) continue;
            Multimap<UUID, Identifier> removed = HashMultimap.create();
            for (Marker marker : markers) {
                if (isVisibleTo(marker, recipient)) removed.put(marker.owner(), marker.id());
            }
            if (!removed.isEmpty()) SurveyorProtocol.send(plugin, recipient, new SyncLandmarksRemovedPacket(dim, removed));
        }
    }

    public void sendGroupChanged(Player player) {
        Map<UUID, PlayerSummaryData> players = currentSummaries(player);
        SurveyorProtocol.send(plugin, player, S2CGroupChangedPacket.ofPlayers(players));
        groupChangedSent.add(player.getUniqueId());
    }

    public void broadcastGroupChanged() {
        for (Player player : surveyorClients()) sendGroupChanged(player);
    }

    private void broadcastGroupAmended(Player newPlayer) {
        S2CGroupAmendedPacket packet = new S2CGroupAmendedPacket(newPlayer.getUniqueId());
        for (Player recipient : surveyorClients()) {
            if (!recipient.equals(newPlayer)) SurveyorProtocol.send(plugin, recipient, packet);
        }
    }

    /** Live position update for every Surveyor client. */
    public void sendGroupUpdated() {
        if (!sharePositions() || surveyorClients().isEmpty()) return;
        Map<UUID, PlayerSummaryData> players = currentSummaries(null);
        if (players.isEmpty()) return;
        S2CGroupUpdatedPacket packet = new S2CGroupUpdatedPacket(players);
        for (Player recipient : surveyorClients()) SurveyorProtocol.send(plugin, recipient, packet);
    }

    private void tickPositions() {
        if (!sharePositions() || surveyorClients().isEmpty()) return;
        Map<UUID, PlayerSummaryData> current = currentSummaries(null);
        if (!current.equals(lastSentPositions)) {
            lastSentPositions = current;
            S2CGroupUpdatedPacket packet = new S2CGroupUpdatedPacket(current);
            for (Player recipient : surveyorClients()) SurveyorProtocol.send(plugin, recipient, packet);
        }
    }

    /**
     * Player summaries for the group. When positions are off, only the
     * recipient themselves is included (so friends = self, no dots).
     */
    private Map<UUID, PlayerSummaryData> currentSummaries(Player recipient) {
        Map<UUID, PlayerSummaryData> out = new HashMap<>();
        if (!sharePositions()) {
            if (recipient != null) out.put(recipient.getUniqueId(), PlayerSummaryData.of(recipient));
            return out;
        }
        for (Player player : Bukkit.getOnlinePlayers()) {
            out.put(player.getUniqueId(), PlayerSummaryData.of(player));
        }
        return out;
    }

    private static ResourceKey<Level> dimKey(String world) {
        return ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION, Identifier.parse(world));
    }

    /** All distinct dimension ids the store has markers in. */
    public Set<String> knownWorlds() {
        Set<String> worlds = new HashSet<>();
        for (Marker marker : store.all()) worlds.add(marker.world());
        return worlds;
    }
}
