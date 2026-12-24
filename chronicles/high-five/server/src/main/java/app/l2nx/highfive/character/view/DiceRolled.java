/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.character.view;

import app.l2nx.highfive.replication.view.CrowdViewEvent;
import lombok.Builder;

/** @param x where the dice falls, as {@code y} and {@code z} */
@Builder(toBuilder = true)
public record DiceRolled(int handle, int itemTemplateId, int number, int x, int y, int z) implements CrowdViewEvent {
    @Override
    public Kind crowdKind() {
        return Kind.GESTURE;
    }
}
