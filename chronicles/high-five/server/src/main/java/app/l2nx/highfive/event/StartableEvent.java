/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.event;

import app.l2nx.highfive.entity.actor.Player;

/** What begins at the times of a schedule or by the word of a game master, see {@link EventStarts}. */
public interface StartableEvent {
    boolean isRunning();

    /** Asked only while it does not run. */
    void begin();

    /** Ends it before its time; asked only while it runs. */
    void cancel();

    /**
     * A word of a game master that is about this event alone.
     *
     * @param order what follows the name of the event, {@code null} for nothing
     * @return the page of the script the game master reads next, {@code null} for none
     */
    default String obey(Player gameMaster, String order) {
        return null;
    }
}
