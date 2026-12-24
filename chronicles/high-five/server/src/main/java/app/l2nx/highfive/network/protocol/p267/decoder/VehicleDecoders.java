/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.decoder;

import app.l2nx.highfive.network.GameConnection;
import app.l2nx.highfive.vehicle.Steering;
import app.l2nx.highfive.vehicle.command.BoardBoat;
import app.l2nx.highfive.vehicle.command.LeaveBoat;
import app.l2nx.highfive.vehicle.command.SteerAirship;
import app.l2nx.highfive.vehicle.command.StopOnBoat;
import app.l2nx.highfive.vehicle.command.WalkOnAirship;
import app.l2nx.highfive.vehicle.command.WalkOnBoat;
import app.l2nx.protocol.codec.Bodies;
import app.l2nx.protocol.codec.PacketDecodeException;
import io.netty.buffer.ByteBuf;

public final class VehicleDecoders {
    private VehicleDecoders() {}

    public static Object board(ByteBuf frame, GameConnection connection) {
        return Bodies.parse(
                "RequestGetOnVehicle",
                frame,
                in -> new BoardBoat(in.readIntLE(), in.readIntLE(), in.readIntLE(), in.readIntLE()));
    }

    public static Object leave(ByteBuf frame, GameConnection connection) {
        return Bodies.parse(
                "RequestGetOffVehicle",
                frame,
                in -> new LeaveBoat(in.readIntLE(), in.readIntLE(), in.readIntLE(), in.readIntLE()));
    }

    public static Object walkOnBoat(ByteBuf frame, GameConnection connection) {
        return Bodies.parse(
                "RequestMoveToLocationInVehicle",
                frame,
                in -> WalkOnBoat.builder()
                        .boatHandle(in.readIntLE())
                        .x(in.readIntLE())
                        .y(in.readIntLE())
                        .z(in.readIntLE())
                        .originX(in.readIntLE())
                        .originY(in.readIntLE())
                        .originZ(in.readIntLE())
                        .build());
    }

    public static Object stopOnBoat(ByteBuf frame, GameConnection connection) {
        return Bodies.parse(
                "CannotMoveAnymoreInVehicle",
                frame,
                in -> StopOnBoat.builder()
                        .boatHandle(in.readIntLE())
                        .x(in.readIntLE())
                        .y(in.readIntLE())
                        .z(in.readIntLE())
                        .heading(in.readIntLE())
                        .build());
    }

    public static Object walkOnAirship(ByteBuf frame, GameConnection connection) {
        return Bodies.parse(
                "MoveToLocationInAirShip",
                frame,
                in -> WalkOnAirship.builder()
                        .airshipHandle(in.readIntLE())
                        .x(in.readIntLE())
                        .y(in.readIntLE())
                        .z(in.readIntLE())
                        .originX(in.readIntLE())
                        .originY(in.readIntLE())
                        .originZ(in.readIntLE())
                        .build());
    }

    /** The second number is there for a course only. */
    public static Object steer(ByteBuf frame, GameConnection connection) {
        return Bodies.parse("MoveToLocationAirShip", frame, in -> {
            final int order = in.readIntLE();
            final int number = in.readIntLE();
            return new SteerAirship(
                    switch (order) {
                        case 0 -> new Steering.Course(number, in.isReadable(Integer.BYTES) ? in.readIntLE() : 0);
                        case 1 -> new Steering.Stop();
                        case 2 -> new Steering.Rise();
                        case 3 -> new Steering.Sink();
                        case 4 -> new Steering.Teleport(number);
                        default -> throw new PacketDecodeException("The order " + order + " to an airship");
                    });
        });
    }
}
