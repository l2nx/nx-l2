/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package app.l2nx.highfive.scripts.quests.Q00615_MagicalPowerOfFirePart1;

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

/** The rest of the course is tested with {@code Q00609_MagicalPowerOfWaterPart1}. */
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00615_MagicalPowerOfFirePart1Test {
    private static final String NAME = "Q00615_MagicalPowerOfFirePart1";
    private static final int NARAN = 31378;
    private static final int UDAN = 31379;
    private static final int BOX = 31559;
    private static final int ENEMY = 21324;
    private static final int EYE = 31684;
    private static final int THIEF_KEY = 1661;
    private static final int STOLEN_TOTEM = 7242;
    private static final int TOTEM = 7243;
    private static final int STONE_OF_WISDOM = 7081;
    private static final int MARK = 7221;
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
        play = new ScriptPlay(new Q00615_MagicalPowerOfFirePart1(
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
        "73, 7221, 31378-00b.html, 31378-00b.html",
        "74, 7211, 31378-00a.html, 31378-00a.html",
        "74, 7221, 31378-01.htm, 31378-02.html",
        "74, 7222, 31378-01.htm, 31378-02.html",
        "74, 7223, 31378-01.htm, 31378-02.html",
        "74, 7224, 31378-01.htm, 31378-02.html",
        "74, 7225, 31378-01.htm, 31378-02.html"
    })
    void messenger_shouldCallTheFriendsOfTheTribe_fromLevel74(int level, int mark, String offer, String answer) {
        when(player.getLevel()).thenReturn(level);
        bag.with(mark, 1);

        play.talk(player, NARAN);
        play.click(player, NARAN, "31378-02.html");

        assertThat(play.pagesOf(player)).containsExactly(offer, answer);
    }

    @Test
    void theft_shouldLeadFromTheMessengerToTheTotem_andPayOnce() {
        bag.with(MARK, 1).with(THIEF_KEY, 2);

        play.click(player, NARAN, "31378-02.html");
        play.talk(player, NARAN);
        play.talk(player, UDAN);
        assertThat(step()).isEqualTo(2);
        play.talk(player, UDAN);
        play.talk(player, BOX);
        play.click(player, BOX, "open_box");
        play.click(player, BOX, "open_box");
        assertHeldAt(3, Map.of(MARK, 1L, THIEF_KEY, 1L, STOLEN_TOTEM, 1L));
        play.talk(player, UDAN);
        play.talk(player, UDAN);
        play.talk(player, NARAN);

        assertThat(bag.content())
                .containsEntry(TOTEM, 1L)
                .containsEntry(STONE_OF_WISDOM, 1L)
                .containsEntry(THIEF_KEY, 1L);
        assertThat(play.pagesOf(player))
                .containsExactly(
                        "31378-02.html",
                        "31378-03.html",
                        "31379-01.html",
                        "31379-02.html",
                        "31559-01.html",
                        "31559-03.html",
                        "31379-04.html",
                        "noquest.htm",
                        "31378-01.htm");
        verifyNoInteractions(casting, spawns);
    }

    @ParameterizedTest(name = "a blow against {0}")
    @ValueSource(
            ints = {
                21324, 21325, 21327, 21328, 21329, 21331, 21332, 21334, 21335, 21336, 21338, 21339, 21340, 21342, 21343,
                21344, 21345, 21346, 21347, 21348, 21349
            })
    void blow_shouldDrawTheEyeOfTheWatcher(int enemy) {
        play.startQuest(player, NAME, 2);

        final Attackable struck = strike(enemy);

        verify(casting).cast(struck, player, GAZE);
        verify(spawns).spawn(EYE, PLACE_OF_THE_ENEMY);
        verify(speech).say(eyes.getFirst(), NpcStringId.YOU_CAN_T_AVOID_THE_EYES_OF_ASEFA);
    }

    @Test
    void eye_shouldLeaveAfterTenSeconds_evenWhenTheQuestIsGivenUp() {
        play.startQuest(player, NAME, 2);
        strike(ENEMY);
        WorldLoopExtension.runInPass(() -> player.getQuestState(NAME).exitQuest(true));

        play.pass(Duration.ofMillis(9_999));
        verify(spawns, never()).despawn(any());
        play.pass(Duration.ofMillis(1));

        verify(speech).say(eyes.getFirst(), NpcStringId.ASEFA_HAS_ALREADY_SEEN_YOUR_FACE);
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
        final Attackable guide = play.npc(UDAN);
        play.talk(player, guide);
        play.talk(player, guide);
        play.click(player, BOX, "open_box");

        verify(casting).cast(guide, player, DISPEL_GAZE);
        assertHeldAt(3, Map.of(STOLEN_TOTEM, 1L));
        assertThat(play.pagesOf(player))
                .containsExactly("31559-04.html", "31379-03.html", "31379-02.html", "31559-03.html");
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
