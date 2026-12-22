/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.mapper;

import static app.l2nx.highfive.network.protocol.ViewMapping.shared;

import app.l2nx.highfive.network.protocol.ViewMapping;
import app.l2nx.highfive.replication.view.Despawned;
import app.l2nx.highfive.replication.view.DoorShown;
import app.l2nx.highfive.replication.view.EmitterSwitched;
import app.l2nx.highfive.replication.view.FenceShown;
import app.l2nx.highfive.replication.view.StaticObjectShown;
import app.l2nx.protocol.game.p557.wire.SDeleteObject;
import app.l2nx.protocol.game.p557.wire.SEventTrigger;
import app.l2nx.protocol.game.p557.wire.SExColosseumFenceInfo;
import app.l2nx.protocol.game.p557.wire.SStaticObjectInfo;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
final class ReplicationMappers implements P557Table {
    private static final int SIGN_OR_THRONE = 0;
    private static final int DOOR = 1;

    @Override
    public List<ViewMapping<?>> rows() {
        return List.of(
                shared(Despawned.class, event -> new SDeleteObject(event.handle())),
                shared(DoorShown.class, ReplicationMappers::door),
                shared(
                        StaticObjectShown.class,
                        event -> SStaticObjectInfo.builder()
                                .staticId(event.staticId())
                                .objectId(event.handle())
                                .type(SIGN_OR_THRONE)
                                .targetable(true)
                                .meshIndex(event.meshIndex())
                                .build()),
                shared(FenceShown.class, ReplicationMappers::fence),
                shared(EmitterSwitched.class, event -> new SEventTrigger(event.emitter(), event.on())));
    }

    private static Object door(DoorShown event) {
        return SStaticObjectInfo.builder()
                .staticId(event.doorId())
                .objectId(event.handle())
                .type(DOOR)
                .targetable(event.targetable())
                .meshIndex(event.meshIndex())
                .closed(!event.open())
                .enemy(event.enemy())
                .hp(event.hp())
                .maxHp(event.maxHp())
                .showHp(event.showHp())
                .damage(event.damage())
                .build();
    }

    private static Object fence(FenceShown event) {
        return event.handles().stream()
                .map(handle -> SExColosseumFenceInfo.builder()
                        .objectId(handle)
                        .state(event.state().getClientId())
                        .x(event.x())
                        .y(event.y())
                        .z(event.z())
                        .width(event.width())
                        .length(event.length())
                        .build())
                .toList();
    }
}
