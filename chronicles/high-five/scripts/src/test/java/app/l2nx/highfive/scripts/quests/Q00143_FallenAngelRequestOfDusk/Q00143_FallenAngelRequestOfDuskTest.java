/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package app.l2nx.highfive.scripts.quests.Q00143_FallenAngelRequestOfDusk;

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
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00143_FallenAngelRequestOfDuskTest {
    private static final String NAME = "Q00143_FallenAngelRequestOfDusk";
    private static final String SHADOW_FOX = "Q00141_ShadowFoxPart3";
    private static final String OTHER_REQUEST = "Q00142_FallenAngelRequestOfDawn";
    private static final int NATOOLS = 30894;
    private static final int ROCK = 32368;
    private static final int ANGEL = 32369;
    private static final int TOBIAS = 30297;
    private static final int CRYSTAL = 10356;
    private static final int MEDICINE = 10357;
    private static final int MESSAGE = 10358;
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
        when(spawns.spawn(eq(ANGEL), any(), anyInt())).thenAnswer(_ -> {
            called = play.npc(ANGEL);
            return called;
        });
        doAnswer(gone -> {
                    when(gone.<Npc>getArgument(0).isDecayed()).thenReturn(true);
                    return null;
                })
                .when(spawns)
                .despawn(any());
        play = new ScriptPlay(new Q00143_FallenAngelRequestOfDusk(quests, bag, spawns, ScriptPlay.timers()));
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
            ScriptManager.getInstance().addNewQuest(new Quest(142, OTHER_REQUEST));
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
                () -> quests.of(free, Q00143_FallenAngelRequestOfDusk.class).drop());
        play.talk(free, NATOOLS);
        assertThat(play.pagesOf(free)).last().isEqualTo(choice);
    }

    @Test
    void angel_shouldBeCalledByTheNext_whenTheFirstLeftAndHerTimeIsOver() {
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
    void angel_shouldAnswerOnlyTheCaller() {
        theRock();
        bag.with(MEDICINE, 1);
        play.click(player, rock, "32368-04.html");

        play.talk(other, called);
        play.click(other, called, "32369-03.html");

        assertThat(bag.content()).containsEntry(MEDICINE, 1L);
        assertThat(play.pagesOf(other)).containsExactly("32369-01.html");
    }

    @Test
    void message_shouldBeGivenOnce_afterTheWholeTale() {
        theRock();
        bag.with(MEDICINE, 1).with(CRYSTAL, 1);
        play.click(player, rock, "32368-04.html");

        play.click(player, called, "32369-06.html");
        play.click(player, called, "32369-11.html");
        final int skipped = step();
        play.click(player, called, "32369-03.html");
        play.click(player, called, "32369-06.html");
        play.click(player, called, "32369-11.html");
        play.click(player, called, "32369-11.html");

        assertThat(skipped).isEqualTo(4);
        assertThat(step()).isEqualTo(5);
        assertThat(bag.content()).containsOnlyKeys(MESSAGE).containsEntry(MESSAGE, 1L);
        verify(spawns).despawn(called);
    }

    @Test
    void reward_shouldBePaidOnce_withExperienceUpToLevel43() {
        startedAt(5);
        when(player.getLevel()).thenReturn(43);

        play.talk(player, TOBIAS);
        play.talk(player, TOBIAS);

        assertThat(bag.content()).containsEntry(Inventory.ADENA_ID, 89_046L);
        verify(quests).rewardExperience(player, 223_036, 13_901);
    }

    private void theRock() {
        rock = play.npc(ROCK);
        other = play.player();
        when(player.getObjectId()).thenReturn(1);
        when(other.getObjectId()).thenReturn(2);
        startedAt(4);
        play.startQuest(other, NAME, 4);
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
