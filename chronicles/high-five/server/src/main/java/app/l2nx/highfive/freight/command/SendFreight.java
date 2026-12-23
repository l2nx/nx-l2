/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.freight.command;

import app.l2nx.engine.core.session.command.Command;
import app.l2nx.highfive.warehouse.ItemAmount;
import java.util.List;

public record SendFreight(int receiverHandle, List<ItemAmount> items) implements Command {
    public SendFreight {
        items = List.copyOf(items);
    }
}
