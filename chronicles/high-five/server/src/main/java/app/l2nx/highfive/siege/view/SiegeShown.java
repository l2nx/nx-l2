/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.siege.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import java.time.Instant;
import java.util.List;
import lombok.Builder;

/**
 * The window that asks a clan whose side it takes.
 *
 * @param lord whether the viewer leads the clan that owns the residence
 * @param owner {@code null} when nobody does
 * @param date of the siege, {@code null} while the viewer may still choose it
 * @param choices the times the viewer may choose from
 */
@Builder(toBuilder = true)
public record SiegeShown(
        int residenceId, boolean lord, SiegeClanView owner, Instant now, Instant date, List<Instant> choices)
        implements ViewEvent {
    public SiegeShown {
        choices = List.copyOf(choices);
    }
}
