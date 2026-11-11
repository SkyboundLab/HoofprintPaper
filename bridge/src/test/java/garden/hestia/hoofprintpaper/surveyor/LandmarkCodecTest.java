package garden.hestia.hoofprintpaper.surveyor;

import com.google.common.collect.HashBasedTable;
import com.google.common.collect.HashMultimap;
import com.google.common.collect.Multimap;
import com.google.common.collect.Table;
import garden.hestia.hoofprintpaper.Marker;
import garden.hestia.hoofprintpaper.surveyor.landmark.Landmark;
import garden.hestia.hoofprintpaper.surveyor.landmark.LandmarkWire;
import garden.hestia.hoofprintpaper.surveyor.packet.C2SKnownLandmarksPacket;
import garden.hestia.hoofprintpaper.surveyor.packet.S2CGroupAmendedPacket;
import garden.hestia.hoofprintpaper.surveyor.packet.S2CGroupChangedPacket;
import garden.hestia.hoofprintpaper.surveyor.packet.S2CGroupUpdatedPacket;
import garden.hestia.hoofprintpaper.surveyor.packet.SyncLandmarksAddedPacket;
import garden.hestia.hoofprintpaper.surveyor.packet.SyncLandmarksRemovedPacket;
import garden.hestia.hoofprintpaper.surveyor.packet.SyncLandmarksRequestedPacket;
import garden.hestia.hoofprintpaper.wire.Id;
import garden.hestia.hoofprintpaper.wire.Nbt;

import java.util.BitSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Round-trip tests for the hand-written Surveyor wire codecs: encode a
 * packet the way the bridge sends it, decode it the way a client would,
 * and assert the landmark data survives. This is the interop contract
 * with Fabric Surveyor, checked without a Fabric client — and without
 * any NMS: these tests run on plain paper-api + JUnit.
 */
class LandmarkCodecTest {
    private static final Id OVERWORLD = Id.of("minecraft", "overworld");
    private static final Id NETHER = Id.of("minecraft", "the_nether");
    private static final UUID GLOBAL = Landmark.GLOBAL;
    private static final UUID PLAYER_A = UUID.fromString("11111111-1111-1111-1111-111111111111");

    private static Marker marker(Id id, UUID owner, int x, int y, int z, String name, int color, String icon, List<String> lore) {
        return new Marker(id, owner, "minecraft:overworld", x, y, z, name, color, icon, lore);
    }

    @Test
    void colouredLandmarkRoundTrip() {
        Marker marker = marker(Id.of("hoofprintpaper", "spawn"), GLOBAL, 12, 64, -34, "Spawn", 0xFF0000, null, List.of());
        Table<UUID, Id, Landmark> table = HashBasedTable.create();
        table.put(marker.owner(), marker.id(), marker.toLandmark());

        byte[] bytes = new SyncLandmarksAddedPacket(OVERWORLD, table).encode();
        SyncLandmarksAddedPacket decoded = SyncLandmarksAddedPacket.decode(bytes);

        assertEquals(OVERWORLD, decoded.dimension());
        assertEquals(1, decoded.landmarks().size());
        Landmark out = decoded.landmarks().get(GLOBAL, Id.of("hoofprintpaper", "spawn"));
        assertArrayEquals(new int[]{12, 64, -34}, out.pos());
        assertEquals("Spawn", out.name());
        assertEquals(0xFF0000, out.color());
    }

    @Test
    void itemIconLandmarkRoundTrip() {
        Marker marker = marker(Id.of("hoofprintpaper", "shop"), PLAYER_A, 100, 70, 200, "Shop", 0xFFFFFF, "minecraft:compass", List.of());
        Table<UUID, Id, Landmark> table = HashBasedTable.create();
        table.put(marker.owner(), marker.id(), marker.toLandmark());

        byte[] bytes = new SyncLandmarksAddedPacket(OVERWORLD, table).encode();
        SyncLandmarksAddedPacket decoded = SyncLandmarksAddedPacket.decode(bytes);

        Landmark out = decoded.landmarks().get(PLAYER_A, Id.of("hoofprintpaper", "shop"));
        assertEquals("minecraft:compass", out.stackItem());
        assertEquals("Shop", out.name());
    }

    @Test
    void loreAndMultipleLandmarksRoundTrip() {
        Table<UUID, Id, Landmark> table = HashBasedTable.create();
        for (int i = 0; i < 5; i++) {
            Marker marker = marker(Id.of("hoofprintpaper", "mark/" + i), GLOBAL, i, 64, i,
                "Mark " + i, i, null, List.of("line one", "line two"));
            table.put(marker.owner(), marker.id(), marker.toLandmark());
        }

        byte[] bytes = new SyncLandmarksAddedPacket(OVERWORLD, table).encode();
        SyncLandmarksAddedPacket decoded = SyncLandmarksAddedPacket.decode(bytes);

        assertEquals(5, decoded.landmarks().size());
        Landmark out = decoded.landmarks().get(GLOBAL, Id.of("hoofprintpaper", "mark/3"));
        assertEquals(List.of("line one", "line two"), out.lore());
    }

    @Test
    void everyComponentTypeRoundTrip() {
        BitSet bits = new BitSet();
        bits.set(0);
        bits.set(5);
        bits.set(300);
        Map<String, Nbt.Tag> components = new LinkedHashMap<>();
        components.put(Landmark.POS, LandmarkWire.posTag(-7, 63, 12345));
        components.put(Landmark.NAME, LandmarkWire.nameTag("All \"quoted\" \\ name"));
        components.put(Landmark.LORE, LandmarkWire.loreTag(List.of("lore one")));
        components.put(Landmark.COLOR, LandmarkWire.colorTag(0x00FF7F));
        components.put(Landmark.TIME, LandmarkWire.timeTag(123456789L));
        components.put(Landmark.SEED, LandmarkWire.seedTag(-42));
        components.put(Landmark.BOX, LandmarkWire.boxTag(1, 2, 3, 4, 5, 6));
        components.put(Landmark.STACK, LandmarkWire.stackTag("minecraft:compass"));
        components.put(Landmark.CHUNKS, LandmarkWire.chunksTag(Map.of(new RegionPos(2, -3), bits)));
        Landmark everything = Landmark.global(Id.of("hoofprintpaper", "all"), components);
        Table<UUID, Id, Landmark> table = HashBasedTable.create();
        table.put(everything.owner(), everything.id(), everything);

        byte[] bytes = new SyncLandmarksAddedPacket(NETHER, table).encode();
        SyncLandmarksAddedPacket decoded = SyncLandmarksAddedPacket.decode(bytes);

        assertEquals(NETHER, decoded.dimension());
        Landmark out = decoded.landmarks().get(GLOBAL, Id.of("hoofprintpaper", "all"));
        assertArrayEquals(new int[]{-7, 63, 12345}, out.pos());
        assertEquals("All \"quoted\" \\ name", out.name());
        assertEquals(List.of("lore one"), out.lore());
        assertEquals(0x00FF7F, out.color());
        assertEquals(123456789L, out.time());
        assertEquals(-42, out.seed());
        assertArrayEquals(new int[]{1, 2, 3, 4, 5, 6}, out.box());
        assertEquals("minecraft:compass", out.stackItem());
        assertEquals(Map.of(new RegionPos(2, -3), bits), out.chunks());
    }

    @Test
    void styledNameDecodesToText() {
        // A styled component encodes as a compound {text, bold, ...};
        // the reader takes its "text" field.
        Nbt.CompoundTag styled = new Nbt.CompoundTag();
        styled.put("text", new Nbt.StringTag("Hi"));
        styled.put("bold", new Nbt.ByteTag((byte) 1));
        Map<String, Nbt.Tag> components = new LinkedHashMap<>();
        components.put(Landmark.POS, LandmarkWire.posTag(0, 64, 0));
        components.put(Landmark.NAME, styled);
        Landmark landmark = Landmark.global(Id.of("hoofprintpaper", "styled"), components);
        Table<UUID, Id, Landmark> table = HashBasedTable.create();
        table.put(landmark.owner(), landmark.id(), landmark);

        Landmark out = SyncLandmarksAddedPacket.decode(
            new SyncLandmarksAddedPacket(OVERWORLD, table).encode())
            .landmarks().get(GLOBAL, Id.of("hoofprintpaper", "styled"));
        assertEquals("Hi", out.name());
    }

    @Test
    void unknownComponentRoundTripsVerbatim() {
        Map<String, Nbt.Tag> components = new LinkedHashMap<>();
        components.put(Landmark.POS, LandmarkWire.posTag(1, 2, 3));
        components.put(Landmark.NAME, LandmarkWire.nameTag("Mystery"));
        components.put("surveyor:future_thing", new Nbt.CompoundTag(Map.of("answer", new Nbt.IntTag(42))));
        Landmark landmark = Landmark.global(Id.of("hoofprintpaper", "mystery"), components);
        Table<UUID, Id, Landmark> table = HashBasedTable.create();
        table.put(landmark.owner(), landmark.id(), landmark);

        Landmark out = SyncLandmarksAddedPacket.decode(
            new SyncLandmarksAddedPacket(OVERWORLD, table).encode())
            .landmarks().get(GLOBAL, Id.of("hoofprintpaper", "mystery"));
        assertEquals("Mystery", out.name());
        assertTrue(out.contains("surveyor:future_thing"));
        Nbt.Tag future = out.components().get("surveyor:future_thing");
        assertTrue(future instanceof Nbt.CompoundTag);
        assertEquals(42, ((Nbt.CompoundTag) future).get("answer") instanceof Nbt.IntTag i ? i.value() : -1);
    }

    @Test
    void knownLandmarksRoundTrip() {
        Multimap<UUID, Id> known = HashMultimap.create();
        known.put(GLOBAL, Id.of("hoofprintpaper", "spawn"));
        known.put(PLAYER_A, Id.of("surveyor", "home"));

        byte[] bytes = new C2SKnownLandmarksPacket(Map.of(OVERWORLD, known)).encode();
        C2SKnownLandmarksPacket decoded = C2SKnownLandmarksPacket.decode(bytes);

        assertEquals(known, decoded.landmarks().get(OVERWORLD));
    }

    @Test
    void removedAndRequestedRoundTrip() {
        Multimap<UUID, Id> keys = HashMultimap.create();
        keys.put(GLOBAL, Id.of("hoofprintpaper", "spawn"));
        keys.put(PLAYER_A, Id.of("surveyor", "home"));

        SyncLandmarksRemovedPacket removed = SyncLandmarksRemovedPacket.decode(
            new SyncLandmarksRemovedPacket(OVERWORLD, keys).encode());
        assertEquals(OVERWORLD, removed.dimension());
        assertEquals(keys, removed.landmarks());

        SyncLandmarksRequestedPacket requested = SyncLandmarksRequestedPacket.decode(
            new SyncLandmarksRequestedPacket(OVERWORLD, keys).encode());
        assertEquals(keys, requested.landmarks());
    }

    @Test
    void groupPacketsRoundTrip() {
        UUID b = UUID.fromString("22222222-2222-2222-2222-222222222222");
        Map<UUID, PlayerSummaryData> players = Map.of(
            PLAYER_A, new PlayerSummaryData("Alice", OVERWORLD, 1.5, 64, -2.5, 90.0f, true),
            b, new PlayerSummaryData("Bob", NETHER, 100, 70, 200, 0.0f, false)
        );

        S2CGroupChangedPacket changed = S2CGroupChangedPacket.decode(
            S2CGroupChangedPacket.ofPlayers(players).encode());
        assertEquals(2, changed.players().size());
        assertEquals("Alice", changed.players().get(PLAYER_A).username());
        assertEquals(1.5, changed.players().get(PLAYER_A).x(), 0.0001);
        assertEquals(90.0f, changed.players().get(PLAYER_A).yaw(), 0.0001f);
        assertTrue(changed.chunks().isEmpty());
        assertTrue(changed.starts().isEmpty());
        assertEquals("Bob", changed.players().get(b).username());
        assertEquals(NETHER, changed.players().get(b).dimension());

        S2CGroupUpdatedPacket updated = S2CGroupUpdatedPacket.decode(
            new S2CGroupUpdatedPacket(players).encode());
        assertEquals(2, updated.players().size());
        assertEquals("Bob", updated.players().get(b).username());

        S2CGroupAmendedPacket amended = S2CGroupAmendedPacket.decode(
            new S2CGroupAmendedPacket(PLAYER_A).encode());
        assertEquals(PLAYER_A, amended.player());
    }

    @Test
    void groupChangedWithTerrainAndStructuresRoundTrip() {
        BitSet bits = new BitSet();
        bits.set(3);
        Table<Id, RegionPos, BitSet> chunks = HashBasedTable.create();
        chunks.put(OVERWORLD, new RegionPos(1, -1), bits);
        Table<Id, Id, Set<Long>> starts = HashBasedTable.create();
        starts.put(OVERWORLD, Id.of("minecraft", "village_plains"), Set.of(12345L, -6789L));
        Map<UUID, PlayerSummaryData> players = Map.of(
            PLAYER_A, new PlayerSummaryData("Alice", OVERWORLD, 0, 64, 0, 0f, true));

        S2CGroupChangedPacket decoded = S2CGroupChangedPacket.decode(
            new S2CGroupChangedPacket(players, chunks, starts).encode());
        assertEquals(bits, decoded.chunks().get(OVERWORLD, new RegionPos(1, -1)));
        assertEquals(Set.of(12345L, -6789L), decoded.starts().get(OVERWORLD, Id.of("minecraft", "village_plains")));
    }

    @Test
    void markerConvertsToAndFromLandmark() {
        Marker marker = marker(Id.of("hoofprintpaper", "spawn"), GLOBAL, 12, 64, -34, "Spawn", 0xFF0000, null, List.of("a", "b"));
        Marker back = Marker.fromLandmark(marker.toLandmark(), "minecraft:overworld");
        assertEquals(marker, back);

        Marker icon = marker(Id.of("hoofprintpaper", "shop"), PLAYER_A, 1, 2, 3, "Shop", 0xFFFFFF, "minecraft:compass", List.of());
        assertEquals(icon, Marker.fromLandmark(icon.toLandmark(), "minecraft:overworld"));
    }
}
