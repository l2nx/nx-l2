/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.teleport.repository;

import static app.l2nx.highfive.repository.LegacyValues.textOrNull;

import app.l2nx.highfive.entity.PlayerTable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.teleport.model.SavedBookmarks;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class BookmarkTable implements PlayerTable<CharacterTeleportBookmark.Key, CharacterTeleportBookmark> {
    private final CharacterTeleportBookmarkRepository bookmarks;

    @Override
    public String name() {
        return "character_teleport_bookmarks";
    }

    @Override
    public List<CharacterTeleportBookmark> read(Collection<UUID> characterIds) {
        return bookmarks.findAllByCharacterIds(characterIds);
    }

    @Override
    public UUID characterOf(CharacterTeleportBookmark row) {
        return row.id().characterId();
    }

    @Override
    public CharacterTeleportBookmark.Key key(CharacterTeleportBookmark row) {
        return row.id();
    }

    @Override
    public List<CharacterTeleportBookmark> rows(Player player) {
        return SavedBookmarks.KEY.require(player).getById().values().stream()
                .map(bookmark -> CharacterTeleportBookmark.builder()
                        .id(new CharacterTeleportBookmark.Key(player.getCharacterId(), bookmark.id()))
                        .x(bookmark.x())
                        .y(bookmark.y())
                        .z(bookmark.z())
                        .icon(bookmark.icon())
                        .tag(textOrNull(bookmark.tag()))
                        .name(bookmark.name())
                        .build())
                .toList();
    }
}
