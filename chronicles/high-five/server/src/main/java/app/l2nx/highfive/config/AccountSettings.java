/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.config;

import jakarta.validation.constraints.PositiveOrZero;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/** @param maxCharacters 0 for no limit; High Five shows 7 at most */
@Validated
@ConfigurationProperties("l2nx.game.accounts")
public record AccountSettings(
        @DefaultValue("7") @PositiveOrZero int maxCharacters) {}
