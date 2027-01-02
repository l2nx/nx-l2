/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.world.combat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.ai.AttackableAI;
import app.l2nx.highfive.combat.SceneProtection;
import app.l2nx.highfive.combat.StandIns;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Summon;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.taskmanagers.DecayTaskManager;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class DeathTest {
    private final Death death = new Death();
    private final Player player = mock(Player.class);

    @Test
    void protection_shouldLeaveWhatElseMakesThePlayerInvulnerable() {
        WorldLoopExtension.runInPass(() -> {
            death.protect(player);
            assertThat(SceneProtection.isOn(player)).isTrue();

            death.unprotect(player);

            assertThat(SceneProtection.isOn(player)).isFalse();
        });
        verify(player, never()).setInvul(anyBoolean());
    }

    @Test
    void protection_shouldReachTheSummonToo() {
        final Summon summon = mock(Summon.class);
        ReflectionTestUtils.setField(summon, "owner", player);
        when(summon.isInvul()).thenCallRealMethod();

        WorldLoopExtension.runInPass(() -> {
            assertThat(summon.isInvul()).isFalse();
            death.protect(summon);
            assertThat(summon.isInvul()).isTrue();

            death.unprotect(summon);

            assertThat(summon.isInvul()).isFalse();
        });
    }

    @Test
    void unprotect_shouldLeaveAGameMasterInvulnerable() {
        final Player gameMaster = mock(Player.class);
        ReflectionTestUtils.setField(gameMaster, "invul", true);
        when(gameMaster.isInvul()).thenCallRealMethod();

        WorldLoopExtension.runInPass(() -> {
            death.protect(gameMaster);
            death.unprotect(gameMaster);

            assertThat(gameMaster.isInvul()).isTrue();
        });
    }

    @Test
    void wound_shouldReachAPlayerToo_withNobodyBehindIt() {
        death.wound(player, 250, null);

        verify(player).reduceCurrentHp(250, null, null);
    }

    @Test
    void fall_shouldLeaveTheNpcAsIfDead_butTellNobodyOfADeath() {
        final Attackable npc = npc();

        WorldLoopExtension.runInPass(() -> {
            death.fall(npc);

            assertThat(npc.vitals().isDead()).isTrue();
            assertThat(npc.vitals().hp()).isZero();
        });
        verify(npc).abortCast();
        verify(npc).setTarget(null);
        verify(npc).stopMove(null);
        verify(npc.getStatus()).stopHpMpRegeneration();
        verify(npc).stopAllEffectsExceptThoseThatLastThroughDeath();
        verify(npc.getAI()).notifyActionDeath();
        verify(npc, never()).doDie(any());
    }

    @Test
    void fall_shouldDoNothing_toOneThatLiesAlready() {
        final Attackable npc = npc();
        WorldLoopExtension.runInPass(() -> npc.vitals().setDead(true));

        WorldLoopExtension.runInPass(() -> death.fall(npc));

        verify(npc, never()).abortCast();
        verifyNoInteractions(npc.getAI());
    }

    @Test
    void getUp_shouldReviveTheNpc_withTheHpAskedFor() {
        final Attackable npc = npc();

        WorldLoopExtension.runInPass(() -> {
            death.fall(npc);
            death.getUp(npc, 250);

            assertThat(npc.vitals().isDead()).isFalse();
            assertThat(npc.vitals().hp()).isEqualTo(250.0);
        });
    }

    @Test
    void killFallen_shouldBeARealDeath_withItsKiller() {
        final Attackable npc = npc();
        final boolean[] livedBefore = new boolean[1];
        when(npc.doDie(player)).thenAnswer(_ -> livedBefore[0] = !npc.vitals().isDead());

        WorldLoopExtension.runInPass(() -> {
            death.fall(npc);
            death.killFallen(npc, player);
        });

        verify(npc).doDie(player);
        assertThat(livedBefore[0]).isTrue();
    }

    @Test
    void kill_shouldReachAPlayerToo_byTheirOwnHand() {
        death.kill(player, player);

        verify(player).doDie(player);
    }

    @Test
    void keepTheBody_shouldStopTheDecay() {
        final Attackable npc = npc();
        final DecayTaskManager bodies = mock(DecayTaskManager.class);

        WorldLoopExtension.runInPass(() -> {
            try (MockedStatic<DecayTaskManager> manager = mockStatic(DecayTaskManager.class)) {
                manager.when(DecayTaskManager::getInstance).thenReturn(bodies);
                death.keepTheBody(npc);
            }
        });

        verify(bodies).cancel(npc);
    }

    private static Attackable npc() {
        final Attackable npc = StandIns.withVitals(mock(Attackable.class));
        final AttackableAI ai = mock(AttackableAI.class);
        when(npc.getMaxHp()).thenReturn(1_000);
        when(npc.getAI()).thenReturn(ai);
        when(npc.isDead()).thenAnswer(_ -> npc.vitals().isDead());
        doAnswer(_ -> {
                    npc.vitals().setDead(false);
                    return null;
                })
                .when((Creature) npc)
                .doRevive();
        WorldLoopExtension.runInPass(() -> npc.vitals().setHp(700, 1_000));
        return npc;
    }
}
