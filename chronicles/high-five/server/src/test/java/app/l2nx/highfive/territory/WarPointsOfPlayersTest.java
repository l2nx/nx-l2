/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.territory;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.entity.WorldTestObjects;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.territory.model.WarPoints;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class WarPointsOfPlayersTest {
    private static final Instant WAR = Instant.parse("2026-12-19T19:00:00Z");
    private static final int GLUDIO = 81;
    private static final int DION = 82;

    private final Player player = WorldTestObjects.player(1);

    @BeforeEach
    void comeWithoutPoints() {
        WorldLoopExtension.runInPass(() -> WarPointsOfPlayers.take(player));
    }

    private void has(WarPoints points) {
        WorldLoopExtension.runInPass(() -> WarPoints.KEY.attach(player, points));
    }

    private int badges(Instant war) {
        return WorldLoopExtension.<Integer>callInPass(() -> WarPointsOfPlayers.badgesOf(player, war));
    }

    @ParameterizedTest(name = "{0} minutes, {1} quests, {2} players, {3} NPCs, {4} catapults, {5} wards: {6}")
    @CsvSource({
        "9, 5, 200, 9, 9, 9, 0",
        "10, 0, 0, 0, 0, 0, 1",
        "79, 0, 0, 0, 0, 0, 7",
        "120, 0, 0, 0, 0, 0, 7",
        "10, 2, 0, 0, 0, 0, 15",
        "10, 0, 9, 0, 0, 0, 1",
        "10, 0, 49, 0, 0, 0, 5",
        "10, 0, 50, 0, 0, 0, 6",
        "10, 0, 63, 0, 0, 0, 6",
        "10, 0, 64, 0, 0, 0, 7",
        "10, 0, 119, 0, 0, 0, 10",
        "10, 0, 120, 0, 0, 0, 11",
        "10, 0, 900, 0, 0, 0, 11",
        "10, 0, 0, 4, 0, 0, 5",
        "10, 0, 0, 0, 3, 0, 7",
        "10, 0, 0, 0, 0, 1, 6",
        "10, 0, 0, 0, 0, 3, 6"
    })
    void badges_shouldCountEachKindByItsOwnRule(
            int minutes, int quests, int players, int npcs, int catapults, int wards, int badges) {
        has(WarPoints.builder()
                .warStartedAt(WAR)
                .territoryId(GLUDIO)
                .minutes(minutes)
                .quests(quests)
                .playerKills(players)
                .npcKills(npcs)
                .catapultKills(catapults)
                .wards(wards)
                .build());

        assertThat(badges(WAR)).isEqualTo(badges);
    }

    @Test
    void points_shouldCountEachKindApart_forTheTerritoryOfTheFirst() {
        final WarPoints actual = WorldLoopExtension.callInPass(() -> {
            WarPointsOfPlayers.add(player, WAR, GLUDIO, WarPoint.QUEST);
            WarPoint[] others = WarPoint.values();
            for (int i = 0; i < others.length; i++) {
                for (int times = 0; times <= i; times++) {
                    WarPointsOfPlayers.add(player, WAR, DION, others[i]);
                }
            }
            return WarPoints.KEY.require(player);
        });

        assertThat(actual)
                .isEqualTo(WarPoints.builder()
                        .warStartedAt(WAR)
                        .territoryId(GLUDIO)
                        .playerKills(1)
                        .quests(3)
                        .npcKills(3)
                        .catapultKills(4)
                        .wards(5)
                        .minutes(6)
                        .build());
    }

    @Test
    void points_shouldBeginAnew_inTheNextWar() {
        has(WarPoints.builder()
                .warStartedAt(WAR)
                .territoryId(GLUDIO)
                .minutes(120)
                .build());
        final Instant next = WAR.plus(Duration.ofDays(14));

        assertThat(badges(next)).isZero();
        WorldLoopExtension.runInPass(() -> WarPointsOfPlayers.add(player, next, DION, WarPoint.MINUTE_IN_THE_GAME));

        assertThat(WorldLoopExtension.<WarPoints>callInPass(() -> WarPoints.KEY.require(player)))
                .isEqualTo(WarPoints.builder()
                        .warStartedAt(next)
                        .territoryId(DION)
                        .minutes(1)
                        .build());
    }

    @Test
    void points_shouldBeGone_onceTheyAreTaken() {
        has(WarPoints.builder()
                .warStartedAt(WAR)
                .territoryId(GLUDIO)
                .minutes(120)
                .build());

        WorldLoopExtension.runInPass(() -> WarPointsOfPlayers.take(player));

        assertThat(badges(WAR)).isZero();
        assertThat(WorldLoopExtension.<Integer>callInPass(() -> WarPointsOfPlayers.territoryOf(player, WAR)))
                .isZero();
    }
}
