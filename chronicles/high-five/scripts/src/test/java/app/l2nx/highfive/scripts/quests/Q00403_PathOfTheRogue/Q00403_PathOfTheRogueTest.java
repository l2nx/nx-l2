/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00403_PathOfTheRogue;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.entity.item.Weapon;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.ScriptPlay;
import java.util.Map;
import java.util.random.RandomGenerator;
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
class Q00403_PathOfTheRogueTest {
    private static final String NAME = "Q00403_PathOfTheRogue";
    private static final int BEZIQUE = 30379;
    private static final int NETI = 30425;
    private static final int LETTER = 1180;
    private static final int BOW = 1181;
    private static final int DAGGER = 1182;
    private static final int BONES = 1183;
    private static final int HORSESHOE = 1184;
    private static final int WANTED_LIST = 1185;
    private static final int JEWELRY = 1186;
    private static final int NECKLACE = 1189;
    private static final int RECOMMENDATION = 1190;
    private static final int ADENA = 57;
    private static final int BANDIT = 27038;
    private static final int SPARTOI = 20054;

    private final Bag bag = new Bag();
    private final Quests quests = spy(new Quests());
    private final Speech speech = mock(Speech.class);
    private ScriptPlay play;
    private Player player;

    @BeforeEach
    void setUp() {
        doNothing().when(quests).rewardExperience(any(), anyLong(), anyInt());
        doNothing().when(quests).celebrate(any());
        play = new ScriptPlay(new Q00403_PathOfTheRogue(quests, bag, speech));
        player = play.player();
        when(player.getObjectId()).thenReturn(11);
        when(player.getLevel()).thenReturn(18);
        when(player.getPlayerClass()).thenReturn(PlayerClass.FIGHTER);
    }

    @AfterEach
    void close() {
        play.close();
    }

    @ParameterizedTest(name = "{0}, level {1}, recommendations {2}")
    @CsvSource({
        "FIGHTER, 18, 0, 30379-05.htm, 30379-06.htm",
        "FIGHTER, 17, 0, 30379-03.htm, 30379-02.htm",
        "FIGHTER, 18, 1, 30379-04.htm, 30379-02.htm",
        "ROGUE, 40, 0, 30379-02a.htm, 30379-02.htm",
        "MAGE, 18, 0, 30379-02.htm, 30379-02.htm"
    })
    void bezique_shouldSendAFighterFromLevel18(
            PlayerClass classId, int level, int recommendations, String answer, String end) {
        when(player.getPlayerClass()).thenReturn(classId);
        when(player.getLevel()).thenReturn(level);
        if (recommendations > 0) {
            bag.with(RECOMMENDATION, recommendations);
        }

        play.talk(player, BEZIQUE);
        play.click(player, BEZIQUE, "ACCEPT");
        play.click(player, BEZIQUE, "30379-06.htm");
        if (end.equals("30379-06.htm")) {
            play.click(player, BEZIQUE, end);
        }

        assertThat(play.pagesOf(player)).containsExactly("30379-01.htm", answer, end);
        assertThat(bag.count(player, LETTER)).isEqualTo(end.equals("30379-06.htm") ? 1 : 0);
    }

    @Test
    void neti_shouldArmThePlayer_andLendLostWeaponsAgain() {
        play.startQuest(player, NAME, 1);

        play.click(player, NETI, "30425-05.html");
        assertThat(step()).isEqualTo(1);
        talkTwice(BEZIQUE);
        play.talk(player, NETI);
        play.click(player, NETI, "30425-02.html");
        play.click(player, NETI, "30425-03.html");
        play.click(player, NETI, "30425-04.html");
        clickTwice(NETI, "30425-05.html");
        assertThat(step()).isEqualTo(2);
        assertThat(bag.content()).isEqualTo(Map.of(BOW, 1L, DAGGER, 1L));
        bag.takeAll(player, BOW);
        talkTwice(NETI);
        assertThat(bag.content()).isEqualTo(Map.of(BOW, 1L, DAGGER, 1L));
        play.startQuest(player, NAME, 5);
        bag.takeAll(player, DAGGER);
        talkTwice(NETI);

        assertThat(bag.content()).isEqualTo(Map.of(BOW, 1L, DAGGER, 1L));
        assertThat(play.pagesOf(player))
                .containsExactly(
                        "noquest.htm",
                        "30379-07.html",
                        "30379-07.html",
                        "30425-01.html",
                        "30425-02.html",
                        "30425-03.html",
                        "30425-04.html",
                        "30425-05.html",
                        "30425-06.html",
                        "30425-06.html",
                        "30425-08.html",
                        "30425-08.html");
    }

    @ParameterizedTest(name = "the skeleton {0}")
    @CsvSource({"20035, 0.2", "20042, 0.3", "20045, 0.2", "20051, 0.2", "20054, 0.8", "20060, 0.8"})
    void skeleton_shouldHaveBones_withItsChance_upToTen(int skeleton, double chance) {
        play.startQuest(player, NAME, 2);
        bag.with(BONES, 9);

        wield(player, BOW);
        fight(play.npc(skeleton), player);
        wield(player, DAGGER);
        fight(play.npc(skeleton), player);

        assertThat(bag.chanceOf(BONES)).isEqualTo(chance);
        assertThat(bag.content()).isEqualTo(Map.of(BONES, 10L));
        assertThat(step()).isEqualTo(3);
    }

    @Test
    void lostBoneOrStolenThing_shouldBeWonAgain() {
        wield(player, BOW);
        play.startQuest(player, NAME, 3);
        bag.with(BONES, 9);
        fight(play.npc(SPARTOI), player);
        assertThat(bag.content()).isEqualTo(Map.of(BONES, 10L));

        play.startQuest(player, NAME, 6);
        catchABandit(3);

        assertThat(bag.count(player, NECKLACE)).isOne();
    }

    @Test
    void stranger_shouldNotSpoilTheFight() {
        play.startQuest(player, NAME, 2);
        wield(player, BOW);
        final Player stranger = play.player();
        when(stranger.getObjectId()).thenReturn(13);
        final Attackable spartoi = play.npc(SPARTOI);

        play.attack(stranger, spartoi, false);
        fight(spartoi, player);

        assertThat(bag.content()).isEqualTo(Map.of(BONES, 1L));
    }

    @Test
    void enemy_shouldLeaveNothing_forHelpOrAnotherWeapon() {
        play.startQuest(player, NAME, 2);
        final Player friend = player(12, 2);
        wield(friend, BOW);

        fight(play.npc(SPARTOI), player);
        wield(player, BOW);
        final Attackable helped = play.npc(SPARTOI);
        play.attack(player, helped, false);
        play.attack(friend, helped, false);
        play.kill(player, helped);
        play.startQuest(player, NAME, 5);
        wield(player, JEWELRY);
        fight(play.npc(BANDIT), player);

        assertThat(bag.content()).isEmpty();
        verify(speech, never()).say(any(), any());
    }

    @Test
    void bonesAndHorseshoe_shouldChangeHandsOnce() {
        play.startQuest(player, NAME, 3);
        bag.with(BOW, 1).with(DAGGER, 1).with(BONES, 9);

        play.talk(player, NETI);
        play.talk(player, BEZIQUE);
        bag.with(BONES, 1);
        play.talk(player, NETI);
        assertThat(step()).isEqualTo(4);
        bag.takeAll(player, HORSESHOE);
        play.talk(player, BEZIQUE);
        talkTwice(NETI);
        assertThat(bag.content()).isEqualTo(Map.of(BOW, 1L, DAGGER, 1L, HORSESHOE, 1L));
        talkTwice(BEZIQUE);

        assertThat(bag.content()).isEqualTo(Map.of(BOW, 1L, DAGGER, 1L, WANTED_LIST, 1L));
        assertThat(step()).isEqualTo(5);
        assertThat(play.pagesOf(player))
                .containsExactly(
                        "30425-06.html",
                        "30379-10.html",
                        "30425-07.html",
                        "noquest.htm",
                        "30425-08.html",
                        "30425-08.html",
                        "30379-08.html",
                        "30379-11.html");
    }

    @Test
    void bandit_shouldReturnTheStolenThings_oneOfEach() {
        play.startQuest(player, NAME, 5);
        wield(player, DAGGER);

        for (int draw : new int[] {0, 0, 1, 2}) {
            catchABandit(draw);
        }
        assertThat(bag.content()).isEqualTo(Map.of(JEWELRY, 1L, 1187, 1L, 1188, 1L));
        assertThat(step()).isEqualTo(5);
        play.talk(player, BEZIQUE);
        catchABandit(3);

        assertThat(bag.count(player, NECKLACE)).isOne();
        assertThat(step()).isEqualTo(6);
        assertThat(play.pagesOf(player)).containsExactly("30379-11.html");
        verify(speech, times(5)).say(any(), eq(NpcStringId.YOU_CHILDISH_FOOL_DO_YOU_THINK_YOU_CAN_CATCH_ME));
        verify(speech, times(5)).say(any(), eq(NpcStringId.I_MUST_DO_SOMETHING_ABOUT_THIS_SHAMEFUL_INCIDENT));
    }

    @ParameterizedTest(name = "level {0}")
    @CsvSource({"18, 591724, 33628", "19, 456128, 26930", "20, 320534, 20232", "30, 320534, 20232"})
    void bezique_shouldPayForAllFourThings_once(int level, long experience, int sp) {
        when(player.getLevel()).thenReturn(level);
        play.startQuest(player, NAME, 6);
        bag.with(JEWELRY, 1).with(1187, 1).with(1188, 1);

        play.talk(player, BEZIQUE);
        assertThat(step()).isEqualTo(6);
        bag.with(NECKLACE, 1);
        talkTwice(BEZIQUE);

        verify(quests).rewardExperience(player, experience, sp);
        assertThat(bag.content()).containsEntry(ADENA, 163_800L).containsEntry(RECOMMENDATION, 1L);
        assertThat(play.pagesOf(player)).containsExactly("30379-11.html", "30379-09.html", "30379-04.htm");
    }

    private void catchABandit(int draw) {
        final RandomGenerator random = mock(RandomGenerator.class);
        when(random.nextInt(4)).thenReturn(draw);
        try (MockedStatic<ClockBridge> clock = mockStatic(ClockBridge.class, CALLS_REAL_METHODS)) {
            clock.when(ClockBridge::random).thenReturn(random);
            fight(play.npc(BANDIT), player);
        }
    }

    private void fight(Attackable enemy, Player fighter) {
        play.attack(fighter, enemy, false);
        play.kill(fighter, enemy);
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
