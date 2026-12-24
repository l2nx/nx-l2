/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00183_RelicExploration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.cache.HtmCache;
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
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.MockedStatic;

/** After Relic Exploration a player takes one of two quests of the same NPC, and has no state of either before. */
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class NikolasChoiceTest {
    private static final int MAESTRO_NIKOLA = 30621;

    private final MockedStatic<HtmCache> pages = mockStatic(HtmCache.class);
    private final Player player = mock(Player.class);
    private final Npc nikola = mock(Npc.class);

    static List<Class<? extends Quest>> bothQuests() {
        return List.of(Q00184_ArtOfPersuasion.class, Q00185_NikolasCooperation.class);
    }

    @BeforeEach
    void finishRelicExploration() {
        pages.when(HtmCache::getInstance).thenReturn(mock(HtmCache.class));
        when(nikola.getId()).thenReturn(MAESTRO_NIKOLA);
        when(player.getLevel()).thenReturn(40);
        final QuestState explored = mock(QuestState.class);
        when(explored.isCompleted()).thenReturn(true);
        when(player.getQuestState(Q00183_RelicExploration.class.getSimpleName()))
                .thenReturn(explored);
    }

    @AfterEach
    void close() {
        pages.close();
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
    @CsvSource({"Q00184_ArtOfPersuasion, Q00185_NikolasCooperation", "Q00185_NikolasCooperation, Q00184_ArtOfPersuasion"
    })
    void onTalk_shouldOfferNothing_whenTheOtherIsTaken(String asked, String taken) {
        final Class<? extends Quest> type = bothQuests().stream()
                .filter(quest -> quest.getSimpleName().equals(asked))
                .findAny()
                .orElseThrow();
        final Quest quest = newTo(type);
        when(player.getQuestState(taken)).thenReturn(mock(QuestState.class));

        final String page = WorldLoopExtension.callInPass(() -> quest.onTalk(nikola, player));

        assertThat(page).isNotNull().doesNotStartWith("30621-");
    }

    private Quest newTo(Class<? extends Quest> type) {
        final Quest quest = mock(type, CALLS_REAL_METHODS);
        final QuestState created = mock(QuestState.class);
        when(created.isCreated()).thenReturn(true);
        doReturn(created).when(quest).newQuestState(player);
        return quest;
    }
}
