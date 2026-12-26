/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.TerritoryWarScripts;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.managers.TerritoryWarManager;
import app.l2nx.highfive.mechanics.script.QuestState;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.scripts.quests.Q00147_PathtoBecominganEliteMercenary.Q00147_PathtoBecominganEliteMercenary;
import app.l2nx.highfive.scripts.quests.Q00148_PathtoBecominganExaltedMercenary.Q00148_PathtoBecominganExaltedMercenary;
import app.l2nx.highfive.scripts.quests.Q00176_StepsForHonor.Q00176_StepsForHonor;
import app.l2nx.highfive.territory.TerritoryWars;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.MockedStatic;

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
    private final Quests quests = new Quests();
    private final TerritoryWarManager manager = mock(TerritoryWarManager.class);
    private final ScriptPlay play = new ScriptPlay(new Q00176_StepsForHonor(quests, bag, new TerritoryWars(manager)));
    private final Player player = play.player();
    private final Player enemy = mock(Player.class);
    private final QuestState ofTheEnemy = mock(QuestState.class);
    // A mock, as its constructor registers with the server-wide ScriptManager.
    private final TerritoryWarSuperClass war = mock(TerritoryWarSuperClass.class, CALLS_REAL_METHODS);
    private MockedStatic<TerritoryWarManager> wars;

    @BeforeEach
    void beginTheWar() {
        wars = mockStatic(TerritoryWarManager.class);
        wars.when(TerritoryWarManager::getInstance).thenReturn(manager);
        when(manager.getRegisteredTerritoryId(player)).thenReturn(OWN_TERRITORY);
        when(manager.getRegisteredTerritoryId(enemy)).thenReturn(ENEMY_TERRITORY);
        when(player.asPlayer()).thenReturn(player);
        when(enemy.isPlayer()).thenReturn(true);
        when(enemy.getLevel()).thenReturn(61);
        when(ofTheEnemy.getPlayer()).thenReturn(enemy);
        WorldLoopExtension.runInPass(() -> {
            ScriptPlay.register(new Q00147_PathtoBecominganEliteMercenary(quests, bag));
            ScriptPlay.register(new Q00148_PathtoBecominganExaltedMercenary(quests, bag));
        });
        doReturn(734).when(war).getId();
        war.CATAPULT_ID = CATAPULT;
        war.TERRITORY_ID = ENEMY_TERRITORY;
        war.npcString = new NpcStringId[] {NpcStringId.YOU_HAVE_DEFEATED_S2_OF_S1_KNIGHTS};
        final QuestState ofTheWar = mock(QuestState.class);
        when(ofTheWar.isStarted()).thenReturn(true);
        when(ofTheWar.getInt("max")).thenReturn(100);
        doReturn(ofTheWar).when(war).getQuestState(player, true);
    }

    @AfterEach
    void close() {
        wars.close();
        play.close();
    }

    private void slay(int enemies) {
        WorldLoopExtension.runInPass(() -> {
            for (int i = 0; i < enemies; i++) {
                war.onDeath(player, enemy, ofTheEnemy);
            }
        });
    }

    private void destroyCatapult() {
        WorldLoopExtension.runInPass(() -> war.onKill(play.npc(CATAPULT), player, false));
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
}
