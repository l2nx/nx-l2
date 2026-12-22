/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.actor.enums.player;

/** What one player asked another for; only an answer to the same kind takes the request. */
public enum RequestKind {
    EXCHANGE,
    PARTY,
    PARTY_MATCHING_ROOM,
    COMMAND_CHANNEL,
    FRIEND,
    DUEL,
    PARTY_DUEL
}
