/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.shop.command;

import app.l2nx.engine.core.session.command.Command;
import java.util.List;
import lombok.Builder;

/** @param positions in the refund list the player was shown last, from 0 */
@Builder(toBuilder = true)
public record TakeRefund(int listId, List<Integer> positions) implements Command {
    public TakeRefund {
        positions = List.copyOf(positions);
    }
}
