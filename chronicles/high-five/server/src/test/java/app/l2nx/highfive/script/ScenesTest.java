/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.script;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.ai.CreatureAI;
import app.l2nx.highfive.ai.PlayerAI;
import app.l2nx.highfive.combat.view.AttackStanceChanged;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Summon;
import app.l2nx.highfive.entity.actor.SummonAnimation;
import app.l2nx.highfive.message.view.Movie;
import app.l2nx.highfive.message.view.MovieStarted;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.taskmanagers.AttackStanceTaskManager;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.InOrder;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class ScenesTest {
    @Test
    void movie_shouldBeSeenByAll() {
        final List<Player> audience = List.of(mock(Player.class), mock(Player.class));

        WorldLoopExtension.runInPass(() -> new Scenes().forPlayers(audience).movie(Movie.SC_BOSS_FREYA_FORCED_DEFEAT));

        for (Player player : audience) {
            verify(player).tell(new MovieStarted(Movie.SC_BOSS_FREYA_FORCED_DEFEAT.getClientId()));
        }
    }

    @Test
    void select_shouldMakeTheNpcTheTargetOfThePlayer() {
        final Player player = mock(Player.class);
        final Npc npc = mock(Npc.class);

        WorldLoopExtension.runInPass(() -> new Scenes().select(player, npc));

        verify(player).setTarget(npc);
    }

    @Test
    void loseTarget_shouldBreakOffWhatThePlayerIsAt_thenWhatItsSummonIsAt() {
        final Player player = mock(Player.class);
        final PlayerAI mind = mock(PlayerAI.class);
        when(player.getAI()).thenReturn(mind);
        final Summon summon = mock(Summon.class);
        final CreatureAI mindOfTheSummon = mock(CreatureAI.class);
        when(summon.getAI()).thenReturn(mindOfTheSummon);
        when(player.getSummon()).thenReturn(summon);

        WorldLoopExtension.runInPass(() -> new Scenes().loseTarget(player));

        final InOrder order = inOrder(player, mind, summon, mindOfTheSummon);
        order.verify(player).setTarget(null);
        order.verify(player).abortAttack();
        order.verify(player).abortCast();
        order.verify(player).breakAttack();
        order.verify(player).breakCast();
        order.verify(mind).setIntentionIdle();
        order.verify(summon).setTarget(null);
        order.verify(summon).abortAttack();
        order.verify(summon).abortCast();
        order.verify(summon).breakAttack();
        order.verify(summon).breakCast();
        order.verify(mindOfTheSummon).setIntentionIdle();
    }

    @Test
    void loseTarget_shouldStopAPlayerWithoutASummon() {
        final Player player = mock(Player.class);
        final PlayerAI mind = mock(PlayerAI.class);
        when(player.getAI()).thenReturn(mind);

        WorldLoopExtension.runInPass(() -> new Scenes().loseTarget(player));

        verify(mind).setIntentionIdle();
    }

    @Test
    void showAsSummoned_shouldShowTheNpcLikeASummonedOne() {
        final Npc npc = mock(Npc.class);

        final boolean isShown = WorldLoopExtension.callInPass(() -> {
            new Scenes().showAsSummoned(npc);
            return SummonAnimation.isShown(npc);
        });

        assertThat(isShown).isTrue();
    }

    @Test
    void changeTitle_shouldPutTheLineOverTheNameOfTheNpc_forWhoSeesItAlready() {
        final Npc npc = mock(Npc.class);

        WorldLoopExtension.runInPass(() -> new Scenes().changeTitle(npc, "Leona"));

        final InOrder order = inOrder(npc);
        order.verify(npc).setTitle("Leona");
        order.verify(npc).broadcastInfo();
    }

    @Test
    void hide_shouldMakeTheNpcInvisible_untilItIsShown() {
        final Npc npc = mock(Npc.class);

        WorldLoopExtension.runInPass(() -> new Scenes().hide(npc));
        verify(npc).setInvisible(true);

        WorldLoopExtension.runInPass(() -> new Scenes().show(npc));
        verify(npc).setInvisible(false);
    }

    @Test
    void takeFightingPose_shouldRaiseTheWeapon_andLeaveItsEndToTheServer() {
        final Npc npc = mock(Npc.class);
        final AttackStanceTaskManager stances = mock(AttackStanceTaskManager.class);

        try (MockedStatic<AttackStanceTaskManager> managers = mockStatic(AttackStanceTaskManager.class);
                MockedStatic<Replication> replication = mockStatic(Replication.class)) {
            managers.when(AttackStanceTaskManager::getInstance).thenReturn(stances);

            new Scenes().takeFightingPose(npc);

            verify(stances).addAttackStanceTask(npc);
            replication.verify(() -> Replication.emit(npc, AttackStanceChanged.begun(npc)));
        }
    }
}
