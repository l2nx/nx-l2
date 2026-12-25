/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package app.l2nx.highfive.scripts.ai.others.CastleSiegeManager;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mechanics.siege.Castle;
import app.l2nx.highfive.mechanics.siege.Siege;
import app.l2nx.highfive.mechanics.siege.clanhalls.SiegableHall;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.script.ScriptPlay;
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
class CastleSiegeManagerTest {
    private static final int CLAN = 7;
    private static final int OTHER_CLAN = 8;
    private static final int GIRAN_MESSENGER = 35188;
    private static final int DEVASTATED_CASTLE_MESSENGER = 35420;

    private final Castle castle = mock(Castle.class);
    private final Siege castleSiege = mock(Siege.class);
    private final SiegableHall hall = mock(SiegableHall.class);
    private ScriptPlay play;
    private Player leader;

    @BeforeEach
    void leadAClanWithACastle() {
        play = new ScriptPlay(new CastleSiegeManager());
        leader = play.player();
        when(leader.isClanLeader()).thenReturn(true);
        when(leader.getClanId()).thenReturn(CLAN);
        when(castle.getOwnerId()).thenReturn(CLAN);
        when(castle.getSiege()).thenReturn(castleSiege);
    }

    @AfterEach
    void close() {
        play.close();
    }

    @ParameterizedTest
    @CsvSource({"false", "true"})
    void messengerOfAHall_shouldShowTheSiegeOfTheHall_toTheLeaderWithTheCastleNearby(boolean castleInSiege) {
        when(castleSiege.isInProgress()).thenReturn(castleInSiege);

        play.firstTalk(leader, messengerOfTheHall());

        verify(hall).showSiegeInfo(leader);
        assertThat(play.pagesOf(leader)).isEmpty();
    }

    @Test
    void messengerOfAHall_shouldRegisterNobody_whileItsSiegeRuns() {
        when(hall.isInSiege()).thenReturn(true);

        play.firstTalk(leader, messengerOfTheHall());

        verify(hall, never()).showSiegeInfo(leader);
        assertThat(play.pagesOf(leader)).containsExactly("CastleSiegeManager-02.html");
    }

    @ParameterizedTest
    @CsvSource({"false, CastleSiegeManager-01.html", "true, CastleSiegeManager.html"})
    void messengerOfACastle_shouldGreetItsLord(boolean inSiege, String page) {
        when(castleSiege.isInProgress()).thenReturn(inSiege);

        play.firstTalk(leader, messenger(GIRAN_MESSENGER));

        verify(castleSiege, never()).listRegisterClan(leader);
        assertThat(play.pagesOf(leader)).containsExactly(page);
    }

    @Test
    void messengerOfACastle_shouldShowItsSiege_toEverybodyElse() {
        when(castle.getOwnerId()).thenReturn(OTHER_CLAN);

        play.firstTalk(leader, messenger(GIRAN_MESSENGER));

        verify(castleSiege).listRegisterClan(leader);
        assertThat(play.pagesOf(leader)).isEmpty();
    }

    @Test
    void messengerOfACastle_shouldSendAnEnemyAway_duringTheSiege() {
        when(castle.getOwnerId()).thenReturn(OTHER_CLAN);
        when(castleSiege.isInProgress()).thenReturn(true);

        play.firstTalk(leader, messenger(GIRAN_MESSENGER));

        verify(castleSiege, never()).listRegisterClan(leader);
        assertThat(play.pagesOf(leader)).containsExactly("CastleSiegeManager-02.html");
    }

    private Npc messengerOfTheHall() {
        final Npc npc = messenger(DEVASTATED_CASTLE_MESSENGER);
        when(npc.getConquerableHall()).thenReturn(hall);
        return npc;
    }

    private Npc messenger(int npcId) {
        final Npc npc = play.npc(npcId);
        when(npc.getCastle()).thenReturn(castle);
        return npc;
    }
}
