/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.mechanics.olympiad;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.cache.HtmCache;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.html.DialogWindows;
import app.l2nx.highfive.html.HtmlDialog;
import app.l2nx.highfive.managers.AntiFeedManager;
import app.l2nx.highfive.managers.HandysBlockCheckerManager;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.playerclass.PlayerClasses;
import app.l2nx.highfive.rank.Ranks;
import app.l2nx.highfive.util.StatSet;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class OlympiadManagerTest {
    private static final int GLADIATOR = 88;
    private static final int SAGITTARIUS = 92;

    private final Olympiad olympiad = mock(Olympiad.class);
    private final OlympiadGameManager games = mock(OlympiadGameManager.class);

    private MockedStatic<Olympiad> olympiadBridge;
    private MockedStatic<OlympiadGameManager> gamesBridge;
    private final AntiFeedManager addresses = mock(AntiFeedManager.class);
    private MockedStatic<AntiFeedManager> addressesBridge;
    private OlympiadManager manager;
    private int nextObjectId = 268_480_000;

    @BeforeEach
    void openCompetition() {
        when(olympiad.inCompPeriod()).thenReturn(true);
        when(olympiad.getMillisToCompEnd()).thenReturn(3_600_000L);
        when(olympiad.getRemainingWeeklyMatches(anyInt())).thenReturn(70);
        when(olympiad.getRemainingWeeklyMatchesClassed(anyInt())).thenReturn(30);
        when(olympiad.getNobleStats(anyInt())).thenReturn(new StatSet());
        when(olympiad.getNoblePoints(anyInt())).thenReturn(18);
        olympiadBridge = mockStatic(Olympiad.class);
        olympiadBridge.when(Olympiad::getInstance).thenReturn(olympiad);
        gamesBridge = mockStatic(OlympiadGameManager.class);
        gamesBridge.when(OlympiadGameManager::getInstance).thenReturn(games);
        addressesBridge = mockStatic(AntiFeedManager.class);
        addressesBridge.when(AntiFeedManager::getInstance).thenReturn(addresses);
        manager = new OlympiadManager();
    }

    @AfterEach
    void closeBridges() {
        addressesBridge.close();
        gamesBridge.close();
        olympiadBridge.close();
    }

    private Player noble(int baseClass) {
        final Player noble = mock(Player.class);
        when(noble.getObjectId()).thenReturn(nextObjectId++);
        PlayerClasses.setBase(noble, baseClass);
        Ranks.keep(noble, true, false);
        when(noble.isInventoryUnder90(true)).thenReturn(true);
        return noble;
    }

    /** @return the three, the leader first */
    private List<Player> team() {
        final List<Player> members = List.of(noble(GLADIATOR), noble(GLADIATOR), noble(SAGITTARIUS));
        final Player leader = members.getFirst();
        final Party party = mock(Party.class);
        when(party.getMemberCount()).thenReturn(members.size());
        when(party.isLeader(leader)).thenReturn(true);
        doAnswer(call -> call.<List<Player>>getArgument(0).addAll(members))
                .when(party)
                .collectMembers(any());
        when(leader.getParty()).thenReturn(party);
        return members;
    }

    @Nested
    class GetCountOpponents {
        @Test
        void getCountOpponents_shouldCountEveryClassedNoble_whenAClassHasSeveral() {
            final int actual = WorldLoopExtension.callInPass(() -> {
                manager.registerNoble(noble(GLADIATOR), CompetitionType.CLASSED);
                manager.registerNoble(noble(GLADIATOR), CompetitionType.CLASSED);
                manager.registerNoble(noble(SAGITTARIUS), CompetitionType.CLASSED);
                return manager.getCountOpponents();
            });

            assertThat(actual).isEqualTo(3);
        }

        @Test
        void getCountOpponents_shouldCountEveryMemberOfATeam() {
            when(olympiad.getRemainingWeeklyMatchesTeam(anyInt())).thenReturn(10);

            final int actual = WorldLoopExtension.callInPass(() -> {
                manager.registerNoble(team().getFirst(), CompetitionType.TEAMS);
                manager.registerNoble(noble(GLADIATOR), CompetitionType.CLASSED);
                return manager.getCountOpponents();
            });

            assertThat(actual).isEqualTo(4);
        }
    }

    @Nested
    class RegisterNoble {
        private final MockedStatic<HtmCache> pagesBridge = mockStatic(HtmCache.class);
        private final MockedStatic<DialogWindows> windows = mockStatic(DialogWindows.class);

        @AfterEach
        void close() {
            windows.close();
            pagesBridge.close();
        }

        @Test
        void registerNoble_shouldLeadTheLeaderBackToItsOwnNpc_whenAMemberHasNoPoints() {
            final HtmCache pages = mock(HtmCache.class);
            when(pages.getHtm(any(), any())).thenReturn("<html>npc_%objectId%_</html>");
            pagesBridge.when(HtmCache::getInstance).thenReturn(pages);
            final List<Player> team = WorldLoopExtension.callInPass(() -> team());
            final Player leader = team.getFirst();
            final Player member = team.get(1);
            final int memberId = member.getObjectId();
            windows.when(() -> DialogWindows.lastNpcHandle(leader)).thenReturn(10);
            windows.when(() -> DialogWindows.lastNpcHandle(member)).thenReturn(20);
            when(olympiad.getRemainingWeeklyMatchesTeam(anyInt())).thenReturn(10);
            when(olympiad.getNoblePoints(memberId)).thenReturn(0);

            WorldLoopExtension.runInPass(() -> manager.registerNoble(leader, CompetitionType.TEAMS));

            final ArgumentCaptor<HtmlDialog> shown = ArgumentCaptor.captor();
            verify(leader).showHtml(shown.capture());
            assertThat(shown.getValue().getHtml()).contains("npc_10_");
        }
    }

    @Nested
    class OnAListOfTheBlockChecker {
        private final Player leader = WorldLoopExtension.callInPass(() -> team().getFirst());

        @AfterEach
        void emptyTheLists() {
            WorldLoopExtension.runInPass(
                    () -> HandysBlockCheckerManager.getInstance().startUpParticipantsQueue());
        }

        @ParameterizedTest
        @EnumSource(names = {"CLASSED", "NON_CLASSED", "TEAMS"})
        void registerNoble_shouldRefuse_whenSomebodyOfThemWaitsForAnotherMatch(CompetitionType type) {
            when(olympiad.getRemainingWeeklyMatchesTeam(anyInt())).thenReturn(10);
            final List<Player> members = new ArrayList<>();

            final boolean registered = WorldLoopExtension.callInPass(() -> {
                leader.getParty().collectMembers(members);
                final HandysBlockCheckerManager arenas = HandysBlockCheckerManager.getInstance();
                arenas.startUpParticipantsQueue();
                arenas.getHolder(0).addPlayer(type == CompetitionType.TEAMS ? members.getLast() : leader, 0);
                return manager.registerNoble(leader, type);
            });

            assertThat(registered).isFalse();
            verify(leader).tell(ServerText.CANNOT_JOIN_OLYMPIAD_IN_EVENT);
        }
    }

    /** One address may have so many nobles waiting or in a match, and no more. */
    @Nested
    class GiveBackThePlace {
        private final Player noble = WorldLoopExtension.callInPass(() -> noble(GLADIATOR));

        private void verifyGivenBack(int times) {
            verify(addresses, times(times)).removeCharacter(AntiFeedManager.OLYMPIAD_ID, noble.getObjectId());
        }

        @Test
        void removeDisconnectedCompetitor_shouldGiveItBack_whenTheNobleWaited() {
            WorldLoopExtension.runInPass(() -> {
                manager.registerNoble(noble, CompetitionType.CLASSED);

                manager.removeDisconnectedCompetitor(noble);
            });

            verifyGivenBack(1);
        }

        @Test
        void registerNoble_shouldGiveItBack_whenALaterCheckRefuses() {
            when(olympiad.getRemainingWeeklyMatchesClassed(anyInt())).thenReturn(0);

            WorldLoopExtension.runInPass(() -> manager.registerNoble(noble, CompetitionType.CLASSED));

            verifyGivenBack(1);
        }

        @Test
        void giveBackThePlace_shouldKeepIt_whileTheNobleWaits() {
            WorldLoopExtension.runInPass(() -> {
                manager.registerNoble(noble, CompetitionType.CLASSED);

                manager.giveBackThePlace(noble.getObjectId());
            });

            verifyGivenBack(0);
        }

        @Test
        void giveBackThePlace_shouldKeepIt_whileTheNobleIsInAMatch() {
            when(games.isInAMatch(noble.getObjectId())).thenReturn(true);

            WorldLoopExtension.runInPass(() -> manager.giveBackThePlace(noble.getObjectId()));

            verifyGivenBack(0);
        }
    }
}
