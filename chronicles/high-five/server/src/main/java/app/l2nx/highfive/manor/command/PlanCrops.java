/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.manor.command;

import app.l2nx.engine.core.session.command.Command;
import java.util.List;
import lombok.Builder;

/** What the manor of a castle will buy in the next period. */
public record PlanCrops(int castleId, List<Line> lines) implements Command {
    public PlanCrops {
        lines = List.copyOf(lines);
    }

    /** @param reward 1 or 2, which of the two the seller gets */
    @Builder(toBuilder = true)
    public record Line(int cropId, long count, long price, int reward) {}
}
