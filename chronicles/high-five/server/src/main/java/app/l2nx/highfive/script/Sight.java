/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.script;

import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import lombok.Builder;

/** A creature came into the view of an NPC. */
@Builder(toBuilder = true)
public record Sight(Npc npc, Creature seen) {
    /** The player himself or the owner of the summon; {@code null} for anybody else. */
    public Player player() {
        return seen.asPlayer();
    }
}
