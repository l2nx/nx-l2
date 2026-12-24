/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.itemauction.command;

import app.l2nx.engine.core.session.command.Command;

/** The open window asks again and again, to follow the bids. */
public record ShowItemAuction(int auctioneerId) implements Command {}
