/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.shortcut.repository;

import java.util.Arrays;
import java.util.UUID;
import lombok.Builder;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Embedded;
import org.springframework.data.relational.core.mapping.Table;

@Table("character_key_mappings")
@Builder(toBuilder = true)
public record CharacterKeyMapping(@Id @Embedded.Nullable Key id, byte[] mapping) {
    @Builder(toBuilder = true)
    public record Key(UUID characterId, String clientFormat) {}

    // A save compares rows by equality, and arrays are equal only by identity: an unchanged row would be written again.
    @Override
    public boolean equals(Object other) {
        return (other instanceof CharacterKeyMapping that)
                && id.equals(that.id)
                && Arrays.equals(mapping, that.mapping);
    }

    @Override
    public int hashCode() {
        return (31 * id.hashCode()) + Arrays.hashCode(mapping);
    }
}
