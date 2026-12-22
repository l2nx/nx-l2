/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00348_AnArrogantSearch;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.itemcontainer.PlayerInventory;
import app.l2nx.highfive.partition.WorldLoopExtension;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

// The constructor registers the quest with the script engine; the mock runs the real handler without it.
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00348_AnArrogantSearchTest {
    private static final int ANGEL_KILLER = 27184;

    private final Q00348_AnArrogantSearch quest = mock(Q00348_AnArrogantSearch.class, CALLS_REAL_METHODS);

    @Test
    void onAttack_shouldDoNothing_whenAPlayerWithoutTheQuestHitsTheAngelKiller() {
        final Npc angelKiller = mock(Npc.class);
        when(angelKiller.getId()).thenReturn(ANGEL_KILLER);
        final Player stranger = mock(Player.class);
        when(stranger.getInventory()).thenReturn(mock(PlayerInventory.class));

        WorldLoopExtension.runInPass(() -> quest.onAttack(angelKiller, stranger, 1, false));

        verify(angelKiller, never()).say(any(), any(NpcStringId.class));
        verify(angelKiller, never()).deleteMe();
    }
}
