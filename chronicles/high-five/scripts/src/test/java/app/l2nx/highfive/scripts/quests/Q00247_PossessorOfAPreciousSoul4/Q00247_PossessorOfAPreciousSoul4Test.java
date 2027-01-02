/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00247_PossessorOfAPreciousSoul4;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import app.l2nx.highfive.character.Nobility;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.playerclass.PlayerClasses;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.movement.Movements;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

/** Only a subclass may do this quest, so the record of the quests never comes as far as its end. */
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00247_PossessorOfAPreciousSoul4Test {
    private static final String NAME = "Q00247_PossessorOfAPreciousSoul4";
    private static final String BLESSING = "31745-5.html";
    private static final String NO_SUBCLASS = "no_sub.html";
    private static final int CARADINE = 31740;
    private static final int LADY_OF_LAKE = 31745;
    private static final int NOBLESS_TIARA = 7694;
    private static final int GO_WITH_CARADINE = 1;
    private static final int MEET_THE_LADY = 2;

    private final Bag bag = new Bag();
    private final Quests quests = new Quests();
    private final Movements movements = mock(Movements.class);
    private final Casting casting = mock(Casting.class);
    private final Nobility nobility = mock(Nobility.class);
    private ScriptPlay play;
    private Player player;

    @BeforeEach
    void playASubclass() {
        play = new ScriptPlay(new Q00247_PossessorOfAPreciousSoul4(quests, bag, movements, casting, nobility));
        player = play.player();
        WorldLoopExtension.runInPass(() -> PlayerClasses.setIndex(player, 1));
    }

    @AfterEach
    void close() {
        play.close();
    }

    @Test
    void ladyOfTheLake_shouldMakeNoble_andGiveOneTiara() {
        play.startQuest(player, NAME, MEET_THE_LADY);

        play.click(player, LADY_OF_LAKE, BLESSING);
        play.click(player, LADY_OF_LAKE, BLESSING);

        assertThat(play.pagesOf(player)).containsExactly(BLESSING);
        assertThat(bag.content()).isEqualTo(Map.of(NOBLESS_TIARA, 1L));
        assertThat(WorldLoopExtension.<Boolean>callInPass(
                        () -> quests.byName(player, NAME).isCompleted()))
                .isTrue();
        verify(nobility).grant(player);
        verify(casting).cast(any(), eq(player), any());
    }

    @Test
    void ladyOfTheLake_shouldGiveNothing_beforeHerTurn() {
        play.startQuest(player, NAME, GO_WITH_CARADINE);

        play.click(player, LADY_OF_LAKE, BLESSING);

        assertThat(play.pagesOf(player)).isEmpty();
        assertThat(bag.content()).isEmpty();
        verifyNoInteractions(nobility);
    }

    @Test
    void ladyOfTheLake_shouldGiveNothing_toABaseClass() {
        play.startQuest(player, NAME, MEET_THE_LADY);
        WorldLoopExtension.runInPass(() -> PlayerClasses.setIndex(player, 0));

        play.talk(player, LADY_OF_LAKE);
        play.click(player, LADY_OF_LAKE, BLESSING);

        assertThat(play.pagesOf(player)).containsExactly(NO_SUBCLASS, NO_SUBCLASS);
        assertThat(bag.content()).isEmpty();
        verifyNoInteractions(nobility);
    }

    @Test
    void caradine_shouldSendToTheLady() {
        play.startQuest(player, NAME, GO_WITH_CARADINE);

        play.click(player, CARADINE, "TELEPORT");

        assertThat(play.stepOf(player, NAME)).isEqualTo(MEET_THE_LADY);
        verify(movements).teleport(eq(player), any(Location.class));
    }

    @Test
    void caradine_shouldNotSendABaseClass() {
        play.startQuest(player, NAME, GO_WITH_CARADINE);
        WorldLoopExtension.runInPass(() -> PlayerClasses.setIndex(player, 0));

        play.click(player, CARADINE, "TELEPORT");

        assertThat(play.stepOf(player, NAME)).isEqualTo(GO_WITH_CARADINE);
        assertThat(play.pagesOf(player)).containsExactly(NO_SUBCLASS);
        verifyNoInteractions(movements);
    }
}
