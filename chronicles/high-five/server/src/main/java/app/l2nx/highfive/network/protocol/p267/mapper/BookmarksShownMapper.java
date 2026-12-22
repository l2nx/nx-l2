/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.mapper;

import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExGetBookMarkInfoPacket;
import app.l2nx.highfive.teleport.view.BookmarksShown;
import org.springframework.stereotype.Component;

@Component
public final class BookmarksShownMapper implements OutboundMapper<BookmarksShown> {
    @Override
    public Class<BookmarksShown> eventType() {
        return BookmarksShown.class;
    }

    @Override
    public ExGetBookMarkInfoPacket map(BookmarksShown event, GameClient viewer) {
        return new ExGetBookMarkInfoPacket(event.slots(), event.bookmarks());
    }
}
