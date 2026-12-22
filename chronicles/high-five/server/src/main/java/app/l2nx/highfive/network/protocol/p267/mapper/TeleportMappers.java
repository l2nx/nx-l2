/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.mapper;

import static app.l2nx.highfive.network.protocol.ViewMapping.shared;

import app.l2nx.highfive.network.protocol.ViewMapping;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExGetBookMarkInfoPacket;
import app.l2nx.highfive.teleport.view.BookmarksShown;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
final class TeleportMappers implements P267Table {
    @Override
    public List<ViewMapping<?>> rows() {
        return List.of(
                shared(BookmarksShown.class, event -> new ExGetBookMarkInfoPacket(event.slots(), event.bookmarks())));
    }
}
