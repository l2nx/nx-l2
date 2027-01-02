/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.clan;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.partition.WorldFact;

/** Published when a player in the game has joined a clan or is a member of theirs no more, after all that goes with it. */
public record ClanMembershipChanged(Player player) implements WorldFact {}
