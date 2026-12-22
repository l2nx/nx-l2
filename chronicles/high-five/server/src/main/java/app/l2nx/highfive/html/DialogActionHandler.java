/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.html;

import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;

/** Runs one type of link. At most one bean per type; a type without one still goes to {@link UntypedLinks}. */
public interface DialogActionHandler<A extends DialogAction> {
    Class<A> actionType();

    /** Whether the link does nothing on a page of no NPC. */
    default boolean needsNpc() {
        return true;
    }

    /**
     * @param npc the NPC whose page offered the link, alive and in reach; {@code null} for a page of no NPC
     * @param input what the player typed into the link, never part of the action except in an {@code AdminCommand}; {@code null} for none
     */
    void follow(Player player, Npc npc, A action, String input);
}
