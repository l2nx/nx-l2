/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.script;

import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Playable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Summon;
import app.l2nx.highfive.mechanics.skill.Skill;
import lombok.Builder;

/**
 * A hit that an NPC took.
 *
 * @param player who struck, or whose summon did
 * @param skill {@code null} for a plain hit
 */
@Builder(toBuilder = true)
public record Attack(Player player, Npc npc, int damage, Skill skill, boolean bySummon) {
    public boolean isBySummon(int summonHandle) {
        final Summon summon = summon();
        return (summon != null) && (summon.getObjectId() == summonHandle);
    }

    /** @return {@code null} when the player struck themselves */
    public Summon summon() {
        return bySummon ? player.getSummon() : null;
    }

    /** The one that struck: the player, or the summon that is still there. */
    public Playable attacker() {
        final Summon summon = summon();
        return summon == null ? player : summon;
    }
}
