/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.script;

import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Playable;
import app.l2nx.highfive.entity.actor.Player;
import lombok.Builder;

/** A player, or their summon, came into the aggression range of an NPC. */
@Builder(toBuilder = true)
public record Approach(Player player, Npc npc, boolean bySummon) {
    /** @return who came: the player, or the summon; {@code null} when that one is gone already */
    public Playable comer() {
        return bySummon ? player.getSummon() : player;
    }
}
