package garden.hestia.hoofprintpaper.surveyor;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Slim equivalent of Surveyor's {@code PlayerSummary.OfflinePlayerSummary}
 * (folk.sisby.surveyor, LGPL-3.0-or-later): the per-player data sent in
 * {@code surveyor:s2c_group_changed} / {@code surveyor:s2c_group_updated}
 * so Hoofprint can draw live player dots. Wire format mirrors Surveyor
 * exactly: username string, dimension resource key, pos (3 doubles),
 * yaw float, online boolean.
 */
public record PlayerSummaryData(String username, ResourceKey<Level> dimension, Vec3 pos, float yaw, boolean online) {

    public static void writeBuf(RegistryFriendlyByteBuf buf, PlayerSummaryData summary) {
        buf.writeUtf(summary.username());
        buf.writeResourceKey(summary.dimension());
        buf.writeDouble(summary.pos().x);
        buf.writeDouble(summary.pos().y);
        buf.writeDouble(summary.pos().z);
        buf.writeFloat(summary.yaw());
        buf.writeBoolean(summary.online());
    }

    public static PlayerSummaryData readBuf(RegistryFriendlyByteBuf buf) {
        return new PlayerSummaryData(
            buf.readUtf(),
            buf.readResourceKey(Registries.DIMENSION),
            new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble()),
            buf.readFloat(),
            buf.readBoolean()
        );
    }

    /** Build from a Bukkit player without touching NMS player classes. */
    public static PlayerSummaryData of(org.bukkit.entity.Player player) {
        org.bukkit.Location loc = player.getLocation();
        ResourceKey<Level> dim = ResourceKey.create(Registries.DIMENSION,
            Identifier.parse(player.getWorld().getKey().toString()));
        return new PlayerSummaryData(
            player.getName(),
            dim,
            new Vec3(loc.getX(), loc.getY(), loc.getZ()),
            loc.getYaw(),
            true
        );
    }

    /** Block position of the player, for convenience. */
    public BlockPos blockPos() {
        return BlockPos.containing(pos());
    }
}
