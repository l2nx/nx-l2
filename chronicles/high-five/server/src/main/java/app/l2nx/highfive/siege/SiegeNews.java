/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.siege;

import app.l2nx.engine.core.event.DomainEvent;
import app.l2nx.engine.core.session.outbound.ViewEvent;
import java.util.List;
import lombok.Builder;

/**
 * Published when a siege has something to say to its clans at the start of the server, while nobody is in the game.
 *
 * @param clanIds who takes part, or took part
 */
@Builder(toBuilder = true)
public record SiegeNews(List<Integer> clanIds, List<ViewEvent> messages) implements DomainEvent {
    public SiegeNews {
        clanIds = List.copyOf(clanIds);
        messages = List.copyOf(messages);
    }
}
