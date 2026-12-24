/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.autoplay.repository;

import app.l2nx.highfive.autoplay.model.AutoUseKind;
import java.util.UUID;
import lombok.Builder;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Embedded;
import org.springframework.data.relational.core.mapping.Table;

/** @param position among those of its kind: they are used in this order */
@Table("character_auto_uses")
@Builder(toBuilder = true)
public record CharacterAutoUse(@Id @Embedded.Nullable Key id, int position) {
    /** @param targetId an action, a skill or an item template by its kind */
    @Builder(toBuilder = true)
    public record Key(UUID characterId, AutoUseKind kind, int targetId) {}
}
