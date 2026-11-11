package garden.hestia.hoofprintpaper.surveyor;

import garden.hestia.hoofprintpaper.wire.Id;
import garden.hestia.hoofprintpaper.wire.Wire;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Slim equivalent of Surveyor's {@code PlayerSummary.OfflinePlayerSummary}
 * (folk.sisby.surveyor, LGPL-3.0-or-later): the per-player data sent in
 * {@code surveyor:s2c_group_changed} / {@code surveyor:s2c_group_updated}
 * so Hoofprint can draw live player dots. Wire format mirrors Surveyor
 * exactly: username string, dimension id, pos (3 doubles), yaw float,
 * online boolean — verified against golden captures.
 */
public record PlayerSummaryData(String username, Id dimension, double x, double y, double z, float yaw, boolean online) {

    public static void write(Wire.Writer out, PlayerSummaryData summary) {
        out.writeString(summary.username());
        out.writeId(summary.dimension());
        out.writeDouble(summary.x());
        out.writeDouble(summary.y());
        out.writeDouble(summary.z());
        out.writeFloat(summary.yaw());
        out.writeBoolean(summary.online());
    }

    public static PlayerSummaryData read(Wire.Reader in) {
        return new PlayerSummaryData(
            in.readString(),
            in.readId(),
            in.readDouble(),
            in.readDouble(),
            in.readDouble(),
            in.readFloat(),
            in.readBoolean()
        );
    }

    /** A VarInt-counted map of player UUID to summary, as group packets carry. */
    public static void writeMap(Wire.Writer out, Map<UUID, PlayerSummaryData> players) {
        out.writeVarInt(players.size());
        for (Map.Entry<UUID, PlayerSummaryData> entry : players.entrySet()) {
            out.writeUuid(entry.getKey());
            write(out, entry.getValue());
        }
    }

    public static Map<UUID, PlayerSummaryData> readMap(Wire.Reader in) {
        int size = in.readVarInt();
        Map<UUID, PlayerSummaryData> players = new LinkedHashMap<>();
        for (int i = 0; i < size; i++) {
            players.put(in.readUuid(), read(in));
        }
        return players;
    }

    /** Build from a Bukkit player without touching NMS player classes. */
    public static PlayerSummaryData of(org.bukkit.entity.Player player) {
        org.bukkit.Location loc = player.getLocation();
        return new PlayerSummaryData(
            player.getName(),
            Id.parse(player.getWorld().getKey().toString()),
            loc.getX(),
            loc.getY(),
            loc.getZ(),
            loc.getYaw(),
            true
        );
    }
}
