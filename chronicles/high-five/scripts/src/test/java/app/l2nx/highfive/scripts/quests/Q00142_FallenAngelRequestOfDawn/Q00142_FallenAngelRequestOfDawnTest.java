/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package app.l2nx.highfive.scripts.quests.Q00142_FallenAngelRequestOfDawn;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.managers.ScriptManager;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.QuestLog;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00142_FallenAngelRequestOfDawnTest {
    private static final String NAME = "Q00142_FallenAngelRequestOfDawn";
    private static final String SHADOW_FOX = "Q00141_ShadowFoxPart3";
    private static final String OTHER_REQUEST = "Q00143_FallenAngelRequestOfDusk";
    private static final int NATOOLS = 30894;
    private static final int ROCK = 32368;
    private static final int FALLEN_ANGEL = 27338;
    private static final int ANT = 20088;
    private static final int RAYMOND = 30289;
    private static final int FRAGMENT = 10352;
    private static final int BLOOD = 10353;
    private final Spawns spawns = mock(Spawns.class);
    private Player other;
    private Npc rock;
    private Attackable called;

    private final Bag bag = new Bag();
    private final Quests quests = spy(new Quests());
    private ScriptPlay play;
    private Player player;

    @BeforeEach
    void setUp() {
        doNothing().when(quests).rewardExperience(any(), anyLong(), anyInt());
        when(spawns.spawn(eq(FALLEN_ANGEL), any(), anyInt())).thenAnswer(_ -> {
            called = play.npc(FALLEN_ANGEL);
            return called;
        });
        doAnswer(gone -> {
                    when(gone.<Npc>getArgument(0).isDecayed()).thenReturn(true);
                    return null;
                })
                .when(spawns)
                .despawn(any());
        play = new ScriptPlay(new Q00142_FallenAngelRequestOfDawn(quests, bag, spawns, ScriptPlay.timers()));
        player = play.player();
    }

    @AfterEach
    void tearDown() {
        play.close();
    }

    @Test
    void natools_shouldOfferTheChoice_afterThePartsBefore_andOnlyOnce() {
        final String choice = "30894-05.htm";
        final String chosen = "30894-01.html";
        WorldLoopExtension.runInPass(() -> {
            ScriptManager.getInstance().addNewQuest(new Quest(141, SHADOW_FOX));
            ScriptManager.getInstance().addNewQuest(new Quest(143, OTHER_REQUEST));
        });
        when(player.getLevel()).thenReturn(37);

        play.talk(player, NATOOLS);
        play.finishQuest(player, SHADOW_FOX);
        play.talk(player, NATOOLS);
        when(player.getLevel()).thenReturn(38);
        play.talk(player, NATOOLS);
        play.startQuest(player, OTHER_REQUEST, 1);
        play.talk(player, NATOOLS);
        play.click(player, NATOOLS, chosen);
        assertThat(play.pagesOf(player)).containsExactly("noquest.htm", "30894-00.html", choice, "noquest.htm");
        play.finishQuest(player, OTHER_REQUEST);
        play.talk(player, NATOOLS);
        play.click(player, NATOOLS, chosen);
        assertThat(play.pagesOf(player)).hasSize(5).last().isEqualTo("noquest.htm");

        final Player free = play.player();
        when(free.getLevel()).thenReturn(38);
        play.finishQuest(free, SHADOW_FOX);
        play.click(free, NATOOLS, chosen);
        play.click(free, NATOOLS, chosen);
        play.talk(free, NATOOLS);
        assertThat(play.pagesOf(free)).containsExactly(chosen, chosen);
        assertThat(play.stepOf(free, NAME)).isEqualTo(1);
        WorldLoopExtension.runInPass(
                () -> quests.of(free, Q00142_FallenAngelRequestOfDawn.class).drop());
        play.talk(free, NATOOLS);
        assertThat(play.pagesOf(free)).last().isEqualTo(choice);
    }

    @Test
    void angel_shouldBeCalledByTheNext_whenTheFirstLeftAndItsTimeIsOver() {
        theRock();

        play.click(player, rock, "32368-04.html");
        play.click(other, rock, "32368-04.html");
        final Npc first = called;
        play.pass(Duration.ofMinutes(2));
        play.click(other, rock, "32368-04.html");

        assertThat(called).isNotSameAs(first);
        assertThat(play.pagesOf(other)).containsExactly("32368-03.html", "32368-04.html");
    }

    @Test
    void angel_shouldLockNobody_whenAStrangerKillsIt() {
        theRock();
        play.click(player, rock, "32368-04.html");
        final Npc first = called;
        when(called.isDead()).thenReturn(true);

        play.kill(other, called);
        play.click(other, rock, "32368-04.html");

        assertThat(bag.content()).isEmpty();
        assertThat(step()).isEqualTo(5);
        assertThat(called).isNotSameAs(first);
    }

    @Test
    void blood_shouldGoToTheCaller_whoeverOfThePartyKills() {
        theRock();
        final Party party = mock(Party.class);
        doAnswer(call -> call.<List<Player>>getArgument(0).addAll(List.of(other, player)))
                .when(party)
                .collectMembers(any());
        when(other.getParty()).thenReturn(party);
        play.click(player, rock, "32368-04.html");

        play.kill(other, called);

        assertThat(bag.content()).containsEntry(BLOOD, 1L);
        assertThat(step()).isEqualTo(6);
        assertThat(play.stepOf(other, NAME)).isEqualTo(5);
    }

    @ParameterizedTest
    @CsvSource({
        "20079, 0.338",
        "20080, 0.363",
        "20081, 0.611",
        "20082, 0.371",
        "20084, 0.421",
        "20086, 0.371",
        "20087, 0.9",
        "20088, 1.0",
        "20089, 0.431",
        "20090, 0.917"
    })
    void ant_shouldGiveAFragment_withItsChance(int ant, double chance) {
        play.startQuest(player, NAME, 4);

        play.kill(player, ant);

        assertThat(bag.chanceOf(FRAGMENT)).isEqualTo(chance);
        assertThat(bag.count(player, FRAGMENT)).isOne();
    }

    @Test
    void thirtiethFragment_shouldLeadToTheRock_andTakeThemAll() {
        startedAt(4);
        bag.with(FRAGMENT, 28);

        play.kill(player, ANT);
        final int before = step();
        play.kill(player, ANT);

        assertThat(before).isEqualTo(4);
        assertThat(step()).isEqualTo(5);
        assertThat(bag.content()).isEmpty();
    }

    @Test
    void reward_shouldBePaidOnce_withExperienceUpToLevel43() {
        startedAt(6);
        when(player.getLevel()).thenReturn(43);

        play.talk(player, RAYMOND);
        play.talk(player, RAYMOND);

        assertThat(bag.content()).containsEntry(Inventory.ADENA_ID, 92_676L);
        verify(quests).rewardExperience(player, 223_036, 13_091);
    }

    private void theRock() {
        rock = play.npc(ROCK);
        other = play.player();
        when(player.getObjectId()).thenReturn(1);
        when(other.getObjectId()).thenReturn(2);
        startedAt(5);
        play.startQuest(other, NAME, 5);
    }

    private void startedAt(int step) {
        play.startQuest(player, NAME, step);
    }

    private int step() {
        return play.stepOf(player, NAME);
    }

    private boolean isCompleted() {
        return WorldLoopExtension.callInPass(
                () -> QuestLog.stateOf(player, NAME).isCompleted());
    }
}
