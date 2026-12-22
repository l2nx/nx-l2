/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.boot.integration.recording;

/** Which moves of a quest are played in a party too, because its script may choose another member than the player. */
enum PartyMoves {
    KILLS,
    /** The script asks for the party by itself, maybe also when somebody talks. */
    ALL
}
