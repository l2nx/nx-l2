/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.playerclass;

import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * Other classes a character may have beside its first.
 *
 * @param withoutQuests whether one is added without the quests
 * @param atEveryMaster whether every village master changes to every class, not only to those of its race and guild
 * @param most of them for one character
 * @param firstLevel a new one begins at
 * @param lastLevel one can reach
 */
@Validated
@ConfigurationProperties("l2nx.subclass")
public record SubclassSettings(
        @DefaultValue("false") boolean withoutQuests,
        @DefaultValue("false") boolean atEveryMaster,
        @DefaultValue("3") @PositiveOrZero int most,
        @DefaultValue("40") @Positive byte firstLevel,
        @DefaultValue("80") @Positive byte lastLevel) {}
