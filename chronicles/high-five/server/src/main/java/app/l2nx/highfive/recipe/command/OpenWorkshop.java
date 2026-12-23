/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.recipe.command;

import app.l2nx.engine.core.session.command.Command;
import app.l2nx.highfive.recipe.WorkshopOffer;
import java.util.List;

/** The player sits down and crafts for others. */
public record OpenWorkshop(List<WorkshopOffer> offers) implements Command {
    public OpenWorkshop {
        offers = List.copyOf(offers);
    }
}
