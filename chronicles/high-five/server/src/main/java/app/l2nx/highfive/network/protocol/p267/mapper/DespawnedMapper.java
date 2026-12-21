/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.mapper;

import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.replication.view.Despawned;
import app.l2nx.protocol.game.p267.serverpackets.GameServerPacket;
import app.l2nx.protocol.game.p267.serverpackets.SDeleteObject;
import org.springframework.stereotype.Component;

@Component
public final class DespawnedMapper implements OutboundMapper<Despawned> {
    @Override
    public Class<Despawned> eventType() {
        return Despawned.class;
    }

    @Override
    public GameServerPacket map(Despawned event, GameClient viewer) {
        return new SDeleteObject(event.handle());
    }

    @Override
    public int sizeHint() {
        return 9;
    }
}
