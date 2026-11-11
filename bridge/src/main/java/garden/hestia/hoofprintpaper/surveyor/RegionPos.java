package garden.hestia.hoofprintpaper.surveyor;

import java.util.BitSet;

/**
 * A Surveyor region position: a 32x32-chunk area, identified by region
 * coordinates (chunk >> 5). Pure Java — the old version borrowed Mojang's
 * {@code ChunkPos}/{@code BlockPos} for helpers the bridge never used.
 *
 * <p>Wire forms: as a string {@code "x,z"} (the map key in the
 * {@code chunks} landmark component) and as a packed long (x in the low
 * 32 bits, z in the high 32) in terrain packets.
 */
public record RegionPos(int x, int z) {
    public static final int CHUNK_POWER = 5;
    public static final int CHUNK_SIZE = 1 << CHUNK_POWER;
    public static final int CHUNK_AREA = CHUNK_SIZE * CHUNK_SIZE;

    public static final int BLOCK_POWER = 9;
    public static final int BLOCK_SIZE = 1 << BLOCK_POWER;

    public static int regionRelative(int xz) {
        return xz & (CHUNK_SIZE - 1);
    }

    public static int regionToChunk(int xz) {
        return xz << CHUNK_POWER;
    }

    public static int chunkToRegion(int xz) {
        return xz >> CHUNK_POWER;
    }

    public static int regionToBlock(int xz) {
        return xz << BLOCK_POWER;
    }

    public static int blockToRegion(int xz) {
        return xz >> BLOCK_POWER;
    }

    public static int chunkToBit(int relativeChunkX, int relativeChunkZ) {
        return (relativeChunkX << CHUNK_POWER) + relativeChunkZ;
    }

    public static BitSet chunkToBitSet(int chunkX, int chunkZ) {
        BitSet chunks = new BitSet(CHUNK_AREA);
        chunks.set(chunkToBit(regionRelative(chunkX), regionRelative(chunkZ)));
        return chunks;
    }

    public static int bitToX(int bit) {
        return bit >> CHUNK_POWER;
    }

    public static int bitToZ(int bit) {
        return bit & (CHUNK_SIZE - 1);
    }

    public static RegionPos of(long packed) {
        return new RegionPos((int) packed, (int) (packed >> 32));
    }

    public static RegionPos of(String pos) {
        String[] parts = pos.split(",", 2);
        if (parts.length != 2) throw new IllegalArgumentException("Bad region pos '" + pos + "'");
        return new RegionPos(Integer.parseInt(parts[0]), Integer.parseInt(parts[1]));
    }

    public static RegionPos ofChunk(int chunkX, int chunkZ) {
        return new RegionPos(chunkToRegion(chunkX), chunkToRegion(chunkZ));
    }

    @Override
    public String toString() {
        return x + "," + z;
    }

    public int chunkX() {
        return regionToChunk(x);
    }

    public int chunkZ() {
        return regionToChunk(z);
    }

    public int blockX() {
        return regionToBlock(x);
    }

    public int blockZ() {
        return regionToBlock(z);
    }

    public long toLong() {
        return ((long) x & 0xFFFFFFFFL) | (((long) z & 0xFFFFFFFFL) << 32);
    }
}
