/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00065_CertifiedSoulBreaker;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.chat.ChatType;
import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.data.enums.CategoryType;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.appearance.PlayerAppearance;
import app.l2nx.highfive.entity.actor.enums.creature.Race;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Lives;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.scripts.ai.others.Katenar.Katenar;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.movement.Movements;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.ArrayList;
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
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00065_CertifiedSoulBreakerTest {
    private static final String NAME = "Q00065_CertifiedSoulBreaker";
    private static final int LUCAS = 30071;
    private static final int JACOB = 30073;
    private static final int HARLAN = 30074;
    private static final int FELTON = 30879;
    private static final int KEKROPUS = 32138;
    private static final int CASCA = 32139;
    private static final int HOLST = 32199;
    private static final int VITUS = 32213;
    private static final int MELDINA = 32214;
    private static final int KATENAR = 32242;
    private static final int BOX = 32243;
    private static final int SUSPICIOUS_MAN = 32244;
    private static final int WYRM = 20176;
    private static final int ANGEL = 27332;
    private static final int DOCUMENT = 9803;
    private static final int HEART = 9804;
    private static final int RECOMMENDATION = 9805;
    private static final int CERTIFICATE = 9806;
    private static final int DIAMOND = 7562;
    private static final int ADENA = 57;
    private static final Location BESIDE_THE_BOX = new Location(36110, 191921, -3712);

    private final Bag bag = new Bag();
    private final Quests quests = spy(new Quests());
    private final Spawns spawns = mock(Spawns.class);
    private final NpcAi ai = mock(NpcAi.class);
    private final Movements movements = mock(Movements.class);
    private final Speech speech = mock(Speech.class);
    private final List<Attackable> called = new ArrayList<>();
    private ScriptPlay play;
    private Player player;

    @BeforeEach
    void setUp() {
        doNothing().when(quests).rewardExperience(any(), anyLong(), anyInt());
        when(spawns.spawnNear(anyInt(), any())).thenAnswer(call -> call(call.getArgument(0)));
        when(spawns.spawn(anyInt(), any())).thenAnswer(call -> call(call.getArgument(0)));
        doAnswer(call -> {
                    leave(call.getArgument(0));
                    return null;
                })
                .when(spawns)
                .despawn(any());
        play = new ScriptPlay(
                new Q00065_CertifiedSoulBreaker(quests, bag, spawns, ScriptPlay.timers(), ai, movements, speech));
        player = player(11);
    }

    @AfterEach
    void tearDown() {
        play.close();
    }

    @ParameterizedTest(name = "{0} of level {1}, first class {2}")
    @CsvSource({
        "ORC, 39, true, 32213-02.html",
        "KAMAEL, 38, true, 32213-03.html",
        "KAMAEL, 39, false, 32213-03.html",
        "KAMAEL, 39, true, 32213-01.htm"
    })
    void vitus_shouldAskKamaelOfLevel39WithAFirstClass(Race race, int level, boolean firstClass, String page) {
        be(race, level, firstClass);

        play.talk(player, VITUS);

        assertThat(play.pagesOf(player)).containsExactly(page);
    }

    @Test
    void diamonds_shouldNotBeGivenAgain_toWhoGivesUpAndBeginsAnew() {
        be(Race.KAMAEL, 39, true);
        play.click(player, VITUS, "ACCEPT");
        WorldLoopExtension.runInPass(() -> player.getQuestState(NAME).exitQuest(true));

        play.click(player, VITUS, "ACCEPT");

        assertThat(play.pagesOf(player)).endsWith("32213-06.htm");
        assertThat(bag.content()).isEqualTo(Map.of(DIAMOND, 47L));
    }

    @Test
    void yes_shouldGiveTheDiamondsOnce() {
        be(Race.KAMAEL, 39, true);

        play.click(player, VITUS, "32213-04.htm");
        clickTwice(VITUS, "ACCEPT");

        assertThat(bag.content()).isEqualTo(Map.of(DIAMOND, 47L));
        assertThat(play.pagesOf(player)).containsExactly("32213-04.htm", "32213-05.htm");
        assertThat(step()).isEqualTo(1);
    }

    @Test
    void kekropus_shouldCallThePlayerByName() {
        startedAt(1);
        play.write("32138-01.html", "%name1%, what brings you here");

        play.talk(player, KEKROPUS);

        assertThat(play.pagesOf(player)).containsExactly("Player, what brings you here");
    }

    @Test
    void chase_shouldLeadToTheFreight() {
        startedAt(1);

        play.click(player, KEKROPUS, "32138-02.html");
        play.click(player, KEKROPUS, "32138-03.html");
        clickTwice(KEKROPUS, "32138-04.html");
        play.talk(player, CASCA);
        clickTwice(CASCA, "32139-02.html");
        play.talk(player, CASCA);
        clickTwice(CASCA, "32139-04.html");
        play.talk(player, HOLST);
        clickTwice(HOLST, "32199-02.html");
        assertThat(called).hasSize(1);
        assertThat(step()).isEqualTo(5);
        talkTwice(HOLST);
        assertThat(step()).isEqualTo(6);
        play.talk(player, JACOB);
        play.talk(player, HARLAN);
        assertThat(step()).isEqualTo(7);
        play.talk(player, LUCAS);
        clickTwice(LUCAS, "30071-02.html");
        play.talk(player, LUCAS);
        play.talk(player, 30075);
        play.talk(player, 30076);
        assertThat(step()).isEqualTo(9);
        play.talk(player, 30123);
        play.talk(player, 30124);
        assertThat(step()).isEqualTo(10);
        play.talk(player, MELDINA);
        clickTwice(MELDINA, "32214-02.html");
        play.talk(player, MELDINA);
        play.talk(player, FELTON);
        play.click(player, FELTON, "30879-02.html");
        clickTwice(FELTON, "30879-03.html");
        play.talk(player, FELTON);
        assertThat(step()).isEqualTo(12);

        assertThat(play.pagesOf(player))
                .containsExactly(
                        "32138-02.html",
                        "32138-03.html",
                        "32138-04.html",
                        "32139-01.html",
                        "32139-02.html",
                        "32139-03.html",
                        "32139-04.html",
                        "32199-01.html",
                        "32199-02.html",
                        "32199-03.html",
                        "32199-04.html",
                        "30073-01.html",
                        "30074-02.html",
                        "30071-01.html",
                        "30071-02.html",
                        "30071-03.html",
                        "30075-01.html",
                        "30076-02.html",
                        "30123-01.html",
                        "30124-02.html",
                        "32214-01.html",
                        "32214-02.html",
                        "32214-03.html",
                        "30879-01.html",
                        "30879-02.html",
                        "30879-03.html",
                        "30879-04.html");
    }

    @ParameterizedTest(name = "at step {0} first the guard {1}, then {2}")
    @CsvSource({
        "6, 30073, 30074, 30073-01a.html",
        "6, 30074, 30073, 30074-01a.html",
        "8, 30075, 30076, 30075-01a.html",
        "8, 30076, 30075, 30076-01a.html",
        "9, 30123, 30124, 30123-01.html",
        "9, 30124, 30123, 30124-01.html"
    })
    void guards_shouldRemember_onceBothAreAsked(int step, int first, int second, String again) {
        startedAt(step);

        talkTwice(first);
        assertThat(step()).isEqualTo(step);
        talkTwice(second);
        play.talk(player, first);

        assertThat(step()).isEqualTo(step + 1);
        assertThat(play.pagesOf(player))
                .containsExactly(
                        first + "-01.html", again, second + "-02.html", second + "-03.html", first + "-03.html");
    }

    @Test
    void suspiciousMan_shouldRunAwayForFiveSeconds() {
        startedAt(4);

        play.click(player, HOLST, "32199-02.html");

        final Npc man = called.getFirst();
        verify(spawns).spawn(SUSPICIOUS_MAN, new Location(16489, 146249, -3112));
        verify(speech).say(man, NpcStringId.DRATS_HOW_COULD_I_BE_SO_WRONG);
        verify(movements).runTo(man, new Location(16490, 145839, -3080));
        play.pass(Duration.ofSeconds(4));
        verify(spawns, never()).despawn(any());
        play.pass(Duration.ofSeconds(1));
        verify(spawns).despawn(man);
    }

    @Test
    void angel_shouldComeForOnePlayerAtATime() {
        startedAt(12);
        final Player other = player(12);
        play.startQuest(other, NAME, 12);

        talkTwice(BOX);
        play.talk(other, BOX);

        verify(spawns).spawnNear(ANGEL, BESIDE_THE_BOX);
        assertThat(called).hasSize(1);
        verify(ai).attack(called.getFirst(), player);
        verify(speech)
                .say(
                        called.getFirst(),
                        NpcStringId.S1_STEP_BACK_FROM_THE_CONFOUNDED_BOX_I_WILL_TAKE_IT_MYSELF,
                        "Visible");
        assertThat(play.pagesOf(player)).containsExactly("32243-01.html", "32243-03.html");
        assertThat(play.pagesOf(other)).containsExactly("32243-02.html");
    }

    @Test
    void angel_shouldLeaveAfter70Seconds_andFreeTheBox() {
        startedAt(12);
        final Player other = player(12);
        play.startQuest(other, NAME, 12);
        play.talk(player, BOX);
        final Npc angel = called.getFirst();

        play.pass(Duration.ofSeconds(69));
        verify(spawns, never()).despawn(any());
        play.pass(Duration.ofSeconds(1));
        verify(spawns).despawn(angel);
        verify(speech)
                .say(angel, NpcStringId.S1_I_WILL_BE_BACK_SOON_STAY_THERE_AND_DON_T_YOU_DARE_WANDER_OFF, "Visible");
        play.talk(other, BOX);

        assertThat(play.pagesOf(other)).containsExactly("32243-01.html");
        assertThat(called).hasSize(2);
    }

    @Test
    void angel_shouldKnowItsPlayer_whoLeavesTheGameAndComesBack() {
        startedAt(12);
        play.talk(player, BOX);
        final Player back = player(11);
        play.startQuest(back, NAME, 12);

        play.talk(back, BOX);
        play.kill(back, called.getFirst());

        assertThat(play.pagesOf(back)).containsExactly("32243-03.html");
        assertThat(called).extracting(Npc::getId).containsExactly(ANGEL, KATENAR);
    }

    @Test
    void angel_shouldNotComeTwice_whileTheKillIsStillToBeTold() {
        startedAt(12);
        play.talk(player, BOX);
        final Attackable angel = called.getFirst();
        when(angel.isDead()).thenReturn(true);
        when(angel.isKillUntold()).thenReturn(true);

        play.talk(player, BOX);

        assertThat(called).hasSize(1);
        assertThat(play.pagesOf(player)).endsWith("32243-03.html");
    }

    @Test
    void angel_shouldStillCount_whenItDiesInItsLastSeconds() {
        startedAt(12);
        play.talk(player, BOX);
        when(called.getFirst().isDead()).thenReturn(true);

        play.pass(Duration.ofSeconds(70));
        verify(spawns, never()).despawn(any());
        play.kill(player, called.getFirst());

        assertThat(called).extracting(Npc::getId).containsExactly(ANGEL, KATENAR);
    }

    /** A stranger who kills the angel only makes the box free. */
    @Test
    void angel_shouldBelongToWhoHasTouchedTheBox_whoeverOfThePartyKills() {
        startedAt(12);
        final Player other = player(12);
        play.startQuest(other, NAME, 12);
        play.talk(player, BOX);
        final Attackable first = called.getFirst();
        when(first.isDead()).thenReturn(true);

        play.kill(other, first);
        verify(speech).say(first, NpcStringId.GRR_WHO_ARE_YOU_AND_WHY_HAVE_YOU_STOPPED_ME);
        assertThat(called).hasSize(1);
        play.talk(player, BOX);
        final Attackable second = called.getLast();
        final Party party = mock(Party.class);
        doAnswer(call -> call.<List<Player>>getArgument(0).addAll(List.of(other, player)))
                .when(party)
                .collectMembers(any());
        when(other.getParty()).thenReturn(party);
        play.kill(other, second);

        verify(speech).say(second, NpcStringId.GRR_I_VE_BEEN_HIT);
        assertThat(called).extracting(Npc::getId).containsExactly(ANGEL, ANGEL, KATENAR);
        play.talk(player, BOX);
        play.talk(other, BOX);
        assertThat(play.pagesOf(player)).endsWith("32243-04.html");
        assertThat(play.pagesOf(other)).containsExactly("32243-02.html");
    }

    @Test
    void katenar_shouldAppearBesideThePlayer_andComeAgainToTheBox() {
        startedAt(12);
        final Player other = player(12);
        play.startQuest(other, NAME, 12);
        when(player.getX()).thenReturn(100);
        when(player.getY()).thenReturn(200);
        when(player.getZ()).thenReturn(300);
        defeatTheAngel(player);
        verify(spawns).spawn(KATENAR, new Location(120, 220, 300));

        leave(called.getLast());
        defeatTheAngel(other);
        play.talk(player, BOX);
        leave(called.getLast());
        play.talk(player, BOX);

        verify(spawns).spawn(KATENAR, BESIDE_THE_BOX);
        assertThat(play.pagesOf(player)).containsExactly("32243-01.html", "32243-05.html", "32243-06.html");
        assertThat(step()).isEqualTo(12);
    }

    @ParameterizedTest(name = "to who has called him: {0}")
    @ValueSource(booleans = {true, false})
    void katenar_shouldGiveTheDocument_toWhoHasDefeatedAnAngel(boolean caller) {
        startedAt(12);
        final Player other = player(12);
        play.startQuest(other, NAME, 12);
        defeatTheAngel(player);
        final Attackable first = called.getLast();
        leave(first);
        defeatTheAngel(other);
        final Attackable katenar = caller ? first : called.getLast();

        assertThat(greet(katenar, player)).isEqualTo(caller ? "32242-02.html" : "32242-03.html");
        assertThat(greet(katenar, player)).isEqualTo("32242-04.html");
        play.talk(player, BOX);

        assertThat(bag.content()).isEqualTo(Map.of(DOCUMENT, 1L));
        assertThat(step()).isEqualTo(13);
        assertThat(play.stepOf(other, NAME)).isEqualTo(12);
        assertThat(play.pagesOf(player)).endsWith("32243-07.html");
    }

    @Test
    void katenar_shouldSendAway_whoHasNotDefeatedAnAngel() {
        final Player stranger = player(12);
        startedAt(12);

        assertThat(greet(play.npc(KATENAR), player)).isEqualTo("32242-01.html");
        assertThat(greet(play.npc(KATENAR), stranger)).endsWith("noquest.htm");

        assertThat(bag.content()).isEmpty();
        assertThat(step()).isEqualTo(12);
    }

    @Test
    void katenar_shouldLeave_afterHisTimeOrWithGoodLuck() {
        final Katenar script = mock(Katenar.class, CALLS_REAL_METHODS);
        doNothing().when(script).startQuestTimer(any(), anyLong(), any(), any());
        final Attackable patient = play.npc(KATENAR);
        final Attackable thanked = play.npc(KATENAR);

        script.onSpawn(patient);
        verify(patient).say(ChatType.NPC_GENERAL, NpcStringId.I_AM_LATE);
        verify(script).startQuestTimer("CREATED_50", 50_000, patient, null);
        script.onEvent("CREATED_50", patient, null);
        verify(patient).deleteMe();

        startedAt(12);
        WorldLoopExtension.runInPass(() -> script.onEvent("GOOD_LUCK", thanked, player));
        verify(thanked, never()).deleteMe();
        startedAt(13);
        WorldLoopExtension.runInPass(() -> script.onEvent("GOOD_LUCK", thanked, player));
        verify(thanked).say(ChatType.NPC_GENERAL, NpcStringId.GOOD_LUCK);
        verify(thanked).deleteMe();
    }

    @Test
    void lastTest_shouldLeadToVitus() {
        startedAt(13);
        bag.with(DOCUMENT, 1);

        play.talk(player, CASCA);
        play.click(player, CASCA, "32139-07.html");
        clickTwice(CASCA, "32139-08.html");
        assertThat(bag.content()).isEmpty();
        play.talk(player, CASCA);
        play.talk(player, KEKROPUS);
        clickTwice(KEKROPUS, "32138-07.html");
        kill(WYRM, 9);
        play.talk(player, KEKROPUS);
        assertThat(step()).isEqualTo(15);
        kill(WYRM, 2);
        assertThat(bag.content()).isEqualTo(Map.of(HEART, 10L));
        assertThat(bag.chanceOf(HEART)).isEqualTo(0.2);
        play.talk(player, KEKROPUS);
        play.click(player, KEKROPUS, "32138-10.html");
        play.click(player, KEKROPUS, "32138-11.html");
        clickTwice(KEKROPUS, "32138-12.html");
        assertThat(bag.content()).isEqualTo(Map.of(RECOMMENDATION, 1L));
        bag.takeAll(player, RECOMMENDATION);
        talkTwice(KEKROPUS);
        assertThat(bag.content()).isEqualTo(Map.of(RECOMMENDATION, 1L));
        // The end of the quest takes its items, which the bag of the test does not know.
        bag.takeAll(player, RECOMMENDATION);
        talkTwice(VITUS);

        assertThat(bag.content()).isEqualTo(Map.of(CERTIFICATE, 1L, ADENA, 71_194L));
        verify(quests).rewardExperience(player, 393_750, 27_020);
        assertThat(play.pagesOf(player))
                .containsExactly(
                        "32139-06.html",
                        "32139-07.html",
                        "32139-08.html",
                        "32139-09.html",
                        "32138-06.html",
                        "32138-07.html",
                        "32138-08.html",
                        "32138-09.html",
                        "32138-10.html",
                        "32138-11.html",
                        "32138-12.html",
                        "32138-13.html",
                        "32138-13.html",
                        "32213-10.html",
                        "alreadycompleted.htm");
    }

    private void defeatTheAngel(Player fighter) {
        play.talk(fighter, BOX);
        play.kill(fighter, called.getLast());
    }

    /** @return the page of the script of Katenar, which gives its document into the bag of the test */
    private String greet(Npc katenar, Player talker) {
        final Katenar script = mock(Katenar.class, CALLS_REAL_METHODS);
        try (MockedStatic<Quest> statics = mockStatic(Quest.class, CALLS_REAL_METHODS)) {
            statics.when(() -> Quest.giveItems(eq(talker), anyInt(), anyLong()))
                    .thenAnswer(call -> bag.give(talker, call.getArgument(1), call.<Long>getArgument(2)));
            return WorldLoopExtension.callInPass(() -> script.onFirstTalk(katenar, talker));
        }
    }

    private Attackable call(int npcId) {
        called.add(play.npc(npcId));
        return called.getLast();
    }

    private static void leave(Npc npc) {
        when(npc.isDecayed()).thenReturn(true);
    }

    private void be(Race race, int level, boolean firstClass) {
        when(player.getRace()).thenReturn(race);
        when(player.getLevel()).thenReturn(level);
        when(player.isInCategory(CategoryType.KAMAEL_SECOND_CLASS_GROUP)).thenReturn(firstClass);
    }

    private Player player(int handle) {
        final Player made = play.player();
        final PlayerAppearance appearance = mock(PlayerAppearance.class);
        when(appearance.getVisibleName()).thenReturn("Visible");
        when(made.getObjectId()).thenReturn(handle);
        when(made.getAppearance()).thenReturn(appearance);
        WorldLoopExtension.runInPass(() -> Lives.begin(made));
        return made;
    }

    private void clickTwice(int npc, String link) {
        play.click(player, npc, link);
        play.click(player, npc, link);
    }

    private void talkTwice(int npc) {
        play.talk(player, npc);
        play.talk(player, npc);
    }

    private void kill(int monster, int times) {
        for (int kill = 0; kill < times; kill++) {
            play.kill(player, monster);
        }
    }

    private void startedAt(int step) {
        play.startQuest(player, NAME, step);
    }

    private int step() {
        return play.stepOf(player, NAME);
    }
}
