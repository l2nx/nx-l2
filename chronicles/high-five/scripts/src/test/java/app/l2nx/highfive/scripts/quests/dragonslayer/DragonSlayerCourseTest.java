/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.dragonslayer;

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
import app.l2nx.highfive.scripts.quests.Q10290_LandDragonConqueror.Q10290_LandDragonConqueror;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

/** What the record of a quest does not see: who of a raid gets the credit. */
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class DragonSlayerCourseTest {
    private static final String NAME = "Q10290_LandDragonConqueror";
    private static final int ANTHARAS = 29068;
    private static final int SHABBY_NECKLACE = 15522;
    private static final int MIRACLE_NECKLACE = 15523;

    private final Bag bag = new Bag().with(SHABBY_NECKLACE, 1);
    private ScriptPlay play;
    private Player onTheQuest;

    @BeforeEach
    void setUp() {
        play = new ScriptPlay(new Q10290_LandDragonConqueror(new DragonSlayerCourse(new Quests(), bag)));
        onTheQuest = play.player();
        play.startQuest(onTheQuest, NAME, 1);
    }

    @AfterEach
    void close() {
        play.close();
    }

    @Test
    void kill_shouldChangeTheNecklaceOfAMember_whenAnotherOneKills() {
        final Player killer = play.player();
        final Party party = mock(Party.class);
        doAnswer(call -> call.<List<Player>>getArgument(0).addAll(List.of(killer, onTheQuest)))
                .when(party)
                .collectMembers(any());
        when(killer.getParty()).thenReturn(party);
        when(killer.isInParty()).thenReturn(true);
        when(onTheQuest.isInParty()).thenReturn(true);

        play.kill(killer, ANTHARAS);

        assertThat(bag.content()).isEqualTo(Map.of(MIRACLE_NECKLACE, 1L));
        assertThat(onTheQuest.getQuestState(NAME).getCond()).isEqualTo(2);
    }

    @Test
    void kill_shouldChangeNothing_withoutAParty() {
        play.kill(onTheQuest, ANTHARAS);

        assertThat(bag.content()).isEqualTo(Map.of(SHABBY_NECKLACE, 1L));
        assertThat(onTheQuest.getQuestState(NAME).getCond()).isEqualTo(1);
    }
}
