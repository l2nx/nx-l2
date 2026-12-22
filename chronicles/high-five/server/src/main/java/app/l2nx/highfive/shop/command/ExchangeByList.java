/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.shop.command;

import app.l2nx.engine.core.session.command.Command;
import lombok.Builder;

/** Takes a line of a multisell, the price and the products times the amount. */
@Builder(toBuilder = true)
public record ExchangeByList(int listId, int entryId, long amount) implements Command {}
