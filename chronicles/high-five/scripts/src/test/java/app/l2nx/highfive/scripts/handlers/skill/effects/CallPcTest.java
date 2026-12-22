/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.handlers.skill.effects;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.mechanics.skill.BuffInfo;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.question.Questions;
import app.l2nx.highfive.util.StatSet;
import java.time.Duration;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class CallPcTest {
    private static final Location PLACE = new Location(1, 2, 3);

    /** The window of the client closes by itself after 30 seconds; the packet can come at any time. */
    @ParameterizedTest(name = "after {0} s, still allowed: {1}")
    @CsvSource({"29, true, 1", "36, true, 0", "1, false, 0"})
    void answer_shouldSummon_onlyWhileTheOfferStands(int seconds, boolean allowed, int summoned) {
        final Player summoner = mock(Player.class);
        final Player target = mock(Player.class);
        when(summoner.asPlayer()).thenReturn(summoner);
        when(summoner.getName()).thenReturn("Summoner");
        when(summoner.getLocation()).thenReturn(PLACE);
        when(target.asPlayer()).thenReturn(target);
        when(target.isPlayer()).thenReturn(true);
        when(target.getPort()).thenReturn(ClientPort.DETACHED);
        final BuffInfo info = mock(BuffInfo.class);
        when(info.getEffector()).thenReturn(summoner);
        when(info.getEffected()).thenReturn(target);

        try (MockedStatic<CallPc> effect = mockStatic(CallPc.class, Mockito.CALLS_REAL_METHODS);
                MockedStatic<Items> items = mockStatic(Items.class)) {
            items.when(() -> Items.chargeAll(any(), any(), any(), any())).thenReturn(true);
            effect.when(() -> CallPc.checkSummonTargetStatus(target, summoner)).thenReturn(true);
            final StatSet template = new StatSet();
            template.set("name", "CallPc");
            WorldLoopExtension.runInPass(
                    () -> new CallPc(null, null, template, new StatSet()).onStart(summoner, target, null));
            effect.when(() -> CallPc.checkSummonTargetStatus(target, summoner)).thenReturn(allowed);
            WorldLoopExtension.passAfter(Duration.ofSeconds(seconds));
            WorldLoopExtension.runInPass(() -> Questions.answer(target, 1, true));
        }

        verify(target, times(summoned)).teleToLocation(PLACE, true);
    }
}
