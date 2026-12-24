/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.conquerablehalls.DevastatedCastle;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.mechanics.siege.clanhalls.ClanHallSiege;
import app.l2nx.highfive.mechanics.siege.clanhalls.HallSieges;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.scripts.conquerablehalls.ClanDamage;
import app.l2nx.highfive.world.ai.NpcAi;
import java.util.function.Consumer;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Who wins is played on the booted server. */
@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class DevastatedCastleTest {
    private static final int GUSTAV = 35_410;

    private final Speech speech = mock(Speech.class);
    private final NpcAi ai = mock(NpcAi.class);
    private final HallSieges sieges = mock(HallSieges.class);

    @SuppressWarnings("unchecked")
    private final ClanHallSiege<ClanDamage> siege = mock(ClanHallSiege.class);

    @ParameterizedTest(name = "{0} of 1200 HP, casting: {1}, a siege: {2}")
    @CsvSource({"99, false, true, 1", "100, false, true, 0", "99, true, true, 0", "99, false, false, 0"})
    void gustav_shouldRetreat_onceHeIsNearlyDead(double health, boolean casting, boolean underWay, int times) {
        when(sieges.<ClanDamage>of(anyInt(), any())).thenReturn(siege);
        doAnswer(call -> {
                    if (underWay) {
                        call.<Consumer<ClanDamage>>getArgument(0).accept(new ClanDamage());
                    }
                    return null;
                })
                .when(siege)
                .inBattle(any());
        try (ScriptPlay play = new ScriptPlay(new DevastatedCastle(sieges, speech, ai))) {
            final Attackable gustav = play.npc(GUSTAV);
            when(gustav.getMaxHp()).thenReturn(1_200);
            when(gustav.getCurrentHp()).thenReturn(health);
            when(gustav.isCastingNow()).thenReturn(casting);

            play.attack(play.player(), gustav, false);

            verify(ai, times(times)).castOnSelf(eq(gustav), any());
            verify(speech, times(times))
                    .say(
                            gustav,
                            NpcStringId
                                    .THIS_IS_UNBELIEVABLE_HAVE_I_REALLY_BEEN_DEFEATED_I_SHALL_RETURN_AND_TAKE_YOUR_HEAD);
        }
    }
}
