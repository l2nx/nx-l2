/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00335_TheSongOfTheHunter;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.mechanics.script.QuestState;
import app.l2nx.highfive.partition.WorldLoopExtension;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;

// The constructor registers the quest with the script engine; the mock runs the real handler without it.
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00335_TheSongOfTheHunterTest {
    private static final int GUARDIAN_BASILISK = 20550;
    private static final int FIRST_CIRCLE_REQUEST_6C = 3732;
    private static final int GUARDIAN_BASILISK_TALON = 3774;

    private final Q00335_TheSongOfTheHunter quest = mock(Q00335_TheSongOfTheHunter.class, CALLS_REAL_METHODS);

    @Test
    void onKill_shouldDrawTheNumberOfTalonsForEachBasilisk() {
        final Player hunter = mock(Player.class);
        final QuestState progress = mock(QuestState.class);
        when(progress.getPlayer()).thenReturn(hunter);
        final Npc basilisk = mock(Npc.class);
        when(basilisk.getId()).thenReturn(GUARDIAN_BASILISK);
        doReturn(progress).when(quest).getRandomPartyMemberState(any(), anyInt(), anyInt(), any());

        try (MockedStatic<Quest> statics = mockStatic(Quest.class)) {
            statics.when(() -> Quest.hasQuestItems(hunter, FIRST_CIRCLE_REQUEST_6C))
                    .thenReturn(true);
            statics.when(() -> Quest.getRandom(100)).thenReturn(59, 60);

            WorldLoopExtension.runInPass(() -> {
                quest.onKill(basilisk, hunter, false);
                quest.onKill(basilisk, hunter, false);
            });

            statics.verify(() -> Quest.giveItemRandomly(hunter, basilisk, GUARDIAN_BASILISK_TALON, 2, 100, 1.0, true));
            statics.verify(() -> Quest.giveItemRandomly(hunter, basilisk, GUARDIAN_BASILISK_TALON, 1, 100, 1.0, true));
        }
    }
}
