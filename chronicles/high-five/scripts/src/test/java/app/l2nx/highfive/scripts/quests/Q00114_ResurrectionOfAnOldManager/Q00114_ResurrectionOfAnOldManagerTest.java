/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00114_ResurrectionOfAnOldManager;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.managers.ScriptManager;
import app.l2nx.highfive.mechanics.events.EventType;
import app.l2nx.highfive.mechanics.events.holders.actor.creature.OnCreatureSee;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Lives;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.world.ai.NpcAi;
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

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00114_ResurrectionOfAnOldManagerTest {
    private static final String NAME = "Q00114_ResurrectionOfAnOldManager";
    private static final String QUEST_BEFORE = "Q00121_PavelTheGiant";
    private static final int NEWYEAR = 31961;
    private static final int YUMI = 32041;
    private static final int STONES = 32046;
    private static final int WENDY = 32047;
    private static final int BOX = 32050;
    private static final int GUARDIAN = 27318;
    private static final int STARSTONE_FOR_WENDY = 8287;
    private static final int LETTER = 8288;
    private static final int STARSTONE = 8289;
    private static final int DETECTOR = 8090;
    private static final int DETECTOR_WITH_A_SIGNAL = 8091;
    private static final int ADENA = 57;

    private final Bag bag = new Bag();
    private final Quests quests = spy(new Quests());
    private final Spawns spawns = mock(Spawns.class);
    private final NpcAi ai = mock(NpcAi.class);
    private final Speech speech = mock(Speech.class);
    private final List<Attackable> called = new ArrayList<>();
    private ScriptPlay play;
    private Player player;

    @BeforeEach
    void setUp() {
        doNothing().when(quests).rewardExperience(any(), anyLong(), anyInt());
        when(spawns.spawn(anyInt(), any())).thenAnswer(call -> {
            called.add(play.npc(call.getArgument(0)));
            return called.getLast();
        });
        doAnswer(call -> {
                    when(call.<Npc>getArgument(0).isDecayed()).thenReturn(true);
                    return null;
                })
                .when(spawns)
                .despawn(any());
        play = new ScriptPlay(
                new Q00114_ResurrectionOfAnOldManager(quests, bag, spawns, ScriptPlay.timers(), ai, speech));
        WorldLoopExtension.runInPass(() -> ScriptManager.getInstance().addNewQuest(new Quest(121, QUEST_BEFORE)));
        player = player(11);
    }

    @AfterEach
    void tearDown() {
        play.close();
    }

    @ParameterizedTest(name = "level {0}, the quest before completed: {1}")
    @CsvSource({"70, false, 32041-01.htm", "69, true, 32041-03.htm", "70, true, 32041-02.htm"})
    void yumi_shouldTrustWhoHasMetPavelTheGiant_fromLevel70(int level, boolean completed, String page) {
        when(player.getLevel()).thenReturn(level);
        if (completed) {
            play.finishQuest(player, QUEST_BEFORE);
        }

        play.talk(player, YUMI);

        assertThat(play.pagesOf(player)).containsExactly(page);
    }

    @ParameterizedTest(name = "the answer {0}")
    @CsvSource({
        "32047-06.html, 3, 32041-12.html, 32047-11a.html",
        "32047-07.html, 4, 32041-13.html, 32047-11b.html",
        "32047-09.html, 5, 32041-14.html, 32047-11c.html"
    })
    void wendy_shouldRememberHowThePlayerIntroducedThemselves(String answer, int step, String report, String greeting) {
        startedAt(2);

        play.click(player, WENDY, "32047-02.html");
        play.click(player, WENDY, "32047-05.html");
        play.click(player, WENDY, "32047-03.html");
        play.click(player, WENDY, "32047-05.html");
        clickTwice(WENDY, answer);
        assertThat(step()).isEqualTo(step);
        play.click(player, YUMI, "32041-12.html");
        play.click(player, YUMI, "32041-26.html");
        play.talk(player, WENDY);

        assertThat(play.pagesOf(player))
                .containsExactly(
                        "32047-02.html",
                        "32047-04.html",
                        "32047-03.html",
                        "32047-05.html",
                        answer,
                        report,
                        "32041-26.html",
                        greeting);
        assertThat(step()).isEqualTo(6);
    }

    @Test
    void guardian_shouldAttackItsCaller_andGiveWayWhenDefeated() {
        startedAt(10);

        clickTwice(WENDY, "32047-15b.html");
        play.kill(player, called.getFirst());

        verify(spawns).spawn(GUARDIAN, new Location(96977, -110625, -3280));
        verify(ai).attack(called.getFirst(), player);
        verify(speech).say(called.getFirst(), NpcStringId.YOU_S1_YOU_ATTACKED_WENDY_PREPARE_TO_DIE, "Player");
        assertThat(play.pagesOf(player)).containsExactly("32047-15b.html", "32047-17b.html");
        assertThat(step()).isEqualTo(11);
    }

    @Test
    void guardian_shouldBelongToItsCaller_whoeverOfThePartyKills() {
        startedAt(10);
        final Player other = player(12);
        play.startQuest(other, NAME, 10);
        play.click(player, WENDY, "32047-15b.html");

        play.click(other, WENDY, "32047-15b.html");
        play.kill(other, called.getFirst());
        assertThat(step()).isEqualTo(10);
        final Party party = mock(Party.class);
        doAnswer(call -> call.<List<Player>>getArgument(0).addAll(List.of(other, player)))
                .when(party)
                .collectMembers(any());
        when(other.getParty()).thenReturn(party);
        play.kill(other, called.getFirst());

        assertThat(play.pagesOf(other)).containsExactly("32047-16b.html");
        assertThat(called).hasSize(1);
        assertThat(step()).isEqualTo(11);
        assertThat(play.stepOf(other, NAME)).isEqualTo(10);
    }

    @Test
    void guardian_shouldComeForTheNextPlayer_afterFiveMinutes_whenItsCallerHasLeft() {
        startedAt(10);
        final Player next = player(12);
        play.startQuest(next, NAME, 10);
        play.click(player, WENDY, "32047-15b.html");
        final Attackable first = called.getFirst();
        WorldLoopExtension.runInPass(() -> Lives.end(player));

        play.pass(Duration.ofMinutes(5).minusSeconds(1));
        play.click(next, WENDY, "32047-15b.html");
        verify(spawns, never()).despawn(any());
        play.pass(Duration.ofSeconds(1));
        play.click(next, WENDY, "32047-15b.html");

        verify(speech)
                .say(
                        first,
                        NpcStringId.S1_YOUR_ENEMY_WAS_DRIVEN_OUT_I_WILL_NOW_WITHDRAW_AND_AWAIT_YOUR_NEXT_COMMAND,
                        "Player");
        verify(spawns).despawn(first);
        assertThat(play.pagesOf(next)).containsExactly("32047-16b.html", "32047-15b.html");
        assertThat(called).hasSize(2);
    }

    @Test
    void guardian_shouldBeCalledAgain_whenAStrangerHasKilledIt() {
        startedAt(10);
        play.click(player, WENDY, "32047-15b.html");
        final Attackable first = called.getFirst();
        when(first.isDead()).thenReturn(true);
        play.kill(player(12), first);

        play.pass(Duration.ofMinutes(1));
        play.click(player, WENDY, "32047-15b.html");
        play.pass(Duration.ofMinutes(4));
        play.kill(player, called.getLast());

        verify(spawns, never()).despawn(any());
        assertThat(called).hasSize(2);
        assertThat(step()).isEqualTo(11);
    }

    @Test
    void guardian_shouldStillCount_whenItDiesInItsLastSeconds() {
        startedAt(10);
        play.click(player, WENDY, "32047-15b.html");
        final Attackable guardian = called.getFirst();
        when(guardian.isDead()).thenReturn(true);
        when(guardian.isKillUntold()).thenReturn(true);

        play.click(player, WENDY, "32047-15b.html");
        play.pass(Duration.ofMinutes(5));
        verify(spawns, never()).despawn(any());
        play.kill(player, guardian);

        assertThat(called).hasSize(1);
        assertThat(step()).isEqualTo(11);
    }

    @Test
    void starstoneOfTheBox_shouldWakeTheMemoryOfWendy() {
        startedAt(13);

        clickTwice(BOX, "32050-03.html");
        assertThat(bag.content()).isEqualTo(Map.of(STARSTONE_FOR_WENDY, 1L));
        bag.takeAll(player, STARSTONE_FOR_WENDY);
        play.click(player, WENDY, "32047-23c.html");
        assertThat(step()).isEqualTo(14);
        play.talk(player, BOX);
        play.talk(player, BOX);
        assertThat(bag.content()).isEqualTo(Map.of(STARSTONE_FOR_WENDY, 1L));
        clickTwice(WENDY, "32047-23c.html");
        play.talk(player, WENDY);

        assertThat(play.pagesOf(player))
                .containsExactly(
                        "32050-03.html",
                        "noquest.htm",
                        "32050-04.html",
                        "32050-04.html",
                        "32047-23c.html",
                        "32047-24c.html");
        assertThat(bag.content()).isEmpty();
        assertThat(step()).isEqualTo(16);
    }

    @ParameterizedTest(name = "step {0}")
    @CsvSource({"9", "12", "16"})
    void detector_shouldRespondToTheStones_once(int step) {
        startedAt(step);

        clickTwice(YUMI, "32041-31.html");
        assertThat(bag.content()).isEqualTo(Map.of(DETECTOR, 1L));
        bag.takeAll(player, DETECTOR);
        comeIntoViewOfTheStones();
        assertThat(step()).isEqualTo(17);
        play.talk(player, YUMI);
        play.talk(player, YUMI);
        assertThat(bag.content()).isEqualTo(Map.of(DETECTOR, 1L));
        comeIntoViewOfTheStones();
        comeIntoViewOfTheStones();

        assertThat(bag.content()).isEqualTo(Map.of(DETECTOR_WITH_A_SIGNAL, 1L));
        assertThat(step()).isEqualTo(18);
    }

    @Test
    void letter_shouldBecomeAStarstone_atNewyear() {
        startedAt(19);
        bag.with(DETECTOR_WITH_A_SIGNAL, 1);

        play.click(player, YUMI, "32041-34.html");
        assertThat(bag.content()).isEmpty();
        clickTwice(YUMI, "32041-40.html");
        assertThat(bag.content()).isEqualTo(Map.of(LETTER, 1L));
        bag.takeAll(player, LETTER);
        play.click(player, NEWYEAR, "31961-02.html");
        assertThat(bag.content()).isEmpty();
        play.talk(player, YUMI);
        play.talk(player, YUMI);
        clickTwice(NEWYEAR, "31961-02.html");

        assertThat(bag.content()).isEqualTo(Map.of(STARSTONE, 1L));
        assertThat(step()).isEqualTo(22);
    }

    @Test
    void wendy_shouldGiveAFriendHerStarstone() {
        startedAt(2);
        play.click(player, WENDY, "32047-06.html");
        startedAtTheChoiceOfAStarstone();

        play.talk(player, WENDY);
        play.click(player, WENDY, "32047-23a.html");
        clickTwice(BOX, "32050-05.html");
        play.talk(player, WENDY);

        assertThat(play.pagesOf(player))
                .endsWith("32047-22a.html", "32047-23a.html", "32050-05.html", "32047-24a.html");
        assertThat(bag.content()).isEqualTo(Map.of(STARSTONE, 1L));
        assertThat(step()).isEqualTo(25);
    }

    @Test
    void wendy_shouldSellTheStarstoneToOthers_for3000() {
        startedAt(2);
        play.click(player, WENDY, "32047-09.html");
        startedAtTheChoiceOfAStarstone();
        bag.with(ADENA, 2_999);

        play.talk(player, WENDY);
        play.click(player, WENDY, "32047-29c.html");
        assertThat(bag.content()).isEqualTo(Map.of(ADENA, 2_999L));
        play.click(player, WENDY, "32047-30c.html");
        play.talk(player, WENDY);
        bag.with(ADENA, 3_002);
        clickTwice(WENDY, "32047-29c.html");

        assertThat(play.pagesOf(player))
                .endsWith("32047-26c.html", "32047-29ca.html", "32047-30c.html", "32047-31c.html", "32047-29c.html");
        assertThat(bag.content()).isEqualTo(Map.of(ADENA, 3_001L, STARSTONE, 1L));
        assertThat(step()).isEqualTo(26);
    }

    @Test
    void wendy_shouldSellTheStarstone_toAFriendWhoHasMadeHerAngry() {
        startedAt(2);
        play.click(player, WENDY, "32047-06.html");
        goOnAt(6);
        play.click(player, WENDY, "32047-14ab.html");
        assertThat(step()).isEqualTo(7);
        startedAtTheChoiceOfAStarstone();

        play.talk(player, WENDY);

        assertThat(play.pagesOf(player)).endsWith("32047-26c.html");
    }

    @Test
    void yumi_shouldNotSendASuspectBackToWendy() {
        startedAt(2);
        play.click(player, WENDY, "32047-07.html");
        goOnAt(19);

        play.click(player, YUMI, "32041-38.html");

        assertThat(play.pagesOf(player)).endsWith("32041-37.html");
    }

    @ParameterizedTest(name = "step {0}")
    @CsvSource({"22", "25", "26"})
    void stones_shouldWakeUp_andPayOnce(int step) {
        startedAt(step);

        play.talk(player, YUMI);
        assertThat(step()).isEqualTo(27);
        clickTwice(STONES, "32046-07.html");

        verify(quests).rewardExperience(player, 1_846_611, 144_270);
        assertThat(isCompleted()).isTrue();
        assertThat(play.pagesOf(player)).containsExactly("32041-41.html", "32046-07.html");
    }

    private void startedAtTheChoiceOfAStarstone() {
        goOnAt(19);
        play.click(player, YUMI, "32041-39.html");
        assertThat(step()).isEqualTo(20);
    }

    private void comeIntoViewOfTheStones() {
        final Attackable stones = play.npc(STONES);
        WorldLoopExtension.runInPass(() -> stones.getTemplate()
                .getListeners(EventType.ON_CREATURE_SEE)
                .forEach(listener -> listener.executeEvent(new OnCreatureSee(stones, player), null)));
    }

    private Player player(int handle) {
        final Player made = play.player();
        when(made.getObjectId()).thenReturn(handle);
        when(made.isPlayer()).thenReturn(true);
        when(made.asPlayer()).thenReturn(made);
        WorldLoopExtension.runInPass(() -> Lives.begin(made));
        return made;
    }

    private void clickTwice(int npc, String link) {
        play.click(player, npc, link);
        play.click(player, npc, link);
    }

    private void startedAt(int step) {
        play.startQuest(player, NAME, step);
    }

    /** With all that the quest has noted before. */
    private void goOnAt(int step) {
        WorldLoopExtension.runInPass(() -> player.getQuestState(NAME).setCond(step));
    }

    private int step() {
        return play.stepOf(player, NAME);
    }

    private boolean isCompleted() {
        return WorldLoopExtension.callInPass(() -> player.getQuestState(NAME).isCompleted());
    }
}
