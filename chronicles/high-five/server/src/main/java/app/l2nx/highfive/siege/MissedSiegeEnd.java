/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.siege;

import app.l2nx.engine.core.event.DomainEvent;
import java.util.List;
import lombok.Builder;

/**
 * Published at the start of the server for a siege that has ended while it was down.
 *
 * @param clanIds who took part
 * @param winnerClanId 0 for a draw
 */
@Builder(toBuilder = true)
public record MissedSiegeEnd(int castleId, List<Integer> clanIds, int winnerClanId) implements DomainEvent {
    public MissedSiegeEnd {
        clanIds = List.copyOf(clanIds);
    }
}
