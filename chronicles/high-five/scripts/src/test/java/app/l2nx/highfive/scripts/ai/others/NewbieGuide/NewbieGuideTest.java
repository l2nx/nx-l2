/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.others.NewbieGuide;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.creature.Race;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.item.HeldItems;
import app.l2nx.highfive.managers.ScriptManager;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.mechanics.script.QuestState;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.scripts.quests.QuestProgress;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.MockedStatic;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class NewbieGuideTest {
    private static final int SOULSHOTS = 5_789;
    private static final int SCROLLS = 8_594;
    private static final int GUIDE_MISSION = 41;

    private final HeldItems items = new HeldItems();
    private final Player novice = items.player(80, 80, 1_000_000);
    private final MockedStatic<Quest> gifts = mockStatic(Quest.class);
    private final MockedStatic<ScriptManager> scripts = mockStatic(ScriptManager.class);

    @AfterEach
    void close() {
        scripts.close();
        gifts.close();
        items.close();
    }

    /** Whatever the tutorial remembers. */
    @Test
    void firstTalk_shouldGiveShotsAndScrollsOnce() {
        scripts.when(ScriptManager::getInstance).thenReturn(mock(ScriptManager.class));
        when(novice.getLevel()).thenReturn(10);
        when(novice.getRace()).thenReturn(Race.HUMAN);
        when(novice.getPlayerClass()).thenReturn(PlayerClass.FIGHTER);
        final Npc npc = mock(Npc.class);
        when(npc.getRace()).thenReturn(Race.HUMAN);
        final NewbieGuide guide = mock(NewbieGuide.class, CALLS_REAL_METHODS);
        doReturn(mock(QuestState.class)).when(guide).getQuestState(any(), eq(true));

        WorldLoopExtension.runInPass(() -> {
            for (int i = 0; i < 2; i++) {
                final QuestState tutorial = mock(QuestState.class);
                ReflectionTestUtils.invokeMethod(guide, "talkGuide", novice, npc, tutorial);
            }
        });

        gifts.verify(() -> Quest.giveItems(any(), eq(SOULSHOTS), eq(200L)));
        gifts.verify(() -> Quest.giveItems(any(), eq(SCROLLS), eq(2L)));
    }

    @Test
    void errandDone_shouldBePaidOnce() {
        final ScriptManager manager = mock(ScriptManager.class);
        scripts.when(ScriptManager::getInstance).thenReturn(manager);
        when(novice.getLevel()).thenReturn(3);
        when(novice.getRace()).thenReturn(Race.HUMAN);
        when(novice.getPlayerClass()).thenReturn(PlayerClass.FIGHTER);
        final Npc npc = mock(Npc.class);
        when(npc.getRace()).thenReturn(Race.HUMAN);
        final NewbieGuide guide = mock(NewbieGuide.class, CALLS_REAL_METHODS);
        when(manager.getScript("NewbieGuide")).thenReturn(guide);
        QuestProgress.of(novice);
        final QuestState memory = novice.getQuestState("NewbieGuide");
        doReturn(memory).when(guide).getQuestState(any(), eq(true));
        final List<String> pages = new ArrayList<>();

        WorldLoopExtension.runInPass(() -> {
            NewbieGuide.finishErrand(novice, 1, NpcStringId.DELIVERY_DUTY_COMPLETE_N_GO_FIND_THE_NEWBIE_GUIDE);
            for (int i = 0; i < 2; i++) {
                final QuestState tutorial = mock(QuestState.class);
                pages.add(ReflectionTestUtils.invokeMethod(guide, "talkGuide", novice, npc, tutorial));
            }
        });

        gifts.verify(() -> Quest.giveAdena(novice, 1_186, true));
        assertThat(pages).containsExactly("newbie-guide-02.htm", "newbie-guide-08.htm");
    }

    @Test
    void errandPaidBefore_shouldGiveNothing() {
        scripts.when(ScriptManager::getInstance).thenReturn(mock(ScriptManager.class));
        when(novice.getLevel()).thenReturn(3);
        final NewbieGuide guide = mock(NewbieGuide.class, CALLS_REAL_METHODS);
        QuestProgress.of(novice);
        final QuestState memory = novice.getQuestState("NewbieGuide");
        doReturn(memory).when(guide).getQuestState(any(), eq(true));
        guide.setNRMemo(memory, GUIDE_MISSION);
        guide.setNRMemoState(memory, GUIDE_MISSION, 21);
        final QuestState tutorial = mock(QuestState.class);
        when(tutorial.getMemoStateEx(1)).thenReturn(5);
        final List<String> pages = new ArrayList<>();

        WorldLoopExtension.runInPass(() ->
                pages.add(ReflectionTestUtils.invokeMethod(guide, "talkGuide", novice, mock(Npc.class), tutorial)));

        gifts.verifyNoInteractions();
        assertThat(pages).containsExactly("newbie-guide-08.htm");
        assertThat(guide.getNRMemoState(memory, GUIDE_MISSION)).isEqualTo(21);
    }

    @Test
    void firstTalk_shouldSendToGuardCaptainGilbert_whenHisErrandIsNotDone() {
        final NewbieGuide guide = guideWhoRemembers(100);

        assertThat(talkOnce(guide)).isEqualTo("newbie-guide-04a.htm");

        gifts.verify(() -> Quest.giveAdena(any(), anyLong(), anyBoolean()), never());
        assertThat(memoryOf(guide)).isEqualTo(100);
    }

    @Test
    void firstTalk_shouldPayTheErrandOfGuardCaptainGilbertOnce() {
        final NewbieGuide guide = guideWhoRemembers(1_100);

        assertThat(talkOnce(guide)).isEqualTo("newbie-guide-05a.htm");
        assertThat(talkOnce(guide)).isEqualTo("newbie-guide-09g.htm");

        gifts.verify(() -> Quest.giveAdena(novice, 12_928, true));
        assertThat(memoryOf(guide)).isEqualTo(11_100);
    }

    @ParameterizedTest
    @CsvSource({"ORC, newbie-guide-05f.htm, -46808, -113184, -112", "KAMAEL, newbie-guide-05h.htm, -118080, 42835, 720"
    })
    void firstTalk_shouldPointToTheOneOnThePage(Race race, String page, int x, int y, int z) {
        final NewbieGuide guide = guideWhoRemembers(1_100);
        when(novice.getRace()).thenReturn(race);

        assertThat(talkOnce(guide)).isEqualTo(page);

        gifts.verify(() -> Quest.addRadar(novice, x, y, z));
    }

    /** A Human Fighter of level 6 meets him for the first time. */
    private NewbieGuide guideWhoRemembers(int errands) {
        scripts.when(ScriptManager::getInstance).thenReturn(mock(ScriptManager.class));
        when(novice.getLevel()).thenReturn(6);
        when(novice.getRace()).thenReturn(Race.HUMAN);
        when(novice.getPlayerClass()).thenReturn(PlayerClass.FIGHTER);
        final NewbieGuide guide = mock(NewbieGuide.class, CALLS_REAL_METHODS);
        QuestProgress.of(novice);
        final QuestState memory = novice.getQuestState("NewbieGuide");
        doReturn(memory).when(guide).getQuestState(any(), eq(true));
        guide.setNRMemo(memory, GUIDE_MISSION);
        guide.setNRMemoState(memory, GUIDE_MISSION, errands);
        return guide;
    }

    private int memoryOf(NewbieGuide guide) {
        return guide.getNRMemoState(novice.getQuestState("NewbieGuide"), GUIDE_MISSION);
    }

    private String talkOnce(NewbieGuide guide) {
        final Npc npc = mock(Npc.class);
        when(npc.getRace()).thenReturn(Race.HUMAN);
        final QuestState tutorial = mock(QuestState.class);
        return WorldLoopExtension.callInPass(
                () -> ReflectionTestUtils.<String>invokeMethod(guide, "talkGuide", novice, npc, tutorial));
    }
}
