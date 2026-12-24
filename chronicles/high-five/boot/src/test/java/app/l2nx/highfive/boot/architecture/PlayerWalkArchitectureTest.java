/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.boot.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import java.util.Collection;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

/**
 * What happens to one player must not cost more with every other one online. Who needs the players of a place asks the region,
 * the zone or the instance; who needs one asks {@code World.getPlayer} or {@code CharInfoTable}. The classes here walk all
 * of them today. The list may only get shorter.
 */
@AnalyzeClasses(packages = "app.l2nx.highfive", importOptions = ImportOption.DoNotIncludeTests.class)
class PlayerWalkArchitectureTest {
    private static final String WORLD = "app.l2nx.highfive.entity.World";
    private static final Set<String> ALL_PLAYERS = Set.of(
            "getPlayers", "getAllGoodPlayers", "getAllEvilPlayers", "forEachPlayerInMapRegion", "getVisibleObjects");

    private enum Reason {
        /** Everybody online is who it is for. */
        FOR_EVERYBODY,
        /**
         * Once in minutes or more, by the clock, by the end of an event or by a punishment. Even ten thousand players are a short walk,
         * so no index is kept up to date for it. Read in the code, not measured.
         */
        SELDOM,
        /** A game master or an operator asks for it. */
        STAFF,
        /** Off by default. */
        OPTION
    }

    // Names: the scripts are only on the runtime classpath of this module.
    private static final Map<Reason, Set<String>> WALK_ALL_PLAYERS = Map.of(
            Reason.FOR_EVERYBODY,
            Set.of(
                    "Shutdown",
                    "chat.OpenChannels",
                    "matching.RoomAnnouncements",
                    "partition.WorldLifecycle",
                    "replication.system.CrowdReplication",
                    "script.Scenes"),
            Reason.SELDOM,
            Set.of(
                    "entity.zone.type.NoPvPZone",
                    "handler.GroupChannels",
                    "managers.PrecautionaryRestartManager",
                    "managers.PremiumManager",
                    "managers.TerritoryWarManager",
                    "mechanics.punishment.PunishmentTask",
                    "mechanics.sevensigns.SevenSigns",
                    "mechanics.sevensigns.SevenSignsFestival",
                    "scripts.ai.others.CastleTeleporter.CastleTeleporter",
                    "scripts.events.SavingSanta.SavingSanta",
                    "scripts.quests.TerritoryWarScripts.TerritoryWarSuperClass",
                    "taskmanagers.GameTimeTaskManager",
                    // The timetable of five boats. Within 20,000 of a dock are some 7,000 cells of the world (counted,
                    // not measured): no
                    // shorter a walk.
                    "vehicle.BoatManager"),
            Reason.STAFF,
            Set.of(
                    "data.sql.CharacterAccessTable",
                    "scripts.handlers.chat.commands.admin.AdminCreateItem",
                    "scripts.handlers.chat.commands.admin.AdminEditChar",
                    "scripts.handlers.chat.commands.admin.AdminKick",
                    "scripts.handlers.chat.commands.admin.AdminOnline",
                    "scripts.handlers.chat.commands.admin.AdminPcCafePoints",
                    "scripts.handlers.chat.commands.admin.AdminServerInfo",
                    "scripts.handlers.chat.commands.admin.AdminSpawn"),
            Reason.OPTION,
            Set.of(
                    "entity.actor.PlayerWorldEntry",
                    "scripts.custom.FactionSystem.FactionSystem",
                    "scripts.handlers.bypass.npc.FindPvP"));

    @ArchTest
    static void walksOverAllPlayers_shouldNotSpread(JavaClasses classes) {
        final Set<String> listed = WALK_ALL_PLAYERS.values().stream()
                .flatMap(Collection::stream)
                .collect(Collectors.toCollection(TreeSet::new));
        final Set<String> found = classes.stream()
                .filter(PlayerWalkArchitectureTest::walksAllPlayers)
                .map(type -> type.getName().split("\\$")[0].substring("app.l2nx.highfive.".length()))
                .collect(Collectors.toCollection(TreeSet::new));

        final Set<String> added = new TreeSet<>(found);
        added.removeAll(listed);
        assertThat(added)
                .as("walk over all players: ask the region, the zone or an index instead")
                .isEmpty();
        listed.removeAll(found);
        assertThat(listed)
                .as("no longer walk over all players: take them off the list")
                .isEmpty();
    }

    /** By number of parameters: {@code World.getVisibleObjects(object, type)} is the view of one object. */
    private static boolean walksAllPlayers(JavaClass type) {
        return !type.getName().equals(WORLD)
                && type.getCodeUnitAccessesFromSelf().stream()
                        .anyMatch(access -> access.getTargetOwner().getName().equals(WORLD)
                                && ALL_PLAYERS.contains(access.getName())
                                && (!access.getName().equals("getVisibleObjects")
                                        || access.getTarget()
                                                .getRawParameterTypes()
                                                .isEmpty()));
    }
}
