/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.mapper;

import app.l2nx.highfive.movement.view.Destination;
import app.l2nx.highfive.movement.view.MovementStarted;
import app.l2nx.highfive.world.view.PlaceView;
import app.l2nx.protocol.game.p267.serverpackets.GameServerPacket;
import app.l2nx.protocol.game.p267.serverpackets.SMoveToLocation;
import app.l2nx.protocol.game.p267.serverpackets.SMoveToPawn;
import org.springframework.stereotype.Component;

@Component
public final class MovementStartedMapper implements SharedMapper<MovementStarted> {
    @Override
    public Class<MovementStarted> eventType() {
        return MovementStarted.class;
    }

    @Override
    public GameServerPacket map(MovementStarted event) {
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

    @Override
    public int sizeHint() {
        return 37;
    }
}
