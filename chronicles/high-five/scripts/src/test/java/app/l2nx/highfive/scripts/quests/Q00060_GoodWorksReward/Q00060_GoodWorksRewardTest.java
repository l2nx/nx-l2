/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00060_GoodWorksReward;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.data.enums.CategoryType;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.appearance.PlayerAppearance;
import app.l2nx.highfive.entity.actor.enums.creature.Race;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.managers.ScriptManager;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.List;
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
class Q00060_GoodWorksRewardTest {
    private static final String NAME = "Q00060_GoodWorksReward";
    private static final List<String> TESTS_OF_A_CLASS = List.of(
            "Q00211_TrialOfTheChallenger",
            "Q00212_TrialOfDuty",
            "Q00213_TrialOfTheSeeker",
            "Q00214_TrialOfTheScholar",
            "Q00215_TrialOfThePilgrim",
            "Q00216_TrialOfTheGuildsman",
            "Q00217_TestimonyOfTrust",
            "Q00218_TestimonyOfLife",
            "Q00219_TestimonyOfFate",
            "Q00220_TestimonyOfGlory",
            "Q00221_TestimonyOfProsperity",
            "Q00222_TestOfTheDuelist",
            "Q00223_TestOfTheChampion",
            "Q00224_TestOfSagittarius",
            "Q00225_TestOfTheSearcher",
            "Q00226_TestOfTheHealer",
            "Q00227_TestOfTheReformer",
            "Q00228_TestOfMagus",
            "Q00229_TestOfWitchcraft",
            "Q00230_TestOfTheSummoner",
            "Q00231_TestOfTheMaestro",
            "Q00232_TestOfTheLord",
            "Q00233_TestOfTheWarSpirit");
    private static final int HELVETIA = 30081;
    private static final int MARKETEER = 31092;
    private static final int DAEGER = 31435;
    private static final int MARK = 32487;
    private static final int PURSUER = 27340;
    private static final int CLOTH = 10867;
    private static final int ANTIDOTE = 10868;
    private static final int ADENA = 57;

    private final Bag bag = new Bag();
    private final Spawns spawns = mock(Spawns.class);
    private final NpcAi ai = mock(NpcAi.class);
    private final Speech speech = mock(Speech.class);
    private ScriptPlay play;
    private Player player;
    private Npc mark;
    /** {@code null} until one has come. */
    private Attackable pursuer;

    @BeforeEach
    void setUp() {
        when(spawns.spawn(anyInt(), any())).thenAnswer(call -> {
            pursuer = play.npc(call.getArgument(0));
            return pursuer;
        });
        doAnswer(call -> {
                    when(call.<Npc>getArgument(0).isDecayed()).thenReturn(true);
                    return null;
                })
                .when(spawns)
                .despawn(any());
        play = new ScriptPlay(new Q00060_GoodWorksReward(new Quests(), bag, spawns, ScriptPlay.timers(), ai, speech));
        WorldLoopExtension.runInPass(() -> {
            for (int test = 0; test < TESTS_OF_A_CLASS.size(); test++) {
                ScriptManager.getInstance().addNewQuest(new Quest(211 + test, TESTS_OF_A_CLASS.get(test)));
            }
        });
        player = player(11);
        mark = play.npc(MARK);
    }

    @AfterEach
    void tearDown() {
        play.close();
    }

    @ParameterizedTest(name = "{0}, before the second class: {1}, level {2}")
    @CsvSource({
        "KAMAEL, true, 39, 31435-06.htm",
        "HUMAN, false, 39, 31435-04.htm",
        "HUMAN, true, 38, 31435-03.htm",
        "HUMAN, true, 39, 31435-01.htm"
    })
    void daeger_shouldAskWhoHasNoSecondClassAtLevel39(Race race, boolean waiting, int level, String page) {
        when(player.getRace()).thenReturn(race);
        when(player.isInCategory(CategoryType.SECOND_CLASS_GROUP)).thenReturn(waiting);
        when(player.getLevel()).thenReturn(level);

        play.talk(player, DAEGER);

        assertThat(play.pagesOf(player)).containsExactly(page);
    }

    @Test
    void pursuer_shouldComeForOnePlayer_andGoAfterAMinute() {
        final Player other = player(12);
        play.startQuest(player, NAME, 1);
        play.startQuest(other, NAME, 1);

        play.click(player, mark, "32487-04.html");
        play.talk(player, mark);
        play.talk(other, mark);
        play.click(other, mark, "32487-04.html");

        assertThat(play.pagesOf(player)).containsExactly("32487-04.html", "32487-03.html");
        assertThat(play.pagesOf(other)).containsExactly("32487-02.html", "32487-05.html");
        verify(spawns).spawn(anyInt(), any());
        assertThat(pursuer.getId()).isEqualTo(PURSUER);
        verify(speech).say(pursuer, NpcStringId.S1_I_MUST_KILL_YOU_BLAME_YOUR_OWN_CURIOSITY, "Player 11");
        verify(ai).attack(pursuer, player);

        play.pass(Duration.ofSeconds(59));
        verify(spawns, never()).despawn(any());
        play.pass(Duration.ofSeconds(1));
        verify(speech).say(pursuer, NpcStringId.YOU_HAVE_GOOD_LUCK_I_SHALL_RETURN);
        verify(spawns).despawn(pursuer);

        play.click(other, mark, "32487-04.html");
        play.kill(other, pursuer);
        assertThat(play.stepOf(other, NAME)).isEqualTo(2);
        assertThat(play.stepOf(player, NAME)).isEqualTo(1);
    }

    @Test
    void pursuer_shouldBelongToWhomItHasCome_whoeverOfThePartyKills() {
        final Player other = player(12);
        play.startQuest(player, NAME, 1);
        play.startQuest(other, NAME, 1);
        play.click(player, mark, "32487-04.html");

        play.kill(other, pursuer);
        verify(speech).say(pursuer, NpcStringId.WHO_ARE_YOU_TO_JOIN_IN_THE_BATTLE_HOW_UPSETTING);
        assertThat(play.stepOf(player, NAME)).isEqualTo(1);
        final Party party = mock(Party.class);
        doAnswer(call -> call.<List<Player>>getArgument(0).addAll(List.of(other, player)))
                .when(party)
                .collectMembers(any());
        when(other.getParty()).thenReturn(party);
        play.kill(other, pursuer);

        verify(speech).say(pursuer, NpcStringId.YOU_ARE_STRONG_THIS_WAS_A_MISTAKE);
        assertThat(play.stepOf(player, NAME)).isEqualTo(2);
        assertThat(play.stepOf(other, NAME)).isEqualTo(1);
    }

    @Test
    void pursuer_shouldNotComeTwice_whileTheKillIsStillToBeTold() {
        play.startQuest(player, NAME, 1);
        play.click(player, mark, "32487-04.html");
        when(pursuer.isDead()).thenReturn(true);
        when(pursuer.isKillUntold()).thenReturn(true);

        play.talk(player, mark);
        play.click(player, mark, "32487-04.html");

        assertThat(play.pagesOf(player)).containsExactly("32487-04.html", "32487-03.html", "32487-05.html");
        verify(spawns).spawn(anyInt(), any());
    }

    @Test
    void pursuer_shouldStillCount_whenItDiesInItsLastSeconds() {
        play.startQuest(player, NAME, 1);
        play.click(player, mark, "32487-04.html");
        when(pursuer.isDead()).thenReturn(true);

        play.pass(Duration.ofMinutes(1));
        verify(spawns, never()).despawn(any());
        play.kill(player, pursuer);

        assertThat(play.stepOf(player, NAME)).isEqualTo(2);
    }

    /** Every talk and every link twice: the second time gives nothing. */
    @Test
    void antidote_shouldBeBoughtOnce_andBroughtToMark() {
        play.startQuest(player, NAME, 2);
        bag.with(ADENA, 2_999_999);

        talkTwice(MARK);
        assertThat(bag.content()).isEqualTo(Map.of(ADENA, 2_999_999L, CLOTH, 1L));
        clickTwice(DAEGER, "31435-10.html");
        clickTwice(HELVETIA, "30081-03.html");
        play.click(player, HELVETIA, "30081-05.html");
        assertThat(play.stepOf(player, NAME)).isEqualTo(6);
        assertThat(bag.content()).isEqualTo(Map.of(ADENA, 2_999_999L));
        bag.with(ADENA, 3_000_002);
        clickTwice(HELVETIA, "30081-05.html");
        assertThat(bag.content()).isEqualTo(Map.of(ADENA, 3_000_001L, ANTIDOTE, 1L));
        clickTwice(MARK, "32487-10.html");
        clickTwice(DAEGER, "31435-14.html");
        talkTwice(DAEGER);

        assertThat(play.pagesOf(player))
                .containsExactly(
                        "32487-06.html",
                        "32487-07.html",
                        "31435-10.html",
                        "30081-03.html",
                        "30081-06.html",
                        "30081-05.html",
                        "32487-10.html",
                        "31435-14.html",
                        "31435-15.html",
                        "31435-16.html");
        assertThat(play.stepOf(player, NAME)).isEqualTo(10);
        assertThat(bag.content()).isEqualTo(Map.of(ADENA, 3_000_001L));
    }

    @Test
    void lostAntidote_shouldBeReplacedByHelvetia_withoutAnotherPayment() {
        play.startQuest(player, NAME, 7);
        bag.with(ADENA, 3_000_000);

        play.click(player, MARK, "32487-10.html");
        talkTwice(HELVETIA);

        assertThat(play.pagesOf(player)).containsExactly("noquest.htm", "30081-09.html", "30081-10.html");
        assertThat(bag.content()).isEqualTo(Map.of(ADENA, 3_000_000L, ANTIDOTE, 1L));
        assertThat(play.stepOf(player, NAME)).isEqualTo(7);
    }

    @ParameterizedTest(name = "after {0}")
    @CsvSource({
        "211, 31092-03.html, 31092-04b.html, 1000000",
        "216 215, 31092-03.html, 31092-04b.html, 1000000",
        "217 221, 31092-03.html, 31092-04b.html, 1000000",
        "222, 31092-03.html, 31092-04b.html, 1000000",
        "233, 31092-03.html, 31092-04b.html, 1000000",
        "213 219, 31092-03.html, 31092-04b.html, 2000000",
        "214 227, 31092-03.html, 31092-04b.html, 2000000",
        "220 229, 31092-03.html, 31092-04b.html, 2000000",
        "212 218 232, 31092-03b.html, 31092-04a.html, 3000000"
    })
    void marketeer_shouldPayAMillionForEachKindOfTest(String tests, String offer, String paid, long adena) {
        waitForTheSecondClass(PlayerClass.WARRIOR);
        play.startQuest(player, NAME, 10);
        for (String test : tests.split(" ")) {
            play.finishQuest(player, TESTS_OF_A_CLASS.get(Integer.parseInt(test) - 211));
        }

        play.talk(player, MARKETEER);
        play.click(player, MARKETEER, "REPLY_1");
        play.click(player, MARKETEER, "REPLY_2");
        clickTwice(MARKETEER, "REPLY_3");

        assertThat(play.pagesOf(player)).containsExactly("31092-01.html", "31092-02.html", offer, paid);
        assertThat(bag.content()).isEqualTo(Map.of(ADENA, adena));
    }

    @Test
    void marketeer_shouldGiveMarksInsteadOfMoney_whenNoTestIsPassed() {
        waitForTheSecondClass(PlayerClass.ARTISAN);
        play.startQuest(player, NAME, 10);

        play.click(player, MARKETEER, "REPLY_2");
        play.click(player, MARKETEER, "REPLY_3");
        play.click(player, MARKETEER, "REPLY_4");
        play.talk(player, MARKETEER);
        play.click(player, MARKETEER, "REPLY_5");

        assertThat(play.pagesOf(player))
                .containsExactly("31092-03a.html", "noquest.htm", "31092-22.html", "31092-23.html", "31092-22a.html");
        assertThat(bag.content()).isEmpty();
    }

    @Test
    void marketeer_shouldPayTheWholePrice_toWhoHasASecondClass() {
        play.startQuest(player, NAME, 10);

        talkTwice(MARKETEER);

        assertThat(play.pagesOf(player)).containsExactly("31092-01a.html", "31092-24.html");
        assertThat(bag.content()).isEqualTo(Map.of(ADENA, 3_000_000L));
    }

    @ParameterizedTest(name = "{1}: {0}")
    @CsvSource({
        "REPLY_6, WARRIOR, 2627, 2734, 2762",
        "REPLY_7, WARRIOR, 2627, 2734, 3276",
        "REPLY_8, KNIGHT, 2633, 2734, 2820",
        "REPLY_9, KNIGHT, 2633, 2734, 3307",
        "REPLY_10, ROGUE, 2673, 2734, 2809",
        "REPLY_11, ROGUE, 2673, 2734, 3293",
        "REPLY_12, WIZARD, 2674, 2734, 2840",
        "REPLY_13, WIZARD, 2674, 2734, 3307",
        "REPLY_14, WIZARD, 2674, 2734, 3336",
        "REPLY_15, CLERIC, 2721, 2734, 2820",
        "REPLY_16, CLERIC, 2721, 2734, 2821",
        "REPLY_17, ELVEN_KNIGHT, 2633, 3140, 2820",
        "REPLY_18, ELVEN_KNIGHT, 2627, 3140, 2762",
        "REPLY_19, ELVEN_SCOUT, 2673, 3140, 2809",
        "REPLY_20, ELVEN_SCOUT, 2673, 3140, 3293",
        "REPLY_21, ELVEN_WIZARD, 2674, 3140, 2840",
        "REPLY_22, ELVEN_WIZARD, 2674, 3140, 3336",
        "REPLY_23, ORACLE, 2721, 3140, 2820",
        "REPLY_24, PALUS_KNIGHT, 2633, 3172, 3307",
        "REPLY_25, PALUS_KNIGHT, 2627, 3172, 2762",
        "REPLY_26, ASSASSIN, 2673, 3172, 2809",
        "REPLY_27, ASSASSIN, 2673, 3172, 3293",
        "REPLY_28, DARK_WIZARD, 2674, 3172, 2840",
        "REPLY_29, DARK_WIZARD, 2674, 3172, 3336",
        "REPLY_30, SHILLIEN_ORACLE, 2721, 3172, 2821",
        "REPLY_31, ORC_RAIDER, 2627, 3203, 3276",
        "REPLY_32, ORC_MONK, 2627, 3203, 2762",
        "REPLY_33, ORC_SHAMAN, 2721, 3203, 3390",
        "REPLY_34, ORC_SHAMAN, 2721, 3203, 2879",
        "REPLY_35, SCAVENGER, 3119, 3238, 2809",
        "REPLY_36, ARTISAN, 3119, 3238, 2867"
    })
    void link_shouldGiveTheMarksOfItsClass_once(String link, PlayerClass from, int first, int second, int third) {
        waitForTheSecondClass(from);
        play.startQuest(player, NAME, 10);
        play.click(player, MARKETEER, link);
        assertThat(bag.content()).isEmpty();
        play.click(player, MARKETEER, "REPLY_4");

        when(player.getPlayerClass()).thenReturn(PlayerClass.FIGHTER);
        play.click(player, MARKETEER, link);
        assertThat(bag.content()).isEmpty();
        when(player.getPlayerClass()).thenReturn(from);
        bag.with(second, 1);
        clickTwice(MARKETEER, link);

        assertThat(bag.content()).isEqualTo(Map.of(first, 1L, second, 1L, third, 1L));
        assertThat(play.pagesOf(player)).endsWith("noquest.htm", "31092-25.html", "31092-25.html");
    }

    @ParameterizedTest(name = "the link {0}")
    @ValueSource(strings = {"REPLY_5", "REPLY_6"})
    void marks_shouldWaitForTheEndOfTheQuest(String link) {
        waitForTheSecondClass(PlayerClass.WARRIOR);

        play.click(player, MARKETEER, link);

        assertThat(play.pagesOf(player)).containsExactly("noquest.htm");
        assertThat(bag.content()).isEmpty();
    }

    private void waitForTheSecondClass(PlayerClass from) {
        when(player.isInCategory(CategoryType.SECOND_CLASS_GROUP)).thenReturn(true);
        when(player.getPlayerClass()).thenReturn(from);
    }

    private void talkTwice(int npc) {
        play.talk(player, npc);
        play.talk(player, npc);
    }

    private void clickTwice(int npc, String link) {
        play.click(player, npc, link);
        play.click(player, npc, link);
    }

    private Player player(int handle) {
        final PlayerAppearance appearance = mock(PlayerAppearance.class);
        when(appearance.getVisibleName()).thenReturn("Player " + handle);
        final Player made = play.player();
        when(made.getObjectId()).thenReturn(handle);
        when(made.getAppearance()).thenReturn(appearance);
        return made;
    }
}
