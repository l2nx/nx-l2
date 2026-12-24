/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.mechanics.olympiad;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.managers.AntiFeedManager;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.playerclass.PlayerClasses;
import app.l2nx.highfive.rank.Ranks;
import app.l2nx.highfive.util.StatSet;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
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
