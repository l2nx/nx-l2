/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00227_TestOfTheReformer;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mechanics.script.QuestState;
import app.l2nx.highfive.partition.WorldLoopExtension;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

// The constructor registers the script with the engine; the mock runs the real handlers without it.
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00227_TestOfTheReformerTest {
    private static final int CRIMSON_WEREWOLF = 27_131;
    private static final int PLAYER = 268_435_457;

    private final Q00227_TestOfTheReformer quest = mock(Q00227_TestOfTheReformer.class, CALLS_REAL_METHODS);

    /** The blow may be the one that kills, and the kill counts for whom the werewolf remembers. */
    @Test
    void onAttack_shouldForgetThePlayer_whoHitsTheWerewolfWithAWeapon() {
        final QuestState started = mock(QuestState.class);
        when(started.isStarted()).thenReturn(true);
        doReturn(started).when(quest).getQuestState(any(), anyBoolean());
        final Player player = mock(Player.class);
        when(player.isPlayer()).thenReturn(true);
        when(player.getObjectId()).thenReturn(PLAYER);
        final Npc werewolf = mock(Npc.class);
        when(werewolf.getId()).thenReturn(CRIMSON_WEREWOLF);

        WorldLoopExtension.runInPass(() -> quest.onAttack(werewolf, player, 1, false, null));

        final var order = inOrder(werewolf);
        order.verify(werewolf).setScriptValue(0);
        order.verify(werewolf).deleteMe();
        verify(werewolf, never()).setScriptValue(PLAYER);
    }
}
