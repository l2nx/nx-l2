/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 *
 * Copyright (c) 2013 L2jMobius
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
 * WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR
 * IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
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
