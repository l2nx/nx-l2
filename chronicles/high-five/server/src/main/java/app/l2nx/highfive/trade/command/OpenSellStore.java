/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.trade.command;

import app.l2nx.engine.core.session.command.Command;
import java.util.List;

/** The owner has confirmed the list of what is on sale; an empty one ends the store. */
public record OpenSellStore(boolean soldAsAWhole, List<Row> rows) implements Command {
    public OpenSellStore {
        rows = List.copyOf(rows);
    }

    /** @param price of one piece */
    public record Row(int itemHandle, long count, long price) {}
}
