/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.others.CastleAmbassador;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.mechanics.siege.Castle;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.script.ScriptEvents;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.siege.FortContracts;
import app.l2nx.highfive.siege.FortContracts.Answer;
import app.l2nx.highfive.world.spawn.Spawns;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class CastleAmbassadorTest {
    private static final int AMBASSADOR = 36_393;

    private final FortContracts contracts = mock(FortContracts.class);

    @ParameterizedTest(name = "{0} by the leader: {1}")
    @CsvSource({"signed, SIGNED, true", "rejected, REFUSED, true", "signed, SIGNED, false", "rejected, REFUSED, false"})
    void answer_shouldCount_onlyWhenTheLeaderOfTheOwnersGivesIt(String link, Answer answer, boolean leads) {
        final Castle castle = mock(Castle.class);
        when(castle.getName()).thenReturn("Gludio");
        when(contracts.castleOf(any())).thenReturn(castle);
        when(contracts.mayAnswer(any(), any())).thenReturn(leads);
        when(contracts.answerTo(any())).thenReturn(Answer.NONE);

        try (ScriptPlay play = new ScriptPlay(new CastleAmbassador(
                contracts, mock(ScriptEvents.class), mock(Spawns.class), ScriptPlay.timers()))) {
            play.click(play.player(), AMBASSADOR, link);
        }

        verify(contracts, times(leads ? 1 : 0)).answer(any(), eq(answer));
    }
}
