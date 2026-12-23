/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.inventory.command;

import app.l2nx.engine.core.session.command.Command;
import java.util.List;

/** Where the player keeps its items in the window of the inventory: the client sorts, the server remembers. */
public record ArrangeInventory(List<Place> places) implements Command {
    public ArrangeInventory {
        places = List.copyOf(places);
    }

    public record Place(int itemHandle, int slot) {}
}
