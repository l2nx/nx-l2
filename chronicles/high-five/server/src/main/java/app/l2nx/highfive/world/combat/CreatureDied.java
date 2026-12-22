/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.world.combat;

import app.l2nx.engine.core.event.DomainEvent;
import app.l2nx.highfive.entity.actor.Creature;

/**
 * Published once per death, after its last step.
 * @param killer {@code null} when nobody killed it
 */
public record CreatureDied(Creature creature, Creature killer) implements DomainEvent {}
