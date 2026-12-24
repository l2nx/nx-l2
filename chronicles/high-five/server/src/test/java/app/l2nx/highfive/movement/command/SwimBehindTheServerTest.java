/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.movement.command;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doCallRealMethod;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.session.outbound.RecordingPort;
import app.l2nx.engine.geo.GeoEngine;
import app.l2nx.engine.geo.GeoPoint;
import app.l2nx.highfive.ai.PlayerAI;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.WorldRegion;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.stat.PlayerStat;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.entity.zone.ZoneRegion;
import app.l2nx.highfive.entity.zone.ZoneType;
import app.l2nx.highfive.entity.zone.form.ZoneCuboid;
import app.l2nx.highfive.entity.zone.type.WaterZone;
import app.l2nx.highfive.geo.Geo;
import app.l2nx.highfive.interfaces.ILocational;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.movement.Breath;
import app.l2nx.highfive.movement.Falls;
import app.l2nx.highfive.movement.LastPlace;
import app.l2nx.highfive.movement.Movement;
import app.l2nx.highfive.movement.ReportedPlaces;
import app.l2nx.highfive.movement.system.MovementSystems;
import app.l2nx.highfive.movement.view.MovementStopped;
import app.l2nx.highfive.partition.WorldLoopExtension;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;
import org.mockito.invocation.InvocationOnMock;
import org.springframework.test.util.ReflectionTestUtils;

/** The walk of the server and the reports of a client that stays under the surface and is slower, played together. */
@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class SwimBehindTheServerTest {
    private static final int SPEED = 44;
    private static final int TICK_MILLIS = 100;
    private static final int FIRST_REPORT_MILLIS = 1_100;
    private static final int CELL = 16;

    private final Player player = mock(Player.class, CALLS_REAL_METHODS);
    private final RecordingPort port = new RecordingPort();
    private final GeoEngine geo = mock(GeoEngine.class);
    private final ZoneManager zones = mock(ZoneManager.class);
    private final MockedStatic<ZoneManager> zoneManager = mockStatic(ZoneManager.class);
    // Neither has a part in it: nobody falls, and nobody runs out of breath.
    private final MockedStatic<Falls> falls = mockStatic(Falls.class);
    private final MockedStatic<Breath> breath = mockStatic(Breath.class);
    private final ReportPositionHandler handler =
            new ReportPositionHandler(new ReportedPlaces(new SimpleMeterRegistry()));
    private final Client client = new Client();

    /** Reports a second and a bit after a click and then once a second, and ends its swim when it is told to stop. */
    private final class Client {
        double x = -96_331;
        double y = 261_469;
        int z = -3_784;
        int goalX;
        int goalY;
        int sinceClickMillis;
        int stopsHeard;
        boolean swims;

        void clicks(int toX, int toY, int toZ) {
            goalX = toX;
            goalY = toY;
            swims = true;
            sinceClickMillis = 0;
            WorldLoopExtension.runInPass(() -> player.moveToLocation(toX, toY, toZ, 0));
        }

        void lives() {
            final int stops = stops();
            swims &= stops == stopsHeard;
            stopsHeard = stops;
            if (!swims) {
                return;
            }
            final double left = Math.hypot(goalX - x, goalY - y);
            final double step = Math.min(left, (SPEED / 2.0 * TICK_MILLIS) / 1_000);
            x += (goalX - x) / left * step;
            y += (goalY - y) / left * step;
            swims = step < left;
            sinceClickMillis += TICK_MILLIS;
            if ((sinceClickMillis >= FIRST_REPORT_MILLIS)
                    && (((sinceClickMillis - FIRST_REPORT_MILLIS) % 1_000) == 0)) {
                reports((int) x, (int) y, z);
            }
        }
    }

    @BeforeEach
    void swimBesideTheFerry() {
        final PlayerStat stat = mock(PlayerStat.class);
        when(stat.getMoveSpeed()).thenReturn((double) SPEED);
        ReflectionTestUtils.setField(player, "stat", stat);
        ReflectionTestUtils.setField(player, "location", new Location((int) client.x, (int) client.y, client.z));
        doReturn(true).when(player).isSpawned();
        doReturn(mock(WorldRegion.class)).when(player).getWorldRegion();
        doReturn(port).when(player).getPort();
        doReturn(mock(PlayerAI.class)).when(player).getAI();
        doReturn(true).when(player).hasAI();
        doReturn(false).when(player).isInsideZone(any());
        doReturn(true).when(player).isInsideZone(ZoneId.WATER);
        doReturn(false).when(player).isMovementDisabled();
        doReturn(false).when(player).isControlBlocked();
        doReturn(false).when(player).isOutOfControl();
        doReturn(false).when(player).isTeleporting();
        doReturn(false).when(player).inObserverMode();
        doReturn(false).when(player).isCastingNow();
        doReturn(false).when(player).isAttackingNow();
        doReturn(false).when(player).isSitting();
        doReturn(false).when(player).isFlying();
        doReturn(false).when(player).isFlyingMounted();
        doReturn(false).when(player).isBlinkActive();
        WorldLoopExtension.runInPass(() -> LastPlace.keepPresent(player));
        doNothing().when(player).broadcastMoveToLocation(anyBoolean());
        doNothing().when(player).revalidateZone(anyBoolean());
        doAnswer(_ -> {
                    ReflectionTestUtils.setField(player, "move", null);
                    port.emit(MovementStopped.of(player));
                    return null;
                })
                .when(player)
                .stopMove(any());

        final WaterZone sea = mock(WaterZone.class);
        when(sea.getWaterZ()).thenReturn(-3_779);
        final ZoneRegion region = mock(ZoneRegion.class);
        zoneManager.when(ZoneManager::getInstance).thenReturn(zones);
        when(zones.getRegion(anyInt(), anyInt())).thenReturn(region);
        when(zones.getRegion(any(ILocational.class))).thenReturn(region);
        when(zones.getZones(player)).thenReturn(List.of(sea));
        when(geo.swim(anyDouble(), anyDouble(), anyInt(), anyDouble(), anyDouble(), anyInt(), anyInt(), anyInt()))
                .thenAnswer(call -> new GeoPoint(whole(call, 3), whole(call, 4), call.getArgument(5)));
        WorldLoopExtension.runInPass(() -> {
            Movement.bind(mock(MovementSystems.class));
            Geo.bind(geo, null);
        });
    }

    @AfterEach
    void unbind() {
        WorldLoopExtension.runInPass(() -> {
            Movement.bind(null);
            Geo.bind(null, null);
        });
        zoneManager.close();
        falls.close();
        breath.close();
    }

    private void reports(int x, int y, int z) {
        WorldLoopExtension.runInPass(() ->
                handler.handle(player, ReportPosition.builder().x(x).y(y).z(z).build()));
    }

    private int stops() {
        return (int)
                port.events().stream().filter(MovementStopped.class::isInstance).count();
    }

    private GeoPoint server() {
        final Location place = (Location) ReflectionTestUtils.getField(player, "location");
        return new GeoPoint(place.getX(), place.getY(), place.getZ());
    }

    private void pass(int millis) {
        for (int at = 0; at < millis; at += TICK_MILLIS) {
            WorldLoopExtension.passAfter(Duration.ofMillis(TICK_MILLIS));
            if (WorldLoopExtension.callInPass(player::updatePosition)) {
                ReflectionTestUtils.setField(player, "move", null);
            }
            client.lives();
        }
    }

    /**
     * Four clicks beside a ferry on 23 December 2026, with the places and the pauses of the log. The client stayed at the
     * surface, the server dived. A second after each click the client was told to stop, the server swam on alone: 690
     * units in the 16 seconds before the third click.
     */
    @Test
    void handle_shouldKeepClientAndServerTogether_whenTheClientSwimsSlowerAndDoesNotDive() {
        client.clicks(-96_301, 261_468, -3_833);
        pass(2_900);
        client.z = -3_785;
        client.clicks(-95_500, 261_450, -4_140);
        pass(16_600);
        client.z = -3_786;
        client.clicks(-95_200, 261_170, -4_260);
        pass(5_500);
        client.z = -3_787;
        client.clicks(-95_100, 261_100, -4_280);
        // The last report is said in the last pass.
        pass(5_100);

        assertThat(stops()).as("stops the client was told").isZero();
        assertThat(client.swims).isTrue();
        // The server stays on its own line to the goal, which begins a little beside the client's.
        assertThat(Math.hypot(server().x() - client.x, server().y() - client.y)).isLessThan(CELL);
        assertThat(server().z()).isCloseTo(client.z, within(2));
    }

    @Test
    void handle_shouldEndTheSwimOfTheServerToo_whenTheClientIsToldToStop() {
        client.clicks(-95_500, 261_450, -4_140);
        pass(1_000);

        reports((int) client.x, (int) client.y + 2_000, client.z);
        final GeoPoint stopped = server();
        pass(3_000);

        assertThat(stops()).isEqualTo(1);
        assertThat(server()).isEqualTo(stopped);
    }

    /** A zone gives its effects, and a siege its flag, to whoever crosses its border. */
    @Test
    void handle_shouldEnterAndLeaveAZoneOnce_howeverOftenTheClientIsBehindAtItsBorder() {
        final int from = server().x();
        final int border = from + 60;
        final List<String> crossings = new ArrayList<>();
        final ZoneRegion region = WorldLoopExtension.callInPass(() -> {
            final ZoneType zone = new ZoneType(70_101) {
                @Override
                protected void onEnter(Creature creature) {
                    crossings.add("enter");
                }

                @Override
                protected void onExit(Creature creature) {
                    crossings.add("exit");
                }
            };
            zone.setZone(new ZoneCuboid(border, border + 5_000, 260_000, 263_000, -5_000, 0));
            final ZoneRegion holding = new ZoneRegion(3, 4);
            holding.addZone(zone);
            return holding;
        });
        when(zones.getRegion(anyInt(), anyInt())).thenReturn(region);
        when(zones.getRegion(any(ILocational.class))).thenReturn(region);
        ReflectionTestUtils.setField(player, "lastZoneValidateLocation", new Location(from, 261_469, -3_784));
        doCallRealMethod().when(player).revalidateZone(anyBoolean());

        serverSwims(from + 800, 2_600);
        assertThat(crossings).containsExactly("enter");

        final int inside = server().x();
        for (int again = 0; again < 100; again++) {
            serverSwims(from + 800, 500);
            assertThat(server().x()).isGreaterThan(inside + 10);
            reports(inside, 261_469, -3_784);
            assertThat(server().x()).isCloseTo(inside, within(5));
        }
        assertThat(crossings).containsExactly("enter");

        serverSwims(from - 800, 5_000);
        assertThat(crossings).containsExactly("enter", "exit");
    }

    private void serverSwims(int toX, int millis) {
        WorldLoopExtension.runInPass(() -> player.moveToLocation(toX, 261_469, -3_784, 0));
        pass(millis);
    }

    /** Places on a way are exact. */
    private static int whole(InvocationOnMock call, int argument) {
        return (int) Math.floor(call.<Double>getArgument(argument));
    }
}
