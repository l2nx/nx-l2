/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.replication;

import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import java.util.Collection;

/** Shows the current appearance of a player or a summon to some of its viewers, those who have missed a change. */
@FunctionalInterface
public interface AppearanceSender {
    void send(Creature shown, Collection<Player> viewers);
}
