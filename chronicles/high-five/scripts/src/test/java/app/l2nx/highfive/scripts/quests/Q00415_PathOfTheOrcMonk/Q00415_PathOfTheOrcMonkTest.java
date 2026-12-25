/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00415_PathOfTheOrcMonk;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.item.type.WeaponType;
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
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00415_PathOfTheOrcMonkTest {
    private static final String NAME = "Q00415_PathOfTheOrcMonk";
    private static final int KASMAN = 30501;
    private static final int GANTAKI = 30587;
    private static final int ROSHEEK = 30590;
    private static final int TORUKU = 30591;
    private static final int MOIRA = 31979;
    private static final int AREN = 32056;
    private static final int POMEGRANATE = 1593;
    private static final int FIRST_POUCH = 1594;
    private static final int THIRD_POUCH_FULL = 1599;
    private static final int CLAW = 1600;
    private static final int FIERY_SPIRIT_SCROLL = 1603;
    private static final int LETTER_OF_ROSHEEK = 1604;
    private static final int LETTER_OF_GANTAKI = 1605;
    private static final int FIG = 1606;
    private static final int FOURTH_POUCH = 1607;
    private static final int FOURTH_POUCH_FULL = 1608;
    private static final int IRON_WILL_SCROLL = 1613;
    private static final int LETTER_OF_TORUKU = 1614;
    private static final int TOTEM = 1615;
    private static final int TOOTH = 8545;
    private static final int HORN = 8546;
    private static final int ADENA = 57;
    private static final int BEAR = 20479;
    private static final int BLADE_SPIDER = 20478;
    private static final int BAAR_DRE_VANUL = 21118;
    private static final int[] WARRIORS = {20014, 20017, 20024, 20359};

    private final Bag bag = new Bag();
    private final Quests quests = spy(new Quests());
    private ScriptPlay play;
    private Player player;

    @BeforeEach
    void setUp() {
        doNothing().when(quests).rewardExperience(any(), anyLong(), anyInt());
        doNothing().when(quests).celebrate(any());
        begin(bag);
    }

    private void begin(Bag items) {
        play = new ScriptPlay(new Q00415_PathOfTheOrcMonk(quests, items));
        player = play.player();
        when(player.getObjectId()).thenReturn(11);
        when(player.getLevel()).thenReturn(18);
        when(player.getPlayerClass()).thenReturn(PlayerClass.ORC_FIGHTER);
    }

    @AfterEach
    void close() {
        play.close();
    }

    @ParameterizedTest(name = "{0}, level {1}, totems {2}")
    @CsvSource({
        "ORC_FIGHTER, 18, 0, 30587-05.htm, 30587-06.htm",
        "ORC_FIGHTER, 17, 0, 30587-03.htm, 30587-02.htm",
        "ORC_FIGHTER, 18, 1, 30587-04.htm, 30587-02.htm",
        "ORC_MONK, 40, 0, 30587-02a.htm, 30587-02.htm",
        "FIGHTER, 18, 0, 30587-02.htm, 30587-02.htm"
    })
    void gantaki_shouldSendAnOrcFighterFromLevel18(
            PlayerClass classId, int level, int totems, String answer, String end) {
        when(player.getPlayerClass()).thenReturn(classId);
        when(player.getLevel()).thenReturn(level);
        if (totems > 0) {
            bag.with(TOTEM, totems);
        }

        play.talk(player, GANTAKI);
        play.click(player, GANTAKI, "ACCEPT");
        play.click(player, GANTAKI, "30587-06.htm");

        assertThat(play.pagesOf(player)).containsExactly("30587-01.htm", answer, end);
        assertThat(bag.count(player, POMEGRANATE)).isEqualTo(end.equals("30587-06.htm") ? 1 : 0);
    }

    @ParameterizedTest(name = "the pouch {2}")
    @CsvSource({
        "2, 20479, 1594, 1600, 1597, 30590-02.html, 30590-03.html, 1595",
        "4, 20478, 1595, 1601, 1598, 30590-04.html, 30590-05.html, 1596",
        "6, 20415, 1596, 1602, 1599, 30590-06.html, 30590-07.html, 1603"
    })
    void rosheek_shouldWantAPouchOfFiveTrophies(
            int step,
            int monster,
            int pouch,
            int trophy,
            int fullPouch,
            String unfinished,
            String finished,
            int thanks) {
        play.startQuest(player, NAME, step);
        bag.with(pouch, 1);

        for (long found = 1; found <= 4; found++) {
            fight(monster);
            assertThat(bag.content()).isEqualTo(Map.of(pouch, 1L, trophy, found));
        }
        play.talk(player, ROSHEEK);
        assertThat(step()).isEqualTo(step);
        fight(monster);
        assertThat(step()).isEqualTo(step + 1);
        fight(monster);
        assertThat(bag.content()).isEqualTo(Map.of(fullPouch, 1L));
        assertThat(bag.chanceOf(trophy)).isEqualTo(1.0);
        play.talk(player, GANTAKI);
        play.talk(player, ROSHEEK);

        assertThat(play.pagesOf(player)).containsExactly(unfinished, "30587-08.html", finished);
        assertThat(bag.count(player, fullPouch)).isZero();
        assertThat(bag.count(player, thanks)).isOne();
        assertThat(step()).isEqualTo(step + 2);
    }

    @Test
    void lostPouch_shouldBeFilledAgain() {
        play.startQuest(player, NAME, 3);

        play.talk(player, ROSHEEK);
        for (int kill = 0; kill < 5; kill++) {
            fight(BEAR);
        }
        play.talk(player, ROSHEEK);
        play.talk(player, ROSHEEK);

        assertThat(play.pagesOf(player)).containsExactly("30590-02.html", "30590-03.html", "30590-04.html");
        assertThat(step()).isEqualTo(4);
    }

    @ParameterizedTest(name = "without the warrior {0}")
    @CsvSource({"20014, 1612", "20017, 1609", "20024, 1611", "20359, 1610"})
    void toruku_shouldWantThreeTrophiesOfEachWarrior(int missing, int trophy) {
        play.startQuest(player, NAME, 11);
        bag.with(FOURTH_POUCH, 1);

        for (int warrior : WARRIORS) {
            for (int kill = 0; kill < 4; kill++) {
                if (warrior != missing) {
                    fight(warrior);
                }
            }
        }
        fight(missing);
        fight(missing);
        play.talk(player, TORUKU);
        assertThat(bag.content()).hasSize(5).containsEntry(trophy, 2L).containsEntry(FOURTH_POUCH, 1L);
        assertThat(step()).isEqualTo(11);
        fight(missing);
        assertThat(bag.content()).isEqualTo(Map.of(FOURTH_POUCH_FULL, 1L));
        assertThat(step()).isEqualTo(12);
        play.talk(player, KASMAN);
        talkTwice(TORUKU);

        assertThat(play.pagesOf(player))
                .containsExactly("30591-02.html", "30501-03.html", "30591-03.html", "30591-04.html");
        assertThat(bag.content()).isEqualTo(Map.of(IRON_WILL_SCROLL, 1L, LETTER_OF_TORUKU, 1L));
        assertThat(step()).isEqualTo(13);
    }

    /** As with a rate of the server for quest items. */
    @ParameterizedTest(name = "{0} at a time")
    @ValueSource(ints = {1, 2, 3, 4, 5})
    void pouch_shouldBeFull_whenTrophiesComeSeveralAtATime(int atATime) {
        final Bag generous = spy(bag);
        doAnswer(call -> bag.collect(
                        call.getArgument(0),
                        call.getArgument(1),
                        call.<Integer>getArgument(2),
                        call.<Long>getArgument(3) * atATime,
                        call.<Long>getArgument(4) * atATime,
                        call.<Long>getArgument(5),
                        call.<Double>getArgument(6),
                        call.<Boolean>getArgument(7)))
                .when(generous)
                .collect(any(), any(), anyInt(), anyLong(), anyLong(), anyLong(), anyDouble(), anyBoolean());
        play.close();
        begin(generous);
        play.startQuest(player, NAME, 11);
        bag.with(FOURTH_POUCH, 1);

        for (int warrior : WARRIORS) {
            assertThat(step()).isEqualTo(11);
            for (int trophies = 0; trophies < 3; trophies += atATime) {
                fight(warrior);
            }
        }

        assertThat(step()).isEqualTo(12);
        assertThat(bag.content()).isEqualTo(Map.of(FOURTH_POUCH_FULL, 1L));
    }

    @ParameterizedTest(name = "at step {0} the monster {1}")
    @CsvSource({
        "2, 20479",
        "4, 20478",
        "6, 20415",
        "11, 20014",
        "11, 20017",
        "11, 20024",
        "11, 20359",
        "15, 20476",
        "15, 20478",
        "17, 21118"
    })
    void enemy_shouldLeaveNothing_forHelpOrAWeapon(int step, int monster) {
        play.startQuest(player, NAME, step);
        final Player friend = play.player();
        when(friend.getObjectId()).thenReturn(12);
        play.startQuest(friend, NAME, step);

        final Attackable helped = play.npc(monster);
        play.attack(player, helped, false);
        play.attack(friend, helped, false);
        play.kill(player, helped);
        wield(WeaponType.SWORD);
        final Attackable cutFirst = play.npc(monster);
        play.attack(player, cutFirst, false);
        wield(null);
        play.attack(player, cutFirst, false);
        play.kill(player, cutFirst);
        final Attackable cutLater = play.npc(monster);
        play.attack(player, cutLater, false);
        wield(WeaponType.SWORD);
        play.attack(player, cutLater, false);
        play.kill(player, cutLater);

        assertThat(bag.content()).isEmpty();
        wield(null);
        fight(monster);
        assertThat(bag.content()).hasSize(1);
    }

    @ParameterizedTest
    @EnumSource(names = {"FIST", "DUALFIST"})
    void weaponsForTheFists_shouldBeAllowed(WeaponType type) {
        play.startQuest(player, NAME, 2);
        wield(type);

        fight(BEAR);

        assertThat(bag.content()).isEqualTo(Map.of(CLAW, 1L));
    }

    @Test
    void stranger_shouldNotSpoilTheFight() {
        play.startQuest(player, NAME, 2);
        final Player stranger = play.player();
        when(stranger.getObjectId()).thenReturn(13);
        final Attackable bear = play.npc(BEAR);

        play.attack(stranger, bear, false);
        play.attack(player, bear, false);
        play.kill(player, bear);

        assertThat(bag.content()).isEqualTo(Map.of(CLAW, 1L));
    }

    @Test
    void firstScroll_shouldLeadToKasmanAndToruku() {
        play.startQuest(player, NAME, 1);

        play.talk(player, ROSHEEK);
        talkTwice(GANTAKI);
        play.talk(player, ROSHEEK);
        assertThat(bag.content()).isEqualTo(Map.of(FIRST_POUCH, 1L));
        assertThat(step()).isEqualTo(2);
        play.startQuest(player, NAME, 7);
        bag.takeAll(player, FIRST_POUCH);
        bag.with(THIRD_POUCH_FULL, 1);
        talkTwice(ROSHEEK);
        assertThat(bag.content()).isEqualTo(Map.of(FIERY_SPIRIT_SCROLL, 1L, LETTER_OF_ROSHEEK, 1L));
        assertThat(step()).isEqualTo(8);
        play.talk(player, GANTAKI);
        play.click(player, GANTAKI, "30587-09b.html");
        play.click(player, GANTAKI, "30587-09b.html");
        play.click(player, GANTAKI, "30587-09c.html");
        assertThat(bag.content()).isEqualTo(Map.of(FIERY_SPIRIT_SCROLL, 1L, LETTER_OF_GANTAKI, 1L));
        assertThat(step()).isEqualTo(9);
        play.talk(player, GANTAKI);
        play.talk(player, ROSHEEK);
        talkTwice(KASMAN);
        assertThat(bag.content()).isEqualTo(Map.of(FIERY_SPIRIT_SCROLL, 1L, FIG, 1L));
        assertThat(step()).isEqualTo(10);
        play.talk(player, GANTAKI);
        talkTwice(TORUKU);

        assertThat(bag.content()).isEqualTo(Map.of(FIERY_SPIRIT_SCROLL, 1L, FOURTH_POUCH, 1L));
        assertThat(step()).isEqualTo(11);
        assertThat(play.pagesOf(player))
                .containsExactly(
                        "noquest.htm",
                        "30587-07.html",
                        "30587-07.html",
                        "30590-01.html",
                        "30590-07.html",
                        "30590-08.html",
                        "30587-09a.html",
                        "30587-09b.html",
                        "30587-10.html",
                        "30590-09.html",
                        "30501-01.html",
                        "30501-02.html",
                        "30587-11.html",
                        "30591-01.html",
                        "30591-02.html");
    }

    @ParameterizedTest(name = "without the item {0}")
    @ValueSource(ints = {FIERY_SPIRIT_SCROLL, LETTER_OF_ROSHEEK})
    void gantaki_shouldAskForTheScrollAndTheLetter(int missing) {
        play.startQuest(player, NAME, 8);
        bag.with(missing == FIERY_SPIRIT_SCROLL ? LETTER_OF_ROSHEEK : FIERY_SPIRIT_SCROLL, 1);

        play.talk(player, GANTAKI);
        play.click(player, GANTAKI, "30587-09b.html");
        play.click(player, GANTAKI, "30587-09c.html");
        assertThat(step()).isEqualTo(8);
        play.talk(player, ROSHEEK);
        play.talk(player, GANTAKI);

        assertThat(play.pagesOf(player))
                .containsExactly("30587-08.html", "noquest.htm", "noquest.htm", "30590-08.html", "30587-09a.html");
    }

    @Test
    void aren_shouldTeachWhoHasFoughtForHer() {
        play.startQuest(player, NAME, 8);
        bag.with(FIERY_SPIRIT_SCROLL, 1).with(LETTER_OF_ROSHEEK, 1);

        play.click(player, GANTAKI, "30587-09c.html");
        play.click(player, GANTAKI, "30587-09b.html");
        assertThat(bag.content()).isEqualTo(Map.of(FIERY_SPIRIT_SCROLL, 1L));
        assertThat(step()).isEqualTo(14);
        play.talk(player, GANTAKI);
        play.talk(player, AREN);
        play.click(player, AREN, "32056-02.html");
        play.click(player, AREN, "32056-03.html");
        assertThat(step()).isEqualTo(15);
        for (int monster : new int[] {20476, BLADE_SPIDER, 20476, BLADE_SPIDER, 20476}) {
            fight(monster);
            assertThat(bag.chanceOf(TOOTH)).isEqualTo(0.7);
        }
        play.talk(player, AREN);
        assertThat(step()).isEqualTo(15);
        fight(BLADE_SPIDER);
        assertThat(step()).isEqualTo(16);
        fight(BLADE_SPIDER);
        assertThat(bag.count(player, TOOTH)).isEqualTo(6);
        talkTwice(AREN);
        assertThat(step()).isEqualTo(17);
        play.click(player, AREN, "32056-08.html");
        fight(BAAR_DRE_VANUL);
        fight(BAAR_DRE_VANUL);
        assertThat(bag.count(player, HORN)).isOne();
        assertThat(bag.chanceOf(HORN)).isEqualTo(0.9);
        assertThat(step()).isEqualTo(18);
        play.talk(player, AREN);
        play.click(player, AREN, "32056-08.html");
        play.click(player, AREN, "32056-08.html");
        play.talk(player, AREN);

        assertThat(bag.content()).isEqualTo(Map.of(FIERY_SPIRIT_SCROLL, 1L));
        assertThat(step()).isEqualTo(19);
        assertThat(play.pagesOf(player))
                .containsExactly(
                        "30587-09c.html",
                        "30587-09c.html",
                        "32056-01.html",
                        "32056-02.html",
                        "32056-03.html",
                        "32056-04.html",
                        "32056-05.html",
                        "32056-06.html",
                        "noquest.htm",
                        "32056-07.html",
                        "32056-08.html",
                        "32056-09.html");
    }

    @ParameterizedTest(name = "level {0}")
    @CsvSource({"18, 591724, 38688", "19, 456128, 31990", "20, 320534, 25292", "30, 320534, 25292"})
    void kasman_shouldPayForTheSecondScroll_once(int level, long experience, int sp) {
        when(player.getLevel()).thenReturn(level);
        play.startQuest(player, NAME, 13);

        play.talk(player, KASMAN);
        assertThat(bag.content()).isEmpty();
        play.talk(player, TORUKU);
        talkTwice(KASMAN);
        play.talk(player, GANTAKI);

        verify(quests).rewardExperience(player, experience, sp);
        assertThat(bag.content()).containsEntry(ADENA, 163_800L).containsEntry(TOTEM, 1L);
        assertThat(play.pagesOf(player))
                .containsExactly("noquest.htm", "30591-04.html", "30501-04.html", "noquest.htm", "30587-04.htm");
    }

    @ParameterizedTest(name = "level {0}")
    @CsvSource({"18, 295862, 19344", "19, 228064, 15995", "20, 160267, 12646", "30, 160267, 12646"})
    void moira_shouldPayForTheRightAnswer_alsoAfterAWrongOne(int level, long experience, int sp) {
        when(player.getLevel()).thenReturn(level);
        play.startQuest(player, NAME, 19);

        play.talk(player, MOIRA);
        play.click(player, MOIRA, "31979-02.html");
        play.click(player, MOIRA, "31979-04.html");
        assertThat(step()).isEqualTo(20);
        assertThat(bag.content()).isEmpty();
        play.talk(player, MOIRA);
        play.click(player, MOIRA, "31979-02.html");
        play.click(player, MOIRA, "31979-03.html");
        play.click(player, MOIRA, "31979-03.html");

        verify(quests).rewardExperience(player, experience, sp);
        assertThat(bag.content()).isEqualTo(Map.of(ADENA, 81_900L, TOTEM, 1L));
        assertThat(play.pagesOf(player))
                .containsExactly(
                        "31979-01.html",
                        "31979-02.html",
                        "31979-04.html",
                        "31979-01.html",
                        "31979-02.html",
                        "31979-03.html");
    }

    private void fight(int monster) {
        final Attackable enemy = play.npc(monster);
        play.attack(player, enemy, false);
        play.kill(player, enemy);
    }

    /** @param type {@code null} for bare hands */
    private void wield(WeaponType type) {
        final Item weapon = type == null ? null : mock(Item.class);
        if (weapon != null) {
            when(weapon.getItemType()).thenReturn(type);
        }
        when(player.getActiveWeaponInstance()).thenReturn(weapon);
    }

    private void talkTwice(int npc) {
        play.talk(player, npc);
        play.talk(player, npc);
    }

    private int step() {
        return play.stepOf(player, NAME);
    }
}
