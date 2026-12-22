/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.managers;

import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.holders.npc.EventDropHolder;
import app.l2nx.highfive.mechanics.script.LongTimeEvent;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("PlayerConfig")
class EventDropManagerTest {
    private static final int FIRST_ITEM_ID = 57;
    private static final int SECOND_ITEM_ID = 1_000;

    private final EventDropManager manager = new EventDropManager();
    private final LongTimeEvent firstEvent = mock(LongTimeEvent.class);
    private final LongTimeEvent secondEvent = mock(LongTimeEvent.class);
    private final Player player = mock(Player.class);
    private final Attackable monster = mock(Attackable.class);
    private Set<Integer> autoLootItemIds;
    private boolean autoLoot;

    @BeforeEach
    void setUp() {
        autoLootItemIds = PlayerConfig.AUTO_LOOT_ITEM_IDS;
        autoLoot = PlayerConfig.AUTO_LOOT;
        PlayerConfig.AUTO_LOOT_ITEM_IDS = Set.of();
        PlayerConfig.AUTO_LOOT = false;
        when(player.isPlayable()).thenReturn(true);
        when(player.controller()).thenReturn(player);
    }

    @AfterEach
    void restore() {
        PlayerConfig.AUTO_LOOT_ITEM_IDS = autoLootItemIds;
        PlayerConfig.AUTO_LOOT = autoLoot;
    }

    private static List<EventDropHolder> certainDrop(int itemId) {
        return List.of(new EventDropHolder(itemId, 1, 1, 100, 0, 100, Set.of()));
    }

    @Nested
    class DoEventDrop {
        @Test
        void doEventDrop_shouldDropNothingOfAnEvent_whenAnEarlierDropEndedItsDrops() {
            doAnswer(_ -> {
                        manager.removeDrops(secondEvent);
                        return null;
                    })
                    .when(monster)
                    .dropItem(player, FIRST_ITEM_ID, 1);

            WorldLoopExtension.runInPass(() -> {
                manager.addDrops(firstEvent, certainDrop(FIRST_ITEM_ID));
                manager.addDrops(secondEvent, certainDrop(SECOND_ITEM_ID));
                manager.doEventDrop(player, monster);
            });

            verify(monster).dropItem(player, FIRST_ITEM_ID, 1);
            verify(monster, never()).dropItem(eq(player), eq(SECOND_ITEM_ID), anyLong());
        }
    }
}
