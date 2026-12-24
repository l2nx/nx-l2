/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.manor.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import java.util.List;

/** The castles that have a manor, by id. */
public record ManorCastlesListed(List<Row> castles) implements ViewEvent {
    public ManorCastlesListed {
        castles = List.copyOf(castles);
    }

    public record Row(int castleId, String name) {}
}
