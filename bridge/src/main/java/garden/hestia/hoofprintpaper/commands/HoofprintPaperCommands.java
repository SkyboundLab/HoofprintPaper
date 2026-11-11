package garden.hestia.hoofprintpaper.commands;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import garden.hestia.hoofprintpaper.HoofprintPaper;
import garden.hestia.hoofprintpaper.Marker;
import garden.hestia.hoofprintpaper.MarkerStore;
import garden.hestia.hoofprintpaper.SurveyorBridge;
import garden.hestia.hoofprintpaper.surveyor.landmark.WorldLandmarksCodec;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.minecraft.resources.Identifier;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.World;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.List;

/**
 * {@code /hmarker} commands (Brigadier, via Paper's lifecycle events).
 * Admin commands need {@code hoofprintpaper.marker.admin} (op by default);
 * {@code list} and {@code debug} are available to everyone / admins.
 */
public final class HoofprintPaperCommands {
    private HoofprintPaperCommands() {
    }

    public static void register(HoofprintPaper plugin) {
        plugin.getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS, event -> {
            var registrar = event.registrar();
            registrar.register(
                Commands.literal("hmarker")
                    .then(Commands.literal("add")
                        .requires(src -> hasAdmin(src.getSender()))
                        .then(Commands.argument("name", StringArgumentType.string())
                            .then(Commands.argument("style", StringArgumentType.string())
                                .executes(ctx -> addHere(plugin, ctx, style(ctx))))
                            .executes(ctx -> addHere(plugin, ctx, null))))
                    .then(Commands.literal("addat")
                        .requires(src -> hasAdmin(src.getSender()))
                        .then(Commands.argument("name", StringArgumentType.string())
                            .then(Commands.argument("x", IntegerArgumentType.integer())
                                .then(Commands.argument("y", IntegerArgumentType.integer())
                                    .then(Commands.argument("z", IntegerArgumentType.integer())
                                        .then(Commands.argument("world", StringArgumentType.string())
                                            .then(Commands.argument("style", StringArgumentType.string())
                                                .executes(ctx -> addAt(plugin, ctx)))
                                            .executes(ctx -> addAt(plugin, ctx)))
                                        .executes(ctx -> addAt(plugin, ctx)))))))
                    .then(Commands.literal("remove")
                        .requires(src -> hasAdmin(src.getSender()))
                        .then(Commands.argument("id", StringArgumentType.string())
                            .suggests(idSuggestions(plugin))
                            .executes(ctx -> remove(plugin, ctx))))
                    .then(Commands.literal("list")
                        .then(Commands.argument("world", StringArgumentType.string())
                            .executes(ctx -> list(plugin, ctx)))
                        .executes(ctx -> list(plugin, ctx)))
                    .then(Commands.literal("reload")
                        .requires(src -> hasAdmin(src.getSender()))
                        .executes(ctx -> reload(plugin, ctx)))
                    .then(Commands.literal("debug")
                        .requires(src -> hasAdmin(src.getSender()))
                        .executes(ctx -> debug(plugin, ctx)))
                    .build(),
                "Manage Hoofprint/Surveyor server markers",
                List.of("hm")
            );
        });
    }

    private static boolean hasAdmin(CommandSender sender) {
        return sender.isOp() || sender.hasPermission(SurveyorBridge.PERM_MARKER_ADMIN);
    }

    private static String style(CommandContext<CommandSourceStack> ctx) {
        try {
            return ctx.getArgument("style", String.class);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    /**
     * Resolve a world argument to a dimension id. Bare names default to
     * the minecraft namespace ("the_nether"), and a Bukkit world name
     * ("world_the_nether") resolves to its dimension key. Returns null
     * when no loaded world matches.
     */
    private static String normalizeWorld(String raw) {
        String key = raw.contains(":") ? raw : "minecraft:" + raw;
        World byKey = Bukkit.getWorld(NamespacedKey.fromString(key));
        if (byKey != null) {
            return byKey.getKey().toString();
        }
        World byName = Bukkit.getWorld(raw);
        return byName == null ? null : byName.getKey().toString();
    }

    /** Parse a style: an item id renders as an item, anything else is a colour. */
    private static Marker styleMarker(HoofprintPaper plugin, String name, String world, int x, int y, int z, String style) {
        int color = 0xFFFFFF;
        String icon = null;
        if (style != null) {
            NamespacedKey key = NamespacedKey.fromString(style);
            boolean isItem = key != null && Registry.ITEM.get(key) != null;
            if (isItem) {
                icon = key.toString();
            } else {
                color = MarkerStore.parseColor(style, -1);
                if (color == -1) {
                    return null;
                }
            }
        }
        Identifier id = plugin.store().nextId(world, WorldLandmarksCodec.GLOBAL, name);
        return new Marker(id, WorldLandmarksCodec.GLOBAL, world, x, y, z, name, color, icon, List.of());
    }

    private static int addHere(HoofprintPaper plugin, CommandContext<CommandSourceStack> ctx, String style) {
        CommandSender sender = ctx.getSource().getSender();
        if (!(sender instanceof Player player)) {
            sender.sendMessage(Component.text("/hmarker add needs a player (use addat with coordinates from console).", NamedTextColor.RED));
            return 0;
        }
        Location loc = player.getLocation();
        String name = ctx.getArgument("name", String.class);
        String world = player.getWorld().getKey().toString();
        Marker marker = styleMarker(plugin, name, world, loc.getBlockX(), loc.getBlockY(), loc.getBlockZ(), style);
        if (marker == null) {
            sender.sendMessage(Component.text("Unknown style '" + style + "'. Use a colour (#RRGGBB, a dye name like red, or a decimal) or an item id (minecraft:compass).", NamedTextColor.RED));
            return 0;
        }
        return add(plugin, sender, marker);
    }

    private static int addAt(HoofprintPaper plugin, CommandContext<CommandSourceStack> ctx) {
        CommandSender sender = ctx.getSource().getSender();
        String name = ctx.getArgument("name", String.class);
        int x = ctx.getArgument("x", Integer.class);
        int y = ctx.getArgument("y", Integer.class);
        int z = ctx.getArgument("z", Integer.class);
        String rawWorld = "minecraft:overworld";
        try {
            rawWorld = ctx.getArgument("world", String.class);
        } catch (IllegalArgumentException ignored) {
        }
        String world = normalizeWorld(rawWorld);
        if (world == null) {
            sender.sendMessage(Component.text("No loaded world '" + rawWorld + "'.", NamedTextColor.RED));
            return 0;
        }
        String style = style(ctx);
        Marker marker = styleMarker(plugin, name, world, x, y, z, style);
        if (marker == null) {
            sender.sendMessage(Component.text("Unknown style '" + style + "'. Use a colour (#RRGGBB, a dye name like red, or a decimal) or an item id (minecraft:compass).", NamedTextColor.RED));
            return 0;
        }
        return add(plugin, sender, marker);
    }

    private static int add(HoofprintPaper plugin, CommandSender sender, Marker marker) {
        plugin.store().put(marker);
        plugin.store().save();
        plugin.bridge().broadcastMarker(marker);
        sender.sendMessage(Component.text("Added marker ", NamedTextColor.GREEN)
            .append(Component.text(marker.id().toString(), NamedTextColor.AQUA))
            .append(Component.text(" '" + marker.name() + "' at " + marker.x() + ", " + marker.y() + ", " + marker.z() + " in " + marker.world() + ".", NamedTextColor.GREEN)));
        return 1;
    }

    private static int remove(HoofprintPaper plugin, CommandContext<CommandSourceStack> ctx) {
        CommandSender sender = ctx.getSource().getSender();
        String idString = ctx.getArgument("id", String.class);
        Identifier id;
        try {
            id = Identifier.parse(idString);
        } catch (Exception e) {
            sender.sendMessage(Component.text("Bad marker id '" + idString + "'.", NamedTextColor.RED));
            return 0;
        }
        Marker found = null;
        for (Marker marker : plugin.store().all()) {
            // Exact id ("hoofprintpaper:spawn") or bare path ("spawn").
            if (marker.id().equals(id) || (!idString.contains(":") && marker.id().getPath().equals(idString))) {
                found = marker;
                break;
            }
        }
        if (found == null) {
            sender.sendMessage(Component.text("No marker '" + idString + "'. See /hmarker list.", NamedTextColor.RED));
            return 0;
        }
        plugin.store().remove(found.world(), found.owner(), found.id());
        plugin.store().save();
        plugin.bridge().broadcastMarkerRemoval(found);
        sender.sendMessage(Component.text("Removed marker ", NamedTextColor.GREEN)
            .append(Component.text(found.id().toString(), NamedTextColor.AQUA))
            .append(Component.text(" '" + found.name() + "'.", NamedTextColor.GREEN)));
        return 1;
    }

    private static int list(HoofprintPaper plugin, CommandContext<CommandSourceStack> ctx) {
        CommandSender sender = ctx.getSource().getSender();
        String world = null;
        try {
            world = ctx.getArgument("world", String.class);
        } catch (IllegalArgumentException ignored) {
        }
        if (world != null) {
            world = normalizeWorld(world);
            if (world == null) {
                sender.sendMessage(Component.text("No loaded world.", NamedTextColor.RED));
                return 0;
            }
        }
        List<Marker> markers = world == null ? List.copyOf(plugin.store().all()) : plugin.store().inWorld(world);
        if (markers.isEmpty()) {
            sender.sendMessage(Component.text(world == null ? "No markers yet. Add one with /hmarker add <name>." : "No markers in " + world + ".", NamedTextColor.YELLOW));
            return 1;
        }
        sender.sendMessage(Component.text("Markers (" + markers.size() + "):", NamedTextColor.GOLD));
        for (Marker marker : markers) {
            sender.sendMessage(Component.text("  " + marker.id() + " ", NamedTextColor.AQUA)
                .append(Component.text("'" + marker.name() + "' ", NamedTextColor.WHITE))
                .append(Component.text(marker.x() + ", " + marker.y() + ", " + marker.z() + " " + marker.world() + (marker.isGlobal() ? "" : " (waypoint)"), NamedTextColor.GRAY)));
        }
        return 1;
    }

    private static int reload(HoofprintPaper plugin, CommandContext<CommandSourceStack> ctx) {
        plugin.reloadConfig();
        plugin.store().load();
        ctx.getSource().getSender().sendMessage(Component.text("HoofprintPaper reloaded: " + plugin.store().all().size() + " marker(s).", NamedTextColor.GREEN));
        return 1;
    }

    private static int debug(HoofprintPaper plugin, CommandContext<CommandSourceStack> ctx) {
        CommandSender sender = ctx.getSource().getSender();
        sender.sendMessage(Component.text("HoofprintPaper " + plugin.getDescription().getVersion(), NamedTextColor.GOLD));
        sender.sendMessage(Component.text("  Markers: " + plugin.store().all().size() + " (" + String.join(", ", plugin.bridge().knownWorlds()) + ")", NamedTextColor.GRAY));
        sender.sendMessage(Component.text("  Surveyor clients online: " + plugin.bridge().surveyorClientCount(), NamedTextColor.GRAY));
        for (Player player : plugin.bridge().surveyorClients()) {
            sender.sendMessage(Component.text("    - " + player.getName(), NamedTextColor.GRAY));
        }
        sender.sendMessage(Component.text("  position-ticks=" + plugin.getConfig().getInt("position-ticks")
            + " share-player-waypoints=" + plugin.getConfig().getBoolean("share-player-waypoints")
            + " share-player-positions=" + plugin.getConfig().getBoolean("share-player-positions"), NamedTextColor.GRAY));
        return 1;
    }

    private static SuggestionProvider<CommandSourceStack> idSuggestions(HoofprintPaper plugin) {
        return (ctx, builder) -> {
            for (String id : plugin.store().ids()) {
                if (id.startsWith(builder.getRemainingLowerCase())) builder.suggest(id);
            }
            return builder.buildFuture();
        };
    }
}
