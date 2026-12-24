/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.shop.command;

import app.l2nx.engine.core.session.command.Command;
import java.util.List;

/** Goods of a merchant the player wants to see on itself. */
public record TryOnItems(int listId, List<Integer> itemTemplateIds) implements Command {
    public TryOnItems {
        itemTemplateIds = List.copyOf(itemTemplateIds);
    }
}
