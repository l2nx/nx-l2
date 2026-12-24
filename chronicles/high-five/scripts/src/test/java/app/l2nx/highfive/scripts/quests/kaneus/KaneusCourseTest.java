/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.kaneus;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.scripts.quests.Q10276_MutatedKaneusGludio.Q10276_MutatedKaneusGludio;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

/** What the record of a quest does not see: who of a party gets the tissue. */
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class KaneusCourseTest {
    private static final int TOMLAN_KAMOS = 18554;
    private static final int TISSUE = 13830;

    @Test
    void kill_shouldGiveTheTissueToTheMember_whoHasNone() {
        final Bag bag = new Bag();
        try (ScriptPlay play = new ScriptPlay(new Q10276_MutatedKaneusGludio(new KaneusCourse(new Quests(), bag)))) {
            final Player killer = play.player();
            final Player member = play.player();
            play.startQuest(member, "Q10276_MutatedKaneusGludio", 1);
            final Party party = mock(Party.class);
            doAnswer(call -> call.<List<Player>>getArgument(0).addAll(List.of(killer, member)))
                    .when(party)
                    .collectMembers(any());
            when(killer.getParty()).thenReturn(party);
            when(killer.isInParty()).thenReturn(true);

            play.kill(killer, TOMLAN_KAMOS);
            play.kill(killer, TOMLAN_KAMOS);

            assertThat(bag.content()).isEqualTo(Map.of(TISSUE, 1L));
        }
    }
}
