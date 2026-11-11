package garden.hestia.hoofprintpaper.surveyor;

import com.google.common.collect.HashBasedTable;
import com.google.common.collect.HashMultimap;
import com.google.common.collect.Multimap;
import com.google.common.collect.Table;
import garden.hestia.hoofprintpaper.surveyor.landmark.Landmark;
import garden.hestia.hoofprintpaper.surveyor.landmark.WorldLandmarksCodec;
import garden.hestia.hoofprintpaper.surveyor.landmark.component.LandmarkComponentTypes;
import garden.hestia.hoofprintpaper.surveyor.packet.C2SKnownLandmarksPacket;
import garden.hestia.hoofprintpaper.surveyor.packet.S2CGroupChangedPacket;
import garden.hestia.hoofprintpaper.surveyor.packet.S2CGroupUpdatedPacket;
import garden.hestia.hoofprintpaper.surveyor.packet.SyncLandmarksAddedPacket;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Round-trip tests for the vendored Surveyor codecs: encode a packet the
 * way the bridge sends it, decode it the way a client would, and assert
 * the landmark data survives byte-for-byte. This is the interop contract
 * with Fabric Surveyor, checked without a Fabric client.
 */
class LandmarkCodecTest {
    // Mojang's built-in registries only exist after bootstrap; without
    // this, BuiltInRegistries.<clinit> throws "Not bootstrapped". Item
    // holders also need their data components bound — a running server
    // does that while loading resources; without it, any ItemStack
    // construction or codec decode fails with "does not have components yet".
    // Binding every item's components needs full datapack loading (the
    // initializers reference trim materials, banner patterns, ...), so
    // this harness binds only the one item the tests use. A compass has
    // no default components, so EMPTY is exactly what a server would bind.
    private static final RegistryAccess REGISTRIES;

    static {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        net.minecraft.core.Holder.Reference<net.minecraft.world.item.Item> compass =
            (net.minecraft.core.Holder.Reference<net.minecraft.world.item.Item>)
                BuiltInRegistries.ITEM.wrapAsHolder(net.minecraft.world.item.Items.COMPASS);
        compass.bindComponents(net.minecraft.core.component.DataComponentMap.EMPTY);
        REGISTRIES = RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);
    }

    private static final ResourceKey<Level> OVERWORLD =
        ResourceKey.create(Registries.DIMENSION, Identifier.fromNamespaceAndPath("minecraft", "overworld"));

    @Test
    void colouredLandmarkRoundTrip() {
        Landmark landmark = Landmark.global(Identifier.fromNamespaceAndPath("hoofprintpaper", "spawn"), builder -> {
            builder.add(LandmarkComponentTypes.POS, new BlockPos(12, 64, -34));
            builder.add(LandmarkComponentTypes.NAME, Component.literal("Spawn"));
            builder.add(LandmarkComponentTypes.COLOR, 0xFF0000);
            return builder;
        });
        Table<UUID, Identifier, Landmark> table = HashBasedTable.create();
        table.put(landmark.owner(), landmark.id(), landmark);

        byte[] bytes = SurveyorProtocol.encode(new SyncLandmarksAddedPacket(OVERWORLD, table), REGISTRIES);
        SyncLandmarksAddedPacket decoded = SurveyorProtocol.decodeLandmarksAdded(bytes, REGISTRIES);

        assertEquals(OVERWORLD, decoded.dimension());
        assertEquals(1, decoded.landmarks().size());
        Landmark out = decoded.landmarks().get(landmark.owner(), landmark.id());
        assertEquals(new BlockPos(12, 64, -34), out.get(LandmarkComponentTypes.POS));
        assertEquals("Spawn", out.get(LandmarkComponentTypes.NAME).getString());
        assertEquals(0xFF0000, out.get(LandmarkComponentTypes.COLOR));
    }

    @Test
    void itemIconLandmarkRoundTrip() {
        Landmark landmark = Landmark.create(UUID.randomUUID(), Identifier.fromNamespaceAndPath("hoofprintpaper", "shop"), builder -> {
            builder.add(LandmarkComponentTypes.POS, new BlockPos(100, 70, 200));
            builder.add(LandmarkComponentTypes.NAME, Component.literal("Shop"));
            builder.add(LandmarkComponentTypes.STACK, new ItemStack(Items.COMPASS));
            return builder;
        });
        Table<UUID, Identifier, Landmark> table = HashBasedTable.create();
        table.put(landmark.owner(), landmark.id(), landmark);

        byte[] bytes = SurveyorProtocol.encode(new SyncLandmarksAddedPacket(OVERWORLD, table), REGISTRIES);
        SyncLandmarksAddedPacket decoded = SurveyorProtocol.decodeLandmarksAdded(bytes, REGISTRIES);

        Landmark out = decoded.landmarks().get(landmark.owner(), landmark.id());
        assertEquals(Items.COMPASS, out.get(LandmarkComponentTypes.STACK).getItem());
        assertEquals("Shop", out.get(LandmarkComponentTypes.NAME).getString());
    }

    @Test
    void loreAndMultipleLandmarksRoundTrip() {
        Table<UUID, Identifier, Landmark> table = HashBasedTable.create();
        for (int i = 0; i < 5; i++) {
            int idx = i;
            Landmark landmark = Landmark.global(Identifier.fromNamespaceAndPath("hoofprintpaper", "mark/" + idx), builder -> {
                builder.add(LandmarkComponentTypes.POS, new BlockPos(idx, 64, idx));
                builder.add(LandmarkComponentTypes.NAME, Component.literal("Mark " + idx));
                builder.add(LandmarkComponentTypes.LORE, List.of(Component.literal("line one"), Component.literal("line two")));
                builder.add(LandmarkComponentTypes.COLOR, idx);
                return builder;
            });
            table.put(landmark.owner(), landmark.id(), landmark);
        }

        byte[] bytes = SurveyorProtocol.encode(new SyncLandmarksAddedPacket(OVERWORLD, table), REGISTRIES);
        SyncLandmarksAddedPacket decoded = SurveyorProtocol.decodeLandmarksAdded(bytes, REGISTRIES);

        assertEquals(5, decoded.landmarks().size());
        Landmark out = decoded.landmarks().get(WorldLandmarksCodec.GLOBAL, Identifier.fromNamespaceAndPath("hoofprintpaper", "mark/3"));
        assertEquals(List.of("line one", "line two"),
            out.get(LandmarkComponentTypes.LORE).stream().map(Component::getString).toList());
    }

    @Test
    void knownLandmarksRoundTrip() {
        UUID player = UUID.randomUUID();
        Multimap<UUID, Identifier> known = HashMultimap.create();
        known.put(WorldLandmarksCodec.GLOBAL, Identifier.fromNamespaceAndPath("hoofprintpaper", "spawn"));
        known.put(player, Identifier.fromNamespaceAndPath("surveyor", "home"));

        byte[] bytes = SurveyorProtocol.encode(new C2SKnownLandmarksPacket(Map.of(OVERWORLD, known)), REGISTRIES);
        C2SKnownLandmarksPacket decoded = SurveyorProtocol.decodeKnownLandmarks(bytes, REGISTRIES);

        assertEquals(known, decoded.landmarks().get(OVERWORLD));
    }

    @Test
    void groupPacketsRoundTrip() {
        UUID a = UUID.randomUUID();
        UUID b = UUID.randomUUID();
        Map<UUID, PlayerSummaryData> players = Map.of(
            a, new PlayerSummaryData("Alice", OVERWORLD, new Vec3(1.5, 64, -2.5), 90.0f, true),
            b, new PlayerSummaryData("Bob", OVERWORLD, new Vec3(100, 70, 200), 0.0f, true)
        );

        byte[] changedBytes = SurveyorProtocol.encode(S2CGroupChangedPacket.ofPlayers(players), REGISTRIES);
        S2CGroupChangedPacket changed = SurveyorProtocol.decodeGroupChanged(changedBytes, REGISTRIES);
        assertEquals(2, changed.players().size());
        assertEquals("Alice", changed.players().get(a).username());
        assertEquals(1.5, changed.players().get(a).pos().x, 0.0001);
        assertTrue(changed.chunks().isEmpty());
        assertTrue(changed.starts().isEmpty());

        byte[] updatedBytes = SurveyorProtocol.encode(new S2CGroupUpdatedPacket(players), REGISTRIES);
        S2CGroupUpdatedPacket updated = SurveyorProtocol.decodeGroupUpdated(updatedBytes, REGISTRIES);
        assertEquals(2, updated.players().size());
        assertEquals("Bob", updated.players().get(b).username());
    }
}
