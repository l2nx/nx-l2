/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.siege.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import java.util.List;

public record SiegeAttackersShown(int residenceId, List<SiegeClanView> clans) implements ViewEvent {
    public SiegeAttackersShown {
        clans = List.copyOf(clans);
    }
}
