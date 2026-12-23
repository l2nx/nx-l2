/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.movement.command;

import app.l2nx.engine.core.session.command.CoalescableCommand;
import lombok.Builder;
import org.jspecify.annotations.Nullable;

/** @param turns the places of the reports it stands for as well, {@code null} for none */
@Builder(toBuilder = true)
public record ReportPosition(
        int x, int y, int z, int heading, @Nullable Turns turns) implements CoalescableCommand {
    @Override
    public @Nullable ReportPosition mergedWith(CoalescableCommand earlier) {
        final ReportPosition before = (ReportPosition) earlier;
        final Turns walked = Turns.with(before.turns, before.x, before.y, before.z);
        return walked == null ? null : toBuilder().turns(walked).build();
    }
}
