/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.vitality.repository;

import java.util.UUID;
import lombok.Builder;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Column;
import org.springframework.data.relational.core.mapping.Table;

@Table("character_nevit_progress")
@Builder(toBuilder = true)
public record CharacterNevitProgress(
        @Id UUID characterId,
        int points,
        @Column("hunting_time_s") int huntingSeconds,
        @Column("blessing_time_left_s") int blessingSeconds) {}
