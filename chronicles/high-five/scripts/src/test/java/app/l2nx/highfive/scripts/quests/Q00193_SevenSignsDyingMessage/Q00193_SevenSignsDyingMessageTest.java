/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00193_SevenSignsDyingMessage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.message.view.Movie;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Scene;
import app.l2nx.highfive.script.Scenes;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.scripts.quests.evilthoughts.EvilThoughtsFight;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.spawn.Spawns;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00193_SevenSignsDyingMessageTest {
    private static final String NAME = "Q00193_SevenSignsDyingMessage";
    private static final int SIR_GUSTAV_ATHEBALDT = 30760;
    private static final int CAIN = 32569;
    private static final int ERIC = 32570;
    private static final int JACOBS_NECKLACE = 13814;
    private static final int DEADMANS_HERB = 13816;
    private static final int MEET_CAIN = 1;
    private static final int GET_THE_HERB = 2;
    private static final int BRING_THE_HERB = 3;
    private static final int DEFEND_THE_SERVICE = 4;
    private static final int TALK_ABOUT_THE_ATTACK = 5;
    private static final int MEET_ATHEBALDT = 6;

    private final Bag bag = new Bag();
    private final Quests quests = spy(new Quests());
    private final Scenes scenes = mock(Scenes.class);
    private final Scene scene = mock(Scene.class);
    private ScriptPlay play;
    private Player player;

    @BeforeEach
    void playTheQuest() {
        doNothing().when(quests).rewardExperience(any(), anyLong(), anyInt());
        final EvilThoughtsFight fight = new EvilThoughtsFight(
                bag,
                mock(Spawns.class),
                mock(NpcAi.class),
                mock(Casting.class),
                mock(Speech.class),
                ScriptPlay.timers());
        play = new ScriptPlay(new Q00193_SevenSignsDyingMessage(quests, bag, scenes, fight));
        player = play.player();
        when(scenes.forPlayer(player)).thenReturn(scene);
        when(player.getLevel()).thenReturn(79);
    }

    @AfterEach
    void close() {
        play.close();
    }

    @Test
    void cain_shouldTakeTheNecklace_andOnlyWhenItIsThere() {
        play.startQuest(player, NAME, MEET_CAIN);

        play.click(player, CAIN, "32569-05.html");
        assertThat(play.stepOf(player, NAME)).isEqualTo(MEET_CAIN);
        bag.with(JACOBS_NECKLACE, 1);
        play.click(player, CAIN, "32569-05.html");

        assertThat(bag.content()).isEmpty();
        assertThat(play.stepOf(player, NAME)).isEqualTo(GET_THE_HERB);
    }

    @Test
    void herb_shouldBeGivenOnce_andBeginTheService() {
        play.startQuest(player, NAME, GET_THE_HERB);

        play.click(player, ERIC, "32570-02.html");
        play.click(player, ERIC, "32570-02.html");
        assertThat(bag.content()).isEqualTo(Map.of(DEADMANS_HERB, 1L));
        play.click(player, CAIN, "showmovie");
        play.click(player, CAIN, "showmovie");

        assertThat(bag.content()).isEmpty();
        assertThat(play.stepOf(player, NAME)).isEqualTo(DEFEND_THE_SERVICE);
        verify(scene).movie(Movie.SSQ_DYING_MASSAGE);
    }

    @Test
    void service_shouldNotBegin_withoutTheHerb() {
        play.startQuest(player, NAME, BRING_THE_HERB);

        play.click(player, CAIN, "showmovie");

        assertThat(play.stepOf(player, NAME)).isEqualTo(BRING_THE_HERB);
        verifyNoInteractions(scenes);
    }

    @Test
    void cain_shouldGoOn_withWhoHasLostTheSculpture() {
        play.startQuest(player, NAME, TALK_ABOUT_THE_ATTACK);

        play.talk(player, CAIN);
        play.click(player, CAIN, "32569-12.html");

        assertThat(play.pagesOf(player)).containsExactly("32569-09.html", "32569-12.html");
        assertThat(play.stepOf(player, NAME)).isEqualTo(MEET_ATHEBALDT);
    }

    @Test
    void athebaldt_shouldPayOnce_andOnlyAtTheLevelOfTheQuest() {
        play.startQuest(player, NAME, MEET_ATHEBALDT);

        when(player.getLevel()).thenReturn(78);
        play.click(player, SIR_GUSTAV_ATHEBALDT, "reward");
        verify(quests, never()).rewardExperience(any(), anyLong(), anyInt());
        assertThat(play.stepOf(player, NAME)).isEqualTo(MEET_ATHEBALDT);
        when(player.getLevel()).thenReturn(79);
        play.click(player, SIR_GUSTAV_ATHEBALDT, "reward");
        play.click(player, SIR_GUSTAV_ATHEBALDT, "reward");

        verify(quests).rewardExperience(player, 52_518_015, 5_817_677);
        assertThat(play.pagesOf(player)).containsExactly("level_check.html", "30760-02.html");
    }
}
