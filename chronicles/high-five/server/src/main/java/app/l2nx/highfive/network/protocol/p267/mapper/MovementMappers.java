/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.mapper;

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
import app.l2nx.highfive.network.protocol.p267.serverpackets.ChairSit;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ChangeMoveType;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ChangeWaitType;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExRotation;
import app.l2nx.highfive.network.protocol.p267.serverpackets.FlyToLocation;
import app.l2nx.highfive.network.protocol.p267.serverpackets.GetOffVehicle;
import app.l2nx.highfive.network.protocol.p267.serverpackets.StartRotation;
import app.l2nx.highfive.network.protocol.p267.serverpackets.StopRotation;
import app.l2nx.highfive.world.view.PlaceView;
import app.l2nx.protocol.game.p267.serverpackets.SMoveToLocation;
import app.l2nx.protocol.game.p267.serverpackets.SMoveToPawn;
import app.l2nx.protocol.game.p267.serverpackets.SStopMove;
import app.l2nx.protocol.game.p267.serverpackets.STeleportToLocation;
import app.l2nx.protocol.game.p267.serverpackets.SValidateLocation;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
final class MovementMappers implements P267Table {
    @Override
    public List<ViewMapping<?>> rows() {
        return List.of(
                shared(MovementStarted.class, MovementMappers::started),
                shared(Flown.class, FlyToLocation::new),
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
                shared(RunningChanged.class, event -> new ChangeMoveType(event.handle(), event.running())),
                shared(PostureChanged.class, ChangeWaitType::new),
                shared(
                        WentAshore.class,
                        event -> new GetOffVehicle(
                                event.handle(), event.vehicleHandle(), event.x(), event.y(), event.z())),
                shared(SeatTaken.class, event -> new ChairSit(event.handle(), event.seat())),
                shared(
                        TurnStarted.class,
                        event -> new StartRotation(event.handle(), event.heading(), event.side(), event.speed())),
                shared(TurnEnded.class, event -> new StopRotation(event.handle(), event.heading(), event.speed())),
                shared(Turned.class, event -> new ExRotation(event.handle(), event.heading())));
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
                        .originX(place.x())
                        .originY(place.y())
                        .originZ(place.z())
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
