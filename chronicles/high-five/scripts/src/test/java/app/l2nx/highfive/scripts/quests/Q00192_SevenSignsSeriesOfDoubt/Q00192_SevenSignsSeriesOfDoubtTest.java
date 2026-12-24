/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00192_SevenSignsSeriesOfDoubt;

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

import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.message.view.Movie;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Lives;
import app.l2nx.highfive.script.Scene;
import app.l2nx.highfive.script.Scenes;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.world.movement.Movements;
import java.time.Duration;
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
class Q00192_SevenSignsSeriesOfDoubtTest {
    private static final String NAME = "Q00192_SevenSignsSeriesOfDoubt";
    private static final int HOLLINT = 30191;
    private static final int CROOP = 30676;
    private static final int UNIDENTIFIED_BODY = 32568;
    private static final int JACOBS_NECKLACE = 13814;
    private static final int CROOPS_LETTER = 13815;
    private static final int HEAR_THE_STORIES = 1;
    private static final int ASK_CROOP_AGAIN = 2;
    private static final int SEARCH_THE_SCENE = 5;
    private static final int BRING_THE_NECKLACE = 6;
    private static final int ARRANGE_THE_SERVICE = 7;

    private final Bag bag = new Bag();
    private final Quests quests = spy(new Quests());
    private final Scenes scenes = mock(Scenes.class);
    private final Scene scene = mock(Scene.class);
    private final Movements movements = mock(Movements.class);
    private ScriptPlay play;
    private Player player;

    @BeforeEach
    void playTheQuest() {
        doNothing().when(quests).rewardExperience(any(), anyLong(), anyInt());
        play = new ScriptPlay(new Q00192_SevenSignsSeriesOfDoubt(quests, bag, scenes, movements, ScriptPlay.timers()));
        player = play.player();
        when(scenes.forPlayer(player)).thenReturn(scene);
        when(player.getLevel()).thenReturn(79);
        WorldLoopExtension.runInPass(() -> Lives.begin(player));
    }

    @AfterEach
    void close() {
        play.close();
    }

    @Test
    void movie_shouldBringThePlayerBackToCroop_whenItIsOver() {
        play.startQuest(player, NAME, HEAR_THE_STORIES);

        play.click(player, CROOP, "video");
        play.click(player, CROOP, "video");

        verify(scene).movie(Movie.SSQ_SUSPICIOUS_DEATHS);
        assertThat(play.stepOf(player, NAME)).isEqualTo(ASK_CROOP_AGAIN);
        play.pass(Duration.ofSeconds(31));
        verifyNoInteractions(movements);
        play.pass(Duration.ofSeconds(1));
        verify(movements).teleport(player, new Location(81654, 54851, -1513));
    }

    @Test
    void necklace_shouldBeTakenOnce_andBecomeOneLetter() {
        play.startQuest(player, NAME, SEARCH_THE_SCENE);

        play.click(player, UNIDENTIFIED_BODY, "32568-02.html");
        play.click(player, UNIDENTIFIED_BODY, "32568-02.html");
        assertThat(bag.content()).isEqualTo(Map.of(JACOBS_NECKLACE, 1L));
        play.click(player, CROOP, "30676-14.html");
        play.click(player, CROOP, "30676-14.html");

        assertThat(bag.content()).isEqualTo(Map.of(CROOPS_LETTER, 1L));
        assertThat(play.stepOf(player, NAME)).isEqualTo(ARRANGE_THE_SERVICE);
    }

    @Test
    void croop_shouldGiveNoLetter_withoutTheNecklace() {
        play.startQuest(player, NAME, BRING_THE_NECKLACE);

        play.click(player, CROOP, "30676-14.html");

        assertThat(bag.content()).isEmpty();
        assertThat(play.stepOf(player, NAME)).isEqualTo(BRING_THE_NECKLACE);
    }

    @Test
    void hollint_shouldPayOnce_forTheLetter_andOnlyAtTheLevelOfTheQuest() {
        play.startQuest(player, NAME, ARRANGE_THE_SERVICE);

        play.click(player, HOLLINT, "reward");
        bag.with(CROOPS_LETTER, 1);
        when(player.getLevel()).thenReturn(78);
        play.click(player, HOLLINT, "reward");
        verify(quests, never()).rewardExperience(any(), anyLong(), anyInt());
        when(player.getLevel()).thenReturn(79);
        play.click(player, HOLLINT, "reward");
        play.click(player, HOLLINT, "reward");

        verify(quests).rewardExperience(player, 52_518_015, 5_817_677);
        assertThat(play.pagesOf(player)).containsExactly("level_check.html", "30191-03.html");
    }
}
