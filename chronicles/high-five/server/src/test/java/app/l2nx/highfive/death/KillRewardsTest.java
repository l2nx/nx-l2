/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.death;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.config.custom.PvpRewardItemConfig;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.item.HeldItems;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.partition.WorldLoopExtension;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("PvpRewardItemConfig")
@ResourceLock(WorldLoopExtension.LOCK)
class KillRewardsTest {
    private static final int MEDAL = 20_000_231;
    private static final int SKULL = 20_000_232;

    private final HeldItems items = new HeldItems();
    private final Player killer = items.player(10, 10, 1_000);
    private final Creature victim = mock(Creature.class);

    /** Two medals for a fight, with a word; three skulls for a murder, without one. */
    @BeforeEach
    void setUp() {
        items.template(MEDAL, "is_stackable", true);
        items.template(SKULL, "is_stackable", true);
        PvpRewardItemConfig.REWARD_PVP_ITEM = true;
        PvpRewardItemConfig.REWARD_PVP_ITEM_ID = MEDAL;
        PvpRewardItemConfig.REWARD_PVP_ITEM_AMOUNT = 2;
        PvpRewardItemConfig.REWARD_PVP_ITEM_MESSAGE = true;
        PvpRewardItemConfig.REWARD_PK_ITEM = true;
        PvpRewardItemConfig.REWARD_PK_ITEM_ID = SKULL;
        PvpRewardItemConfig.REWARD_PK_ITEM_AMOUNT = 3;
        PvpRewardItemConfig.REWARD_PK_ITEM_MESSAGE = false;
        PvpRewardItemConfig.DISABLE_REWARDS_IN_INSTANCES = true;
        PvpRewardItemConfig.DISABLE_REWARDS_IN_PVP_ZONES = true;
    }

    /** No other test reads these settings; off is what the server ships and what a test without them sees. */
    @AfterEach
    void tearDown() {
        items.close();
        PvpRewardItemConfig.REWARD_PVP_ITEM = false;
        PvpRewardItemConfig.REWARD_PK_ITEM = false;
        PvpRewardItemConfig.DISABLE_REWARDS_IN_INSTANCES = false;
        PvpRewardItemConfig.DISABLE_REWARDS_IN_PVP_ZONES = false;
    }

    @Nested
    class Give {
        @Test
        void give_shouldGiveForAFight_andTellIt() {
            assertThat(given(false)).containsExactly(2, 0);
            verify(killer.getPort()).emit(Items.earned(MEDAL, 2));
        }

        @Test
        void give_shouldGiveForAMurder_andSayNothing_whenTheMessageIsOff() {
            assertThat(given(true)).containsExactly(0, 3);
            verify(killer.getPort(), never()).emit(any());
        }

        @ParameterizedTest(name = "for a fight: {0}, for a murder: {1}")
        @CsvSource({"true,false", "false,true", "false,false"})
        void give_shouldGiveOnlyWhatIsSwitchedOn(boolean fight, boolean murder) {
            PvpRewardItemConfig.REWARD_PVP_ITEM = fight;
            PvpRewardItemConfig.REWARD_PK_ITEM = murder;

            assertThat(given(false)).containsExactly(fight ? 2 : 0, 0);
            assertThat(given(true)).containsExactly(fight ? 2 : 0, murder ? 3 : 0);
        }

        /** Where friends could kill each other for it. */
        @ParameterizedTest(name = "instance {0}, arena {1}, both excluded: {2}, paid: {3}")
        @CsvSource({"5,false,true,false", "0,true,true,false", "5,true,false,true", "0,false,true,true"})
        void give_shouldGiveNothing_inAnInstanceAndInAnArena(
                int instance, boolean arena, boolean excluded, boolean paid) {
            when(victim.getInstanceId()).thenReturn(instance);
            when(victim.isInsideZone(ZoneId.PVP)).thenReturn(arena);
            PvpRewardItemConfig.DISABLE_REWARDS_IN_INSTANCES = excluded;
            PvpRewardItemConfig.DISABLE_REWARDS_IN_PVP_ZONES = excluded;

            assertThat(given(false)).containsExactly(paid ? 2 : 0, 0);
        }
    }

    /** Medals and skulls the killer has after it. */
    private long[] given(boolean murder) {
        return WorldLoopExtension.callInPass(() -> {
            KillRewards.give(killer, victim, murder);
            return new long[] {
                killer.getInventory().getInventoryItemCount(MEDAL, -1),
                killer.getInventory().getInventoryItemCount(SKULL, -1)
            };
        });
    }
}
