package com.space_m.command;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.space_m.celestial.CelestialBody;
import com.space_m.dim.SpaceDimensions;
import com.space_m.item.SpaceWandD;
import com.space_m.travel.CelestialTeleporter;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;

/**
 * Abweichung (Nutzerwunsch): {@code /space} (Berechtigung 2) gibt es im Original nicht.
 * <ul>
 *   <li>{@code /space destroystar}: macht dasselbe wie {@code wand_d} schleichend in den Himmel
 *       ({@link SpaceWandD#toggleStar}): Sonne zerstoeren (Schwarzes Loch, {@code CBT_Destroyed} + {@code degas})
 *       bzw. beim zweiten Aufruf alles zuruecksetzen ("kidding"). Nicht im Orbit (dort setzt der Stab Beton).</li>
 *   <li>{@code /space tp <destination> [targets]}: portalloser Dimensionswechsel zu einem Himmelskoerper oder Orbit
 *       ueber {@link CelestialTeleporter} (sichere Landung am Boden bzw. Y=128 im Orbit, analog {@code wand_d}).</li>
 * </ul>
 */
public final class CommandSpace {
    private CommandSpace() {}

    private static final Map<String, ResourceKey<Level>> DESTINATIONS;
    static {
        Map<String, ResourceKey<Level>> map = new LinkedHashMap<>();
        map.put("kerbin", Level.OVERWORLD);
        map.put("orbit", SpaceDimensions.ORBIT);
        map.put("mun", SpaceDimensions.MUN);
        map.put("minmus", SpaceDimensions.MINMUS);
        map.put("duna", SpaceDimensions.DUNA);
        map.put("moho", SpaceDimensions.MOHO);
        map.put("dres", SpaceDimensions.DRES);
        map.put("eve", SpaceDimensions.EVE);
        map.put("ike", SpaceDimensions.IKE);
        map.put("laythe", SpaceDimensions.LAYTHE);
        map.put("tekto", SpaceDimensions.TEKTO);
        map.put("thatmo", SpaceDimensions.THATMO);
        DESTINATIONS = Collections.unmodifiableMap(map);
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("space")
                .requires(s -> s.hasPermission(2))
                .then(Commands.literal("destroystar")
                        .executes(c -> {
                            CommandSourceStack source = c.getSource();
                            ServerLevel level = source.getLevel();
                            if (CelestialBody.inOrbit(level)) {
                                source.sendFailure(Component.literal("Not available in orbit"));
                                return 0;
                            }
                            return SpaceWandD.toggleStar(level, source::sendSystemMessage) ? 1 : 0;
                        }))
                .then(Commands.literal("tp")
                        .then(Commands.argument("destination", StringArgumentType.word())
                                .suggests((ctx, builder) -> SharedSuggestionProvider.suggest(DESTINATIONS.keySet(), builder))
                                .executes(c -> tp(
                                        c.getSource(),
                                        StringArgumentType.getString(c, "destination"),
                                        List.of(c.getSource().getPlayerOrException())))
                                .then(Commands.argument("targets", EntityArgument.players())
                                        .executes(c -> tp(
                                                c.getSource(),
                                                StringArgumentType.getString(c, "destination"),
                                                EntityArgument.getPlayers(c, "targets")))))));
    }

    private static int tp(CommandSourceStack source, String destName, Collection<ServerPlayer> targets) {
        String key = destName.toLowerCase(Locale.ROOT);
        ResourceKey<Level> targetDim = DESTINATIONS.get(key);
        if (targetDim == null) {
            source.sendFailure(Component.literal("Unknown destination: " + destName));
            return 0;
        }

        ServerLevel targetLevel = source.getServer().getLevel(targetDim);
        if (targetLevel == null) {
            source.sendFailure(Component.literal("Dimension not loaded: " + targetDim.location()));
            return 0;
        }

        boolean orbit = SpaceDimensions.isOrbit(targetDim);
        int teleported = 0;
        for (ServerPlayer player : targets) {
            if (player.level().dimension().equals(targetDim)) {
                continue;
            }
            CelestialTeleporter.teleport(player, targetDim, player.getX(), orbit ? 128.0D : 300.0D, player.getZ(), !orbit);
            teleported++;
        }

        if (teleported == 0) {
            source.sendFailure(Component.literal(targets.size() == 1
                    ? targets.iterator().next().getScoreboardName() + " is already in " + key
                    : "All targets are already in " + key));
            return 0;
        }

        String msg = (teleported == 1 && targets.size() == 1)
                ? "Teleported " + targets.iterator().next().getScoreboardName() + " to " + key
                : "Teleported " + teleported + " player(s) to " + key;
        source.sendSuccess(() -> Component.literal(msg), true);
        return teleported;
    }
}
