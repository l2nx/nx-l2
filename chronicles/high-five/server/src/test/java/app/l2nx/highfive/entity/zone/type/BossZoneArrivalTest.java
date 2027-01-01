/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.zone.type;

import static app.l2nx.highfive.entity.zone.ZoneTestObjects.moveTo;
import static app.l2nx.highfive.entity.zone.ZoneTestObjects.player;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.time.Duration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

/** The client still loads: the player stands in the lair already, and the zone does not know it yet. */
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class BossZoneArrivalTest {
    private static final Duration TIME_OF_THE_LAIR = Duration.ofMinutes(30);
    private static final int SECONDS_TO_ARRIVE = 30;
    private static final Location BEFORE_THE_LAIR = new Location(1_000, 2_000, -300);

    private final Player player = player(268_500_001);
    private BossZone lair;

    @BeforeEach
    void setUp() {
        lair = BossZoneTest.bossZone();
        WorldLoopExtension.runInPass(
                () -> lair.setParameter("InvadeTime", String.valueOf(TIME_OF_THE_LAIR.toMillis())));
    }

    @Test
    void removeCharacter_shouldGiveTheTimeOfTheLair_toWhoLeavesTheGameBeforeItArrives() {
        letIn();
        leaveTheGame();

        WorldLoopExtension.passAfter(Duration.ofMinutes(10));

        assertThat(wayOut()).isNull();
    }

    @Test
    void removeCharacter_shouldGiveNoMoreThanTheTimeOfTheLair() {
        letIn();
        leaveTheGame();

        WorldLoopExtension.passAfter(Duration.ofMinutes(31));

        assertThat(wayOut()).isEqualTo(BEFORE_THE_LAIR);
    }

    @Test
    void removeCharacter_shouldGiveNoTime_whenTheEntryHasRunOutBefore() {
        letIn();
        WorldLoopExtension.passAfter(Duration.ofSeconds(SECONDS_TO_ARRIVE));

        leaveTheGame();

        assertThat(wayOut()).isEqualTo(BEFORE_THE_LAIR);
    }

    @Test
    void removeCharacter_shouldLeaveTheTimeToArrive_ofWhoLeavesTheGameElsewhere() {
        letIn();
        moveTo(player, 5_000, 5_000, 0);
        leaveTheGame();

        assertThat(wayOut()).isNull();
        WorldLoopExtension.passAfter(Duration.ofSeconds(SECONDS_TO_ARRIVE));
        assertThat(wayOut()).isEqualTo(BEFORE_THE_LAIR);
    }

    @Test
    void removeCharacter_shouldGiveNoTime_toWhomNobodyLetIn() {
        leaveTheGame();

        assertThat(wayOut()).isEqualTo(BEFORE_THE_LAIR);
    }

    private void letIn() {
        WorldLoopExtension.runInPass(() -> lair.allowPlayerEntry(player, SECONDS_TO_ARRIVE));
    }

    private void leaveTheGame() {
        when(player.isOnline()).thenReturn(false);
        WorldLoopExtension.runInPass(() -> lair.removeCharacter(player));
    }

    private Location wayOut() {
        return WorldLoopExtension.callInPass(() -> lair.wayOutAtEntry(player));
    }
}
