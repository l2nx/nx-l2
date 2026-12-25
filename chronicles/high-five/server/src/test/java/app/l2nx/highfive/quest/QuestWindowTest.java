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
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.highfive.cache.HtmCache;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.templates.NpcTemplate;
import app.l2nx.highfive.managers.ScriptManager;
import app.l2nx.highfive.mechanics.events.EventType;
import app.l2nx.highfive.mechanics.events.listeners.AbstractEventListener;
import app.l2nx.highfive.mechanics.events.listeners.DummyEventListener;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.mechanics.script.QuestState;
import app.l2nx.highfive.mechanics.script.State;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.model.QuestStates;
import app.l2nx.highfive.script.Scripts;
import java.util.ArrayList;
import java.util.List;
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
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class QuestWindowTest {
    private final Scripts scripts = mock(Scripts.class);
    private final Quests quests = new Quests();
    private final QuestWindow window = new QuestWindow(scripts, quests);
    private final Player player = mock(Player.class);
    private final Npc npc = mock(Npc.class);
    private final ClientPort port = mock(ClientPort.class);
    private final ScriptManager manager = mock(ScriptManager.class);
    private final List<AbstractEventListener> starts = new ArrayList<>();
    private MockedStatic<ScriptManager> managers;

    @BeforeEach
    void setUp() {
        final NpcTemplate template = mock(NpcTemplate.class);
        when(npc.getTemplate()).thenReturn(template);
        when(npc.getListeners(EventType.ON_NPC_QUEST_START)).thenReturn(starts);
        when(player.isInventoryUnder90(true)).thenReturn(true);
        when(player.getPort()).thenReturn(port);
        managers = mockStatic(ScriptManager.class);
        managers.when(ScriptManager::getInstance).thenReturn(manager);
        WorldLoopExtension.runInPass(() -> QuestStates.KEY.attach(player, new QuestStates(List.of())));
    }

    @AfterEach
    void closeStatics() {
        managers.close();
    }

    @Test
    void list_shouldOfferOldAndNewQuestsByNumber() {
        startsHere(20, "Q00020_Old");
        startsHere(3, "Q00003_New");
        when(scripts.owns("Q00003_New")).thenReturn(true);

        WorldLoopExtension.runInPass(() -> window.list(player, npc));

        final ArgumentCaptor<String> html = ArgumentCaptor.forClass(String.class);
        verify(npc).insertObjectIdAndShowChatWindow(eq(player), html.capture());
        assertThat(html.getValue())
                .containsSubsequence(
                        "Script Q00003_New\">[<fstring>301</fstring>]",
                        "Script Q00020_Old\">[<fstring>2001</fstring>]");
    }

    @Test
    void list_shouldOpenTheOnlyQuestAtOnce() {
        startsHere(3, "Q00003_New");
        when(scripts.owns("Q00003_New")).thenReturn(true);
        when(scripts.talk("Q00003_New", player, npc)).thenReturn(true);

        WorldLoopExtension.runInPass(() -> window.list(player, npc));

        verify(scripts).talk("Q00003_New", player, npc);
        verify(npc, never()).insertObjectIdAndShowChatWindow(any(), anyString());
    }

    /** They have not taken the quest, and it does not start here. */
    @ParameterizedTest(name = "at the NPC {0}, who can help: {1}")
    @CsvSource({"7, true, true", "7, false, false", "8, true, false"})
    void list_shouldOpenTheQuestOfAnother_toWhoCanHelp(int npcId, boolean canHelp, boolean opens) {
        final Quest quest = mock(Quest.class);
        when(quest.getName()).thenReturn("Q00003_New");
        when(scripts.owns("Q00003_New")).thenReturn(true);
        when(scripts.talk("Q00003_New", player, npc)).thenReturn(true);
        when(npc.getId()).thenReturn(npcId);
        quests.askForHelp(quest, 7, _ -> canHelp);

        try (MockedStatic<HtmCache> pages = mockStatic(HtmCache.class)) {
            pages.when(HtmCache::getInstance).thenReturn(mock(HtmCache.class));
            WorldLoopExtension.runInPass(() -> window.list(player, npc));
        }

        verify(scripts, times(opens ? 1 : 0)).talk("Q00003_New", player, npc);
    }

    @Test
    void talk_shouldTakeTheOldRoute_whenNoNewScriptOwnsTheName() {
        final Quest old = startsHere(20, "Q00020_Old");

        WorldLoopExtension.runInPass(() -> window.talk(player, npc, "Q00020_Old"));

        verify(old).notifyTalk(npc, player);
        verify(scripts, never()).talk(any(), any(), any());
    }

    @Test
    void talk_shouldRefuseTheQuestAfterTheFortieth() {
        final Quest old = startsHere(20, "Q00020_Old");
        startQuests(39);
        WorldLoopExtension.runInPass(() -> window.talk(player, npc, "Q00020_Old"));
        verify(old).notifyTalk(npc, player);
        startQuests(40);

        try (MockedStatic<HtmCache> pages = mockStatic(HtmCache.class)) {
            pages.when(HtmCache::getInstance).thenReturn(mock(HtmCache.class));
            WorldLoopExtension.runInPass(() -> window.talk(player, npc, "Q00020_Old"));
        }

        verify(old).notifyTalk(npc, player);
        verify(player).showHtml(any());
    }

    @Test
    void talk_shouldBeRefused_whenTheInventoryIsNearlyFull() {
        final Quest old = startsHere(20, "Q00020_Old");
        when(player.isInventoryUnder90(true)).thenReturn(false);

        WorldLoopExtension.runInPass(() -> window.talk(player, npc, "Q00020_Old"));

        verify(port).emit(MessageShown.of(MessageKey.INVENTORY_NEARLY_FULL));
        verify(old, never()).notifyTalk(any(), any());
    }

    private void startQuests(int count) {
        WorldLoopExtension.runInPass(() -> {
            for (int number = 1; number <= count; number++) {
                final Quest quest = mock(Quest.class);
                final String name = "Q%05d_Started".formatted(number + 100);
                when(quest.getId()).thenReturn(number + 100);
                when(quest.getName()).thenReturn(name);
                when(manager.getScript(name)).thenReturn(quest);
                new QuestState(quest, player, State.STARTED);
            }
        });
    }

    private Quest startsHere(int number, String name) {
        final Quest quest = mock(Quest.class);
        when(quest.getId()).thenReturn(number);
        when(quest.getNpcStringId()).thenReturn(number);
        when(quest.getName()).thenReturn(name);
        when(manager.getScript(name)).thenReturn(quest);
        starts.add(new DummyEventListener(null, EventType.ON_NPC_QUEST_START, quest));
        return quest;
    }
}
