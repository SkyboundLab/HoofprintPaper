package garden.hestia.hoofprintpaper.surveyor;

import garden.hestia.hoofprintpaper.surveyor.landmark.Landmark;
import garden.hestia.hoofprintpaper.surveyor.packet.C2SKnownLandmarksPacket;
import garden.hestia.hoofprintpaper.surveyor.packet.S2CGroupAmendedPacket;
import garden.hestia.hoofprintpaper.surveyor.packet.S2CGroupChangedPacket;
import garden.hestia.hoofprintpaper.surveyor.packet.S2CGroupUpdatedPacket;
import garden.hestia.hoofprintpaper.surveyor.packet.SyncLandmarksAddedPacket;
import garden.hestia.hoofprintpaper.surveyor.packet.SyncLandmarksRemovedPacket;
import garden.hestia.hoofprintpaper.surveyor.packet.SyncLandmarksRequestedPacket;
import garden.hestia.hoofprintpaper.wire.Id;

import java.io.IOException;
import java.io.InputStream;
import java.util.BitSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Compatibility with the bytes Surveyor itself produces: every golden
 * file under {@code src/test/resources/golden/} was captured from the
 * old NMS (DFU-codec) implementation, which encoded exactly what a
 * Fabric Surveyor server/client sends. The NMS-free codecs must decode
 * those bytes to the same values — that is the proof the rewrite still
 * speaks Surveyor's protocol.
 *
 * <p>Note what this does <em>not</em> assert: byte-identical re-encoding.
 * NBT compound entry order is not part of the protocol (the client
 * decodes compounds into maps), and the old encoder's order was DFU's
 * internal hash order. What matters is that the values, tag types and
 * packet framing match — which these tests pin down.
 */
class GoldenCompatibilityTest {
    private static final Id OVERWORLD = Id.of("minecraft", "overworld");
    private static final Id NETHER = Id.of("minecraft", "the_nether");
    private static final UUID GLOBAL = Landmark.GLOBAL;
    private static final UUID PLAYER_A = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final UUID PLAYER_B = UUID.fromString("22222222-2222-2222-2222-222222222222");

    private static byte[] golden(String name) throws IOException {
        try (InputStream in = GoldenCompatibilityTest.class.getResourceAsStream("/golden/" + name + ".bin")) {
            return Objects.requireNonNull(in, "missing golden " + name).readAllBytes();
        }
    }

    @Test
    void colouredLandmarkGolden() throws Exception {
        SyncLandmarksAddedPacket packet = SyncLandmarksAddedPacket.decode(golden("added-coloured"));
        assertEquals(OVERWORLD, packet.dimension());
        assertEquals(1, packet.landmarks().size());
        Landmark out = packet.landmarks().get(GLOBAL, Id.of("hoofprintpaper", "spawn"));
        assertArrayEquals(new int[]{12, 64, -34}, out.pos());
        assertEquals("Spawn", out.name());
        assertEquals(0xFF0000, out.color());
        // Re-encoding the decoded values decodes back to the same values.
        Landmark again = SyncLandmarksAddedPacket.decode(
            new SyncLandmarksAddedPacket(packet.dimension(), packet.landmarks()).encode())
            .landmarks().get(GLOBAL, Id.of("hoofprintpaper", "spawn"));
        assertEquals("Spawn", again.name());
        assertEquals(0xFF0000, again.color());
    }

    @Test
    void itemLandmarkGolden() throws Exception {
        SyncLandmarksAddedPacket packet = SyncLandmarksAddedPacket.decode(golden("added-item"));
        Landmark out = packet.landmarks().get(PLAYER_A, Id.of("hoofprintpaper", "shop"));
        assertArrayEquals(new int[]{100, 70, 200}, out.pos());
        assertEquals("Shop", out.name());
        assertEquals("minecraft:compass", out.stackItem());
    }

    @Test
    void loreLandmarksGolden() throws Exception {
        SyncLandmarksAddedPacket packet = SyncLandmarksAddedPacket.decode(golden("added-lore5"));
        assertEquals(5, packet.landmarks().size());
        Landmark out = packet.landmarks().get(GLOBAL, Id.of("hoofprintpaper", "mark/3"));
        assertEquals(List.of("line one", "line two"), out.lore());
        assertEquals(3, out.color());
        assertEquals("Mark 3", out.name());
    }

    @Test
    void everythingGolden() throws Exception {
        SyncLandmarksAddedPacket packet = SyncLandmarksAddedPacket.decode(golden("added-everything"));
        assertEquals(NETHER, packet.dimension());
        Landmark out = packet.landmarks().get(GLOBAL, Id.of("hoofprintpaper", "all"));
        assertArrayEquals(new int[]{-7, 63, 12345}, out.pos());
        assertEquals("All \"quoted\" \\ name", out.name());
        assertEquals(List.of("lore one"), out.lore());
        assertEquals(0x00FF7F, out.color());
        assertEquals(123456789L, out.time());
        assertEquals(-42, out.seed());
        assertArrayEquals(new int[]{1, 2, 3, 4, 5, 6}, out.box());
        assertEquals("minecraft:compass", out.stackItem());
        BitSet bits = new BitSet();
        bits.set(0);
        bits.set(5);
        bits.set(300);
        assertEquals(Map.of(new RegionPos(2, -3), bits), out.chunks());
    }

    @Test
    void emptyAddedGolden() throws Exception {
        SyncLandmarksAddedPacket packet = SyncLandmarksAddedPacket.decode(golden("added-empty"));
        assertEquals(OVERWORLD, packet.dimension());
        assertTrue(packet.landmarks().isEmpty());
    }

    @Test
    void knownLandmarksGolden() throws Exception {
        C2SKnownLandmarksPacket packet = C2SKnownLandmarksPacket.decode(golden("known-landmarks"));
        assertEquals(1, packet.landmarks().size());
        assertTrue(packet.landmarks().get(OVERWORLD).containsEntry(GLOBAL, Id.of("hoofprintpaper", "spawn")));
        assertTrue(packet.landmarks().get(OVERWORLD).containsEntry(PLAYER_A, Id.of("surveyor", "home")));
    }

    @Test
    void removedAndRequestedGolden() throws Exception {
        SyncLandmarksRemovedPacket removed = SyncLandmarksRemovedPacket.decode(golden("removed"));
        assertEquals(OVERWORLD, removed.dimension());
        assertTrue(removed.landmarks().containsEntry(GLOBAL, Id.of("hoofprintpaper", "spawn")));
        assertTrue(removed.landmarks().containsEntry(PLAYER_A, Id.of("surveyor", "home")));

        SyncLandmarksRequestedPacket requested = SyncLandmarksRequestedPacket.decode(golden("requested"));
        assertEquals(removed.landmarks(), requested.landmarks());
    }

    @Test
    void groupChangedGolden() throws Exception {
        S2CGroupChangedPacket packet = S2CGroupChangedPacket.decode(golden("group-changed"));
        assertEquals(2, packet.players().size());
        PlayerSummaryData alice = packet.players().get(PLAYER_A);
        assertEquals("Alice", alice.username());
        assertEquals(OVERWORLD, alice.dimension());
        assertEquals(1.5, alice.x(), 0.0001);
        assertEquals(64.0, alice.y(), 0.0001);
        assertEquals(-2.5, alice.z(), 0.0001);
        assertEquals(90.0f, alice.yaw(), 0.0001f);
        assertTrue(alice.online());
        PlayerSummaryData bob = packet.players().get(PLAYER_B);
        assertEquals("Bob", bob.username());
        assertEquals(NETHER, bob.dimension());
        assertEquals(100.0, bob.x(), 0.0001);
        assertTrue(!bob.online());
        assertTrue(packet.chunks().isEmpty());
        assertTrue(packet.starts().isEmpty());
    }

    @Test
    void groupUpdatedGolden() throws Exception {
        S2CGroupUpdatedPacket packet = S2CGroupUpdatedPacket.decode(golden("group-updated"));
        assertEquals(2, packet.players().size());
        assertEquals("Alice", packet.players().get(PLAYER_A).username());
        assertEquals("Bob", packet.players().get(PLAYER_B).username());
    }

    @Test
    void groupAmendedGolden() throws Exception {
        S2CGroupAmendedPacket packet = S2CGroupAmendedPacket.decode(golden("group-amended"));
        assertEquals(PLAYER_A, packet.player());
    }

    @Test
    void groupChangedEmptyGolden() throws Exception {
        S2CGroupChangedPacket packet = S2CGroupChangedPacket.decode(golden("group-changed-empty"));
        assertTrue(packet.players().isEmpty());
        assertTrue(packet.chunks().isEmpty());
        assertTrue(packet.starts().isEmpty());
    }
}
