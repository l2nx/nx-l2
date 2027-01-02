/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.quest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.html.HtmlDialog;
import app.l2nx.highfive.managers.ScriptManager;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.Scripts;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class QuestWindowTest {
    private static final int GIVER = 1;
    private static final int SMITH = 2;
    private static final int MONUMENT = 3;
    private static final int HELPING_LEVEL = 40;
    private static final Map<Integer, String> NAMES = Map.of(3, "Q00003_Earlier", 20, "Q00020_Later");

    private final Scripts scripts = mock(Scripts.class);
    private final Quests quests = new Quests();
    private final QuestWindow window = new QuestWindow(scripts, quests);
    private ScriptPlay play;
    private Player player;

    /** Begins at the giver and goes on at the smith; at the monument one can help another with it. */
    private record Errand(Quests quests, int number) implements Script {
        @Override
        public String name() {
            return NAMES.get(number);
        }

        @Override
        public void register(ScriptRegistration on) {
            final QuestRegistration quest = quests.define(on, number);
            quest.start(GIVER).offer("offer.htm").accept("start.htm");
            quest.talk(SMITH).atStep(1).open("go.htm");
            quest.talkToHelper(MONUMENT, player -> player.getLevel() >= HELPING_LEVEL, talk -> talk.open("help.htm"));
        }
    }

    @BeforeEach
    void setUp() {
        play = new ScriptPlay(new Errand(quests, 20));
        WorldLoopExtension.runInPass(() -> ScriptPlay.register(new Errand(quests, 3)));
        player = play.player();
        when(player.isInventoryUnder90(true)).thenReturn(true);
        when(scripts.owns(anyString())).thenReturn(true);
        when(scripts.talk(anyString(), any(), any())).thenAnswer(call -> {
            call.<Player>getArgument(1).showHtml(new HtmlDialog(0, "talk of " + call.getArgument(0)));
            return true;
        });
    }

    @AfterEach
    void close() {
        play.close();
    }

    private void list(Npc npc) {
        WorldLoopExtension.runInPass(() -> window.list(player, npc));
    }

    private void talk(Npc npc, String quest) {
        WorldLoopExtension.runInPass(() -> window.talk(player, npc, quest));
    }

    @ParameterizedTest(name = "at the NPC {0}, on the quests {1}, at level {2}: {3}")
    @CsvSource({
        "1, '', 20, [301][2001]",
        "1, 20, 20, [301][2002]",
        "2, '', 20, noquest.htm",
        "2, 20, 20, talk of Q00020_Later",
        "2, 20 3, 20, [302][2002]",
        "3, '', 39, noquest.htm",
        "3, '', 40, [301][2001]",
        "3, 3, 39, talk of Q00003_Earlier",
        "3, 3, 40, [302][2001]",
        "4, 3, 40, noquest.htm"
    })
    void list_shouldOfferWhatBeginsHere_whatThePlayerHas_andWhereTheyCanHelp(
            int npcId, String started, int level, String page) {
        when(player.getLevel()).thenReturn(level);
        for (String number : started.isEmpty() ? new String[0] : started.split(" ")) {
            play.startQuest(player, NAMES.get(Integer.parseInt(number)), 1);
        }

        list(play.npc(npcId));

        assertThat(play.pagesOf(player)).containsExactly(page);
    }

    @Test
    void startNpcsOf_shouldLeaveOutWhereTheQuestOnlyTalks() {
        WorldLoopExtension.runInPass(() -> assertThat(quests.at(SMITH))
                .hasSize(2)
                .allSatisfy(quest -> {
                    assertThat(quests.startNpcsOf(quest)).containsExactly(GIVER);
                    assertThat(quests.npcsOf(quest)).containsExactly(GIVER, SMITH, MONUMENT);
                }));
    }

    @Test
    void list_shouldLinkEveryQuestByItsName() {
        final Npc giver = play.npc(GIVER);

        list(giver);

        final ArgumentCaptor<String> html = ArgumentCaptor.forClass(String.class);
        verify(giver).insertObjectIdAndShowChatWindow(eq(player), html.capture());
        assertThat(html.getValue())
                .containsSubsequence(
                        "Script Q00003_Earlier\">[<fstring>301</fstring>]",
                        "Script Q00020_Later\">[<fstring>2001</fstring>]");
    }

    @Test
    void talk_shouldTakeTheOldRoute_whenNoNewScriptOwnsTheName() {
        final Npc npc = play.npc(GIVER);
        final Quest old = mock(Quest.class);
        when(old.getName()).thenReturn("Q00021_Old");
        when(old.getId()).thenReturn(21);
        when(scripts.owns("Q00021_Old")).thenReturn(false);
        WorldLoopExtension.runInPass(() -> ScriptManager.getInstance().addNewQuest(old));

        talk(npc, "Q00021_Old");

        verify(old).notifyTalk(npc, player);
        verify(scripts, never()).talk(any(), any(), any());
    }

    @Test
    void talk_shouldRefuseTheQuestAfterTheFortieth() {
        beginQuests(1, 39);
        talk(play.npc(GIVER), "Q00020_Later");
        beginQuests(40, 40);
        talk(play.npc(GIVER), "Q00020_Later");

        assertThat(play.pagesOf(player)).containsExactly("talk of Q00020_Later", "fullquest.html");
    }

    @Test
    void talk_shouldBeRefused_whenTheInventoryIsNearlyFull() {
        when(player.isInventoryUnder90(true)).thenReturn(false);

        talk(play.npc(GIVER), "Q00020_Later");

        verify(player.getPort()).emit(MessageShown.of(MessageKey.INVENTORY_NEARLY_FULL));
        assertThat(play.pagesOf(player)).isEmpty();
    }

    private void beginQuests(int first, int last) {
        WorldLoopExtension.runInPass(() -> {
            for (int number = first; number <= last; number++) {
                final String name = "Q%05d_Started".formatted(number + 100);
                quests.defineForTheLog(name, number + 100);
                quests.byName(player, name).startUnasked();
            }
        });
    }
}
