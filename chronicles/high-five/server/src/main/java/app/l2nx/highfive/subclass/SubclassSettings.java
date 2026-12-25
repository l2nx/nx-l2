/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.subclass;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * Other classes a character may have beside its first.
 *
 * @param withoutQuests whether one is added without the quests
 * @param atEveryMaster whether every village master changes to every class, not only to those of its race and guild
 */
@Validated
@ConfigurationProperties("l2nx.subclass")
public record SubclassSettings(
        @DefaultValue("false") boolean withoutQuests,
        @DefaultValue("false") boolean atEveryMaster) {}
