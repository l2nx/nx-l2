/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.skill;

import app.l2nx.engine.core.event.DomainEvent;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mechanics.skill.Skill;

/** Published when a trainer has taught a skill and the player knows of it. */
public record SkillTaught(Player player, Skill skill) implements DomainEvent {}
