/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.clan.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import java.util.List;

/** @param against the wars declared against the clan, not those it has declared */
public record WarsShown(boolean against, List<War> wars) implements ViewEvent {
    public WarsShown {
        wars = List.copyOf(wars);
    }

    /** @param mutual whether both clans have declared it */
    public record War(String clanName, boolean mutual) {}
}
