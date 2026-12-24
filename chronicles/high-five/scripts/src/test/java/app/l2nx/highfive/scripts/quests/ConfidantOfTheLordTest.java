/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.cache.HtmCache;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.managers.CastleManager;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.mechanics.siege.Castle;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.scripts.quests.Q00708_PathToBecomingALordGludio.Q00708_PathToBecomingALordGludio;
import app.l2nx.highfive.scripts.quests.Q00709_PathToBecomingALordDion.Q00709_PathToBecomingALordDion;
import app.l2nx.highfive.scripts.quests.Q00711_PathToBecomingALordInnadril.Q00711_PathToBecomingALordInnadril;
import app.l2nx.highfive.scripts.quests.Q00716_PathToBecomingALordRune.Q00716_PathToBecomingALordRune;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.MockedStatic;

/** Four quests of the castle lords go on with one member of the clan, whom the lord has chosen. */
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class ConfidantOfTheLordTest {
    private final MockedStatic<HtmCache> pages = mockStatic(HtmCache.class);
    private final MockedStatic<CastleManager> castles = mockStatic(CastleManager.class);
    private final Clan clan = mock(Clan.class);
    private final Player lord = member(1);
    private final Player chosen = member(2);
    private final Player other = member(3);
    private final Npc npc = mock(Npc.class);

    @BeforeEach
    void giveTheClanACastle() {
        pages.when(HtmCache::getInstance).thenReturn(mock(HtmCache.class));
        final Castle castle = mock(Castle.class);
        when(castle.getOwner()).thenReturn(clan);
        when(clan.getLeaderPlayer()).thenReturn(lord);
        final CastleManager manager = mock(CastleManager.class);
        when(manager.getCastleById(anyInt())).thenReturn(castle);
        castles.when(CastleManager::getInstance).thenReturn(manager);
    }

    @AfterEach
    void close() {
        castles.close();
        pages.close();
    }

    private Player member(int handle) {
        final Player player = mock(Player.class);
        when(player.getObjectId()).thenReturn(handle);
        when(player.getCharacterId()).thenReturn(new UUID(0, handle));
        when(player.getClan()).thenReturn(clan);
        return player;
    }

    static Stream<Arguments> quests() {
        return Stream.of(
                Arguments.of(Q00708_PathToBecomingALordGludio.class, 2, "35100-08.html", 3, 30298, "30298-01.html"),
                Arguments.of(Q00709_PathToBecomingALordDion.class, 2, "35142-06.html", 3, 31418, "31418-01.html"),
                Arguments.of(Q00711_PathToBecomingALordInnadril.class, 2, "35316-08.html", 3, 30969, "30969-01.html"),
                Arguments.of(Q00711_PathToBecomingALordInnadril.class, 2, "35316-08.html", 4, 30969, "30969-03.html"),
                Arguments.of(Q00716_PathToBecomingALordRune.class, 4, "35509-08.html", 5, 31328, "31328-01.html"));
    }

    @ParameterizedTest(name = "{0}, the lord at step {3}")
    @MethodSource("quests")
    void onTalk_shouldKnowTheChosenMember_afterARestartGaveEverybodyAnotherHandle(
            Class<? extends Quest> type, int before, String chooses, int stepOfTheLord, int nextNpc, String nextPage) {
        final Quest quest = mock(type, CALLS_REAL_METHODS);
        final QuestProgress ofTheLord = QuestProgress.of(lord);
        ofTheLord.set("cond", before);
        QuestProgress.of(chosen).set("cond", 0);
        QuestProgress.of(other).set("cond", 0);
        when(npc.getId()).thenReturn(nextNpc);
        WorldLoopExtension.runInPass(() -> quest.onEvent(chooses, npc, chosen));

        ofTheLord.set("cond", stepOfTheLord);
        when(chosen.getObjectId()).thenReturn(3);
        when(other.getObjectId()).thenReturn(2);

        assertThat(WorldLoopExtension.<String>callInPass(() -> quest.onTalk(npc, other)))
                .isNotEqualTo(nextPage);
        assertThat(WorldLoopExtension.<String>callInPass(() -> quest.onTalk(npc, chosen)))
                .isEqualTo(nextPage);
    }
}
