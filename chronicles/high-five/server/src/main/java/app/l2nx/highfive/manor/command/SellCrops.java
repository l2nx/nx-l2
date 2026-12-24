/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.manor.command;

import app.l2nx.engine.core.session.command.Command;
import java.util.List;
import lombok.Builder;

public record SellCrops(List<Line> lines) implements Command {
    public SellCrops {
        lines = List.copyOf(lines);
    }

    /** @param castleId whose manor buys the crops */
    @Builder(toBuilder = true)
    public record Line(int itemHandle, int cropId, int castleId, long count) {}
}
