/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.others.PriestOfBlessing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.world.spawn.Spawns;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.ArgumentCaptor;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class PriestOfBlessingTest {
    private static final int PRIEST = 32783;
    private static final int PRICE_AT_LEVEL_80 = 5_000_000;
    private static final int FIRST_HOURGLASS = 17125;

    private final Items items = mock(Items.class);
    private ScriptPlay play;
    private Player player;

    @BeforeEach
    void aRichPlayer() {
        play = new ScriptPlay(new PriestOfBlessing(items, mock(Spawns.class)));
        player = play.player();
        when(player.getLevel()).thenReturn(80);
        when(items.count(player, Inventory.ADENA_ID)).thenReturn((long) PRICE_AT_LEVEL_80);
        when(items.take(player, Inventory.ADENA_ID, PRICE_AT_LEVEL_80)).thenReturn(true);
    }

    @AfterEach
    void close() {
        play.close();
    }

    /** Whichever is drawn is the one that is paid for: no refusal may come after the draw. */
    @Test
    void hourglass_shouldBeGiven_whicheverIsDrawn() {
        play.click(player, PRIEST, "buy_hourglass");

        verify(items).take(player, Inventory.ADENA_ID, PRICE_AT_LEVEL_80);
        final ArgumentCaptor<Integer> given = ArgumentCaptor.forClass(Integer.class);
        verify(items).give(eq(player), given.capture(), eq(1L));
        assertThat(given.getValue()).isBetween(FIRST_HOURGLASS, FIRST_HOURGLASS + 4);
    }
}
