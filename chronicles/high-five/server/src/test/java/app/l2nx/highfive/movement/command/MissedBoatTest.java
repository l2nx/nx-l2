/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.movement.command;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doCallRealMethod;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.session.outbound.RecordingPort;
import app.l2nx.engine.geo.GeoEngine;
import app.l2nx.engine.geo.GeoPoint;
import app.l2nx.highfive.ai.PlayerAI;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.Boat;
import app.l2nx.highfive.entity.actor.stat.PlayerStat;
import app.l2nx.highfive.geo.Geo;
import app.l2nx.highfive.managers.BoatManager;
import app.l2nx.highfive.movement.MoveInput;
import app.l2nx.highfive.movement.ReportedPlaces;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.replication.ChangedState;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Duration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;

@ResourceLock(WorldLoopExtension.LOCK)
class MissedBoatTest {
    private static final int SPEED = 200;
    private static final int START = 1_000;
    private static final int DECK = 900;

    @RegisterExtension
    static final WorldLoopExtension WORLD = WorldLoopExtension.perTest();

    private final ReportedPlaces places = new ReportedPlaces(new SimpleMeterRegistry());
    private final GeoEngine geo = mock(GeoEngine.class);
    private final Player player = mock(Player.class);
    private final Boat boat = mock(Boat.class);
    private final BoatManager boats = mock(BoatManager.class);
    private int x = START;
    private int y;
    private int z;

    @BeforeEach
    void standOnThePier() {
        when(boats.getBoat(anyInt())).thenReturn(boat);
        when(boat.isNear(anyInt(), anyInt(), anyInt())).thenReturn(true);
        doCallRealMethod().when(boat).expect(any(), anyDouble());
        when(geo.standable(anyInt(), anyInt(), anyInt())).thenReturn(true);
        when(player.getAI()).thenReturn(mock(PlayerAI.class));
        when(player.getLastServerPosition()).thenAnswer(_ -> new Location(x, y, z));
        when(geo.covers(anyInt(), anyInt())).thenReturn(true);
        when(geo.reachable(anyInt(), anyInt(), anyInt(), anyInt(), anyInt(), anyInt(), anyInt()))
                .thenAnswer(call -> new GeoPoint(call.getArgument(3), call.getArgument(4), call.getArgument(5)));
        WorldLoopExtension.runInPass(() -> Geo.bind(geo, null));
        final PlayerStat stat = mock(PlayerStat.class);
        when(stat.getMoveSpeed()).thenReturn((double) SPEED);
        when(player.getStat()).thenReturn(stat);
        when(player.isOnline()).thenReturn(true);
        when(player.getPort()).thenReturn(new RecordingPort());
        when(player.changedState(any())).thenReturn(new ChangedState());
        when(player.getX()).thenAnswer(_ -> x);
        when(player.getY()).thenAnswer(_ -> y);
        when(player.getZ()).thenAnswer(_ -> z);
        doAnswer(call -> {
                    serverMovesTo(call.getArgument(0), call.getArgument(1), call.getArgument(2));
                    return null;
                })
                .when(player)
                .setSyncedXYZ(anyInt(), anyInt(), anyInt());
    }

    @AfterEach
    void unbind() {
        WorldLoopExtension.runInPass(() -> Geo.bind(null, null));
    }

    private void serverMovesTo(int toX, int toY, int toZ) {
        x = toX;
        y = toY;
        z = toZ;
    }

    private void setsOutForTheDeck() {
        WorldLoopExtension.runInPass(() -> boat.expect(player, DECK));
    }

    private void withTheBoat(Runnable said) {
        WorldLoopExtension.runInPass(() -> {
            try (MockedStatic<BoatManager> manager = mockStatic(BoatManager.class)) {
                manager.when(BoatManager::getInstance).thenReturn(boats);
                said.run();
            }
        });
    }

    private void clicksFrom(int fromX) {
        withTheBoat(() -> new MoveToHandler(places)
                .handle(
                        player,
                        MoveTo.builder()
                                .originX(fromX)
                                .originY(y)
                                .originZ(z)
                                .targetX(fromX + 50)
                                .targetY(y)
                                .targetZ(z)
                                .input(MoveInput.MOUSE)
                                .build()));
    }

    private void reportsFrom(int fromX) {
        withTheBoat(() -> new ReportPositionHandler(places)
                .handle(player, ReportPosition.builder().x(fromX).y(y).z(z).build()));
    }

    /** Fallen into the water beside the boat it clicked at once, and was pulled back on the pier. */
    @ParameterizedTest(name = "after {0} ms from {1} units away: {2}")
    @CsvSource({
        "0,100,false",
        "300,200,true",
        "1000,220,true",
        "3000,650,true",
        "1000,300,false",
        "3000,800,false",
        "0,900,false"
    })
    void handle_shouldTakeOverWhereAClickComesFrom_asFarAsItCanHaveWalked(int millis, int away, boolean taken) {
        setsOutForTheDeck();
        WorldLoopExtension.passAfter(Duration.ofMillis(millis));

        clicksFrom(START + away);

        assertThat(x).isEqualTo(taken ? START + away : START);
    }

    @Test
    void handle_shouldEndTheBoardingByAClick_soThatNoReportIsTakenOverAfterIt() {
        setsOutForTheDeck();
        WorldLoopExtension.passAfter(Duration.ofSeconds(2));
        clicksFrom(START + 300);

        WorldLoopExtension.passAfter(Duration.ofSeconds(3));
        reportsFrom(START + 900);

        assertThat(x).isEqualTo(START + 300);
    }

    /** It sets out for the deck and clicks at once, again and again, each time from as far away as may pass. */
    @ParameterizedTest(name = "claims {0} units each time")
    @ValueSource(ints = {12, 32, 40, 250, 900})
    void handle_shouldNotMakeItFaster_whenItClicksAHundredTimes(int claimed) {
        for (int i = 0; i < 100; i++) {
            setsOutForTheDeck();
            WorldLoopExtension.passAfter(Duration.ofMillis(50));
            clicksFrom(x + claimed);
        }

        // Five seconds, and what who stands may have saved up.
        assertThat(x - START).isLessThanOrEqualTo((int) (((5 * 1.15) + 1.25) * SPEED));
    }

    /** Each time it says that it has not got on board, and names another place by the boat. */
    @ParameterizedTest(name = "walks {0} units meanwhile")
    @ValueSource(ints = {0, 500})
    void handle_shouldGainNobodyMoreThanItsWalk_whenItMissesTheBoatAHundredTimes(int walked) {
        final Duration wait = Duration.ofMillis(((DECK * 1_000L) / SPEED) + 2_050);

        for (int i = 0; i < 100; i++) {
            setsOutForTheDeck();
            serverMovesTo(x + walked, y, z);
            WorldLoopExtension.passAfter(wait);
            for (int again = 0; again < 3; again++) {
                reportsFrom(x + DECK);
            }
        }

        assertThat(x - START).isEqualTo(100 * (walked == 0 ? DECK : walked)).isLessThan((int)
                (100 * SPEED * wait.toMillis() / 1_000));
    }
}
