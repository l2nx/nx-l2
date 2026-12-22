/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.world.combat;

/** What one player is to another, as far as a client draws it. */
public enum Relation {
    CLAN_MEMBER,
    CLAN_LEADER,
    SAME_CLAN,
    ALLIANCE_MEMBER,
    IN_SIEGE,
    SIEGE_ATTACKER,
    SIEGE_ALLY,
    SIEGE_ENEMY,
    TERRITORY_WAR,
    /** The clan of the viewer has declared war, this one has not answered. */
    ONE_SIDED_WAR,
    MUTUAL_WAR
}
