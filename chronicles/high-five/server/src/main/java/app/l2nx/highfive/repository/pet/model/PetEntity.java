/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.pet.model;

import java.time.Instant;
import java.util.List;
import lombok.Builder;
import org.springframework.data.relational.core.mapping.Column;
import org.springframework.data.relational.core.mapping.MappedCollection;
import org.springframework.data.relational.core.mapping.Table;

/**
 * @param skillSaves the effects of the pet while it is not summoned, in the order they are applied in
 * @param effectsSavedAtGameMs game time of the save that wrote the skill saves, {@code null} when there are none
 */
@Table("pets")
@Builder(toBuilder = true)
public record PetEntity(
        String name,
        @Column("pet_level") int level,
        int currentHp,
        int currentMp,
        long exp,
        long sp,
        int fed,
        @Column("restore_on_login") boolean restore,
        Long effectsSavedAtGameMs,
        Instant diedAt,

        @MappedCollection(idColumn = "item_id", keyColumn = "buff_index")
        List<PetSkillSave> skillSaves) {
    public PetEntity {
        skillSaves = skillSaves == null ? List.of() : List.copyOf(skillSaves);
    }

    public boolean isDead() {
        return currentHp < 1;
    }
}
