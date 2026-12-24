/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.autoplay.repository;

import java.util.UUID;
import lombok.Builder;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

/** @param active the character was hunting when it was saved */
@Table("character_auto_play_settings")
@Builder(toBuilder = true)
public record CharacterAutoPlaySettings(
        @Id UUID characterId,
        boolean active,
        boolean pickUp,
        int nextTargetMode,
        boolean shortRange,
        boolean respectfulHunting,
        int potionPercent) {}
