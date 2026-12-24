/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.siege.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.mechanics.siege.SiegeClanType;
import java.util.List;

public record SiegeDefendersShown(int castleId, List<Defender> clans) implements ViewEvent {
    public SiegeDefendersShown {
        clans = List.copyOf(clans);
    }

    /** @param standing whether it owns the castle, may defend it, or waits for the word of the owner */
    public record Defender(SiegeClanView clan, SiegeClanType standing) {}
}
