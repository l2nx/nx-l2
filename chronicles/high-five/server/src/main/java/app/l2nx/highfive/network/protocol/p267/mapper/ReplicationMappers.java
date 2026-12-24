/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.mapper;

import static app.l2nx.highfive.network.protocol.ViewMapping.shared;

import app.l2nx.highfive.network.protocol.ViewMapping;
import app.l2nx.highfive.network.protocol.p267.serverpackets.CharInfo;
import app.l2nx.highfive.network.protocol.p267.serverpackets.DoorStatusUpdate;
import app.l2nx.highfive.network.protocol.p267.serverpackets.DropItem;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExBrExtraUserInfo;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExChangeNpcState;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExColosseumFenceInfo;
import app.l2nx.highfive.network.protocol.p267.serverpackets.GetItem;
import app.l2nx.highfive.network.protocol.p267.serverpackets.NpcInfo;
import app.l2nx.highfive.network.protocol.p267.serverpackets.OnEventTrigger;
import app.l2nx.highfive.network.protocol.p267.serverpackets.PetDelete;
import app.l2nx.highfive.network.protocol.p267.serverpackets.PetInfo;
import app.l2nx.highfive.network.protocol.p267.serverpackets.PetStatusUpdate;
import app.l2nx.highfive.network.protocol.p267.serverpackets.RelationChanged;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ServerObjectInfo;
import app.l2nx.highfive.network.protocol.p267.serverpackets.SpawnItem;
import app.l2nx.highfive.network.protocol.p267.serverpackets.StaticObjectInfo;
import app.l2nx.highfive.replication.view.Despawned;
import app.l2nx.highfive.replication.view.DoorShown;
import app.l2nx.highfive.replication.view.EmitterSwitched;
import app.l2nx.highfive.replication.view.FenceShown;
import app.l2nx.highfive.replication.view.GroundItemFell;
import app.l2nx.highfive.replication.view.GroundItemShown;
import app.l2nx.highfive.replication.view.GroundItemTaken;
import app.l2nx.highfive.replication.view.HealthShown;
import app.l2nx.highfive.replication.view.NpcShown;
import app.l2nx.highfive.replication.view.NpcStateChanged;
import app.l2nx.highfive.replication.view.OwnSummonLeft;
import app.l2nx.highfive.replication.view.OwnSummonShown;
import app.l2nx.highfive.replication.view.PlayerShown;
import app.l2nx.highfive.replication.view.RelationShown;
import app.l2nx.highfive.replication.view.RelationsShown;
import app.l2nx.highfive.replication.view.StaticObjectShown;
import app.l2nx.highfive.replication.view.SummonShown;
import app.l2nx.protocol.game.p267.serverpackets.SDeleteObject;
import app.l2nx.protocol.game.p267.serverpackets.SStatusUpdate;
import app.l2nx.protocol.game.p267.serverpackets.SStatusUpdate.Attribute;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
final class ReplicationMappers implements P267Table {
    @Override
    public List<ViewMapping<?>> rows() {
        return List.of(
                shared(NpcStateChanged.class, event -> new ExChangeNpcState(event.handle(), event.state())),
                shared(Despawned.class, event -> new SDeleteObject(event.handle())),
                shared(DoorShown.class, event -> List.of(new StaticObjectInfo(event), new DoorStatusUpdate(event))),
                shared(StaticObjectShown.class, StaticObjectInfo::new),
                shared(GroundItemShown.class, SpawnItem::new),
                shared(GroundItemFell.class, DropItem::new),
                shared(GroundItemTaken.class, GetItem::new),
                shared(
                        NpcShown.class,
                        event -> event.looks().immobile() ? new ServerObjectInfo(event) : new NpcInfo(event)),
                shared(SummonShown.class, NpcInfo::new),
                shared(OwnSummonShown.class, event -> List.of(new PetInfo(event), new PetStatusUpdate(event))),
                shared(OwnSummonLeft.class, PetDelete::new),
                shared(
                        PlayerShown.class,
                        event -> List.of(new CharInfo(event), new ExBrExtraUserInfo(event.handle(), event.looks()))),
                shared(RelationShown.class, event -> new RelationChanged(List.of(event))),
                shared(RelationsShown.class, event -> new RelationChanged(event.relations())),
                shared(
                        HealthShown.class,
                        event -> new SStatusUpdate(
                                event.handle(),
                                List.of(
                                        new Attribute(SStatusUpdate.MAX_HP, event.maxHp()),
                                        new Attribute(SStatusUpdate.CUR_HP, event.hp())))),
                shared(
                        FenceShown.class,
                        event -> event.handles().stream()
                                .map(handle -> new ExColosseumFenceInfo(handle, event))
                                .toList()),
                shared(EmitterSwitched.class, event -> new OnEventTrigger(event.emitter(), event.on())));
    }
}
