/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.TerritoryWarScripts;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.managers.TerritoryWarManager;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.QuestCounter;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.PlayerPlay;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.scripts.quests.Q00147_PathtoBecominganEliteMercenary.Q00147_PathtoBecominganEliteMercenary;
import app.l2nx.highfive.scripts.quests.Q00148_PathtoBecominganExaltedMercenary.Q00148_PathtoBecominganExaltedMercenary;
import app.l2nx.highfive.scripts.quests.Q00176_StepsForHonor.Q00176_StepsForHonor;
import app.l2nx.highfive.territory.TerritoryWars;
import app.l2nx.highfive.world.combat.CreatureDied;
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
class WarQuestStepsTest {
    private static final String ELITE = "Q00147_PathtoBecominganEliteMercenary";
    private static final String EXALTED = "Q00148_PathtoBecominganExaltedMercenary";
    private static final String HONOR = "Q00176_StepsForHonor";

    private static final int OWN_TERRITORY = 81;
    private static final int ENEMY_TERRITORY = 82;
    private static final int CATAPULT = 36500;

    private final Bag bag = new Bag();
    private final Quests quests = spy(new Quests());
    private final TerritoryWarManager manager = mock(TerritoryWarManager.class);
    private final TerritoryWars wars = new TerritoryWars(manager);
    private final TerritoryWarQuests script = new TerritoryWarQuests(wars, quests);
    private final ScriptPlay play = new ScriptPlay(script);
    private final Player player = play.player();
    private final Player enemy = play.player();

    @BeforeEach
    void beginTheWar() {
        // It takes the script's ear for the entry of players away, which all tests of the JVM share.
        new PlayerPlay(play, script);
        doNothing().when(quests).rewardExperience(any(), anyLong(), anyInt());
        WorldLoopExtension.runInPass(() -> {
            ScriptPlay.register(new Q00147_PathtoBecominganEliteMercenary(quests, bag));
            ScriptPlay.register(new Q00148_PathtoBecominganExaltedMercenary(quests, bag));
            ScriptPlay.register(new Q00176_StepsForHonor(quests, bag, wars));
        });
        when(manager.isTWInProgress()).thenReturn(true);
        when(manager.getRegisteredTerritoryId(player)).thenReturn(OWN_TERRITORY);
        when(manager.getRegisteredTerritoryId(enemy)).thenReturn(ENEMY_TERRITORY);
        when(player.controller()).thenReturn(player);
        when(enemy.getLevel()).thenReturn(61);
        when(enemy.getPlayerClass()).thenReturn(PlayerClass.PALADIN);
    }

    @AfterEach
    void close() {
        play.close();
    }

    private void slay(int enemies) {
        for (int i = 0; i < enemies; i++) {
            play.happens(new CreatureDied(enemy, player));
        }
    }

    private void destroyCatapult() {
        play.kill(player, CATAPULT);
    }

    private void isAtStep(String quest, int step) {
        assertThat(play.stepOf(player, quest)).isEqualTo(step);
    }

    @Test
    void eliteMercenary_shouldNeedTenEnemies_thenACatapult() {
        play.startQuest(player, ELITE, 1);

        slay(9);
        isAtStep(ELITE, 1);
        slay(1);
        isAtStep(ELITE, 2);
        destroyCatapult();

        isAtStep(ELITE, 4);
    }

    @Test
    void eliteMercenary_shouldNeedACatapult_thenTenEnemies() {
        play.startQuest(player, ELITE, 1);

        destroyCatapult();
        isAtStep(ELITE, 3);
        slay(9);
        isAtStep(ELITE, 3);
        slay(1);

        isAtStep(ELITE, 4);
    }

    @ParameterizedTest(name = "a fighter for {0} is at step {1}")
    @CsvSource({OWN_TERRITORY + ", 3", ENEMY_TERRITORY + ", 1", "0, 1"})
    void eliteMercenary_shouldCountTheCatapultOfAnEnemy(int territory, int step) {
        when(manager.getRegisteredTerritoryId(player)).thenReturn(territory);
        play.startQuest(player, ELITE, 1);

        destroyCatapult();

        isAtStep(ELITE, step);
    }

    @Test
    void exaltedMercenary_shouldNeedThirtyEnemiesAndTwoCatapults_afterTheQuestBefore() {
        play.finishQuest(player, ELITE);
        play.startQuest(player, EXALTED, 1);

        slay(29);
        isAtStep(EXALTED, 1);
        slay(1);
        isAtStep(EXALTED, 2);
        destroyCatapult();
        isAtStep(EXALTED, 2);
        destroyCatapult();

        isAtStep(EXALTED, 4);
    }

    @ParameterizedTest(name = "step {0}: {1} enemies")
    @CsvSource({"1, 9", "3, 18", "5, 27", "7, 36"})
    void stepsForHonor_shouldNeedTheEnemiesOfItsTask(int step, int enemies) {
        play.startQuest(player, HONOR, step);

        slay(enemies - 1);
        isAtStep(HONOR, step);
        slay(1);

        isAtStep(HONOR, step + 1);
    }

    @Test
    void stepsForHonor_shouldCountAnew_afterEachTask() {
        play.startQuest(player, HONOR, 1);

        slay(9);

        isAtStep(HONOR, 2);
        WorldLoopExtension.runInPass(
                () -> assertThat(quests.byName(player, HONOR).get(QuestCounter.named("kills")))
                        .isZero());
    }
}
