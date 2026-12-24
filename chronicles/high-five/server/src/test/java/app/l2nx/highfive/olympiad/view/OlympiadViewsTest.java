/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.olympiad.view;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.mechanics.olympiad.AbstractOlympiadGame;
import app.l2nx.highfive.mechanics.olympiad.CompetitionType;
import app.l2nx.highfive.mechanics.olympiad.Hero;
import app.l2nx.highfive.mechanics.olympiad.Olympiad;
import app.l2nx.highfive.mechanics.olympiad.OlympiadGameManager;
import app.l2nx.highfive.mechanics.olympiad.OlympiadGameTask;
import app.l2nx.highfive.mechanics.olympiad.Participant;
import app.l2nx.highfive.olympiad.OlympiadMatches;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.util.StatSet;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class OlympiadViewsTest {
    @Test
    void matches_shouldBeThoseThatGoOn() {
        final OlympiadGameManager manager = mock(OlympiadGameManager.class);
        final OlympiadGameTask fights = task(1, true, false);
        when(fights.isBattleStarted()).thenReturn(true);
        final OlympiadGameTask prepares = task(2, true, false);
        final OlympiadGameTask waits = task(3, false, false);
        final OlympiadGameTask over = task(4, true, true);
        when(manager.getNumberOfStadiums()).thenReturn(4);
        when(manager.getOlympiadTask(0)).thenReturn(fights);
        when(manager.getOlympiadTask(1)).thenReturn(prepares);
        when(manager.getOlympiadTask(2)).thenReturn(waits);
        when(manager.getOlympiadTask(3)).thenReturn(over);

        try (MockedStatic<OlympiadGameManager> managers = mockStatic(OlympiadGameManager.class)) {
            managers.when(OlympiadGameManager::getInstance).thenReturn(manager);

            assertThat(OlympiadMatchesShown.now().matches())
                    .containsExactly(
                            new OlympiadMatchesShown.Match(1, CompetitionType.CLASSED, true, "Al", "Bo"),
                            new OlympiadMatchesShown.Match(2, CompetitionType.CLASSED, false, "Al", "Bo"));
        }
    }

    @Test
    void participant_shouldBeShownWithWhatIsLeftOfHpAndCp() {
        final Player player = mock(Player.class);
        WorldLoopExtension.runInPass(() -> OlympiadMatches.enterArena(player, 1, 1, 0));
        when(player.getObjectId()).thenReturn(7);
        when(player.getName()).thenReturn("Al");
        when(player.getPlayerClass()).thenReturn(PlayerClass.DUELIST);
        when(player.getCurrentHp()).thenReturn(10.9);
        when(player.getMaxHp()).thenReturn(20);
        when(player.getCurrentCp()).thenReturn(30.9);
        when(player.getMaxCp()).thenReturn(40);

        assertThat(WorldLoopExtension.callInPass(() -> OlympiadParticipantShown.of(player)))
                .isEqualTo(new OlympiadParticipantShown(1, 7, "Al", PlayerClass.DUELIST.getId(), 10, 20, 30, 40));
    }

    @Test
    void heroes_shouldBeShownWithTheirClanAndAlliance() {
        final StatSet hero = new StatSet();
        hero.set(Olympiad.CHAR_NAME, "Al");
        hero.set(Olympiad.CLASS_ID, 88);
        hero.set(Hero.CLAN_NAME, "Clan");
        hero.set(Hero.CLAN_CREST, 5);
        hero.set(Hero.ALLY_NAME, "Ally");
        hero.set(Hero.ALLY_CREST, 6);
        hero.set(Hero.COUNT, 2);
        final StatSet loner = new StatSet();
        loner.set(Olympiad.CHAR_NAME, "Bo");
        loner.set(Olympiad.CLASS_ID, 89);
        loner.set(Hero.COUNT, 1);
        final Hero heroes = mock(Hero.class);
        final Map<Integer, StatSet> both = new LinkedHashMap<>();
        both.put(1, hero);
        both.put(2, loner);
        when(heroes.getHeroes()).thenReturn(both);

        try (MockedStatic<Hero> holder = mockStatic(Hero.class)) {
            holder.when(Hero::getInstance).thenReturn(heroes);

            assertThat(HeroesShown.now().heroes())
                    .containsExactly(
                            new HeroesShown.HeroView("Al", 88, "Clan", 5, "Ally", 6, 2),
                            new HeroesShown.HeroView("Bo", 89, null, 0, null, 0, 1));
        }
    }

    /** One who is gone keeps a window with their name, empty of HP. */
    @Test
    void participant_shouldBeShown_whenTheirPlayerIsGone() {
        final Participant gone = mock(Participant.class);
        when(gone.getSide()).thenReturn(2);
        when(gone.getObjectId()).thenReturn(7);
        when(gone.getName()).thenReturn("Al");
        when(gone.getBaseClass()).thenReturn(88);

        assertThat(OlympiadParticipantShown.of(gone))
                .isEqualTo(new OlympiadParticipantShown(2, 7, "Al", 88, 0, 100, 0, 100));
    }

    private static OlympiadGameTask task(int stadium, boolean started, boolean finished) {
        final AbstractOlympiadGame game = mock(AbstractOlympiadGame.class);
        when(game.getStadiumId()).thenReturn(stadium);
        when(game.getType()).thenReturn(CompetitionType.CLASSED);
        when(game.getPlayerNames()).thenReturn(new String[] {"Al", "Bo"});
        final OlympiadGameTask task = mock(OlympiadGameTask.class);
        when(task.getGame()).thenReturn(game);
        when(task.isGameStarted()).thenReturn(started);
        when(task.isBattleFinished()).thenReturn(finished);
        return task;
    }
}
