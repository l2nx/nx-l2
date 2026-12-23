/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.decoder;

import app.l2nx.highfive.movement.MoveInput;
import app.l2nx.highfive.movement.command.CompleteTeleport;
import app.l2nx.highfive.movement.command.EndTurn;
import app.l2nx.highfive.movement.command.MoveBlocked;
import app.l2nx.highfive.movement.command.MoveTo;
import app.l2nx.highfive.movement.command.ReportPosition;
import app.l2nx.highfive.movement.command.StartTurn;
import app.l2nx.highfive.network.GameConnection;
import app.l2nx.protocol.codec.Bodies;
import app.l2nx.protocol.game.p267.clientpackets.CAppearing;
import app.l2nx.protocol.game.p267.clientpackets.CCanNotMoveAnymore;
import app.l2nx.protocol.game.p267.clientpackets.CMoveToLocation;
import app.l2nx.protocol.game.p267.clientpackets.CValidatePosition;
import io.netty.buffer.ByteBuf;

public final class MovementDecoders {
    private MovementDecoders() {}

    public static Object appearing(ByteBuf frame, GameConnection connection) {
        CAppearing.decode(frame);
        return new CompleteTeleport();
    }

    /** The client sends 0 for the cursor keys; any mode but the mouse is read as the keys. */
    public static Object moveToLocation(ByteBuf frame, GameConnection connection) {
        final CMoveToLocation packet = CMoveToLocation.decode(frame);
        return MoveTo.builder()
                .targetX(packet.targetX())
                .targetY(packet.targetY())
                .targetZ(packet.targetZ())
                .originX(packet.originX())
                .originY(packet.originY())
                .originZ(packet.originZ())
                .input((packet.movementMode() == CMoveToLocation.MOUSE) ? MoveInput.MOUSE : MoveInput.KEYBOARD)
                .build();
    }

    /** The vehicle id is dropped: the server knows which vehicle its player is on. */
    public static Object validatePosition(ByteBuf frame, GameConnection connection) {
        final CValidatePosition packet = CValidatePosition.decode(frame);
        return ReportPosition.builder()
                .x(packet.x())
                .y(packet.y())
                .z(packet.z())
                .heading(packet.heading())
                .build();
    }

    public static Object cannotMoveAnymore(ByteBuf frame, GameConnection connection) {
        final CCanNotMoveAnymore packet = CCanNotMoveAnymore.decode(frame);
        return MoveBlocked.builder()
                .x(packet.x())
                .y(packet.y())
                .z(packet.z())
                .heading(packet.heading())
                .build();
    }

    public static Object startTurn(ByteBuf frame, GameConnection connection) {
        return Bodies.parse("StartRotating", frame, in -> new StartTurn(in.readIntLE(), in.readIntLE()));
    }

    /** What stands behind the heading is no part of the turn. */
    public static Object endTurn(ByteBuf frame, GameConnection connection) {
        return Bodies.parse("FinishRotating", frame, in -> new EndTurn(in.readIntLE()));
    }
}
