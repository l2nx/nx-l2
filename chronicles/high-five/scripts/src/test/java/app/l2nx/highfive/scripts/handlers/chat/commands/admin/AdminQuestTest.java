/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.handlers.chat.commands.admin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.script.ScriptRegistration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class AdminQuestTest {
    private static final int LETTER = 7571;

    private final Quests quests = new Quests();
    private ScriptPlay play;
    private Player master;

    /** Begins at one NPC and goes on at the next one. */
    private record Errand(Quests quests, String name, int number, int giver) implements Script {
        @Override
        public void register(ScriptRegistration on) {
            final QuestRegistration quest = quests.define(on, number).items(LETTER);
            quest.start(giver).offer("offer.htm").accept("start.htm");
            quest.talk(giver + 1).atStep(1).open("go.htm");
        }
    }

    @BeforeEach
    void setUp() {
        play = new ScriptPlay(new Errand(quests, "Q00003_Earlier", 3, 1));
        WorldLoopExtension.runInPass(() -> ScriptPlay.register(new Errand(quests, "Q00020_Later", 20, 2)));
        play.write("npc-quests.htm", "%questName%;%quests%");
        master = play.player();
    }

    @AfterEach
    void close() {
        play.close();
    }

    private void order(String command) {
        WorldLoopExtension.runInPass(() -> new AdminQuest().onCommand(command, master));
    }

    @ParameterizedTest(name = "at the NPC {0}: {1}")
    @CsvSource({"1, ;Q00003_Earlier", "2, ;Q00020_LaterQ00003_Earlier", "3, ;Q00020_Later", "4, ;"})
    void showQuests_shouldListWhatBeginsAndWhatTalksAtTheNpc_eachOnce(int npcId, String page) {
        final Creature target = play.npc(npcId);
        when(target.isCreature()).thenReturn(true);
        when(target.isNpc()).thenReturn(true);
        when(target.asCreature()).thenReturn(target);
        when(master.getTarget()).thenReturn(target);

        order("admin_show_quests");

        assertThat(play.pagesOf(master)).containsExactly(page);
    }

    /** The number of a player is the one of their class. */
    @Test
    void showQuests_shouldListNothing_forAPlayer() {
        final Player target = play.player();
        when(target.getId()).thenReturn(1);
        when(target.isCreature()).thenReturn(true);
        when(target.asCreature()).thenReturn(target);
        when(master.getTarget()).thenReturn(target);

        order("admin_show_quests");

        assertThat(play.pagesOf(master)).containsExactly(";");
    }

    @Test
    void questInfo_shouldShowNumberNameNpcsAndItems() {
        order("admin_quest_info Q00020_Later");

        assertThat(play.pagesOf(master))
                .containsExactly("Q00020_Later;ID: 20Name: Q00020_LaterNPCs: 2: 2, 3Items: 1: 7571");
    }
}
