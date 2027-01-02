/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q10292_SevenSignsGirlOfDoubt;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.playerclass.PlayerClasses;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.ScriptPlay;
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
import org.junit.jupiter.params.provider.ValueSource;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class Q10292_SevenSignsGirlOfDoubtTest {
    private static final String NAME = "Q10292_SevenSignsGirlOfDoubt";
    private static final int ELCADIA = 32784;
    private static final int GOLEM = 22801;
    private static final int ELCADIAS_MARK = 17226;
    private static final int TENT = 7;
    private static final String CALL = "SPAWN";
    private static final String STILL_THERE = "32784-07.html";
    private static final int FIRST_TEST = 3;
    private static final int REPORT_THE_FIRST_TEST = 4;
    private static final int SECOND_TEST = 5;
    private static final int REPORT_THE_SECOND_TEST = 6;
    private static final int REPORT_TO_ELCADIA = 8;

    private final Bag bag = new Bag();
    private final Quests quests = spy(new Quests());
    private final Spawns spawns = mock(Spawns.class);
    private final List<Attackable> creatures = new ArrayList<>();
    private ScriptPlay play;
    private Player player;
    private Npc elcadia;

    @BeforeEach
    void setUp() {
        play = new ScriptPlay(new Q10292_SevenSignsGirlOfDoubt(quests, bag, spawns, ScriptPlay.timers()));
        doNothing().when(quests).rewardExperience(any(), anyLong(), anyInt());
        when(spawns.spawn(anyInt(), any(), eq(TENT))).thenAnswer(call -> {
            final Attackable creature = play.npc(call.getArgument(0));
            when(creature.getInstanceId()).thenReturn(TENT);
            creatures.add(creature);
            return creature;
        });
        doAnswer(call -> when(call.<Npc>getArgument(0).isDecayed()).thenReturn(true))
                .when(spawns)
                .despawn(any());
        player = play.player();
        WorldLoopExtension.runInPass(() -> PlayerClasses.setIndex(player, 0));
        elcadia = elcadiaOfATent();
    }

    @AfterEach
    void close() {
        play.close();
    }

    @Test
    void elcadia_shouldTakeTenMarks_once() {
        play.startQuest(player, NAME, FIRST_TEST);

        hunt(9);
        play.talk(player, elcadia);
        assertThat(play.stepOf(player, NAME)).isEqualTo(FIRST_TEST);
        hunt(1);
        assertThat(play.stepOf(player, NAME)).isEqualTo(REPORT_THE_FIRST_TEST);
        play.talk(player, elcadia);
        hunt(1);
        play.talk(player, elcadia);

        assertThat(bag.content()).isEmpty();
        assertThat(play.pagesOf(player)).containsExactly("32784-03.html", "32784-04.html", "32784-08.html");
    }

    @ParameterizedTest
    @ValueSource(ints = {22801, 22802, 22803, 22804, 22805, 22806})
    void golem_shouldGiveAMark_withAChanceOfSeventyPercent(int golem) {
        play.startQuest(player, NAME, FIRST_TEST);

        play.kill(player, golem);

        assertThat(bag.chanceOf(ELCADIAS_MARK)).isEqualTo(0.7);
        assertThat(bag.content()).isEqualTo(Map.of(ELCADIAS_MARK, 1L));
    }

    @Test
    void lostMark_shouldBeFoundAgain() {
        play.startQuest(player, NAME, REPORT_THE_FIRST_TEST);
        bag.with(ELCADIAS_MARK, 9);

        play.talk(player, elcadia);
        play.click(player, elcadia, CALL);
        play.click(player, elcadia, "32784-06.html");
        assertThat(creatures).isEmpty();
        hunt(1);
        play.talk(player, elcadia);
        play.click(player, elcadia, "32784-06.html");

        assertThat(play.pagesOf(player)).containsExactly("32784-03.html", "32784-04.html", "32784-06.html");
        assertThat(play.stepOf(player, NAME)).isEqualTo(SECOND_TEST);
    }

    @Test
    void secondTest_shouldBeginFromThePageOfTheReturnToo() {
        play.startQuest(player, NAME, FIRST_TEST);
        hunt(10);
        play.talk(player, elcadia);

        play.click(player, elcadia, CALL);
        killAllOf(creatures);

        assertThat(play.stepOf(player, NAME)).isEqualTo(REPORT_THE_SECOND_TEST);
    }

    @Test
    void secondTest_shouldWantBothCreatures() {
        play.startQuest(player, NAME, SECOND_TEST);

        play.click(player, elcadia, CALL);
        kill(player, creatures.getFirst());
        play.click(player, elcadia, CALL);
        assertThat(play.stepOf(player, NAME)).isEqualTo(SECOND_TEST);
        kill(player, creatures.getLast());

        assertThat(creatures).extracting(Npc::getId).containsExactly(27422, 27424);
        assertThat(play.pagesOf(player)).containsExactly(STILL_THERE);
        assertThat(play.stepOf(player, NAME)).isEqualTo(REPORT_THE_SECOND_TEST);
    }

    @Test
    void creatures_shouldLeaveAfterTenMinutes_andTheTestBeginsAnew() {
        play.startQuest(player, NAME, SECOND_TEST);
        play.click(player, elcadia, CALL);
        final Attackable survivor = creatures.getLast();
        kill(player, creatures.getFirst());

        play.pass(Duration.ofMinutes(10).minusSeconds(1));
        verify(spawns, never()).despawn(survivor);
        play.pass(Duration.ofSeconds(1));
        verify(spawns).despawn(survivor);

        play.click(player, elcadia, CALL);
        assertThat(creatures).hasSize(4);
        kill(player, creatures.get(2));
        assertThat(play.stepOf(player, NAME)).isEqualTo(SECOND_TEST);
        kill(player, creatures.get(3));
        assertThat(play.stepOf(player, NAME)).isEqualTo(REPORT_THE_SECOND_TEST);
    }

    @Test
    void creaturesKilledByAStranger_shouldNotLockTheTest() {
        play.startQuest(player, NAME, SECOND_TEST);
        play.click(player, elcadia, CALL);
        final Player stranger = play.player();
        when(stranger.getInstanceId()).thenReturn(TENT);

        List.copyOf(creatures).forEach(creature -> kill(stranger, creature));
        assertThat(play.stepOf(player, NAME)).isEqualTo(SECOND_TEST);
        play.click(player, elcadia, CALL);

        assertThat(creatures).hasSize(4);
        killAllOf(creatures.subList(2, 4));
        assertThat(play.stepOf(player, NAME)).isEqualTo(REPORT_THE_SECOND_TEST);
    }

    @Test
    void nextTent_shouldHaveItsOwnCreatures() {
        play.startQuest(player, NAME, SECOND_TEST);

        play.click(player, elcadia, CALL);
        play.click(player, elcadiaOfATent(), CALL);

        assertThat(creatures).hasSize(4);
        assertThat(play.pagesOf(player)).isEmpty();
    }

    @Test
    void elcadia_shouldRewardOnce_andNoSubclass() {
        play.startQuest(player, NAME, REPORT_TO_ELCADIA);

        WorldLoopExtension.runInPass(() -> PlayerClasses.setIndex(player, 1));
        play.talk(player, elcadia);
        verify(quests, never()).rewardExperience(any(), anyLong(), anyInt());
        WorldLoopExtension.runInPass(() -> PlayerClasses.setIndex(player, 0));
        play.talk(player, elcadia);
        play.talk(player, elcadia);

        assertThat(play.pagesOf(player)).startsWith("32784-15.html", "32784-16.html");
        verify(quests).rewardExperience(player, 10_000_000, 1_000_000);
        assertThat(WorldLoopExtension.<Boolean>callInPass(
                        () -> quests.byName(player, NAME).isCompleted()))
                .isTrue();
    }

    private void hunt(int kills) {
        when(player.getInstanceId()).thenReturn(0);
        for (int i = 0; i < kills; i++) {
            play.kill(player, GOLEM);
        }
        when(player.getInstanceId()).thenReturn(TENT);
    }

    private void killAllOf(List<Attackable> dying) {
        List.copyOf(dying).forEach(creature -> kill(player, creature));
    }

    private void kill(Player killer, Attackable creature) {
        when(player.getInstanceId()).thenReturn(TENT);
        when(creature.isDead()).thenReturn(true);
        play.kill(killer, creature);
    }

    private Npc elcadiaOfATent() {
        final Npc npc = play.npc(ELCADIA);
        when(npc.getInstanceId()).thenReturn(TENT);
        return npc;
    }
}
