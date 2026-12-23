/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.movement.command;

import app.l2nx.engine.core.session.command.CoalescableCommand;
import app.l2nx.highfive.movement.MoveInput;
import app.l2nx.highfive.movement.model.Steps;
import lombok.Builder;
import org.jspecify.annotations.Nullable;

/** @param steps the places of the steps it stands for as well, {@code null} for none */
@Builder(toBuilder = true)
public record MoveTo(
        int targetX,
        int targetY,
        int targetZ,
        int originX,
        int originY,
        int originZ,
        MoveInput input,
        @Nullable Steps steps)
        implements CoalescableCommand {
    /** The latest click counts alone. A step has been walked, so the later one keeps where it began. */
    @Override
    public @Nullable MoveTo mergedWith(CoalescableCommand earlier) {
        final MoveTo before = (MoveTo) earlier;
        if (input != before.input) {
            return null;
        }
        if (input == MoveInput.MOUSE) {
            return this;
        }
        final Steps walked = Steps.with(before.steps, before.originX, before.originY, before.originZ);
        return walked == null ? null : toBuilder().steps(walked).build();
    }
}
