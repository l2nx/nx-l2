/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.item;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * What a warehouse keeper asks first of who wants something back: which kind of items to show.
 *
 * @param sortsPrivate for the warehouse of a player
 * @param sortsClan for that of a clan
 */
@Validated
@ConfigurationProperties("l2nx.warehouse")
public record WarehouseSettings(
        @DefaultValue("false") boolean sortsPrivate,
        @DefaultValue("false") boolean sortsClan) {}
