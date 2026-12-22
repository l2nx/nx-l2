/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.shop;

/** Whose shop it is. */
public enum ShopTerms {
    MERCHANT,
    /** The chamberlain of a castle. */
    CASTLE,
    /** The mercenary manager of a castle. The prices of his lists include all taxes. */
    MERCENARIES,
    /** The manager of a clan hall whose clan has bought the creation of items. */
    CLAN_HALL,
    /** The shop of the community board, which no NPC opens. */
    BOARD,
    /** Any list, opened by a command. */
    GAME_MASTER;

    boolean hasNpc() {
        return (this != BOARD) && (this != GAME_MASTER);
    }
}
