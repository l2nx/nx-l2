/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.shop.command;

import app.l2nx.engine.core.session.command.Command;
import java.util.List;
import lombok.Builder;

@Builder(toBuilder = true)
public record BuyFromShop(int listId, List<Line> lines) implements Command {
    public BuyFromShop {
        lines = List.copyOf(lines);
    }

    @Builder(toBuilder = true)
    public record Line(int itemTemplateId, long count) {}
}
