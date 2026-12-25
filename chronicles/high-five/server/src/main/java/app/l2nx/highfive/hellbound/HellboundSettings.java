/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.hellbound;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * The island of Hellbound.
 *
 * @param withoutQuest whether players may go there who have not done the quest for it
 */
@Validated
@ConfigurationProperties("l2nx.hellbound")
public record HellboundSettings(@DefaultValue("false") boolean withoutQuest) {}
