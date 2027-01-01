/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.handlers.skill.effects;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.holders.ItemHolder;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.item.PlayerInventory;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.question.Questions;
import app.l2nx.highfive.util.StatSet;
import java.time.Duration;
import java.util.Collection;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class CallPcTest {
    private static final Location PLACE = new Location(1, 2, 3);
    private static final int CRYSTAL = 8_615;
    private static final MessageShown CRYSTAL_IS_MISSING = MessageShown.builder(MessageKey.S1_IS_REQUIRED_FOR_SUMMONING)
            .item(CRYSTAL)
            .build();

    private final Player summoner = mock(Player.class);
    private final Player target = mock(Player.class);
    private final PlayerInventory bag = mock(PlayerInventory.class);
    private MockedStatic<CallPc> effect;
    private MockedStatic<Items> items;

    @BeforeEach
    void setUp() {
        when(summoner.asPlayer()).thenReturn(summoner);
        when(summoner.getName()).thenReturn("Summoner");
        when(summoner.getLocation()).thenReturn(PLACE);
        when(target.asPlayer()).thenReturn(target);
        when(target.getPort()).thenReturn(ClientPort.DETACHED);
        when(target.getInventory()).thenReturn(bag);
        when(bag.getInventoryItemCount(CRYSTAL, -1)).thenReturn(1L);
        effect = mockStatic(CallPc.class, CALLS_REAL_METHODS);
        effect.when(() -> CallPc.checkSummonTargetStatus(target, summoner)).thenReturn(true);
        items = mockStatic(Items.class);
        items.when(() -> Items.chargeAll(any(), any(), any(), any())).thenReturn(true);
    }

    @AfterEach
    void closeStatics() {
        items.close();
        effect.close();
    }

    /** The window of the client closes by itself after 30 seconds; the packet can come at any time. */
    @ParameterizedTest(name = "after {0} s, yes: {1}, still allowed: {2}")
    @CsvSource({"29, true, true, 1", "36, true, true, 0", "1, true, false, 0", "1, false, true, 0"})
    void answer_shouldSummonForTheCrystal_onlyWithAYesWhileTheOfferStands(
            int seconds, boolean yes, boolean allowed, int summoned) {
        cast();
        effect.when(() -> CallPc.checkSummonTargetStatus(target, summoner)).thenReturn(allowed);
        WorldLoopExtension.passAfter(Duration.ofSeconds(seconds));

        answer(yes);

        items.verify(
                () -> Items.chargeAll(
                        eq(ItemProcessType.FEE), eq(target), argThat(CallPcTest::isOneCrystal), eq(summoner)),
                times(summoned));
        verify(target, times(summoned)).teleToLocation(PLACE, true);
    }

    @Test
    void answer_shouldLeaveTheTargetWhereItIs_whenTheCrystalIsGone() {
        cast();
        items.when(() -> Items.chargeAll(any(), any(), any(), any())).thenReturn(false);

        answer(true);

        verify(target).tell(CRYSTAL_IS_MISSING);
        verify(target, never()).teleToLocation(any(), anyBoolean());
    }

    @Test
    void onStart_shouldNotAsk_withoutTheCrystal() {
        when(bag.getInventoryItemCount(CRYSTAL, -1)).thenReturn(0L);

        cast();

        verify(target).tell(CRYSTAL_IS_MISSING);
        assertThat(WorldLoopExtension.callInPass(() -> Questions.isOpen(target, CallPc.class)))
                .isFalse();
    }

    private static boolean isOneCrystal(Collection<ItemHolder> price) {
        final ItemHolder crystal = price.iterator().next();
        return (price.size() == 1) && (crystal.getId() == CRYSTAL) && (crystal.getCount() == 1);
    }

    private void cast() {
        final StatSet template = new StatSet();
        template.set("name", "CallPc");
        final StatSet params = new StatSet();
        params.set("itemId", CRYSTAL);
        params.set("itemCount", 1);
        WorldLoopExtension.runInPass(() -> new CallPc(template, params).onStart(summoner, target, null));
    }

    private void answer(boolean yes) {
        WorldLoopExtension.runInPass(() -> Questions.answer(target, 1, yes));
    }
}
