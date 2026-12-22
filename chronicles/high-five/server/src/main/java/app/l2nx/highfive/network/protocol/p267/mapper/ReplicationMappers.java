/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.mapper;

import static app.l2nx.highfive.network.protocol.ViewMapping.shared;

import app.l2nx.highfive.network.protocol.ViewMapping;
import app.l2nx.highfive.network.protocol.p267.serverpackets.DoorStatusUpdate;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExColosseumFenceInfo;
import app.l2nx.highfive.network.protocol.p267.serverpackets.OnEventTrigger;
import app.l2nx.highfive.network.protocol.p267.serverpackets.StaticObjectInfo;
import app.l2nx.highfive.replication.view.Despawned;
import app.l2nx.highfive.replication.view.DoorShown;
import app.l2nx.highfive.replication.view.EmitterSwitched;
import app.l2nx.highfive.replication.view.FenceShown;
import app.l2nx.highfive.replication.view.StaticObjectShown;
import app.l2nx.protocol.game.p267.serverpackets.SDeleteObject;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
final class ReplicationMappers implements P267Table {
    @Override
    public List<ViewMapping<?>> rows() {
        return List.of(
                shared(Despawned.class, event -> new SDeleteObject(event.handle())),
                shared(DoorShown.class, event -> List.of(new StaticObjectInfo(event), new DoorStatusUpdate(event))),
                shared(StaticObjectShown.class, StaticObjectInfo::new),
                shared(
                        FenceShown.class,
                        event -> event.handles().stream()
                                .map(handle -> new ExColosseumFenceInfo(handle, event))
                                .toList()),
                shared(EmitterSwitched.class, event -> new OnEventTrigger(event.emitter(), event.on())));
    }
}
