/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package app.l2nx.highfive.scripts.quests.Q00609_MagicalPowerOfWaterPart1;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.managers.ScriptManager;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Lives;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.scripts.quests.stolentotem.StolenTotemCourse;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/** What the course does beyond the numbers of a quest is tested here for 615 as well. */
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00609_MagicalPowerOfWaterPart1Test {
    private static final String NAME = "Q00609_MagicalPowerOfWaterPart1";
    private static final int WAHKAN = 31371;
    private static final int ASEFA = 31372;
    private static final int BOX = 31561;
    private static final int ENEMY = 21350;
    private static final int EYE = 31684;
    private static final int THIEF_KEY = 1661;
    private static final int STOLEN_TOTEM = 7237;
    private static final int TOTEM = 7238;
    private static final int STONE_OF_WISDOM = 7081;
    private static final int MARK = 7211;
    private static final SkillHolder GAZE = new SkillHolder(4547, 1);
    private static final SkillHolder DISPEL_GAZE = new SkillHolder(4548, 1);
    private static final Location PLACE_OF_THE_ENEMY = new Location(1_000, 2_000, -300, 4_000);

    @RegisterExtension
    static final WorldLoopExtension LOOP = WorldLoopExtension.perTest();

    private final Bag bag = new Bag();
    private final Spawns spawns = mock(Spawns.class);
    private final Speech speech = mock(Speech.class);
    private final Casting casting = mock(Casting.class);
    private final List<Npc> eyes = new ArrayList<>();
    private ScriptPlay play;
    private Player player;

    @BeforeEach
    void setUp() {
        when(spawns.spawn(anyInt(), any())).thenAnswer(call -> {
            final Npc eye = play.npc(call.getArgument(0));
            Lives.begin(eye);
            eyes.add(eye);
            return eye;
        });
        play = new ScriptPlay(new Q00609_MagicalPowerOfWaterPart1(
                new StolenTotemCourse(new Quests(), bag, spawns, speech, casting, ScriptPlay.timers())));
        player = play.player();
        when(player.getLevel()).thenReturn(74);
    }

    @AfterEach
    void tearDown() {
        play.close();
    }

    @ParameterizedTest(name = "level {0} with the mark {1}")
    @CsvSource({
        "73, 7211, 31371-00b.html, 31371-00b.html",
        "74, 7221, 31371-00a.html, 31371-00a.html",
        "74, 7211, 31371-01.htm, 31371-02.html",
        "74, 7212, 31371-01.htm, 31371-02.html",
        "74, 7213, 31371-01.htm, 31371-02.html",
        "74, 7214, 31371-01.htm, 31371-02.html",
        "74, 7215, 31371-01.htm, 31371-02.html"
    })
    void messenger_shouldCallTheFriendsOfTheTribe_fromLevel74(int level, int mark, String offer, String answer) {
        when(player.getLevel()).thenReturn(level);
        bag.with(mark, 1);

        play.talk(player, WAHKAN);
        play.click(player, WAHKAN, "31371-02.html");

        assertThat(play.pagesOf(player)).containsExactly(offer, answer);
    }

    @Test
    void theft_shouldLeadFromTheMessengerToTheTotem_andPayOnce() {
        bag.with(MARK, 1).with(THIEF_KEY, 2);

        play.click(player, WAHKAN, "31371-02.html");
        play.talk(player, WAHKAN);
        play.talk(player, ASEFA);
        assertThat(step()).isEqualTo(2);
        play.talk(player, ASEFA);
        play.talk(player, BOX);
        play.click(player, BOX, "open_box");
        play.click(player, BOX, "open_box");
        assertHeldAt(3, Map.of(MARK, 1L, THIEF_KEY, 1L, STOLEN_TOTEM, 1L));
        play.talk(player, ASEFA);
        play.talk(player, ASEFA);
        play.talk(player, WAHKAN);

        assertThat(bag.content())
                .containsEntry(TOTEM, 1L)
                .containsEntry(STONE_OF_WISDOM, 1L)
                .containsEntry(THIEF_KEY, 1L);
        assertThat(play.pagesOf(player))
                .containsExactly(
                        "31371-02.html",
                        "31371-03.html",
                        "31372-01.html",
                        "31372-02.html",
                        "31561-01.html",
                        "31561-03.html",
                        "31372-04.html",
                        "noquest.htm",
                        "31371-01.htm");
        verifyNoInteractions(casting, spawns);
    }

    @ParameterizedTest(name = "a blow against {0}")
    @ValueSource(
            ints = {
                21350, 21351, 21353, 21354, 21355, 21357, 21358, 21360, 21361, 21362, 21364, 21365, 21366, 21368, 21369,
                21370, 21371, 21372, 21373, 21374, 21375
            })
    void blow_shouldDrawTheEyeOfTheWatcher(int enemy) {
        play.startQuest(player, NAME, 2);

        final Attackable struck = strike(enemy);

        verify(casting).cast(struck, player, GAZE);
        verify(spawns).spawn(EYE, PLACE_OF_THE_ENEMY);
        verify(speech).say(eyes.getFirst(), NpcStringId.YOU_CAN_T_AVOID_THE_EYES_OF_UDAN);
    }

    @Test
    void eye_shouldLeaveAfterTenSeconds_evenWhenTheQuestIsGivenUp() {
        play.startQuest(player, NAME, 2);
        strike(ENEMY);
        WorldLoopExtension.runInPass(() -> player.getQuestState(NAME).exitQuest(true));

        play.pass(Duration.ofMillis(9_999));
        verify(spawns, never()).despawn(any());
        play.pass(Duration.ofMillis(1));

        verify(speech).say(eyes.getFirst(), NpcStringId.UDAN_HAS_ALREADY_SEEN_YOUR_FACE);
        verify(spawns).despawn(eyes.getFirst());
    }

    @Test
    void box_shouldBeEmpty_untilTheGuideHasLiftedTheCurse() {
        play.startQuest(player, NAME, 2);
        bag.with(THIEF_KEY, 2);
        strike(ENEMY);
        strike(ENEMY);
        assertThat(eyes).hasSize(1);

        play.click(player, BOX, "open_box");
        assertHeldAt(2, Map.of(THIEF_KEY, 1L));
        final Attackable guide = play.npc(ASEFA);
        play.talk(player, guide);
        play.talk(player, guide);
        play.click(player, BOX, "open_box");

        verify(casting).cast(guide, player, DISPEL_GAZE);
        assertHeldAt(3, Map.of(STOLEN_TOTEM, 1L));
        assertThat(play.pagesOf(player))
                .containsExactly("31561-04.html", "31372-03.html", "31372-02.html", "31561-03.html");
    }

    @Test
    void thief_shouldBeNoticedAgain_afterTheCurseWasLifted() {
        play.startQuest(player, NAME, 2);
        strike(ENEMY);
        play.talk(player, ASEFA);

        strike(ENEMY);

        assertThat(eyes).hasSize(2);
    }

    @Test
    void box_shouldNotOpen_withoutAKey() {
        play.startQuest(player, NAME, 2);

        play.click(player, BOX, "open_box");

        assertHeldAt(2, Map.of());
        assertThat(play.pagesOf(player)).containsExactly("31561-02.html");
    }

    @ParameterizedTest(name = "at the step {0}")
    @ValueSource(ints = {1, 3})
    void blow_shouldDrawNobody_whileThereIsNothingToSteal(int step) {
        play.startQuest(player, NAME, step);

        strike(ENEMY);

        verifyNoInteractions(casting, spawns);
    }

    @Test
    void blowOfAStranger_shouldDrawNobody() {
        strike(ENEMY);

        verifyNoInteractions(casting, spawns);
    }

    /** The step tells that the box was opened. */
    @Test
    void lostTotem_shouldNotLockTheQuest() {
        play.startQuest(player, NAME, 3);

        play.talk(player, ASEFA);

        assertThat(bag.content()).isEqualTo(Map.of(TOTEM, 1L, STONE_OF_WISDOM, 1L));
    }

    @Test
    void end_shouldTakeTheStolenTotem() {
        final int[] taken = WorldLoopExtension.callInPass(
                () -> ScriptManager.getInstance().getScript(NAME).getRegisteredItemIds());

        assertThat(taken).containsExactly(STOLEN_TOTEM);
    }

    private Attackable strike(int enemyId) {
        final Attackable enemy = play.npc(enemyId);
        when(enemy.getLocation()).thenReturn(PLACE_OF_THE_ENEMY);
        play.attack(player, enemy, false);
        return enemy;
    }

    private int step() {
        return play.stepOf(player, NAME);
    }

    private void assertHeldAt(int step, Map<Integer, Long> items) {
        assertThat(step()).isEqualTo(step);
        assertThat(bag.content()).isEqualTo(items);
    }
}
