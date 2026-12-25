/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.clan;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.fame.Fame;
import app.l2nx.highfive.fame.FameSettings;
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
@ResourceLock("GameSettings.FAME")
class ClanReputationTest {
    private static final int BLOOD_OATH = 9910;

    private final HeldItems items = new HeldItems();
    private final Player member = items.player(80, 20, 1_000);
    private final Clan clan = mock(Clan.class);
    private final ClanReputation reputation = new ClanReputation(new Items());
    private final boolean[] moving = new boolean[1];
    private final ChangedSetting<FameSettings> mostFame = ChangedSetting.of(GameSettings.FAME, "most=1000");

    @BeforeEach
    void memberWithTenOathsAndFame() {
        when(member.getClan()).thenReturn(clan);
        WorldLoopExtension.runInPass(() -> Fame.set(member, 1_000));
        doAnswer(_ -> moving[0] = WorldPartition.writeBehind().isMoving())
                .when(clan)
                .addReputationScore(anyInt());
        WorldLoopExtension.runInPass(
                () -> items.hold(member.getInventory(), items.template(BLOOD_OATH, "is_stackable", true), 10));
    }

    @AfterEach
    void close() {
        mostFame.close();
        items.close();
    }

    private int fame() {
        return WorldLoopExtension.<Integer>callInPass(() -> Fame.of(member));
    }

    private long oaths() {
        return WorldLoopExtension.<Long>callInPass(() -> member.getInventory().getInventoryItemCount(BLOOD_OATH, -1));
    }

    @Test
    void buyWithItems_shouldTakeThemAndAddReputation_inOneMove() {
        assertThat(WorldLoopExtension.<Boolean>callInPass(() -> reputation.buyWithItems(member, BLOOD_OATH, 10, 200)))
                .isTrue();

        assertThat(oaths()).isZero();
        verify(clan).addReputationScore(200);
        assertThat(moving[0]).isTrue();
    }

    @Test
    void buyWithItems_shouldChangeNothing_whenOneIsMissing() {
        assertThat(WorldLoopExtension.<Boolean>callInPass(() -> reputation.buyWithItems(member, BLOOD_OATH, 11, 200)))
                .isFalse();

        assertThat(oaths()).isEqualTo(10);
        verify(clan, never()).addReputationScore(anyInt());
    }

    @Test
    void buyWithFame_shouldTakeItAndAddReputation_inOneMove() {
        assertThat(WorldLoopExtension.<Boolean>callInPass(() -> reputation.buyWithFame(member, 1_000, 50)))
                .isTrue();

        assertThat(fame()).isZero();
        verify(clan).addReputationScore(50);
        assertThat(moving[0]).isTrue();
    }

    @Test
    void buyWithFame_shouldChangeNothing_whenThereIsTooLittle() {
        assertThat(WorldLoopExtension.<Boolean>callInPass(() -> reputation.buyWithFame(member, 1_001, 50)))
                .isFalse();

        assertThat(fame()).isEqualTo(1_000);
        verify(clan, never()).addReputationScore(anyInt());
    }
}
