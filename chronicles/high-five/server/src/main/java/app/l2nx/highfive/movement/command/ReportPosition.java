/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.movement.command;

import app.l2nx.engine.core.session.command.CoalescableCommand;
import app.l2nx.highfive.movement.model.Steps;
import lombok.Builder;
import org.jspecify.annotations.Nullable;

/** @param steps the places of the reports it stands for as well, {@code null} for none */
@Builder(toBuilder = true)
public record ReportPosition(
        int x, int y, int z, int heading, @Nullable Steps steps) implements CoalescableCommand {
    @Override
    public @Nullable ReportPosition mergedWith(CoalescableCommand earlier) {
        final ReportPosition before = (ReportPosition) earlier;
        final Steps walked = Steps.with(before.steps, before.x, before.y, before.z);
        return walked == null ? null : toBuilder().steps(walked).build();
    }
}
