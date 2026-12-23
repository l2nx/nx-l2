/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.item;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.instance.Item;

/** Gives a player the skills of the items it holds. Exactly one bean: without it items would give none. */
public interface ItemSkills {
    /** In the place of all that the same giver gave before. */
    void give(Player player, GivenSkills given);

    /** Whether the player is casting a skill that the item gives, by whichever item it is paid. */
    boolean isCasting(Player player, Item item);
}
