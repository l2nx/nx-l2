/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.mapper;

import static app.l2nx.highfive.network.protocol.ViewMapping.shared;

import app.l2nx.highfive.movement.Destination;
import app.l2nx.highfive.movement.view.Flown;
import app.l2nx.highfive.movement.view.MovementStarted;
import app.l2nx.highfive.movement.view.MovementStopped;
import app.l2nx.highfive.movement.view.PositionCorrected;
import app.l2nx.highfive.movement.view.PostureChanged;
import app.l2nx.highfive.movement.view.RunningChanged;
import app.l2nx.highfive.movement.view.SeatTaken;
import app.l2nx.highfive.movement.view.Teleported;
import app.l2nx.highfive.movement.view.TurnEnded;
import app.l2nx.highfive.movement.view.TurnStarted;
import app.l2nx.highfive.movement.view.Turned;
import app.l2nx.highfive.movement.view.WentAshore;
import app.l2nx.highfive.network.protocol.ViewMapping;
import app.l2nx.highfive.world.view.PlaceView;
import app.l2nx.protocol.game.p557.serverpackets.SMoveToLocation;
import app.l2nx.protocol.game.p557.serverpackets.SStopMove;
import app.l2nx.protocol.game.p557.serverpackets.STeleportToLocation;
import app.l2nx.protocol.game.p557.serverpackets.SValidateLocation;
import app.l2nx.protocol.game.p557.wire.SChairSit;
import app.l2nx.protocol.game.p557.wire.SChangeMoveType;
import app.l2nx.protocol.game.p557.wire.SChangeWaitType;
import app.l2nx.protocol.game.p557.wire.SExRotation;
import app.l2nx.protocol.game.p557.wire.SFlyToLocation;
import app.l2nx.protocol.game.p557.wire.SMoveToPawn;
import app.l2nx.protocol.game.p557.wire.SStartRotation;
import app.l2nx.protocol.game.p557.wire.SStopRotation;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
final class MovementMappers implements P557Table {
    @Override
    public List<ViewMapping<?>> rows() {
        return List.of(
                shared(MovementStarted.class, MovementMappers::started),
                shared(
                        Flown.class,
                        event -> SFlyToLocation.builder()
                                .objectId(event.handle())
                                .x(event.x())
                                .y(event.y())
                                .z(event.z())
                                .fromX(event.fromX())
                                .fromY(event.fromY())
                                .fromZ(event.fromZ())
                                .type(event.way().ordinal())
                                .build()),
                shared(
                        MovementStopped.class,
                        event -> SStopMove.builder()
                                .objectId(event.handle())
                                .x(event.place().x())
                                .y(event.place().y())
                                .z(event.place().z())
                                .heading(event.place().heading())
                                .build()),
                shared(
                        Teleported.class,
                        event -> STeleportToLocation.builder()
                                .objectId(event.handle())
                                .x(event.x())
                                .y(event.y())
                                .z(event.z())
                                .heading(event.heading())
                                .build()),
                shared(
                        PositionCorrected.class,
                        event -> SValidateLocation.builder()
                                .objectId(event.handle())
                                .x(event.x())
                                .y(event.y())
                                .z(event.z())
                                .heading(event.heading())
                                .build()),
                shared(RunningChanged.class, event -> new SChangeMoveType(event.handle(), event.running())),
                shared(
                        PostureChanged.class,
                        event -> SChangeWaitType.builder()
                                .objectId(event.handle())
                                .type(event.posture().ordinal())
                                .x(event.place().x())
                                .y(event.place().y())
                                .z(event.place().z())
                                .build()),
                // Nor is this client shown the boat.
                shared(WentAshore.class, _ -> null),
                shared(SeatTaken.class, event -> new SChairSit(event.handle(), event.seat())),
                shared(
                        TurnStarted.class,
                        event -> SStartRotation.builder()
                                .objectId(event.handle())
                                .heading(event.heading())
                                .side(event.side())
                                .speed(event.speed())
                                .build()),
                shared(TurnEnded.class, event -> new SStopRotation(event.handle(), event.heading(), event.speed())),
                shared(Turned.class, event -> new SExRotation(event.handle(), event.heading())));
    }

    private static Object started(MovementStarted event) {
        final PlaceView place = event.place();
        return switch (event.destination()) {
            case Destination.Point(int x, int y, int z) ->
                SMoveToLocation.builder()
                        .objectId(event.handle())
                        .targetX(x)
                        .targetY(y)
                        .targetZ(z)
                        .x(place.x())
                        .y(place.y())
                        .z(place.z())
                        .build();
            case Destination.Target(int target, int distance, PlaceView targetPlace) ->
                SMoveToPawn.builder()
                        .objectId(event.handle())
                        .targetObjectId(target)
                        .distance(distance)
                        .x(place.x())
                        .y(place.y())
                        .z(place.z())
                        .targetX(targetPlace.x())
                        .targetY(targetPlace.y())
                        .targetZ(targetPlace.z())
                        .build();
        };
    }
}
