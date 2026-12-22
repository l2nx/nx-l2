/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.trade.command;

import app.l2nx.engine.core.session.command.Command;
import app.l2nx.highfive.entity.actor.enums.player.PrivateStoreType;

/**
 * @param kind {@code SELL}, {@code PACKAGE_SELL} or {@code BUY}
 * @param title {@code null} for none
 */
public record WriteSign(PrivateStoreType kind, String title) implements Command {}
