/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.enchant.command;

import app.l2nx.engine.core.session.command.Command;

/** Puts a scroll into the window of scrolls, which is open already. */
public record PutEnchantScroll(int scrollHandle) implements Command {}
