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
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.Boat;
import app.l2nx.highfive.entity.actor.stat.PlayerStat;
import app.l2nx.highfive.geo.Geo;
import app.l2nx.highfive.managers.BoatManager;
import app.l2nx.highfive.movement.ReportedPlaces;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.replication.ChangedState;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Duration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;

@ResourceLock(WorldLoopExtension.LOCK)
class MissedBoatTest {
    private static final int SPEED = 200;
    private static final int START = 1_000;

    @RegisterExtension
    static final WorldLoopExtension WORLD = WorldLoopExtension.perTest();

    private final ReportedPlaces places = new ReportedPlaces(new SimpleMeterRegistry());
    private final GeoEngine geo = mock(GeoEngine.class);
    private final Player player = mock(Player.class);
    private int x = START;
    private int y;
    private int z;

    @BeforeEach
    void standOnThePier() {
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

    /** Each time it says that it has not got on board, and names another place by the boat. */
    @ParameterizedTest(name = "walks {0} units meanwhile")
    @ValueSource(ints = {0, 500})
    void handle_shouldGainNobodyMoreThanItsWalk_whenItMissesTheBoatAHundredTimes(int walked) {
        final int deck = 900;
        final Boat boat = mock(Boat.class);
        final BoatManager boats = mock(BoatManager.class);
        when(boats.getBoat(anyInt())).thenReturn(boat);
        when(boat.isNear(anyInt(), anyInt(), anyInt())).thenReturn(true);
        doCallRealMethod().when(boat).expect(any(), anyDouble());
        final ReportPositionHandler handler = new ReportPositionHandler(places);
        final Duration wait = Duration.ofMillis(((deck * 1_000L) / SPEED) + 2_050);

        for (int i = 0; i < 100; i++) {
            WorldLoopExtension.runInPass(() -> boat.expect(player, deck));
            serverMovesTo(x + walked, y, z);
            WorldLoopExtension.passAfter(wait);
            for (int again = 0; again < 3; again++) {
                WorldLoopExtension.runInPass(() -> {
                    try (MockedStatic<BoatManager> manager = mockStatic(BoatManager.class)) {
                        manager.when(BoatManager::getInstance).thenReturn(boats);
                        handler.handle(
                                player,
                                ReportPosition.builder().x(x + deck).y(y).z(z).build());
                    }
                });
            }
        }

        assertThat(x - START).isEqualTo(100 * (walked == 0 ? deck : walked)).isLessThan((int)
                (100 * SPEED * wait.toMillis() / 1_000));
    }
}
