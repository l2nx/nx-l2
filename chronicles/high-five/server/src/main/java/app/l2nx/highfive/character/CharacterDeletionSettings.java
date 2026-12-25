/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.character;

import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import org.hibernate.validator.constraints.time.DurationMin;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * What becomes of a character its player deletes.
 *
 * @param after it is gone for good, until then the player can take it back; 0 for at once
 */
@Validated
@ConfigurationProperties("l2nx.character.deletion")
public record CharacterDeletionSettings(
        @DefaultValue("7d") @NotNull @DurationMin Duration after) {}
