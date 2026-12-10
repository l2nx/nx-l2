/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.character.model;

import java.util.UUID;
import lombok.Builder;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Embedded;
import org.springframework.data.relational.core.mapping.Table;

@Table("character_teleport_bookmarks")
@Builder(toBuilder = true)
public record CharacterTeleportBookmark(
        @Id @Embedded.Nullable Key id, int x, int y, int z, int icon, String tag, String name) {
    @Builder(toBuilder = true)
    public record Key(UUID characterId, int bookmarkId) {}
}
