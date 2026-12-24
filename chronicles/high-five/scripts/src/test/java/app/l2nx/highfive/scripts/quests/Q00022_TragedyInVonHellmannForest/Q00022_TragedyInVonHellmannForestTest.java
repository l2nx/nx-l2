/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00022_TragedyInVonHellmannForest;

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
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.Quests;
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
import org.junit.jupiter.params.provider.ValueSource;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00022_TragedyInVonHellmannForestTest {
    private static final String NAME = "Q00022_TragedyInVonHellmannForest";
    private static final int INNOCENTIN = 31328;
    private static final int TIFAREN = 31334;
    private static final int WELL = 31527;
    private static final int ADVENTURER = 31529;
    private static final int TRAMPLED_MAN = 21553;
    private static final int SKULL = 7142;
    private static final int JEWEL = 7144;
    private static final int CHANGED_JEWEL = 7145;
    private static final int LETTER = 7143;
    private static final int SEALED_BOX = 7146;
    private static final int REPORT_BOX = 7147;

    private final Bag bag = new Bag();
    private final Quests quests = spy(new Quests());
    private final Spawns spawns = mock(Spawns.class);
    private final Speech speech = mock(Speech.class);
    private final List<Attackable> spawned = new ArrayList<>();
    private ScriptPlay play;
    private Npc tifaren;
    private Npc well;
    private int nextPlayerId = 268_400_000;

    @BeforeEach
    void setUp() {
        doNothing().when(quests).rewardExperience(any(), anyLong(), anyInt());
        play = new ScriptPlay(new Q00022_TragedyInVonHellmannForest(
                quests, bag, spawns, mock(NpcAi.class), speech, ScriptPlay.timers()));
        tifaren = play.npc(TIFAREN);
        well = play.npc(WELL);
        when(spawns.spawnNear(anyInt(), any())).thenAnswer(call -> {
            spawned.add(play.npc(call.getArgument(0)));
            return spawned.getLast();
        });
        doAnswer(call -> when(call.<Npc>getArgument(0).isDecayed()).thenReturn(true))
                .when(spawns)
                .despawn(any());
    }

    @AfterEach
    void close() {
        play.close();
    }

    @Test
    void tifaren_shouldCallThePriestForTheNextPlayer_whenTheTimeOfTheFirstIsOver() {
        final Player first = player(5);
        final Player second = player(7);
        bag.with(SKULL, 1);

        play.click(first, tifaren, "31334-13.html");
        play.click(second, tifaren, "31334-13.html");
        assertThat(play.stepOf(first, NAME)).isEqualTo(7);
        assertThat(play.stepOf(second, NAME)).isEqualTo(6);
        assertThat(bag.content()).isEmpty();
        play.pass(Duration.ofSeconds(119));
        verify(spawns, never()).despawn(any());
        play.pass(Duration.ofSeconds(1));
        play.click(second, tifaren, "31334-13.html");

        verify(spawns).despawn(spawned.getFirst());
        verify(speech).say(spawned.getFirst(), NpcStringId.I_M_CONFUSED_MAYBE_IT_S_TIME_TO_GO_BACK);
        assertThat(spawned).hasSize(2);
        assertThat(play.pagesOf(second)).containsExactly("31334-14.html", "31334-13.html");
        assertThat(play.stepOf(second, NAME)).isEqualTo(7);
    }

    @Test
    void secondClick_shouldNotDisturbTheSeanceOfThePlayer() {
        final Player player = player(5);
        bag.with(SKULL, 1);

        play.click(player, tifaren, "31334-13.html");
        play.click(player, tifaren, "31334-13.html");

        assertThat(play.pagesOf(player)).containsExactly("31334-13.html", "31334-15.html");
        assertThat(play.stepOf(player, NAME)).isEqualTo(7);
        assertThat(spawned).hasSize(1);
    }

    @Test
    void priest_shouldSpeakOnlyWithWhoCalled_andLeaveSoonAfter() {
        final Player caller = player(7);
        final Player stranger = player(7);
        play.click(caller, tifaren, "31334-13.html");
        final Attackable priest = spawned.getFirst();

        play.talk(stranger, priest);
        play.click(stranger, priest, "31528-08.html");
        play.talk(caller, priest);
        play.click(caller, priest, "31528-08.html");

        assertThat(play.pagesOf(stranger)).containsExactly("31528-03.html");
        assertThat(play.stepOf(stranger, NAME)).isEqualTo(7);
        assertThat(play.pagesOf(caller)).containsExactly("31334-13.html", "31528-01.html", "31528-08.html");
        assertThat(play.stepOf(caller, NAME)).isEqualTo(8);
        play.pass(Duration.ofSeconds(3));
        verify(spawns).despawn(priest);
        play.pass(Duration.ofMinutes(2));
        verify(speech, never()).say(priest, NpcStringId.I_M_CONFUSED_MAYBE_IT_S_TIME_TO_GO_BACK);
    }

    @ParameterizedTest
    @ValueSource(ints = {21553, 21554, 21555, 21556, 21561})
    void monster_shouldHaveASkull_withAChanceOfTenPercent(int monster) {
        final Player player = player(4);

        play.kill(player, monster);

        assertThat(bag.chanceOf(SKULL)).isEqualTo(0.1);
        assertThat(bag.content()).isEqualTo(Map.of(SKULL, 1L));
        assertThat(play.stepOf(player, NAME)).isEqualTo(5);
    }

    @Test
    void lostSkull_shouldSendThePlayerBackToTheHunt() {
        final Player player = player(5);

        play.talk(player, tifaren);
        play.click(player, tifaren, "31334-13.html");
        assertThat(spawned).isEmpty();
        play.kill(player, TRAMPLED_MAN);
        play.talk(player, tifaren);

        assertThat(play.pagesOf(player)).containsExactly("31334-09.html", "31334-10.html");
        assertThat(bag.content()).isEqualTo(Map.of(SKULL, 1L));
        assertThat(play.stepOf(player, NAME)).isEqualTo(5);
    }

    @Test
    void adventurer_shouldGiveOneJewel_afterTheLetterAndThePlan() {
        final Player player = player(9);

        play.talk(player, ADVENTURER);
        play.click(player, ADVENTURER, "31529-03.html");
        bag.with(LETTER, 1);
        play.talk(player, ADVENTURER);
        play.click(player, ADVENTURER, "31529-08.html");
        play.click(player, ADVENTURER, "31529-11.html");
        play.click(player, ADVENTURER, "31529-03.html");
        play.talk(player, ADVENTURER);
        play.click(player, ADVENTURER, "31529-11.html");
        assertThat(bag.content()).isEqualTo(Map.of(LETTER, 1L));
        play.click(player, ADVENTURER, "31529-08.html");
        play.talk(player, ADVENTURER);
        assertThat(play.stepOf(player, NAME)).isEqualTo(9);
        play.click(player, ADVENTURER, "31529-11.html");
        play.click(player, ADVENTURER, "31529-11.html");

        assertThat(play.pagesOf(player))
                .containsExactly(
                        "noquest.htm",
                        "31529-01.html",
                        "31529-03.html",
                        "31529-03a.html",
                        "31529-08.html",
                        "31529-10.html",
                        "31529-11.html");
        assertThat(bag.content()).isEqualTo(Map.of(LETTER, 1L, JEWEL, 1L));
        assertThat(play.stepOf(player, NAME)).isEqualTo(10);
    }

    @Test
    void jewel_shouldChange_onlyAfterNinetySecondsOfFight() {
        final Player player = player(10);
        final Player other = play.player();
        bag.with(JEWEL, 1);
        play.click(player, well, "31527-02.html");
        final Attackable soul = spawned.getFirst();

        play.attack(player, soul, false);
        play.attack(player, soul, false);
        play.pass(Duration.ofSeconds(89));
        play.attack(player, soul, false);
        assertThat(bag.content()).isEqualTo(Map.of(JEWEL, 1L));
        play.pass(Duration.ofSeconds(1));
        play.attack(other, soul, false);
        assertThat(bag.content()).isEqualTo(Map.of(JEWEL, 1L));
        play.attack(player, soul, false);
        play.attack(player, soul, false);

        assertThat(bag.content()).isEqualTo(Map.of(CHANGED_JEWEL, 1L));
        assertThat(play.stepOf(player, NAME)).isEqualTo(11);
    }

    @Test
    void soul_shouldComeAgain_whenAStrangerKilledIt_andTakeItsTimeAgain() {
        final Player player = player(10);
        bag.with(JEWEL, 1);
        play.click(player, well, "31527-02.html");
        play.attack(player, spawned.getFirst(), false);
        play.pass(Duration.ofSeconds(100));

        play.click(player, well, "31527-02.html");
        when(spawned.getFirst().isDead()).thenReturn(true);
        play.click(player, well, "31527-02.html");
        play.attack(player, spawned.getLast(), false);

        assertThat(play.pagesOf(player)).containsExactly("31527-02.html", "31527-03.html", "31527-02.html");
        assertThat(spawned).hasSize(2);
        assertThat(bag.content()).isEqualTo(Map.of(JEWEL, 1L));
        play.pass(Duration.ofSeconds(120));
        verify(spawns).despawn(spawned.getLast());
    }

    @Test
    void report_shouldGoThroughEachHandOnce() {
        final Player player = player(12);

        play.talk(player, WELL);
        play.talk(player, WELL);
        assertThat(bag.content()).isEqualTo(Map.of(SEALED_BOX, 1L));
        bag.with(CHANGED_JEWEL, 1);
        play.talk(player, ADVENTURER);
        play.talk(player, ADVENTURER);
        assertThat(bag.content()).isEqualTo(Map.of(REPORT_BOX, 1L));
        play.click(player, INNOCENTIN, "31328-11.html");
        play.click(player, INNOCENTIN, "31328-11.html");

        assertThat(bag.content()).isEmpty();
        assertThat(play.stepOf(player, NAME)).isEqualTo(15);
        assertThat(play.pagesOf(player))
                .containsExactly("31527-04.html", "31527-05.html", "31529-16.html", "31529-17.html", "31328-11.html");
    }

    @ParameterizedTest
    @CsvSource({"63, 31328-21.html", "64, 31328-20.html"})
    void innocentin_shouldRewardOnce_andNameTheLevelOfTheNextQuest(int level, String page) {
        final Player player = player(16);
        when(player.getLevel()).thenReturn(level);

        play.talk(player, INNOCENTIN);
        play.talk(player, INNOCENTIN);

        verify(quests).rewardExperience(player, 345_966, 31_578);
        assertThat(play.pagesOf(player)).startsWith(page).hasSize(2);
    }

    private Player player(int step) {
        final Player player = play.player();
        when(player.getObjectId()).thenReturn(nextPlayerId++);
        play.startQuest(player, NAME, step);
        return player;
    }
}
