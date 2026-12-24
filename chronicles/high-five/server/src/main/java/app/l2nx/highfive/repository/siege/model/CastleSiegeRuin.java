/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.siege.model;

import lombok.Builder;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Embedded;
import org.springframework.data.relational.core.mapping.Table;

/** What has fallen in a siege under way. */
@Table("castle_siege_ruins")
@Builder(toBuilder = true)
public record CastleSiegeRuin(@Id @Embedded.Nullable Key id) {
    public enum Structure {
        DOOR,
        CONTROL_TOWER,
        FLAME_TOWER
    }

    /** @param structureId the id of a door, the number of a tower in the settings of the sieges */
    @Builder(toBuilder = true)
    public record Key(int castleId, Structure structure, int structureId) {}
}
