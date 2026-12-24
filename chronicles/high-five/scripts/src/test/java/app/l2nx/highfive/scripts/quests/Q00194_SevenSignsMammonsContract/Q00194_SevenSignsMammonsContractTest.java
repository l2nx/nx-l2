/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00194_SevenSignsMammonsContract;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.transform.Transform;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.message.view.Movie;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Scene;
import app.l2nx.highfive.script.Scenes;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.shape.Shapes;
import app.l2nx.highfive.world.casting.Casting;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

/** The record of the quests knows no transformed player. */
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00194_SevenSignsMammonsContractTest {
    private static final String NAME = "Q00194_SevenSignsMammonsContract";
    private static final int SIR_GUSTAV_ATHEBALDT = 30760;
    private static final int COLIN = 32571;
    private static final int FROG = 32572;
    private static final int FROG_KINGS_BEAD = 13820;
    private static final int SHAPE_OF_A_FROG = 111;
    private static final int LISTEN_TO_ATHEBALDT = 1;
    private static final int HEAR_THE_REST = 2;
    private static final int BE_A_FROG = 4;
    private static final int BRING_THE_BEAD = 5;
    private static final int PREPARE_TO_BE_A_CHILD = 6;

    private final Bag bag = new Bag();
    private final Casting casting = mock(Casting.class);
    private final Scenes scenes = mock(Scenes.class);
    private ScriptPlay play;
    private Player player;

    @BeforeEach
    void playTheQuest() {
        play = new ScriptPlay(new Q00194_SevenSignsMammonsContract(new Quests(), bag, casting, scenes));
        player = play.player();
    }

    @AfterEach
    void close() {
        play.close();
    }

    @Test
    void athebaldt_shouldShowTheMovie() {
        final Scene scene = mock(Scene.class);
        when(scenes.forPlayer(player)).thenReturn(scene);
        play.startQuest(player, NAME, LISTEN_TO_ATHEBALDT);

        play.click(player, SIR_GUSTAV_ATHEBALDT, "showmovie");

        assertThat(play.stepOf(player, NAME)).isEqualTo(HEAR_THE_REST);
        verify(scene).movie(Movie.SSQ_CONTRACT_OF_MAMMON);
    }

    @Test
    void frogKing_shouldGiveTheBead_toAFrog() {
        play.startQuest(player, NAME, BE_A_FROG);
        turnIntoAFrog();

        play.talk(player, FROG);
        play.click(player, FROG, "32572-05.html");
        play.talk(player, FROG);

        assertThat(play.pagesOf(player)).containsExactly("32572-02.html", "32572-05.html", "32572-07.html");
        assertThat(bag.content()).isEqualTo(Map.of(FROG_KINGS_BEAD, 1L));
        assertThat(play.stepOf(player, NAME)).isEqualTo(BRING_THE_BEAD);
    }

    @Test
    void frogKing_shouldSendAway_whoHasLostTheShape_andColinRenewsIt() {
        play.startQuest(player, NAME, BE_A_FROG);

        play.talk(player, FROG);
        play.click(player, FROG, "32572-05.html");
        play.talk(player, COLIN);
        play.click(player, COLIN, "32571-07.html");

        assertThat(play.pagesOf(player))
                .containsExactly("32572-06.html", "32572-06.html", "32571-06.html", "32571-07.html");
        assertThat(bag.content()).isEmpty();
        assertThat(play.stepOf(player, NAME)).isEqualTo(BE_A_FROG);
        verify(casting).cast(any(), eq(player), any());
    }

    @Test
    void colin_shouldRemoveTheShape_andLeaveTheOtherEffects() {
        play.startQuest(player, NAME, BE_A_FROG);
        turnIntoAFrog();

        play.talk(player, COLIN);
        play.click(player, COLIN, "32571-09.html");

        assertThat(play.pagesOf(player)).containsExactly("32571-08.html", "32571-09.html");
        verify(casting).endTransformation(player);
        verifyNoMoreInteractions(casting);
    }

    @Test
    void colin_shouldTakeTheBead_fromWhoHasLostTheShapeOnTheWay() {
        bag.with(FROG_KINGS_BEAD, 1);
        play.startQuest(player, NAME, BRING_THE_BEAD);

        play.talk(player, COLIN);
        play.click(player, COLIN, "32571-11.html");

        assertThat(play.pagesOf(player)).containsExactly("32571-10.html", "32571-11.html");
        assertThat(bag.content()).isEmpty();
        assertThat(play.stepOf(player, NAME)).isEqualTo(PREPARE_TO_BE_A_CHILD);
    }

    private void turnIntoAFrog() {
        final Transform frog = mock(Transform.class);
        when(frog.getId()).thenReturn(SHAPE_OF_A_FROG);
        WorldLoopExtension.runInPass(() -> Shapes.set(player, frog));
    }
}
