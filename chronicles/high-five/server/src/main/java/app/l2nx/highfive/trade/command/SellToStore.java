/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.trade.command;

import app.l2nx.engine.core.session.command.Command;
import java.util.List;

/** @param ownerHandle of the character with the store */
public record SellToStore(int ownerHandle, List<Row> rows) implements Command {
    public SellToStore {
        rows = List.copyOf(rows);
    }

    /** @param price of one piece, as the customer has read it */
    public record Row(int itemHandle, int itemTemplateId, long count, long price) {}
}
