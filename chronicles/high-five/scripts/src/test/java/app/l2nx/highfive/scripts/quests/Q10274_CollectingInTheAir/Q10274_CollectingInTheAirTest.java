/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q10274_CollectingInTheAir;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.scripts.quests.Q10273_GoodDayToFly.Q10273_GoodDayToFly;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.combat.Death;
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

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class Q10274_CollectingInTheAirTest {
    private static final String NAME = "Q10274_CollectingInTheAir";
    private static final String GOOD_DAY = "Q10273_GoodDayToFly";
    private static final int LEKON = 32557;
    private static final int SCROLL = 13844;
    private static final int RED = 13858;
    private static final int BLUE = 13859;
    private static final int GREEN = 13860;
    private static final int COLLECT = 2630;

    private final Bag bag = new Bag();
    private final Quests quests = spy(new Quests());
    private final Death death = mock(Death.class);
    private ScriptPlay play;
    private Player player;

    @BeforeEach
    void setUp() {
        doNothing().when(quests).rewardExperience(any(), anyLong(), anyInt());
        play = new ScriptPlay(new Q10274_CollectingInTheAir(quests, bag, death));
        final Script goodDay = new Q10273_GoodDayToFly(quests, bag, mock(Casting.class));
        WorldLoopExtension.runInPass(() -> ScriptPlay.register(goodDay));
        player = play.player();
        when(player.getLevel()).thenReturn(75);
    }

    @AfterEach
    void close() {
        play.close();
    }

    @Test
    void lekon_shouldAskForLevel75AndTheCertificate() {
        play.talk(player, LEKON);
        play.startQuest(player, GOOD_DAY, 2);
        play.talk(player, LEKON);
        play.finishQuest(player, GOOD_DAY);
        when(player.getLevel()).thenReturn(74);
        play.talk(player, LEKON);
        when(player.getLevel()).thenReturn(75);
        play.talk(player, LEKON);

        assertThat(play.pagesOf(player))
                .containsExactly("32557-00.html", "32557-00.html", "32557-00.html", "32557-01.htm");
    }

    @Test
    void lekon_shouldGiveEightScrolls_andWhatIsLostOfThem() {
        play.finishQuest(player, GOOD_DAY);
        play.click(player, LEKON, "32557-03.html");
        play.talk(player, LEKON);
        assertThat(bag.content()).isEqualTo(Map.of(SCROLL, 8L));

        bag.with(SCROLL, -6).with(RED, 3);
        play.talk(player, LEKON);
        play.talk(player, LEKON);

        assertThat(bag.content()).isEqualTo(Map.of(SCROLL, 5L, RED, 3L));
    }

    @ParameterizedTest(name = "{0} gives {1}")
    @CsvSource({
        "18684, 13858",
        "18685, 13858",
        "18686, 13858",
        "18687, 13859",
        "18688, 13859",
        "18689, 13859",
        "18690, 13860",
        "18691, 13860",
        "18692, 13860"
    })
    void starStone_shouldGiveItsColor_andBeGone(int starStone, int extracted) {
        play.startQuest(player, NAME, 1);
        final Attackable target = play.npc(starStone);

        play.cast(player, target, skill(COLLECT));

        assertThat(bag.content()).isEqualTo(Map.of(extracted, 1L));
        assertThat(bag.chanceOf(extracted)).isEqualTo(1.0);
        verify(death).kill(target, player);
    }

    @Test
    void starStone_shouldStay_forAnotherSkillAndWithoutTheQuest() {
        final Attackable target = play.npc(18684);
        play.cast(player, target, skill(COLLECT));
        play.startQuest(player, NAME, 1);
        play.cast(player, target, skill(COLLECT + 1));

        assertThat(bag.content()).isEmpty();
        verify(death, never()).kill(any(), any());
    }

    @Test
    void starStone_shouldStay_whenTheScrollIsMeantForAnother() {
        play.startQuest(player, NAME, 1);

        play.castBeside(player, play.npc(18684), play.npc(18687), skill(COLLECT));

        assertThat(bag.content()).isEmpty();
        verify(death, never()).kill(any(), any());
    }

    @Test
    void eightStonesOfAnyColor_shouldBePaidOnce() {
        play.startQuest(player, NAME, 1);
        bag.with(RED, 2).with(BLUE, 2).with(GREEN, 3).with(SCROLL, 1);
        play.talk(player, LEKON);
        play.cast(player, play.npc(18690), skill(COLLECT));
        play.talk(player, LEKON);
        play.talk(player, LEKON);

        assertThat(play.pagesOf(player)).containsExactly("32557-04.html", "32557-05.html", "32557-0a.html");
        assertThat(bag.content()).containsEntry(13728, 1L);
        verify(quests, times(1)).rewardExperience(player, 25_160, 2_525);
    }

    private static Skill skill(int id) {
        final Skill skill = mock(Skill.class);
        when(skill.getId()).thenReturn(id);
        return skill;
    }
}
