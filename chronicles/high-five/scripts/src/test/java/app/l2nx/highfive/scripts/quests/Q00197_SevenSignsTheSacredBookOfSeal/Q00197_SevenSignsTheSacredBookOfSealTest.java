/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00197_SevenSignsTheSacredBookOfSeal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.scripts.quests.evilthoughts.EvilThoughtsFight;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00197_SevenSignsTheSacredBookOfSealTest {
    private static final String NAME = "Q00197_SevenSignsTheSacredBookOfSeal";
    private static final int WOOD = 32593;
    private static final int LAWRENCE = 32595;
    private static final int SOPHIA = 32596;
    private static final int EVIL_THOUGHTS = 27396;
    private static final int MYSTERIOUS_HAND_WRITTEN_TEXT = 13829;
    private static final int SCULPTURE_OF_DOUBT = 14354;
    private static final int ASK_LAWRENCE = 3;
    private static final int HEAR_THE_ANSWER = 4;
    private static final int BRING_THE_TEXT = 6;

    private final Bag bag = new Bag();
    private final Quests quests = spy(new Quests());
    private final Spawns spawns = mock(Spawns.class);
    private final Casting casting = mock(Casting.class);
    private MockedStatic<World> world;
    private ScriptPlay play;
    private Player player;

    @BeforeEach
    void playTheQuest() {
        world = mockStatic(World.class);
        doNothing().when(quests).rewardExperience(any(), anyLong(), anyInt());
        final EvilThoughtsFight fight =
                new EvilThoughtsFight(bag, spawns, mock(NpcAi.class), casting, mock(Speech.class), ScriptPlay.timers());
        play = new ScriptPlay(new Q00197_SevenSignsTheSacredBookOfSeal(quests, bag, fight));
        player = play.player();
        when(player.getObjectId()).thenReturn(11);
        when(player.getLevel()).thenReturn(79);
        world.when(() -> World.getPlayer(11)).thenReturn(player);
    }

    @AfterEach
    void close() {
        play.close();
        world.close();
    }

    @Test
    void monster_shouldComeWithAPage_andLeaveTheSculpture_withoutAnyHelp() {
        final Attackable monster = play.npc(EVIL_THOUGHTS);
        when(spawns.spawn(EVIL_THOUGHTS, new Location(152520, -57502, -3408), 0))
                .thenReturn(monster);
        final Npc lawrence = play.npc(LAWRENCE);
        when(lawrence.isInsideRadius3D(player, 600)).thenReturn(true);
        play.startQuest(player, NAME, ASK_LAWRENCE);

        play.click(player, lawrence, "32595-04.html");
        play.talk(player, lawrence);
        play.pass(Duration.ofSeconds(30));
        play.kill(player, monster);

        assertThat(play.pagesOf(player)).containsExactly("32595-04.html", "32595-05.html");
        verifyNoInteractions(casting);
        assertThat(bag.content()).isEqualTo(Map.of(SCULPTURE_OF_DOUBT, 1L));
        assertThat(play.stepOf(player, NAME)).isEqualTo(HEAR_THE_ANSWER);
    }

    @Test
    void lostSculpture_shouldHoldNobodyUp() {
        play.startQuest(player, NAME, HEAR_THE_ANSWER);

        play.talk(player, LAWRENCE);
        play.click(player, LAWRENCE, "32595-09.html");
        play.talk(player, SOPHIA);
        play.click(player, SOPHIA, "32596-04.html");
        play.click(player, SOPHIA, "32596-04.html");
        assertThat(bag.content()).isEqualTo(Map.of(MYSTERIOUS_HAND_WRITTEN_TEXT, 1L));
        play.talk(player, WOOD);
        play.click(player, WOOD, "32593-09.html");

        assertThat(play.pagesOf(player))
                .containsExactly(
                        "32595-06.html",
                        "32595-09.html",
                        "32596-01.html",
                        "32596-04.html",
                        "32593-07.html",
                        "32593-09.html");
        verify(quests).rewardExperience(player, 52_518_015, 5_817_677);
    }

    @Test
    void wood_shouldPayOnce_andOnlyAtTheLevelOfTheQuest() {
        play.startQuest(player, NAME, BRING_THE_TEXT);
        bag.with(MYSTERIOUS_HAND_WRITTEN_TEXT, 1);

        when(player.getLevel()).thenReturn(78);
        play.click(player, WOOD, "32593-09.html");
        verify(quests, never()).rewardExperience(any(), anyLong(), anyInt());
        assertThat(play.stepOf(player, NAME)).isEqualTo(BRING_THE_TEXT);
        when(player.getLevel()).thenReturn(79);
        play.click(player, WOOD, "32593-09.html");
        play.click(player, WOOD, "32593-09.html");

        verify(quests).rewardExperience(player, 52_518_015, 5_817_677);
        assertThat(play.pagesOf(player)).containsExactly("level_check.html", "32593-09.html");
    }

    @Test
    void wood_shouldPayNothing_withoutTheText() {
        play.startQuest(player, NAME, BRING_THE_TEXT);

        play.click(player, WOOD, "32593-09.html");

        verify(quests, never()).rewardExperience(any(), anyLong(), anyInt());
        assertThat(play.stepOf(player, NAME)).isEqualTo(BRING_THE_TEXT);
    }
}
