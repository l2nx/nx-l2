/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.enchant.command;

import app.l2nx.engine.core.session.command.Command;

/**
 * @param itemHandle {@link #NO_ITEM} closes the window
 * @param attempts the most stones to use, one after another while they work
 */
public record EnchantAttribute(int itemHandle, long attempts) implements Command {
    public static final int NO_ITEM = -1;
}
