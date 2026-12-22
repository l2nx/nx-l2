/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.world.combat;

import app.l2nx.engine.core.event.DomainEvent;
import app.l2nx.highfive.entity.actor.Creature;

/**
 * Published once per death, right after the creature is marked dead: its items are still in the bag, its effects still on
 * (a summon has stored its own), and the common steps of the death follow. Whoever wants to revive or move the creature does it in a task of its own.
 * @param killer {@code null} when nobody killed it
 */
public record CreatureDied(Creature creature, Creature killer) implements DomainEvent {}
