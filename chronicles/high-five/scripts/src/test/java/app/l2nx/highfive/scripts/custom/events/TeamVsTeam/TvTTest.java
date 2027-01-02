/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.custom.events.TeamVsTeam;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;

import app.l2nx.highfive.chat.view.ScreenLineShown.Position;
import app.l2nx.highfive.chat.view.ScreenTextShown;
import app.l2nx.highfive.chat.view.ServerLineShown;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.creature.Team;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.scripts.ScriptText;
import app.l2nx.highfive.scripts.custom.events.ArenaEventsTest.Coliseum;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("GameSettings.DATAPACK")
@ResourceLock("GameSettings.PLAYERS_PER_ADDRESS")
class TvTTest {
    private static final int MANAGER = 70_010;

    @RegisterExtension
    static final WorldLoopExtension LOOP = WorldLoopExtension.perTest();

    private Coliseum coliseum;
    private List<Player> players;
    private List<Player> blue;
    private List<Player> red;

    @BeforeEach
    void comeIntoTheArena() {
        coliseum = new Coliseum(TvT::new);
        coliseum.play.start();
        coliseum.begin();
        players = coliseum.signUp(4, MANAGER);
        pass(Duration.ofMinutes(10));
        blue = coliseum.playersOf(Team.BLUE, players);
        red = coliseum.playersOf(Team.RED, players);
    }

    @AfterEach
    void close() {
        coliseum.close();
    }

    private void pass(Duration time) {
        coliseum.play.pass(time);
    }

    private static ScreenTextShown points(int ofBlue, int ofRed) {
        return ScreenTextShown.builder(ScriptText.TEAM_SCORE, Duration.ofSeconds(15))
                .number(ofBlue)
                .number(ofRed)
                .position(Position.BOTTOM_RIGHT)
                .fade(true)
                .build();
    }

    @Test
    void sides_shouldComeToTheirBases() {
        verify(coliseum.speech)
                .announce(ServerLineShown.announcing(ScriptText.EVENT_REGISTRATION_OPEN)
                        .text(ScriptText.NAME_OF_TVT)
                        .number(10)
                        .build());
        assertThat(coliseum.lowestLevel()).isEqualTo(76);
        assertThat(coliseum.template()).isEqualTo(3_049);
        assertThat(coliseum.placeOf(blue.getFirst())).isEqualTo(new Location(147_447, 46_722, -3_416));
        assertThat(coliseum.placeOf(red.getFirst())).isEqualTo(new Location(151_536, 46_722, -3_416));

        coliseum.enter(red.getFirst(), Coliseum.BASE_OF_BLUE);
        assertThat(coliseum.told(red.getFirst())).endsWith(Coliseum.onScreen(ScriptText.EVENT_ENEMY_HEADQUARTERS, 10));
    }

    @Test
    void kills_shouldDecide() {
        pass(Duration.ofMinutes(1));
        coliseum.forgetWhatWasTold();
        final Player watches = blue.getLast();

        coliseum.die(blue.getFirst(), red.getFirst());
        assertThat(coliseum.takeTold(watches)).hasSize(2).contains(points(0, 1));
        coliseum.die(red.getFirst(), red.getLast());
        coliseum.die(red.getLast(), null);
        coliseum.die(blue.getFirst(), coliseum.player("Stranger"));
        assertThat(coliseum.takeTold(watches)).isEmpty();
        coliseum.die(blue.getLast(), red.getFirst());
        coliseum.die(red.getFirst(), blue.getFirst());
        assertThat(coliseum.takeTold(watches)).contains(points(0, 2), points(1, 2));
        pass(Duration.ofMinutes(20));

        red.forEach(winner -> coliseum.assertPaid(winner, 100_000));
        blue.forEach(coliseum::assertNotPaid);
    }
}
