/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q10272_LightFragment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;

import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.ScriptPlay;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class Q10272_LightFragmentTest {
    private static final String NAME = "Q10272_LightFragment";
    private static final int LEKON = 32557;
    private static final int ARTIUS = 32559;
    private static final int GINBY = 32566;
    private static final int LELRIKIA = 32567;
    private static final int ROYAL_GUARD_CAPTAIN = 22536;
    private static final int ADENA = 57;
    private static final int DARK_POWDER = 13853;
    private static final int LIGHT_POWDER = 13854;
    private static final int LIGHT_FRAGMENT = 13855;

    private final Bag bag = spy(new Bag());
    private final Quests quests = spy(new Quests());
    private final ScriptPlay play = new ScriptPlay(new Q10272_LightFragment(quests, bag));
    private final Player player = play.player();

    @BeforeEach
    void setUp() {
        doNothing().when(quests).rewardExperience(any(), anyLong(), anyInt());
    }

    @AfterEach
    void close() {
        play.close();
    }

    @Test
    void ginby_shouldTakeTheBribeOnce_andLeadToLelrikia() {
        play.startQuest(player, NAME, 3);
        bag.with(ADENA, 9_999);

        play.click(player, GINBY, "32566-06.html");
        play.talk(player, GINBY);
        play.click(player, GINBY, "32566-04.html");
        play.click(player, GINBY, "pay");
        assertThat(play.pagesOf(player)).containsExactly("32566-01.html", "32566-04.html", "32566-04a.html");
        assertThat(bag.content()).isEqualTo(Map.of(ADENA, 9_999L));

        bag.with(ADENA, 10_002);
        play.click(player, GINBY, "pay");
        play.click(player, GINBY, "pay");
        play.click(player, GINBY, "32566-06.html");
        play.talk(player, GINBY);
        assertThat(play.pagesOf(player))
                .endsWith("32566-05.html", "32566-05.html", "32566-06.html", "32566-06.html")
                .hasSize(7);
        assertThat(bag.content()).isEqualTo(Map.of(ADENA, 10_001L));
    }

    @Test
    void lelrikia_shouldSendToArtius_andGinbyShouldLeadBackIn() {
        play.startQuest(player, NAME, 3);

        play.talk(player, LELRIKIA);
        play.click(player, LELRIKIA, "32567-02.html");
        play.click(player, LELRIKIA, "32567-03.html");
        play.click(player, LELRIKIA, "32567-04.html");
        play.talk(player, LELRIKIA);
        play.talk(player, GINBY);

        assertThat(play.stepOf(player, NAME)).isEqualTo(4);
        assertThat(play.pagesOf(player))
                .containsExactly(
                        "32567-01.html",
                        "32567-02.html",
                        "32567-03.html",
                        "32567-04.html",
                        "32567-05.html",
                        "32566-09.html");
    }

    @Test
    void guard_shouldGivePowder_upToAHundred_withAChanceOfSixtyPercent() {
        final Attackable guard = play.npc(ROYAL_GUARD_CAPTAIN);
        play.startQuest(player, NAME, 5);
        bag.with(DARK_POWDER, 98);

        play.kill(player, guard);
        verify(bag).collect(player, guard, DARK_POWDER, 1, 100, 0.6);
        play.talk(player, ARTIUS);
        assertThat(play.stepOf(player, NAME)).isEqualTo(5);
        play.kill(player, guard);
        play.kill(player, guard);
        play.talk(player, ARTIUS);

        assertThat(play.pagesOf(player)).containsExactly("32559-14.html", "32559-15.html");
        assertThat(bag.content()).isEqualTo(Map.of(DARK_POWDER, 100L));
        assertThat(play.stepOf(player, NAME)).isEqualTo(6);
    }

    @ParameterizedTest
    @ValueSource(
            ints = {22536, 22537, 22538, 22539, 22540, 22541, 22542, 22543, 22544, 22547, 22550, 22551, 22552, 22596})
    void monster_shouldGivePowder_withAChanceOfSixtyPercent(int monster) {
        play.startQuest(player, NAME, 5);

        play.kill(player, monster);

        assertThat(bag.chanceOf(DARK_POWDER)).isEqualTo(0.6);
        assertThat(bag.content()).isEqualTo(Map.of(DARK_POWDER, 1L));
    }

    /** Dark and light powder together make a hundred, whatever was lost on the way. */
    @ParameterizedTest(name = "step {0}: {1} light powders, {2} dark ones after the hunt")
    @CsvSource({"6, 0, 5", "6, 97, 3", "6, 100, 0", "7, 98, 2", "7, 100, 0"})
    void guard_shouldGiveOnlyThePowderThatIsMissing(int step, int light, long dark) {
        play.startQuest(player, NAME, step);
        bag.with(LIGHT_POWDER, light);

        for (int kill = 0; kill < 5; kill++) {
            play.kill(player, ROYAL_GUARD_CAPTAIN);
        }

        assertThat(bag.count(player, DARK_POWDER)).isEqualTo(dark);
    }

    @Test
    void artius_shouldAskForAHundredLightPowders() {
        play.startQuest(player, NAME, 6);
        bag.with(LIGHT_POWDER, 99);

        play.talk(player, ARTIUS);
        assertThat(play.stepOf(player, NAME)).isEqualTo(6);
        bag.with(LIGHT_POWDER, 1);
        play.talk(player, ARTIUS);
        play.talk(player, ARTIUS);

        assertThat(play.pagesOf(player)).containsExactly("32559-16.html", "32559-17.html", "32559-17.html");
        assertThat(play.stepOf(player, NAME)).isEqualTo(7);
        assertThat(bag.content()).isEqualTo(Map.of(LIGHT_POWDER, 100L));
    }

    @Test
    void lekon_shouldMakeOneFragment_ofAHundredPowders() {
        play.startQuest(player, NAME, 7);
        bag.with(LIGHT_POWDER, 99);

        play.click(player, LEKON, "32557-03.html");
        play.talk(player, LEKON);
        assertThat(bag.content()).isEqualTo(Map.of(LIGHT_POWDER, 99L));
        bag.with(LIGHT_POWDER, 1);
        play.click(player, LEKON, "32557-03.html");
        play.click(player, LEKON, "32557-03.html");
        play.kill(player, ROYAL_GUARD_CAPTAIN);
        play.talk(player, ARTIUS);
        assertThat(bag.content()).isEmpty();
        play.talk(player, LEKON);
        play.talk(player, LEKON);

        assertThat(play.pagesOf(player))
                .containsExactly(
                        "32557-04.html",
                        "32557-01.html",
                        "32557-03.html",
                        "32557-03.html",
                        "32559-17.html",
                        "32557-05.html",
                        "32557-06.html");
        assertThat(bag.content()).isEqualTo(Map.of(LIGHT_FRAGMENT, 1L));
        assertThat(play.stepOf(player, NAME)).isEqualTo(8);
    }

    @Test
    void artius_shouldRewardOnce() {
        play.startQuest(player, NAME, 8);

        play.talk(player, ARTIUS);
        play.talk(player, ARTIUS);

        assertThat(play.pagesOf(player)).containsExactly("32559-18.html", "32559-19.html");
        assertThat(bag.content()).isEqualTo(Map.of(ADENA, 556_980L));
        verify(quests).rewardExperience(player, 1_009_016, 91_363);
    }
}
