/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.residence;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * Clan halls. What their functions cost stands in {@code data/ResidenceFunctions.xml}.
 *
 * @param magicCostsNoMp whether the manager of a hall gives its supplementary magic without spending MP
 */
@Validated
@ConfigurationProperties("l2nx.clan-hall")
public record ClanHallSettings(@DefaultValue("false") boolean magicCostsNoMp) {}
