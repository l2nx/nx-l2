/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.script;

import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mechanics.skill.Skill;
import java.util.List;
import lombok.Builder;

/** A player, or their summon, cast a skill near an NPC, at whomever. */
@Builder(toBuilder = true)
public record SkillSeen(Npc npc, Player caster, Skill skill, List<WorldObject> targets) {}
