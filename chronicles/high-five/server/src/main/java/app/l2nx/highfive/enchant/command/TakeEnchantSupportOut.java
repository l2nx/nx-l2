/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.enchant.command;

import app.l2nx.engine.core.session.command.Command;

/** Takes the support item out of the window of a scroll. */
public record TakeEnchantSupportOut() implements Command {}
