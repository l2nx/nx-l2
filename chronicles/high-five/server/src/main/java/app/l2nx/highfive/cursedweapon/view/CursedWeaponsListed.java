/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.cursedweapon.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import java.util.List;

/** All there are in the game, whether somebody holds them or not. */
public record CursedWeaponsListed(List<Integer> itemTemplateIds) implements ViewEvent {
    public CursedWeaponsListed {
        itemTemplateIds = List.copyOf(itemTemplateIds);
    }
}
