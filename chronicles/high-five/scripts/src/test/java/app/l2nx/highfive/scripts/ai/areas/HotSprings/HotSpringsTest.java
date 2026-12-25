/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.areas.HotSprings;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.world.casting.Casting;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class HotSpringsTest {
    private static final int BANDERSNATCHLING = 21_314;
    private static final int RHEUMATISM = 4_551;
    private static final int ENOUGH_BLOWS = 200;

    private final Casting casting = mock(Casting.class);

    @ParameterizedTest(name = "of level {0} gets level {1}")
    @CsvSource({"0, 1", "4, 5", "9, 10", "10, 10"})
    void disease_shouldGetWorse_upToTheTenthLevel(int before, int after) {
        when(casting.levelOn(any(), eq(RHEUMATISM))).thenReturn(before);
        when(casting.canCast(any(), any())).thenReturn(true);
        try (ScriptPlay play = new ScriptPlay(new HotSprings(casting))) {
            final Player player = play.player();
            final Attackable animal = play.npc(BANDERSNATCHLING);
            for (int blow = 0; blow < ENOUGH_BLOWS; blow++) {
                play.attack(player, animal, false);
            }

            verify(casting, atLeastOnce())
                    .cast(
                            eq(animal),
                            eq(player),
                            argThat(disease ->
                                    (disease.getSkillId() == RHEUMATISM) && (disease.getSkillLevel() == after)));
            verify(casting, never())
                    .cast(
                            any(),
                            any(),
                            argThat(disease ->
                                    (disease.getSkillId() == RHEUMATISM) && (disease.getSkillLevel() != after)));
        }
    }
}
