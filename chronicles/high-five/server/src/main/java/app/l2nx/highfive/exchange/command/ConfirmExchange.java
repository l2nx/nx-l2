/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.exchange.command;

import app.l2nx.engine.core.session.command.Command;

/** @param confirmed {@code false}: the player cancels the exchange */
public record ConfirmExchange(boolean confirmed) implements Command {}
