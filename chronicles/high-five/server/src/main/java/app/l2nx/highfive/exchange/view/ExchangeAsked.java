/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.exchange.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import lombok.Builder;

/**
 * @param handle of the character that asks
 * @param level of the same character
 */
@Builder(toBuilder = true)
public record ExchangeAsked(int handle, int level) implements ViewEvent {}
