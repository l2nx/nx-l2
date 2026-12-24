/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.vehicle.command;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.geo.GeoPoint;
import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.holders.creature.EffectList;
import app.l2nx.highfive.entity.actor.instance.AirShip;
import app.l2nx.highfive.entity.actor.stat.VehicleStat;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.util.FloodProtectors;
import app.l2nx.highfive.util.PacketLimit;
import app.l2nx.highfive.vehicle.AirshipAction;
import app.l2nx.highfive.vehicle.Steering;
import app.l2nx.highfive.vehicle.Voyage;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class AirshipCommandsTest {
    private final Player player = mock(Player.class);
    private final AirShip ship = mock(AirShip.class);
    private final Voyage voyage = new Voyage();
    private final FloodProtectors limits = mock(FloodProtectors.class);

    @BeforeEach
    void theCaptainOfAShipUnderWay() {
        final GameClient client = mock(GameClient.class);
        when(player.getClient()).thenReturn(client);
        when(client.getFloodProtectors()).thenReturn(limits);
        when(limits.admits(PacketLimit.DECK)).thenReturn(true);
        when(player.isInAirShip()).thenReturn(true);
        when(player.getAirShip()).thenReturn(ship);
        when(player.getEffectList()).thenReturn(mock(EffectList.class));
        when(ship.isCaptain(player)).thenReturn(true);
        when(ship.canBeControlled()).thenReturn(true);
        when(ship.getX()).thenReturn(10);
        when(ship.getY()).thenReturn(20);
        when(ship.voyage()).thenReturn(voyage);
        final VehicleStat stat = mock(VehicleStat.class);
        when(stat.getMoveSpeed()).thenReturn(280.0);
        when(ship.getStat()).thenReturn(stat);
    }

    static Stream<Arguments> orders() {
        return Stream.of(
                Arguments.of(new Steering.Course(-170_000, 250_000), 1_000, new GeoPoint(-170_000, 250_000, 1_000)),
                Arguments.of(new Steering.Rise(), 1_000, new GeoPoint(10, 20, 1_300)),
                Arguments.of(new Steering.Rise(), 6_000, new GeoPoint(10, 20, 6_105)),
                Arguments.of(new Steering.Sink(), 1_000, new GeoPoint(10, 20, 700)),
                Arguments.of(new Steering.Sink(), -800, new GeoPoint(10, 20, -895)));
    }

    @ParameterizedTest(name = "{0} at a height of {1}")
    @MethodSource("orders")
    void steer_shouldSendTheShipThere(Steering steering, int height, GeoPoint goal) {
        when(ship.getZ()).thenReturn(height);

        steer(steering);

        assertThat(WorldLoopExtension.callInPass(voyage::destination)).isEqualTo(goal);
    }

    @ParameterizedTest(name = "to {0} {1}")
    @CsvSource({
        "-166168, 250000",
        "-294912, 250000",
        "-200000, 294912",
        "-200000, -262144",
        "-2147483648, 250000",
        "-200000, 2147483647"
    })
    void steer_shouldLeaveTheShipOnItsWay_whenTheCourseLeadsOutOfGracia(int x, int y) {
        steer(new Steering.Course(x, y));

        assertThat(WorldLoopExtension.callInPass(voyage::isUnderWay)).isFalse();
    }

    @Test
    void steer_shouldLeaveTheShipOnItsWay_whenThePlayerIsNotTheCaptain() {
        when(ship.isCaptain(player)).thenReturn(false);

        steer(new Steering.Rise());

        assertThat(WorldLoopExtension.callInPass(voyage::isUnderWay)).isFalse();
    }

    @Test
    void steer_shouldLeaveTheShipOnItsWay_whenItIsNotToBeControlled() {
        when(ship.canBeControlled()).thenReturn(false);

        steer(new Steering.Rise());

        assertThat(WorldLoopExtension.callInPass(voyage::isUnderWay)).isFalse();
    }

    @Test
    void steer_shouldBeRefused_whenTheCaptainSteersTooOften() {
        when(limits.admits(PacketLimit.DECK)).thenReturn(false);

        steer(new Steering.Rise());

        assertThat(WorldLoopExtension.callInPass(voyage::isUnderWay)).isFalse();
        verify(player).tell(ActionCancelled.INSTANCE);
    }

    @Test
    void action_shouldBeRefused_whenThePlayerTakesTheHelmTooOften() {
        when(limits.admits(PacketLimit.DECK)).thenReturn(false);

        use(AirshipAction.TAKE_HELM);

        verify(ship, never()).setCaptain(any());
        verify(player).tell(ActionCancelled.INSTANCE);
    }

    @Test
    void getOff_shouldOnlyLeaveTheHelm_whenThePlayerIsTheCaptain() {
        when(ship.isInDock()).thenReturn(true);
        when(ship.setCaptain(null)).thenReturn(true);

        use(AirshipAction.GET_OFF);

        verify(ship).setCaptain(null);
        verify(player).broadcastUserInfo();
        verify(ship, never()).oustPlayer(any());
    }

    @Test
    void getOff_shouldPutAPassengerAshore_inADockOnly() {
        when(ship.isCaptain(player)).thenReturn(false);

        use(AirshipAction.GET_OFF);
        verify(ship, never()).oustPlayer(any());

        when(ship.isInDock()).thenReturn(true);
        use(AirshipAction.GET_OFF);
        verify(ship).oustPlayer(player);
    }

    @ParameterizedTest
    @EnumSource(AirshipAction.class)
    void action_shouldLeaveATransformedPlayerOnlyTheWayOff(AirshipAction action) {
        when(player.isTransformed()).thenReturn(true);
        when(ship.isInDock()).thenReturn(true);
        when(ship.isCaptain(player)).thenReturn(false);

        use(action);

        verify(player, action == AirshipAction.GET_OFF ? never() : times(1)).tell(ActionCancelled.INSTANCE);
    }

    private void steer(Steering steering) {
        WorldLoopExtension.runInPass(() -> new SteerAirshipHandler().handle(player, new SteerAirship(steering)));
    }

    private void use(AirshipAction action) {
        WorldLoopExtension.runInPass(() -> new UseAirshipActionHandler().handle(player, new UseAirshipAction(action)));
    }
}
