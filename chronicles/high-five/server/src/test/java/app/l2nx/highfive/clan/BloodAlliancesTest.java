/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.clan;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.item.HeldItems;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class BloodAlliancesTest {
    private static final int BLOOD_ALLIANCE = 9911;

    private final HeldItems items = new HeldItems();
    private final Player lord = items.player(80, 20, 1_000);
    private final Clan clan = mock(Clan.class);
    private final BloodAlliances alliances = new BloodAlliances(new Items());

    @BeforeEach
    void lordOfAClan() {
        items.template(BLOOD_ALLIANCE, "is_stackable", true);
        when(lord.getClan()).thenReturn(clan);
    }

    @AfterEach
    void close() {
        items.close();
    }

    @Test
    void handOut_shouldGiveAllOfThemAndCountAnew_inOneMove() {
        final boolean[] moving = new boolean[1];
        when(clan.getBloodAllianceCount()).thenReturn(3);
        doAnswer(_ -> moving[0] = WorldPartition.writeBehind().isMoving())
                .when(clan)
                .resetBloodAllianceCount();

        assertThat(WorldLoopExtension.<Boolean>callInPass(() -> alliances.handOut(lord)))
                .isTrue();

        assertThat(WorldLoopExtension.<Long>callInPass(
                        () -> lord.getInventory().getInventoryItemCount(BLOOD_ALLIANCE, -1)))
                .isEqualTo(3);
        assertThat(moving[0]).isTrue();
    }

    @Test
    void handOut_shouldDoNothing_whenTheClanHasNone() {
        assertThat(WorldLoopExtension.<Boolean>callInPass(() -> alliances.handOut(lord)))
                .isFalse();

        verify(clan, never()).resetBloodAllianceCount();
    }
}
