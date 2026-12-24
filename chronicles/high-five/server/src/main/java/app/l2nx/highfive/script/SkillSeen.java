/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.script;

import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Playable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Summon;
import app.l2nx.highfive.mechanics.skill.Skill;
import java.util.List;
import lombok.Builder;

/** A player, or their summon, cast a skill near an NPC, at whomever. */
@Builder(toBuilder = true)
public record SkillSeen(Npc npc, Player caster, Skill skill, List<WorldObject> targets, boolean bySummon) {
    /** @return {@code null} when the player has cast it themselves */
    public Summon summon() {
        return bySummon ? caster.getSummon() : null;
    }

    /** The one that has cast it: the player, or the summon that is still there. */
    public Playable attacker() {
        final Summon summon = summon();
        return summon == null ? caster : summon;
    }
}
