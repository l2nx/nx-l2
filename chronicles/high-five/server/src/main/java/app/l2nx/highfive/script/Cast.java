/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.script;

import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mechanics.skill.Skill;
import lombok.Builder;

/**
 * An NPC finished casting the skill.
 *
 * @param target the player it was cast at, or whose summon
 */
@Builder(toBuilder = true)
public record Cast(Npc npc, Skill skill, Player target) {}
