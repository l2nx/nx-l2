/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash.model;

/** What the test writes into the commit stream itself, so that a stored stream can be checked without its run. */
public enum StreamMark {
    /** The state after this transaction is what every later one is compared with. */
    SEEDED,
    /** What the character who learns skills begins with is there. */
    LEARNER_STORED,
    /** What the two who deal with a merchant begin with is there, and the castle of their clan. */
    SHOPPERS_STORED,
    /** What the character who changes its classes begins with is there. */
    CLASSES_STORED,
    /** What those who kill and die begin with is there. */
    MORTALS_STORED,
    /** What the character who enchants begins with is there. */
    ENCHANTER_STORED,
    /** What the character who augments weapons and enchants a skill begins with is there. */
    SMITH_STORED,
    /** What those who bid at the auctions of items begin with is there, and the auctions have begun. */
    BIDDERS_STORED,
    /** What the two clans who bid for a clan hall begin with is there. */
    HALL_BIDDERS_STORED,
    /** What a lord and a grower begin with is there, and the castle with its manor. */
    LORD_STORED,
    /** What the customer of the item mall begins with is there. */
    CUSTOMER_STORED,
    /** What a leader and the clan begin with is there. */
    LEADER_STORED,
    /** Who has subclasses certified is there, without a certificate. */
    CERTIFIED_STORED,
    /** Dimensional items wait for their character, and it has taken none. */
    GIFTS_STORED,
    /** The leader of a clan with a licence is there with its stones, and no airship is out. */
    CAPTAIN_STORED,
    /** Who uses its things up is there with all of them. */
    SUPPLIES_STORED,
    /** Who registers clans for sieges is there, and no clan is registered. */
    REGISTRANTS_STORED,
    /** The dwarf who runs errands is there, with its proof. */
    ERRANDS_STORED,
    /** Who gets a cursed weapon is there, without it. */
    CURSED_STORED,
    /** No server is running and one is about to start. */
    STARTING,
    /** The server about to start keeps the items on the ground over a restart. */
    GROUND_SAVED,
    /** Until the next start {@link app.l2nx.load.app.integration.crash.SeededItems} of the stores are only sold, for their price. */
    GOODS_ONLY_SOLD,
    /** One pet dies whose master will not be there when the body goes: its collar goes with the body, and nothing else. */
    COLLAR_GOES,
    /** From now on the database takes the enchant level it refused; one item with it is in the game. */
    REFUSED_VALUE_TAKEN,
    /** The server has loaded the world and nobody has logged in yet. */
    STARTED
}
