/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.mapper;

import static app.l2nx.highfive.network.protocol.ViewMapping.shared;

import app.l2nx.highfive.block.view.BlockedShown;
import app.l2nx.highfive.network.protocol.ViewMapping;
import app.l2nx.protocol.game.p557.wire.SBlockPacketList;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
final class BlockMappers implements P557Table {
    @Override
    public List<ViewMapping<?>> rows() {
        return List.of(shared(BlockedShown.class, event -> new SBlockPacketList(event.names())));
    }
}
