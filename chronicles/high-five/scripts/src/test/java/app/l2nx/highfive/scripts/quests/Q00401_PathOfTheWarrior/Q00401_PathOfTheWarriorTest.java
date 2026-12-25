/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00401_PathOfTheWarrior;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.entity.item.Weapon;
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

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00401_PathOfTheWarriorTest {
    private static final String NAME = "Q00401_PathOfTheWarrior";
    private static final int AURON = 30010;
    private static final int SIMPLON = 30253;
    private static final int AURONS_LETTER = 1138;
    private static final int GUILD_MARK = 1139;
    private static final int RUSTED_SWORD = 1140;
    private static final int SWORD_OF_TRIAL = 1141;
    private static final int BLESSED_SWORD = 1142;
    private static final int SIMPLONS_LETTER = 1143;
    private static final int LEG = 1144;
    private static final int MEDALLION = 1145;
    private static final int ADENA = 57;
    private static final int SPIDER = 20038;

    private final Bag bag = new Bag();
    private final Quests quests = spy(new Quests());
    private ScriptPlay play;
    private Player player;

    @BeforeEach
    void setUp() {
        doNothing().when(quests).rewardExperience(any(), anyLong(), anyInt());
        doNothing().when(quests).celebrate(any());
        play = new ScriptPlay(new Q00401_PathOfTheWarrior(quests, bag));
        player = play.player();
        when(player.getObjectId()).thenReturn(11);
        when(player.getLevel()).thenReturn(18);
        when(player.getPlayerClass()).thenReturn(PlayerClass.FIGHTER);
    }

    @AfterEach
    void close() {
        play.close();
    }

    @ParameterizedTest(name = "{0}, level {1}, medallions {2}")
    @CsvSource({
        "FIGHTER, 18, 0, 30010-05.htm, 30010-06.htm",
        "FIGHTER, 17, 0, 30010-02.htm, 30010-03.htm",
        "FIGHTER, 18, 1, 30010-04.htm, 30010-03.htm",
        "WARRIOR, 40, 0, 30010-02a.htm, 30010-03.htm",
        "MAGE, 18, 0, 30010-03.htm, 30010-03.htm"
    })
    void auron_shouldTestAFighterFromLevel18(
            PlayerClass classId, int level, int medallions, String answer, String end) {
        when(player.getPlayerClass()).thenReturn(classId);
        when(player.getLevel()).thenReturn(level);
        if (medallions > 0) {
            bag.with(MEDALLION, medallions);
        }

        play.talk(player, AURON);
        play.click(player, AURON, "ACCEPT");
        play.click(player, AURON, "30010-06.htm");
        if (end.equals("30010-06.htm")) {
            play.click(player, AURON, end);
        }

        assertThat(play.pagesOf(player)).containsExactly("30010-01.htm", answer, end);
        assertThat(bag.count(player, AURONS_LETTER)).isEqualTo(end.equals("30010-06.htm") ? 1 : 0);
    }

    @Test
    void letterAndSwords_shouldChangeHandsOnce() {
        play.startQuest(player, NAME, 1);
        play.talk(player, SIMPLON);
        play.click(player, SIMPLON, "30253-02.html");
        assertThat(step()).isEqualTo(1);
        talkTwice(AURON);
        assertThat(bag.content()).isEqualTo(Map.of(AURONS_LETTER, 1L));
        play.talk(player, SIMPLON);
        clickTwice(SIMPLON, "30253-02.html");
        assertThat(bag.content()).isEqualTo(Map.of(GUILD_MARK, 1L));
        assertThat(step()).isEqualTo(2);

        play.talk(player, SIMPLON);
        bag.with(RUSTED_SWORD, 9);
        play.talk(player, SIMPLON);
        play.talk(player, AURON);
        play.kill(player, 20035);
        assertThat(step()).isEqualTo(3);
        talkTwice(SIMPLON);

        assertThat(step()).isEqualTo(4);
        assertThat(bag.content()).isEqualTo(Map.of(SWORD_OF_TRIAL, 1L, SIMPLONS_LETTER, 1L));
        assertThat(play.pagesOf(player))
                .containsExactly(
                        "noquest.htm",
                        "noquest.htm",
                        "30010-07.html",
                        "30010-07.html",
                        "30253-01.html",
                        "30253-02.html",
                        "30253-03.html",
                        "30253-04.html",
                        "30010-08.html",
                        "30253-05.html",
                        "30253-06.html");
    }

    @ParameterizedTest(name = "the skeleton {0}")
    @CsvSource({"20035", "20042"})
    void skeleton_shouldHaveASwordInFourOfTen_upToTen(int skeleton) {
        play.startQuest(player, NAME, 2);
        bag.with(RUSTED_SWORD, 9);

        play.kill(player, skeleton);
        play.kill(player, skeleton);

        assertThat(bag.chanceOf(RUSTED_SWORD)).isEqualTo(0.4);
        assertThat(bag.content()).isEqualTo(Map.of(RUSTED_SWORD, 10L));
    }

    @ParameterizedTest(name = "without the item {0}")
    @CsvSource({"1141", "1143"})
    void swordOfTrial_shouldBeBlessed_onlyWithTheLetterOfSimplon(int lost) {
        play.startQuest(player, NAME, 4);
        bag.with(SWORD_OF_TRIAL, 1).with(SIMPLONS_LETTER, 1).takeAll(player, lost);

        play.talk(player, AURON);
        play.click(player, AURON, "30010-11.html");
        assertThat(step()).isEqualTo(4);
        talkTwice(SIMPLON);
        assertThat(bag.content()).isEqualTo(Map.of(SWORD_OF_TRIAL, 1L, SIMPLONS_LETTER, 1L));
        play.talk(player, AURON);
        play.click(player, AURON, "30010-10.html");
        clickTwice(AURON, "30010-11.html");

        assertThat(bag.content()).isEqualTo(Map.of(BLESSED_SWORD, 1L));
        assertThat(step()).isEqualTo(5);
        assertThat(play.pagesOf(player))
                .containsExactly(
                        "noquest.htm",
                        "noquest.htm",
                        "30253-06.html",
                        "30253-06.html",
                        "30010-09.html",
                        "30010-10.html",
                        "30010-11.html");
    }

    @ParameterizedTest(name = "the spider {0}")
    @CsvSource({"20038", "20043"})
    void spider_shouldLeaveItsLeg_toWhoFightsAloneWithTheSword(int spider) {
        play.startQuest(player, NAME, 5);
        bag.with(LEG, 19);
        wield(player, BLESSED_SWORD);

        fight(play.npc(spider), player);
        fight(play.npc(spider), player);

        assertThat(bag.count(player, LEG)).isEqualTo(20);
        assertThat(step()).isEqualTo(6);
    }

    @Test
    void lostSwordOrLeg_shouldBeHuntedAgain() {
        play.startQuest(player, NAME, 3);
        bag.with(RUSTED_SWORD, 9);
        play.kill(player, 20042);
        assertThat(bag.content()).isEqualTo(Map.of(RUSTED_SWORD, 10L));

        play.startQuest(player, NAME, 6);
        bag.with(LEG, 19);
        wield(player, BLESSED_SWORD);
        fight(play.npc(SPIDER), player);

        assertThat(bag.count(player, LEG)).isEqualTo(20);
    }

    @Test
    void stranger_shouldNotSpoilTheFight() {
        play.startQuest(player, NAME, 5);
        wield(player, BLESSED_SWORD);
        final Player stranger = play.player();
        when(stranger.getObjectId()).thenReturn(13);
        final Attackable spider = play.npc(SPIDER);

        play.attack(stranger, spider, false);
        fight(spider, player);

        assertThat(bag.content()).isEqualTo(Map.of(LEG, 1L));
    }

    @Test
    void spider_shouldLeaveNothing_forHelpOrAnotherWeapon() {
        play.startQuest(player, NAME, 5);
        final Player friend = player(12, 5);
        wield(friend, BLESSED_SWORD);

        fight(play.npc(SPIDER), player);
        wield(player, RUSTED_SWORD);
        fight(play.npc(SPIDER), player);
        wield(player, BLESSED_SWORD);
        final Attackable helped = play.npc(SPIDER);
        play.attack(friend, helped, false);
        fight(helped, player);
        final Attackable second = play.npc(SPIDER);
        play.attack(player, second, false);
        wield(player, RUSTED_SWORD);
        play.attack(player, second, false);
        wield(player, BLESSED_SWORD);
        play.kill(player, second);

        assertThat(bag.content()).isEmpty();
    }

    @ParameterizedTest(name = "level {0}")
    @CsvSource({"18, 160267, 34408", "19, 456128, 27710", "20, 320534, 21012", "30, 320534, 21012"})
    void auron_shouldPayForTwentyLegs_once(int level, long experience, int sp) {
        when(player.getLevel()).thenReturn(level);
        play.startQuest(player, NAME, 6);
        bag.with(LEG, 19);

        talkTwice(AURON);
        assertThat(bag.content()).isEqualTo(Map.of(LEG, 19L, BLESSED_SWORD, 1L));
        assertThat(step()).isEqualTo(6);
        bag.with(LEG, 1);
        talkTwice(AURON);

        verify(quests).rewardExperience(player, experience, sp);
        assertThat(bag.content()).containsEntry(ADENA, 163_800L).containsEntry(MEDALLION, 1L);
        assertThat(play.pagesOf(player))
                .containsExactly("30010-12.html", "30010-12.html", "30010-13.html", "30010-04.htm");
    }

    private void fight(Attackable spider, Player fighter) {
        play.attack(fighter, spider, false);
        play.kill(fighter, spider);
    }

    private Player player(int handle, int step) {
        final Player made = play.player();
        when(made.getObjectId()).thenReturn(handle);
        play.startQuest(made, NAME, step);
        return made;
    }

    private static void wield(Player player, int weaponId) {
        final Weapon weapon = mock(Weapon.class);
        when(weapon.getId()).thenReturn(weaponId);
        when(player.getActiveWeaponItem()).thenReturn(weapon);
    }

    private void clickTwice(int npc, String link) {
        play.click(player, npc, link);
        play.click(player, npc, link);
    }

    private void talkTwice(int npc) {
        play.talk(player, npc);
        play.talk(player, npc);
    }

    private int step() {
        return play.stepOf(player, NAME);
    }
}
