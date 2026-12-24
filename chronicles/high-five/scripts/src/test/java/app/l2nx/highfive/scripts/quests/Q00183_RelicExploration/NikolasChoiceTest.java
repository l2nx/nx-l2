/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00183_RelicExploration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.mechanics.script.QuestState;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.scripts.quests.Q00184_ArtOfPersuasion.Q00184_ArtOfPersuasion;
import app.l2nx.highfive.scripts.quests.Q00185_NikolasCooperation.Q00185_NikolasCooperation;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.MockedStatic;

/** After Relic Exploration a player takes one of two quests of the same NPC, and has no state of either before. */
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class NikolasChoiceTest {
    private static final int MAESTRO_NIKOLA = 30621;
    private static final String NOTHING = "nothing for you";

    private final MockedStatic<Quest> questStatics = mockStatic(Quest.class);
    private final Player player = mock(Player.class);
    private final Npc nikola = mock(Npc.class);
    private final QuestState explored = mock(QuestState.class);

    static List<Class<? extends Quest>> bothQuests() {
        return List.of(Q00184_ArtOfPersuasion.class, Q00185_NikolasCooperation.class);
    }

    @BeforeEach
    void finishRelicExploration() {
        questStatics.when(() -> Quest.getNoQuestMsg(player)).thenReturn(NOTHING);
        when(nikola.getId()).thenReturn(MAESTRO_NIKOLA);
        when(player.getLevel()).thenReturn(40);
        when(explored.isCompleted()).thenReturn(true);
        when(player.getQuestState(Q00183_RelicExploration.class.getSimpleName()))
                .thenReturn(explored);
    }

    @AfterEach
    void close() {
        questStatics.close();
    }

    @ParameterizedTest
    @MethodSource("bothQuests")
    void onEvent_shouldOpenTheOffer_whenThePlayerHasNoStateOfTheQuest(Class<? extends Quest> type) {
        final Quest quest = newTo(type);

        final String page = WorldLoopExtension.callInPass(() -> quest.onEvent("30621-03.htm", nikola, player));

        assertThat(page).isEqualTo("30621-03.htm");
    }

    @ParameterizedTest
    @MethodSource("bothQuests")
    void onTalk_shouldOfferBoth_whenNeitherIsTaken(Class<? extends Quest> type) {
        final Quest quest = newTo(type);

        final String page = WorldLoopExtension.callInPass(() -> quest.onTalk(nikola, player));

        assertThat(page).isEqualTo("30621-01.htm");
    }

    @ParameterizedTest
    @MethodSource("bothQuests")
    void onEvent_shouldStartTheQuest(Class<? extends Quest> type) {
        final Quest quest = newTo(type);

        assertThat(accept(quest)).isEqualTo("30621-06.htm");

        verify(player.getQuestState(type.getSimpleName())).startQuest();
    }

    @ParameterizedTest
    @MethodSource("bothQuests")
    void onEvent_shouldNotStartTheSecondQuest_whenItsPageIsStillOpen(Class<? extends Quest> type) {
        final Quest second = newTo(type);
        WorldLoopExtension.callInPass(() -> second.onEvent("30621-03.htm", nikola, player));
        accept(newTo(theOther(type)));

        assertThat(accept(second)).isEqualTo(NOTHING);

        verify(player.getQuestState(type.getSimpleName()), never()).startQuest();
    }

    @ParameterizedTest
    @MethodSource("bothQuests")
    void onEvent_shouldNotStartTheQuest_whenRelicExplorationIsNotDone(Class<? extends Quest> type) {
        final Quest quest = newTo(type);
        when(explored.isCompleted()).thenReturn(false);

        assertThat(accept(quest)).isEqualTo(NOTHING);

        verify(player.getQuestState(type.getSimpleName()), never()).startQuest();
    }

    @ParameterizedTest
    @MethodSource("bothQuests")
    void onEvent_shouldNotStartTheQuest_whenTheLevelIsTooLow(Class<? extends Quest> type) {
        final Quest quest = newTo(type);
        when(player.getLevel()).thenReturn(39);

        assertThat(accept(quest)).isEqualTo("30621-02.htm");

        verify(player.getQuestState(type.getSimpleName()), never()).startQuest();
    }

    @ParameterizedTest
    @MethodSource("bothQuests")
    void onTalk_shouldOfferNothing_whenTheOtherIsTaken(Class<? extends Quest> type) {
        final Quest quest = newTo(type);
        accept(newTo(theOther(type)));

        final String page = WorldLoopExtension.callInPass(() -> quest.onTalk(nikola, player));

        assertThat(page).isEqualTo(NOTHING);
    }

    private static Class<? extends Quest> theOther(Class<? extends Quest> type) {
        return bothQuests().stream().filter(quest -> quest != type).findAny().orElseThrow();
    }

    /** The player opens the offer, which makes the state, and takes the quest at once. */
    private String accept(Quest quest) {
        return WorldLoopExtension.callInPass(() -> {
            if (player.getQuestState(quest.getName()) == null) {
                quest.onEvent("30621-03.htm", nikola, player);
            }
            return quest.onEvent("30621-06.htm", nikola, player);
        });
    }

    private Quest newTo(Class<? extends Quest> type) {
        final Quest quest = mock(type, CALLS_REAL_METHODS);
        doAnswer(_ -> {
                    final QuestState state = mock(QuestState.class);
                    when(state.isCreated()).thenReturn(true);
                    doAnswer(_ -> when(state.isCreated()).thenReturn(false))
                            .when(state)
                            .startQuest();
                    when(player.getQuestState(type.getSimpleName())).thenReturn(state);
                    return state;
                })
                .when(quest)
                .newQuestState(player);
        return quest;
    }
}
