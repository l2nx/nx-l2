/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.custom.events.Deathmatch;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;

import app.l2nx.highfive.chat.view.ServerLineShown;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.minigame.view.MatchPhase;
import app.l2nx.highfive.minigame.view.MatchScoresShown;
import app.l2nx.highfive.minigame.view.MatchScoresShown.Score;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.scripts.ScriptText;
import app.l2nx.highfive.scripts.custom.events.ArenaEventsTest.Coliseum;
import java.time.Duration;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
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
class DeathmatchTest {
    private static final int MANAGER = 70_011;
    private static final Set<Integer> ZONES = Set.of(200_138, 200_139, 200_140);

    @RegisterExtension
    static final WorldLoopExtension LOOP = WorldLoopExtension.perTest();

    private Coliseum coliseum;
    private List<Player> players;

    @BeforeEach
    void signUp() {
        coliseum = new Coliseum(Deathmatch::new);
        coliseum.play.start();
        coliseum.begin();
        players = coliseum.signUp(4, MANAGER);
    }

    @AfterEach
    void close() {
        coliseum.close();
    }

    private void pass(Duration time) {
        coliseum.play.pass(time);
    }

    /** One after the other, by the numbers of the table. */
    @Test
    void match_shouldBeWonByTheMostKills() {
        verify(coliseum.speech)
                .announce(ServerLineShown.announcing(ScriptText.EVENT_REGISTRATION_OPEN)
                        .text(ScriptText.NAME_OF_DEATHMATCH)
                        .number(1)
                        .build());
        assertThat(coliseum.lowestLevel()).isEqualTo(85);
        pass(Duration.ofMinutes(1));
        assertThat(coliseum.template()).isEqualTo(3_049);
        pass(Duration.ofSeconds(20));
        assertThat(coliseum.told(players.getFirst()))
                .endsWith(Coliseum.onScreen(ScriptText.EVENT_FIGHT_BEGINS, 5).toBuilder()
                        .effect(true)
                        .build());

        coliseum.die(players.get(0), players.get(1));
        coliseum.die(players.get(2), null);
        assertThat(coliseum.told(players.get(3)))
                .endsWith(new MatchScoresShown(
                        MatchPhase.GOES_ON,
                        List.of(new Score("P2", 1), new Score("P1", 0), new Score("P3", 0), new Score("P4", 0))));
        pass(Duration.ofMinutes(3));

        coliseum.assertPaid(players.get(1), 1_000_000);
        pass(Duration.ofSeconds(7));
        assertThat(coliseum.isRunning()).isFalse();
    }

    @Test
    void places_shouldBeInOneOfThreeZones() {
        pass(Duration.ofMinutes(1));
        pass(Duration.ofSeconds(20));
        final Player one = players.getFirst();
        final Set<Integer> drawn = new HashSet<>();

        for (int i = 0; i < 100; i++) {
            coliseum.die(one, null);
            coliseum.clicksAWayBack(one);
            drawn.add(coliseum.placeOf(one).getX());
        }

        assertThat(drawn).isEqualTo(ZONES);
    }
}
