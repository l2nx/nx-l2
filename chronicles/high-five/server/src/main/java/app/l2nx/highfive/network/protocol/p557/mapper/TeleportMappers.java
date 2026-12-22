/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.mapper;

import static app.l2nx.highfive.network.protocol.ViewMapping.shared;

import app.l2nx.highfive.network.protocol.ViewMapping;
import app.l2nx.highfive.teleport.view.Bookmark;
import app.l2nx.highfive.teleport.view.BookmarksShown;
import app.l2nx.protocol.game.p557.serverpackets.SExUserBookmark;
import app.l2nx.protocol.game.p557.serverpackets.SExUserBookmark.TeleportBookmark;
import java.util.List;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;

@Component
final class TeleportMappers implements P557Table {
    @Override
    public List<ViewMapping<?>> rows() {
        return List.of(shared(
                BookmarksShown.class,
                event -> new SExUserBookmark(
                        event.slots(),
                        event.bookmarks().stream()
                                .map(TeleportMappers::bookmark)
                                .toList())));
    }

    private static TeleportBookmark bookmark(Bookmark bookmark) {
        return TeleportBookmark.builder()
                .id(bookmark.id())
                .x(bookmark.x())
                .y(bookmark.y())
                .z(bookmark.z())
                .name(bookmark.name())
                .icon(bookmark.icon())
                // The player may leave it empty.
                .tag(StringUtils.defaultIfEmpty(bookmark.tag(), null))
                .build();
    }
}
