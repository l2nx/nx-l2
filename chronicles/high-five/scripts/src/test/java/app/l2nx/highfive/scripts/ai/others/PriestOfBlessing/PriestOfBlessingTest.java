/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.others.PriestOfBlessing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.holders.ItemHolder;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.item.Items.Draw;
import app.l2nx.highfive.item.Items.Exchanged;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.world.spawn.Spawns;
import java.util.List;
import java.util.OptionalInt;
import java.util.function.Supplier;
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
    private static final List<Integer> HOURGLASSES = List.of(17125, 17126, 17127, 17128, 17129);

    private final Items items = mock(Items.class);
    private ScriptPlay play;
    private Player player;

    @BeforeEach
    void aRichPlayer() {
        play = new ScriptPlay(new PriestOfBlessing(items, mock(Spawns.class)));
        player = play.player();
        when(player.getLevel()).thenReturn(80);
        when(items.count(player, Inventory.ADENA_ID)).thenReturn((long) PRICE_AT_LEVEL_80);
    }

    @AfterEach
    void close() {
        play.close();
    }

    /** Whichever is drawn is the one that is paid for: no refusal may come after the draw. */
    @Test
    void hourglass_shouldBeDrawn_onlyWhenAnyOfItsKindCouldBeGiven() {
        when(items.exchangeForOneOf(any(), any(), any(), any()))
                .thenReturn(new Draw(Exchanged.REFUSED, OptionalInt.empty()));

        play.click(player, PRIEST, "buy_hourglass");

        final ArgumentCaptor<List<ItemHolder>> cost = ArgumentCaptor.captor();
        final ArgumentCaptor<Supplier<OptionalInt>> draw = ArgumentCaptor.captor();
        verify(items).exchangeForOneOf(eq(player), cost.capture(), eq(HOURGLASSES), draw.capture());
        assertThat(cost.getValue())
                .extracting(ItemHolder::getId, ItemHolder::getCount)
                .containsExactly(tuple(Inventory.ADENA_ID, (long) PRICE_AT_LEVEL_80));
        assertThat(draw.getValue().get().orElseThrow()).isIn(HOURGLASSES);
        verify(items, never()).take(any(), anyInt(), anyLong());
        verify(items, never()).give(any(), anyInt(), anyLong());
    }
}
