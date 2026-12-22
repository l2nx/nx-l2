/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.world.view;

import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.enums.player.PrivateStoreType;

/** What everybody sees a player do. */
public interface PlayerActivityView extends ActivityView {
    boolean seated();

    PrivateStoreType privateStore();

    /** Waits in a room of the party search. */
    boolean seeksParty();

    /** Where the float of its fishing line lies, {@code null} when it does not fish. */
    Location bait();
}
