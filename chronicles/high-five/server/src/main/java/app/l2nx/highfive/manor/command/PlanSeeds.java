/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.manor.command;

import app.l2nx.engine.core.session.command.Command;
import java.util.List;
import lombok.Builder;

/** What the manor of a castle will sell in the next period. */
public record PlanSeeds(int castleId, List<Line> lines) implements Command {
    public PlanSeeds {
        lines = List.copyOf(lines);
    }

    @Builder(toBuilder = true)
    public record Line(int seedId, long count, long price) {}
}
