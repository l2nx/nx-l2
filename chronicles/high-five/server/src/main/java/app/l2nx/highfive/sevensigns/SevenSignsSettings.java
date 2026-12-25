/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.sevensigns;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * The contest of the Seven Signs.
 *
 * @param mammonsAnnounced whether everybody is told where the merchant and the blacksmith of Mammon are
 */
@Validated
@ConfigurationProperties("l2nx.seven-signs")
public record SevenSignsSettings(@DefaultValue("false") boolean mammonsAnnounced) {}
