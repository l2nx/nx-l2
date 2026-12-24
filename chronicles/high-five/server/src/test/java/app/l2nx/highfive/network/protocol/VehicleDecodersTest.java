/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import app.l2nx.highfive.network.protocol.p267.decoder.ActionDecoders;
import app.l2nx.highfive.vehicle.AirshipAction;
import app.l2nx.highfive.vehicle.Steering;
import app.l2nx.highfive.vehicle.command.BoardBoat;
import app.l2nx.highfive.vehicle.command.LeaveBoat;
import app.l2nx.highfive.vehicle.command.SteerAirship;
import app.l2nx.highfive.vehicle.command.StopOnBoat;
import app.l2nx.highfive.vehicle.command.UseAirshipAction;
import app.l2nx.highfive.vehicle.command.WalkOnAirship;
import app.l2nx.highfive.vehicle.command.WalkOnBoat;
import app.l2nx.protocol.codec.PacketDecodeException;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;

class VehicleDecodersTest {
    private static final int SHIP = 0x10000010;

    @Test
    void board_shouldCarryThePlaceOnDeck() {
        assertThat(VehicleDecoders.board(body(SHIP, 1, -2, 3), null)).isEqualTo(new BoardBoat(SHIP, 1, -2, 3));
    }

    @Test
    void leave_shouldCarryThePlaceAshore() {
        assertThat(VehicleDecoders.leave(body(SHIP, 1, -2, 3), null)).isEqualTo(new LeaveBoat(SHIP, 1, -2, 3));
    }

    @Test
    void walk_shouldNameTheGoalBeforeTheOrigin() {
        assertThat(VehicleDecoders.walkOnBoat(body(SHIP, 1, -2, 3, 4, -5, 6), null))
                .isEqualTo(WalkOnBoat.builder()
                        .boatHandle(SHIP)
                        .x(1)
                        .y(-2)
                        .z(3)
                        .originX(4)
                        .originY(-5)
                        .originZ(6)
                        .build());
        assertThat(VehicleDecoders.walkOnAirship(body(SHIP, 1, -2, 3, 4, -5, 6), null))
                .isEqualTo(WalkOnAirship.builder()
                        .airshipHandle(SHIP)
                        .x(1)
                        .y(-2)
                        .z(3)
                        .originX(4)
                        .originY(-5)
                        .originZ(6)
                        .build());
    }

    @Test
    void stop_shouldCarryThePlaceAndTheHeading() {
        assertThat(VehicleDecoders.stopOnBoat(body(SHIP, 1, -2, 3, 4), null))
                .isEqualTo(StopOnBoat.builder()
                        .boatHandle(SHIP)
                        .x(1)
                        .y(-2)
                        .z(3)
                        .heading(4)
                        .build());
    }

    static Stream<Arguments> orders() {
        return Stream.of(
                Arguments.of(new int[] {0, 7, -8}, new Steering.Course(7, -8)),
                Arguments.of(new int[] {1, 0}, new Steering.Stop()),
                Arguments.of(new int[] {2, 0}, new Steering.Rise()),
                Arguments.of(new int[] {3, 0}, new Steering.Sink()),
                Arguments.of(new int[] {4, -1}, new Steering.Teleport(-1)));
    }

    @ParameterizedTest(name = "{1}")
    @MethodSource("orders")
    void steer_shouldBeTheOrderOfTheCaptain(int[] body, Steering steering) {
        assertThat(VehicleDecoders.steer(body(body), null)).isEqualTo(new SteerAirship(steering));
    }

    @Test
    void steer_shouldFailAsABadPacket_whenTheOrderIsUnknown() {
        final ByteBuf body = body(5, 0);

        assertThatThrownBy(() -> VehicleDecoders.steer(body, null)).isInstanceOf(PacketDecodeException.class);
    }

    @ParameterizedTest
    @CsvSource({"67, TAKE_HELM", "68, LEAVE_HELM", "69, SHOW_DESTINATIONS", "70, GET_OFF"})
    void action_shouldBeAButtonOfTheAirship(int number, AirshipAction action) {
        final ByteBuf body = body(number, 0).writeByte(0);

        assertThat(ActionDecoders.use(body, null)).isEqualTo(new UseAirshipAction(action));
    }

    private static ByteBuf body(int... numbers) {
        final ByteBuf body = Unpooled.buffer();
        for (int number : numbers) {
            body.writeIntLE(number);
        }
        return body;
    }
}
