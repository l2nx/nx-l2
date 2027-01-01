/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.admin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.data.holders.AccessLevel;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.entity.item.EtcItem;
import app.l2nx.highfive.item.HeldItems;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.vitality.Vitality;
import app.l2nx.highfive.vitality.model.Recommendation;
import it.unimi.dsi.fastutil.ints.IntList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("GameSettings.ITEM")
class HoldingsTest {
    private static final int POTION = 20_000_060;

    private final HeldItems held = new HeldItems();
    private final EtcItem potion = held.template(POTION, "is_stackable", true);
    private final Player player = held.player(80, 100, Integer.MAX_VALUE);
    private int stack;

    @BeforeEach
    void thePlayerHoldsAStack() {
        final AccessLevel level = mock(AccessLevel.class);
        when(player.getAccessLevel()).thenReturn(level);
        when(player.getPlayerClass()).thenReturn(PlayerClass.FIGHTER);
        WorldLoopExtension.runInPass(() -> {
            Recommendation.KEY.attach(player, new Recommendation());
            Vitality.startWith(player, Vitality.MIN_POINTS);
            stack = held.hold(player.getInventory(), potion, 5).getObjectId();
        });
    }

    @AfterEach
    void forgetTheItems() {
        held.close();
    }

    @Nested
    class ChangesTo {
        @ParameterizedTest(name = "a write holds the stack: {0}")
        @ValueSource(booleans = {true, false})
        void changesTo_shouldNameTheStackThatHasGrown(boolean pending) {
            final List<String> actual = WorldLoopExtension.callInPass(() -> {
                final IntList handles = IntList.of(stack);
                if (pending) {
                    WorldPartition.pendingItems().reserve(handles);
                }
                try {
                    final Holdings before = Holdings.of(player);
                    new Items().give(player, POTION, 10);
                    return before.changesTo(Holdings.of(player));
                } finally {
                    WorldPartition.pendingItems().release(handles);
                }
            });

            assertThat(actual).containsExactly("item " + POTION + " #" + stack + ": 5 -> 15");
        }

        @Test
        void changesTo_shouldBeEmpty_whenAWriteBeginsToHoldTheStackMeanwhile() {
            final List<String> actual = WorldLoopExtension.callInPass(() -> {
                final IntList handles = IntList.of(stack);
                final Holdings before = Holdings.of(player);
                WorldPartition.pendingItems().reserve(handles);
                try {
                    return before.changesTo(Holdings.of(player));
                } finally {
                    WorldPartition.pendingItems().release(handles);
                }
            });

            assertThat(actual).isEmpty();
        }
    }
}
