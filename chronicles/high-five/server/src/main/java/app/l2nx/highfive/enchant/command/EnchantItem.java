/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.enchant.command;

import app.l2nx.engine.core.session.command.Command;

/** @param afterABar the client lets the player wait for a bar to fill first, so one that comes earlier is not from it */
public record EnchantItem(int itemHandle, boolean afterABar) implements Command {}
