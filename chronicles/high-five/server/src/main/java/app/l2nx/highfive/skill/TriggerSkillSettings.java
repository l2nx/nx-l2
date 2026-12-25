/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.skill;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * Skills that go off by themselves, as at a hit.
 *
 * @param obeyPvpRules whether such a skill of a player asks, like one that is cast, whom it may land on
 */
@Validated
@ConfigurationProperties("l2nx.skill.trigger")
public record TriggerSkillSettings(@DefaultValue("false") boolean obeyPvpRules) {}
