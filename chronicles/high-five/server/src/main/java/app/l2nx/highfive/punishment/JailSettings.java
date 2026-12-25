/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.punishment;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * The jail.
 *
 * @param pvp whether prisoners can fight each other; holds for who comes in from now on
 * @param closesChat whether a prisoner can only speak to those around, and gets no whispers and no mail
 * @param closesTrade whether a prisoner can drop, exchange, sell or mail no items
 */
@Validated
@ConfigurationProperties("l2nx.jail")
public record JailSettings(
        @DefaultValue("false") boolean pvp,
        @DefaultValue("true") boolean closesChat,
        @DefaultValue("false") boolean closesTrade) {}
