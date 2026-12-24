/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.script;

import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Playable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Summon;
import lombok.Builder;

/** @param player who struck last, also through a summon */
@Builder(toBuilder = true)
public record Kill(Player player, Npc npc, boolean bySummon) {
    /** @return {@code null} when the player killed the NPC themselves */
    public Summon summon() {
        return bySummon ? player.getSummon() : null;
    }

    /** The one that struck: the player, or the summon that is still there. */
    public Playable attacker() {
        final Summon summon = summon();
        return summon == null ? player : summon;
    }
}
